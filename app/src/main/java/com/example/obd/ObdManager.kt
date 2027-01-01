package com.example.obd

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

private val SPP_UUID: UUID = UUID.fromString("00001101-0000-1000-8000-00805F9B34FB")

/**
 * Manages real Classic Bluetooth SPP / RFCOMM communication with ELM327 OBD-II adapters.
 * Never fabricates or simulates telemetry when disconnected.
 */
class ObdManager(private val context: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val ioMutex = Mutex()

    private val bluetoothAdapter: BluetoothAdapter?
        get() = context.getSystemService(BluetoothManager::class.java)?.adapter

    private var socket: BluetoothSocket? = null
    private var inputStream: InputStream? = null
    private var outputStream: OutputStream? = null
    private var pollJob: Job? = null

    private val _telemetry = MutableStateFlow(ObdTelemetry())
    val telemetry: StateFlow<ObdTelemetry> = _telemetry.asStateFlow()

    private val _pairedDevices = MutableStateFlow<List<ObdDeviceItem>>(emptyList())
    val pairedDevices: StateFlow<List<ObdDeviceItem>> = _pairedDevices.asStateFlow()

    fun hasBluetoothPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun isBluetoothEnabled(): Boolean {
        return runCatching { bluetoothAdapter?.isEnabled == true }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    fun refreshPairedDevices(): List<ObdDeviceItem> {
        if (!hasBluetoothPermission()) {
            _pairedDevices.value = emptyList()
            return emptyList()
        }
        val adapter = bluetoothAdapter ?: run {
            _pairedDevices.value = emptyList()
            return emptyList()
        }
        val obdKeywords = listOf("obd", "elm", "vgate", "konnwei", "veepeak", "carista", "autel", "scan", "icar", "bafx")
        val items = runCatching {
            adapter.bondedDevices.orEmpty().map { dev: BluetoothDevice ->
                val safeName = dev.name?.takeIf { it.isNotBlank() } ?: "Bluetooth Cihaz (${dev.address.takeLast(5)})"
                val isObd = obdKeywords.any { safeName.contains(it, ignoreCase = true) }
                ObdDeviceItem(
                    name = safeName,
                    address = dev.address,
                    isLikelyObd = isObd,
                )
            }.sortedWith(compareByDescending<ObdDeviceItem> { it.isLikelyObd }.thenBy { it.name })
        }.getOrDefault(emptyList())
        _pairedDevices.value = items
        return items
    }

    @SuppressLint("MissingPermission")
    fun connectToDevice(deviceItem: ObdDeviceItem) {
        if (!hasBluetoothPermission()) {
            _telemetry.update {
                it.copy(
                    connectionState = ObdConnectionState.ERROR,
                    errorMessage = "OBD cihazına bağlanmak için Bluetooth izni gerekli.",
                    statusMessage = "Bluetooth izni bekleniyor",
                )
            }
            return
        }
        val adapter = bluetoothAdapter
        if (adapter == null || !isBluetoothEnabled()) {
            _telemetry.update {
                it.copy(
                    connectionState = ObdConnectionState.ERROR,
                    errorMessage = "Lütfen telefonunuzdan Bluetooth'u açın.",
                    statusMessage = "Bluetooth kapalı",
                )
            }
            return
        }

        disconnectInternal()
        _telemetry.value = ObdTelemetry(
            connectionState = ObdConnectionState.CONNECTING,
            connectedDeviceName = deviceItem.name,
            connectedAddress = deviceItem.address,
            statusMessage = "${deviceItem.name} bağlanıyor…",
            gearSourceNote = "Bağlanıyor…",
        )

        pollJob = scope.launch {
            try {
                runCatching { adapter.cancelDiscovery() }
                val device = adapter.getRemoteDevice(deviceItem.address)
                val btSocket = createRfcommSocket(device)
                btSocket.connect()

                socket = btSocket
                inputStream = btSocket.inputStream
                outputStream = btSocket.outputStream

                _telemetry.update {
                    it.copy(
                        connectionState = ObdConnectionState.INITIALIZING,
                        statusMessage = "ELM327 protokolü başlatılıyor…",
                        errorMessage = null,
                    )
                }

                // Standard ELM327 initialization sequence
                sendCommand("ATZ", timeoutMs = 2000L)
                delay(400L)
                sendCommand("ATE0")
                sendCommand("ATL0")
                sendCommand("ATS0")
                sendCommand("ATH0")
                sendCommand("ATSP0", timeoutMs = 1500L)

                val protocolRaw = sendCommand("ATDP", timeoutMs = 1200L)
                val cleanProto = ObdProtocolParser.cleanResponse(protocolRaw)
                    .takeIf { it.isNotBlank() && !it.contains("?", ignoreCase = true) }
                val vinRaw = sendCommand("0902", timeoutMs = 1600L)
                val vin = ObdProtocolParser.parseVin(vinRaw)

                _telemetry.update {
                    it.copy(
                        connectionState = ObdConnectionState.CONNECTED,
                        protocolName = cleanProto ?: "Otomatik OBD-II",
                        vin = vin,
                        statusMessage = "Canlı OBD-II verisi alınıyor",
                        errorMessage = null,
                    )
                }

                var cycle = 0
                while (isActive && socket?.isConnected == true) {
                    pollCycle(readExtendedPids = (cycle % 3 == 0))
                    cycle++
                    delay(280L)
                }
            } catch (e: IOException) {
                disconnectInternal()
                _telemetry.update {
                    it.copy(
                        connectionState = ObdConnectionState.ERROR,
                        statusMessage = "Bağlantı kesildi",
                        errorMessage = "OBD cihazına ulaşılamadı. Kontağın açık ve adaptörün takılı olduğundan emin olun.",
                        gearSourceNote = "Bağlı değil",
                    )
                }
            } catch (e: SecurityException) {
                disconnectInternal()
                _telemetry.update {
                    it.copy(
                        connectionState = ObdConnectionState.ERROR,
                        statusMessage = "Bluetooth izni yok",
                        errorMessage = "Bluetooth bağlantı iznini onaylayın.",
                        gearSourceNote = "Bağlı değil",
                    )
                }
            }
        }
    }

    @SuppressLint("MissingPermission")
    private fun createRfcommSocket(device: BluetoothDevice): BluetoothSocket {
        return try {
            device.createRfcommSocketToServiceRecord(SPP_UUID)
        } catch (_: Exception) {
            device.createInsecureRfcommSocketToServiceRecord(SPP_UUID)
        }
    }

    private suspend fun pollCycle(readExtendedPids: Boolean) {
        val speed = ObdProtocolParser.parseSpeedKmh(sendCommand("010D"))
        val rpm = ObdProtocolParser.parseRpm(sendCommand("010C"))
        val directGear = ObdProtocolParser.parseDirectGear01A4(sendCommand("01A4"))
        val throttle = ObdProtocolParser.parsePercent(sendCommand("0111"), "4111")
        val load = ObdProtocolParser.parsePercent(sendCommand("0104"), "4104")
        val voltage = ObdProtocolParser.parseVoltage(sendCommand("ATRV"))
        val maf = ObdProtocolParser.parseMaf(sendCommand("0110"))

        val (gearLabel, gearDirect, gearNote) = if (directGear != null) {
            Triple(directGear, true, "OBD Doğrudan (PID 01A4)")
        } else {
            val (est, note) = ObdProtocolParser.estimateGearFromRpmSpeed(rpm, speed)
            Triple(est, false, note)
        }
        val (lPer100, lPerHour) = ObdProtocolParser.estimateFuelConsumption(maf, speed)

        var coolant: Int? = null
        var oil: Int? = null
        var intake: Int? = null
        var ambient: Int? = null
        var fuelLevel: Float? = null
        var mapKpa: Int? = null
        var baroKpa: Int? = null
        var timing: Float? = null
        var stft: Float? = null
        var ltft: Float? = null
        var milStatus: Pair<Boolean, Int>? = null

        if (readExtendedPids) {
            coolant = ObdProtocolParser.parseTempMinus40(sendCommand("0105"), "4105")
            oil = ObdProtocolParser.parseTempMinus40(sendCommand("015C"), "415C")
            intake = ObdProtocolParser.parseTempMinus40(sendCommand("010F"), "410F")
            ambient = ObdProtocolParser.parseTempMinus40(sendCommand("0146"), "4146")
            fuelLevel = ObdProtocolParser.parsePercent(sendCommand("012F"), "412F")
            mapKpa = ObdProtocolParser.parseSingleByte(sendCommand("010B"), "410B")
            baroKpa = ObdProtocolParser.parseSingleByte(sendCommand("0133"), "4133")
            timing = ObdProtocolParser.parseTimingAdvance(sendCommand("010E"))
            stft = ObdProtocolParser.parseFuelTrim(sendCommand("0106"), "4106")
            ltft = ObdProtocolParser.parseFuelTrim(sendCommand("0107"), "4107")
            milStatus = ObdProtocolParser.parseMilAndDtcCount(sendCommand("0101"))
        }

        _telemetry.update { cur ->
            cur.copy(
                connectionState = ObdConnectionState.CONNECTED,
                speedKmh = speed ?: cur.speedKmh,
                rpm = rpm ?: cur.rpm,
                gearLabel = gearLabel ?: cur.gearLabel,
                gearIsDirectFromObd = gearDirect,
                gearSourceNote = gearNote,
                throttlePercent = throttle ?: cur.throttlePercent,
                engineLoadPercent = load ?: cur.engineLoadPercent,
                batteryVoltageV = voltage ?: cur.batteryVoltageV,
                mafGramsPerSec = maf ?: cur.mafGramsPerSec,
                fuelRateLPer100Km = lPer100 ?: cur.fuelRateLPer100Km,
                fuelRateLPerHour = lPerHour ?: cur.fuelRateLPerHour,
                coolantTempC = coolant ?: cur.coolantTempC,
                oilTempC = oil ?: cur.oilTempC,
                intakeTempC = intake ?: cur.intakeTempC,
                ambientTempC = ambient ?: cur.ambientTempC,
                fuelLevelPercent = fuelLevel ?: cur.fuelLevelPercent,
                mapKpa = mapKpa ?: cur.mapKpa,
                barometricKpa = baroKpa ?: cur.barometricKpa,
                timingAdvanceDeg = timing ?: cur.timingAdvanceDeg,
                shortTermFuelTrimPct = stft ?: cur.shortTermFuelTrimPct,
                longTermFuelTrimPct = ltft ?: cur.longTermFuelTrimPct,
                milOn = milStatus?.first ?: cur.milOn,
                dtcCount = milStatus?.second ?: cur.dtcCount,
                lastUpdateMillis = System.currentTimeMillis(),
            )
        }
    }

    fun readTroubleCodes() {
        if (!_telemetry.value.isConnected) return
        scope.launch {
            _telemetry.update { it.copy(isScanningDtc = true) }
            try {
                val raw = sendCommand("03", timeoutMs = 2000L)
                val codes = ObdProtocolParser.parseDtcCodes(raw)
                _telemetry.update {
                    it.copy(
                        dtcCodes = codes,
                        dtcCount = codes.size.coerceAtLeast(if (it.milOn) it.dtcCount else 0),
                        isScanningDtc = false,
                        statusMessage = if (codes.isEmpty()) "Kayıtlı arıza kodu bulunamadı" else "${codes.size} arıza kodu okundu",
                    )
                }
            } catch (_: Exception) {
                _telemetry.update {
                    it.copy(
                        isScanningDtc = false,
                        errorMessage = "Arıza kodları okunamadı.",
                    )
                }
            }
        }
    }

    fun clearTroubleCodes() {
        if (!_telemetry.value.isConnected) return
        scope.launch {
            try {
                sendCommand("04", timeoutMs = 2000L)
                _telemetry.update {
                    it.copy(
                        dtcCodes = emptyList(),
                        dtcCount = 0,
                        milOn = false,
                        statusMessage = "Arıza kodları silme komutu gönderildi",
                    )
                }
            } catch (_: Exception) {
                _telemetry.update { it.copy(errorMessage = "Arıza kodları silinemedi.") }
            }
        }
    }

    fun disconnect() {
        disconnectInternal()
        _telemetry.value = ObdTelemetry(
            connectionState = ObdConnectionState.DISCONNECTED,
            statusMessage = "OBD-II bağlantısı kapatıldı",
            gearSourceNote = "Bağlı değil",
        )
    }

    private fun disconnectInternal() {
        pollJob?.cancel()
        pollJob = null
        runCatching { inputStream?.close() }
        runCatching { outputStream?.close() }
        runCatching { socket?.close() }
        inputStream = null
        outputStream = null
        socket = null
    }

    private suspend fun sendCommand(cmd: String, timeoutMs: Long = 800L): String = ioMutex.withLock {
        val out = outputStream ?: throw IOException("Socket output closed")
        val inp = inputStream ?: throw IOException("Socket input closed")

        out.write("$cmd\r".toByteArray(Charsets.US_ASCII))
        out.flush()

        val buffer = StringBuilder()
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (inp.available() > 0) {
                val c = inp.read()
                if (c < 0) throw IOException("EOF")
                val ch = c.toChar()
                if (ch == '>') break
                buffer.append(ch)
            } else {
                delay(18L)
            }
        }
        return buffer.toString()
    }

    fun release() {
        disconnectInternal()
    }
}
