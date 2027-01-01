package com.example.ui.components

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Cast
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.ScreenRotation
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.OrientationMode
import com.example.ui.theme.ActiveEmerald
import com.example.ui.theme.TelemetryCyan

/**
 * In-car screen mirroring & Android Auto hub dialog.
 * Launches Android's official wireless Cast/Miracast/Smart View settings and offers
 * a quick landscape lock before mirroring, while explaining Android Auto's platform limits honestly.
 */
@Composable
fun CarMirrorDialog(
    currentOrientation: OrientationMode,
    onSwitchToLandscape: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current

    val openCastSettings = {
        val castIntent = Intent(Settings.ACTION_CAST_SETTINGS)
        val launched = runCatching {
            context.startActivity(castIntent)
            true
        }.getOrDefault(false)
        if (!launched) {
            runCatching { context.startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS)) }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Outlined.Cast,
                contentDescription = "Araç ekranına yansıt",
                tint = TelemetryCyan,
                modifier = Modifier.size(28.dp),
            )
        },
        title = {
            Text(
                text = "Ekran Yansıtma & Android Auto",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                // Honest Android Auto status card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = TelemetryCyan.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, TelemetryCyan.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DirectionsCar,
                            contentDescription = null,
                            tint = TelemetryCyan,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "Android Auto bağlantısında Geveze'nin 3D haritası, yatay temalı dijital hız/vites göstergesi ve radyosu otomatik açılır. " +
                                "Google kuralları gereği Android Auto, tam telefon ekranı veya video yansıtmasına izin vermez.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }

                // Wireless Cast / Miracast card
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ActiveEmerald.copy(alpha = 0.10f),
                    border = BorderStroke(1.dp, ActiveEmerald.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = ActiveEmerald,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "Telefon ekranınızı birebir araç ekranına yansıtmak için aşağıdaki Kablosuz Yansıtma (Miracast / Smart View / Cast) ayarını kullanabilir veya APK'yı doğrudan Android multimedya cihazına kurabilirsiniz.",
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }

                Spacer(Modifier.height(2.dp))

                Button(
                    onClick = {
                        if (currentOrientation != OrientationMode.LANDSCAPE) {
                            onSwitchToLandscape()
                        }
                        openCastSettings()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = TelemetryCyan,
                        contentColor = Color(0xFF04141D),
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("start_screen_cast_btn"),
                ) {
                    Icon(Icons.Outlined.Cast, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Kablosuz Yansıtmayı Aç", fontWeight = FontWeight.Bold)
                }

                if (currentOrientation != OrientationMode.LANDSCAPE) {
                    OutlinedButton(
                        onClick = onSwitchToLandscape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("lock_landscape_for_mirror_btn"),
                    ) {
                        Icon(Icons.Outlined.ScreenRotation, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Yatay Kokpite Geç")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Kapat")
            }
        },
    )
}
