package com.example.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BatteryChargingFull
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.BluetoothConnected
import androidx.compose.material.icons.outlined.BluetoothDisabled
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeviceThermostat
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.LocalGasStation
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Speed
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.obd.ObdConnectionState
import com.example.obd.ObdDeviceItem
import com.example.obd.ObdTelemetry
import com.example.ui.theme.ActiveEmerald
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.NavBlue
import com.example.ui.theme.SmokedGlassBorder
import com.example.ui.theme.TelemetryCyan
import kotlin.math.roundToInt

/**
 * Dedicated Vehicle Gear & ELM327 Bluetooth OBD-II Diagnostics page.
 * Shows 100% real data polled from a paired OBD-II adapter — never simulated values.
 */
@Composable
fun ObdScreen(
    obd: ObdTelemetry,
    pairedDevices: List<ObdDeviceItem>,
    hasBluetoothPermission: Boolean,
    isBluetoothEnabled: Boolean,
    isLandscape: Boolean,
    onRequestBluetoothPermission: () -> Unit,
    onRefreshDevices: () -> Unit,
    onConnectDevice: (ObdDeviceItem) -> Unit,
    onDisconnect: () -> Unit,
    onReadDtc: () -> Unit,
    onClearDtc: () -> Unit,
    onAskAiAboutCode: (String) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    var showDevicePicker by remember { mutableStateOf(false) }
    var showClearConfirm by remember { mutableStateOf(false) }

    if (showDevicePicker) {
        ObdDevicePickerDialog(
            devices = pairedDevices,
            hasPermission = hasBluetoothPermission,
            isBluetoothEnabled = isBluetoothEnabled,
            onRequestPermission = {
                showDevicePicker = false
                onRequestBluetoothPermission()
            },
            onRefresh = onRefreshDevices,
            onOpenBtSettings = {
                runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
            },
            onSelectDevice = { dev ->
                showDevicePicker = false
                onConnectDevice(dev)
            },
            onDismiss = { showDevicePicker = false },
        )
    }

    if (showClearConfirm) {
        AlertDialog(
            onDismissRequest = { showClearConfirm = false },
            title = { Text("Arıza Kodlarını Sil") },
            text = {
                Text(
                    "Bu işlem aracın ECU hafızasındaki arıza kodlarını (Mode 04) ve motor arıza lambasını temizler. " +
                        "Güvenlik için araç park halinde, motor kapalı ve kontak açıkken uygulayın.",
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showClearConfirm = false
                        onClearDtc()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = LiveCrimson),
                    modifier = Modifier.testTag("obd_confirm_clear_dtc_btn"),
                ) {
                    Text("Evet, Sil")
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearConfirm = false }) {
                    Text("Vazgeç")
                }
            },
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    0.0f to Color(0xFF060E16),
                    0.5f to Color(0xFF091420),
                    1.0f to Color(0xFF050B11),
                ),
            ),
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header
            item(key = "obd_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("obd_back_btn"),
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Geri",
                                tint = Color.White,
                            )
                        }
                        Column {
                            Text(
                                text = "Araç Vites & OBD-II",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                            )
                            Text(
                                text = obd.connectedDeviceName ?: obd.statusMessage,
                                style = MaterialTheme.typography.labelSmall,
                                color = when (obd.connectionState) {
                                    ObdConnectionState.CONNECTED -> ActiveEmerald
                                    ObdConnectionState.CONNECTING, ObdConnectionState.INITIALIZING -> AmberGlow
                                    ObdConnectionState.ERROR -> LiveCrimson
                                    ObdConnectionState.DISCONNECTED -> Color.White.copy(alpha = 0.65f)
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }

                    // Connection status pill
                    val statusColor = when (obd.connectionState) {
                        ObdConnectionState.CONNECTED -> ActiveEmerald
                        ObdConnectionState.CONNECTING, ObdConnectionState.INITIALIZING -> AmberGlow
                        ObdConnectionState.ERROR -> LiveCrimson
                        ObdConnectionState.DISCONNECTED -> TelemetryCyan
                    }
                    Surface(
                        shape = CircleShape,
                        color = statusColor.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, statusColor.copy(alpha = 0.65f)),
                        modifier = Modifier
                            .height(48.dp)
                            .clip(CircleShape)
                            .clickable {
                                if (!hasBluetoothPermission) {
                                    onRequestBluetoothPermission()
                                } else {
                                    onRefreshDevices()
                                    showDevicePicker = true
                                }
                            }
                            .testTag("obd_connect_pill"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            if (obd.isBusyConnecting) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp,
                                    color = statusColor,
                                )
                            } else {
                                Icon(
                                    imageVector = when {
                                        obd.isConnected -> Icons.Outlined.BluetoothConnected
                                        !isBluetoothEnabled -> Icons.Outlined.BluetoothDisabled
                                        else -> Icons.Outlined.Bluetooth
                                    },
                                    contentDescription = "OBD Bluetooth bağlantısı",
                                    tint = statusColor,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Text(
                                text = when (obd.connectionState) {
                                    ObdConnectionState.CONNECTED -> "Bağlı"
                                    ObdConnectionState.CONNECTING -> "Bağlanıyor"
                                    ObdConnectionState.INITIALIZING -> "Başlatılıyor"
                                    ObdConnectionState.ERROR -> "Tekrar"
                                    ObdConnectionState.DISCONNECTED -> "OBD Bağla"
                                },
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White,
                            )
                        }
                    }
                }
            }

            // Hero Digital Gear + RPM Cluster
            item(key = "obd_hero_cluster") {
                if (isLandscape) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        GearHeroCard(
                            obd = obd,
                            modifier = Modifier.weight(1f),
                        )
                        RpmAndSpeedCard(
                            obd = obd,
                            modifier = Modifier.weight(1.35f),
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        GearHeroCard(obd = obd, modifier = Modifier.fillMaxWidth())
                        RpmAndSpeedCard(obd = obd, modifier = Modifier.fillMaxWidth())
                    }
                }
            }

            // Connection & Adapter Controls Card
            item(key = "obd_connection_card") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xCC0D1B2A),
                    border = BorderStroke(1.dp, SmokedGlassBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.DirectionsCar,
                                    contentDescription = null,
                                    tint = TelemetryCyan,
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = "OBD-II Adaptör & Protokol",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = Color.White,
                                )
                            }
                            if (obd.vin != null) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = TelemetryCyan.copy(alpha = 0.14f),
                                ) {
                                    Text(
                                        text = obd.vin,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = TelemetryCyan,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                    )
                                }
                            }
                        }

                        Text(
                            text = obd.errorMessage
                                ?: if (obd.isConnected) {
                                    "Protokol: ${obd.protocolName ?: "Otomatik OBD-II"} • Canlı ELM327 veri akışı aktif."
                                } else {
                                    "ELM327 uyumlu Bluetooth OBD-II adaptörünüzü telefonunuzla eşleştirip seçin. Tüm vites, devir, sıcaklık, yakıt ve arıza kodu verileri doğrudan araçtan okunur."
                                },
                            style = MaterialTheme.typography.bodySmall,
                            color = if (obd.errorMessage != null) LiveCrimson else Color.White.copy(alpha = 0.78f),
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = {
                                    if (!hasBluetoothPermission) {
                                        onRequestBluetoothPermission()
                                    } else {
                                        onRefreshDevices()
                                        showDevicePicker = true
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = TelemetryCyan,
                                    contentColor = Color(0xFF04141D),
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("obd_select_device_btn"),
                            ) {
                                Icon(Icons.Outlined.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = if (!hasBluetoothPermission) "Bluetooth İzni" else if (obd.isConnected) "Cihaz Değiştir" else "Cihaz Seç",
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                )
                            }

                            if (obd.isConnected || obd.isBusyConnecting) {
                                OutlinedButton(
                                    onClick = onDisconnect,
                                    border = BorderStroke(1.dp, LiveCrimson.copy(alpha = 0.7f)),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("obd_disconnect_btn"),
                                ) {
                                    Text("Kes", color = LiveCrimson, fontWeight = FontWeight.SemiBold)
                                }
                            } else {
                                OutlinedButton(
                                    onClick = {
                                        runCatching { context.startActivity(Intent(Settings.ACTION_BLUETOOTH_SETTINGS)) }
                                    },
                                    border = BorderStroke(1.dp, SmokedGlassBorder),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("obd_bt_settings_btn"),
                                ) {
                                    Icon(Icons.Outlined.Settings, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Ayarlar", color = Color.White)
                                }
                            }
                        }
                    }
                }
            }

            // Section Title: Motor & Sıcaklık
            item(key = "obd_sec_engine") {
                SectionHeader("Motor & Sıcaklık Verileri")
            }
            item(key = "obd_grid_engine") {
                MetricGrid(
                    items = listOf(
                        ObdMetric("Hararet (Su)", obd.coolantTempC?.let { "$it °C" }, "PID 0105", Icons.Outlined.DeviceThermostat, if ((obd.coolantTempC ?: 0) >= 102) LiveCrimson else TelemetryCyan),
                        ObdMetric("Yağ Sıcaklığı", obd.oilTempC?.let { "$it °C" }, "PID 015C", Icons.Outlined.DeviceThermostat, AmberGlow),
                        ObdMetric("Motor Yükü", obd.engineLoadPercent?.let { "${it.roundToInt()} %" }, "PID 0104", Icons.Outlined.Speed, NavBlue),
                        ObdMetric("Gaz Kelebeği", obd.throttlePercent?.let { "${it.roundToInt()} %" }, "PID 0111", Icons.Outlined.Speed, ActiveEmerald),
                        ObdMetric("Ateşleme Avansı", obd.timingAdvanceDeg?.let { "${"%.1f".format(it)}°" }, "PID 010E", Icons.Outlined.Speed, Color(0xFFA78BFA)),
                        ObdMetric("Akü Voltajı", obd.batteryVoltageV?.let { "${"%.1f".format(it)} V" }, "ATRV", Icons.Outlined.BatteryChargingFull, if ((obd.batteryVoltageV ?: 12.6f) < 11.8f) LiveCrimson else ActiveEmerald),
                    ),
                    columns = if (isLandscape) 3 else 2,
                )
            }

            // Section Title: Yakıt & Hava
            item(key = "obd_sec_fuel") {
                SectionHeader("Yakıt, Hava & Basınç")
            }
            item(key = "obd_grid_fuel") {
                MetricGrid(
                    items = listOf(
                        ObdMetric("Yakıt Seviyesi", obd.fuelLevelPercent?.let { "${it.roundToInt()} %" }, "PID 012F", Icons.Outlined.LocalGasStation, AmberGlow),
                        ObdMetric(
                            "Anlık Tüketim",
                            obd.fuelRateLPer100Km?.let { "${"%.1f".format(it)} L/100" }
                                ?: obd.fuelRateLPerHour?.let { "${"%.1f".format(it)} L/s" },
                            "MAF Hesabı",
                            Icons.Outlined.LocalGasStation,
                            TelemetryCyan,
                        ),
                        ObdMetric("MAF Hava Akışı", obd.mafGramsPerSec?.let { "${"%.1f".format(it)} g/s" }, "PID 0110", Icons.Outlined.Speed, NavBlue),
                        ObdMetric("MAP Basıncı", obd.mapKpa?.let { "$it kPa" }, "PID 010B", Icons.Outlined.Speed, ActiveEmerald),
                        ObdMetric("Emme Havası", obd.intakeTempC?.let { "$it °C" }, "PID 010F", Icons.Outlined.DeviceThermostat, TelemetryCyan),
                        ObdMetric("Dış Sıcaklık", obd.ambientTempC?.let { "$it °C" }, "PID 0146", Icons.Outlined.DeviceThermostat, NavBlue),
                        ObdMetric("Barometrik", obd.barometricKpa?.let { "$it kPa" }, "PID 0133", Icons.Outlined.Speed, Color(0xFF94A3B8)),
                        ObdMetric("Kısa Yakıt Trim", obd.shortTermFuelTrimPct?.let { "${"%.1f".format(it)} %" }, "PID 0106", Icons.Outlined.LocalGasStation, AmberGlow),
                        ObdMetric("Uzun Yakıt Trim", obd.longTermFuelTrimPct?.let { "${"%.1f".format(it)} %" }, "PID 0107", Icons.Outlined.LocalGasStation, Color(0xFFA78BFA)),
                    ),
                    columns = if (isLandscape) 3 else 2,
                )
            }

            // Fault Codes (DTC) Card
            item(key = "obd_dtc_card") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = Color(0xCC0D1B2A),
                    border = BorderStroke(1.dp, if (obd.milOn || obd.dtcCodes.isNotEmpty()) LiveCrimson.copy(alpha = 0.65f) else SmokedGlassBorder),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.WarningAmber,
                                    contentDescription = "Arıza kodları",
                                    tint = if (obd.milOn || obd.dtcCodes.isNotEmpty()) LiveCrimson else ActiveEmerald,
                                    modifier = Modifier.size(22.dp),
                                )
                                Column {
                                    Text(
                                        text = "Arıza Kodları (DTC)",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = Color.White,
                                    )
                                    Text(
                                        text = when {
                                            !obd.isConnected -> "Okumak için OBD bağlantısı gerekli"
                                            obd.milOn -> "Motor arıza lambası AÇIK (${obd.dtcCount} kod)"
                                            obd.dtcCodes.isNotEmpty() -> "${obd.dtcCodes.size} kayıtlı kod bulundu"
                                            else -> "Motor arıza lambası kapalı • Temiz"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (obd.milOn || obd.dtcCodes.isNotEmpty()) LiveCrimson else Color.White.copy(alpha = 0.72f),
                                    )
                                }
                            }
                        }

                        if (obd.dtcCodes.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                obd.dtcCodes.forEach { code ->
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = LiveCrimson.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, LiveCrimson.copy(alpha = 0.45f)),
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(
                                                text = code,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                                color = Color.White,
                                            )
                                            TextButton(
                                                onClick = { onAskAiAboutCode(code) },
                                                modifier = Modifier.testTag("obd_explain_$code"),
                                            ) {
                                                Icon(Icons.Outlined.AutoAwesome, contentDescription = null, tint = TelemetryCyan, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("AI Açıkla", color = TelemetryCyan)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Button(
                                onClick = onReadDtc,
                                enabled = obd.isConnected && !obd.isScanningDtc,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = NavBlue,
                                    contentColor = Color(0xFF04141D),
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("obd_read_dtc_btn"),
                            ) {
                                if (obd.isScanningDtc) {
                                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp, color = Color(0xFF04141D))
                                } else {
                                    Icon(Icons.Outlined.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                }
                                Spacer(Modifier.width(6.dp))
                                Text("Kodları Oku", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { showClearConfirm = true },
                                enabled = obd.isConnected,
                                border = BorderStroke(1.dp, LiveCrimson.copy(alpha = if (obd.isConnected) 0.7f else 0.25f)),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("obd_clear_dtc_btn"),
                            ) {
                                Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = if (obd.isConnected) LiveCrimson else Color.Gray, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Sil", color = if (obd.isConnected) LiveCrimson else Color.Gray)
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun GearHeroCard(
    obd: ObdTelemetry,
    modifier: Modifier = Modifier,
) {
    val gearText = obd.gearLabel ?: "--"
    val accent = when {
        !obd.isConnected -> Color(0xFF64748B)
        gearText == "P" || gearText == "P / N" -> TelemetryCyan
        obd.rpm != null && obd.rpm >= 5000 -> LiveCrimson
        obd.rpm != null && obd.rpm >= 3400 -> AmberGlow
        else -> ActiveEmerald
    }
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color(0xD90A1724),
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.65f)),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 18.dp, horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = "AKTİF VİTES",
                style = MaterialTheme.typography.labelSmall.copy(
                    letterSpacing = 1.6.sp,
                    fontWeight = FontWeight.Bold,
                ),
                color = accent,
            )

            Box(
                modifier = Modifier.size(116.dp),
                contentAlignment = Alignment.Center,
            ) {
                Canvas(modifier = Modifier.fillMaxSize()) {
                    val stroke = 7.dp.toPx()
                    drawCircle(
                        color = Color.White.copy(alpha = 0.10f),
                        style = Stroke(width = stroke),
                    )
                    val rpmFrac = ((obd.rpm ?: 0) / 7000f).coerceIn(0f, 1f)
                    if (obd.isConnected && rpmFrac > 0.01f) {
                        drawArc(
                            color = accent,
                            startAngle = 140f,
                            sweepAngle = 260f * rpmFrac,
                            useCenter = false,
                            topLeft = Offset(stroke / 2f, stroke / 2f),
                            size = Size(size.width - stroke, size.height - stroke),
                            style = Stroke(width = stroke, cap = StrokeCap.Round),
                        )
                    }
                }
                Text(
                    text = gearText,
                    style = MaterialTheme.typography.displayLarge.copy(
                        fontSize = if (gearText.length > 2) 30.sp else 54.sp,
                        fontWeight = FontWeight.ExtraBold,
                    ),
                    color = Color.White,
                    textAlign = TextAlign.Center,
                )
            }

            Surface(
                shape = CircleShape,
                color = accent.copy(alpha = 0.16f),
            ) {
                Text(
                    text = if (obd.gearIsDirectFromObd) "OBD Doğrudan" else obd.gearSourceNote,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = Color.White.copy(alpha = 0.9f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun RpmAndSpeedCard(
    obd: ObdTelemetry,
    modifier: Modifier = Modifier,
) {
    val rpm = obd.rpm ?: 0
    val rpmFrac = (rpm / 8000f).coerceIn(0f, 1f)
    val segments = 20

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = Color(0xD90A1724),
        border = BorderStroke(1.dp, SmokedGlassBorder),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column {
                    Text(
                        text = "MOTOR DEVRİ",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold),
                        color = TelemetryCyan,
                    )
                    Text(
                        text = obd.rpm?.let { "$it" } ?: "--",
                        style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color.White,
                    )
                    Text("d/d (RPM)", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.65f))
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "OBD HIZ",
                        style = MaterialTheme.typography.labelSmall.copy(letterSpacing = 1.2.sp, fontWeight = FontWeight.Bold),
                        color = ActiveEmerald,
                    )
                    Text(
                        text = obd.speedKmh?.let { "$it" } ?: "--",
                        style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.ExtraBold),
                        color = Color.White,
                    )
                    Text("km/s", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.65f))
                }
            }

            // 20-segment digital RPM shift bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(14.dp),
                horizontalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                for (i in 0 until segments) {
                    val lit = obd.isConnected && i < (rpmFrac * segments)
                    val segColor = when {
                        i >= 15 -> LiveCrimson
                        i >= 11 -> AmberGlow
                        else -> TelemetryCyan
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize()
                            .clip(RoundedCornerShape(3.dp))
                            .background(if (lit) segColor else Color.White.copy(alpha = 0.12f)),
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text("0", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.5f))
                Text("2000", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.5f))
                Text("4000", style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.5f))
                Text("6000", style = MaterialTheme.typography.labelSmall, color = AmberGlow.copy(alpha = 0.85f))
                Text("8000", style = MaterialTheme.typography.labelSmall, color = LiveCrimson.copy(alpha = 0.85f))
            }
        }
    }
}

private data class ObdMetric(
    val label: String,
    val value: String?,
    val pid: String,
    val icon: ImageVector,
    val accent: Color,
)

@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
        color = Color.White.copy(alpha = 0.9f),
        modifier = Modifier.padding(top = 4.dp, start = 2.dp),
    )
}

@Composable
private fun MetricGrid(items: List<ObdMetric>, columns: Int) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.chunked(columns).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                rowItems.forEach { metric ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xCC0D1B2A),
                        border = BorderStroke(1.dp, SmokedGlassBorder),
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    imageVector = metric.icon,
                                    contentDescription = metric.label,
                                    tint = metric.accent,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = metric.pid,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = Color.White.copy(alpha = 0.45f),
                                )
                            }
                            Text(
                                text = metric.value ?: "--",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                                color = Color.White,
                                maxLines = 1,
                            )
                            Text(
                                text = metric.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.72f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
                repeat(columns - rowItems.size) {
                    Spacer(Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ObdDevicePickerDialog(
    devices: List<ObdDeviceItem>,
    hasPermission: Boolean,
    isBluetoothEnabled: Boolean,
    onRequestPermission: () -> Unit,
    onRefresh: () -> Unit,
    onOpenBtSettings: () -> Unit,
    onSelectDevice: (ObdDeviceItem) -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("OBD-II Cihaz Seç")
                IconButton(onClick = onRefresh, modifier = Modifier.testTag("obd_refresh_devices_btn")) {
                    Icon(Icons.Outlined.Refresh, contentDescription = "Yenile")
                }
            }
        },
        text = {
            when {
                !hasPermission -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Eşleşmiş OBD-II adaptörlerini listelemek için Bluetooth izni gerekiyor.")
                        Button(onClick = onRequestPermission) { Text("İzin Ver") }
                    }
                }
                !isBluetoothEnabled -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Bluetooth kapalı. Lütfen cihaz ayarlarından Bluetooth'u açın.")
                        Button(onClick = onOpenBtSettings) { Text("Bluetooth Ayarları") }
                    }
                }
                devices.isEmpty() -> {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Eşleşmiş Bluetooth cihazı bulunamadı. ELM327 / OBD-II adaptörünüzü önce Bluetooth ayarlarından eşleştirin.")
                        Button(onClick = onOpenBtSettings) { Text("Eşleştirmeye Git") }
                    }
                }
                else -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        items(devices, key = { it.address }) { dev ->
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (dev.isLikelyObd) TelemetryCyan.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(
                                    1.dp,
                                    if (dev.isLikelyObd) TelemetryCyan else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectDevice(dev) }
                                    .testTag("obd_device_${dev.address}"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Bluetooth,
                                        contentDescription = null,
                                        tint = if (dev.isLikelyObd) TelemetryCyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = dev.name,
                                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = if (dev.isLikelyObd) "OBD-II Adaptörü • ${dev.address}" else dev.address,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Kapat") }
        },
    )
}
