package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.TelemetryMonoFontFamily
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun rememberCurrentTimeMillis(): Long {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            now = System.currentTimeMillis()
            val delayMs = 1000L - (now % 1000L)
            delay(delayMs.coerceAtLeast(100L))
        }
    }
    return now
}

/**
 * Minimal frameless clock floating centered beneath the panoramic circular speedometer.
 */
@Composable
fun InlineCockpitClock(
    modifier: Modifier = Modifier,
) {
    val nowMillis = rememberCurrentTimeMillis()
    val trLocale = remember { Locale.forLanguageTag("tr-TR") }
    val timeFormatter = remember { SimpleDateFormat("HH:mm", trLocale) }
    val dateFormatter = remember { SimpleDateFormat("EEE, d MMM", trLocale) }

    val date = Date(nowMillis)
    val hhmm = timeFormatter.format(date)
    val dateText = dateFormatter.format(date).uppercase(trLocale)

    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Text(
            text = hhmm,
            style = MaterialTheme.typography.headlineMedium.copy(
                fontSize = 24.sp,
                lineHeight = 26.sp,
                fontWeight = FontWeight.SemiBold,
                fontFeatureSettings = "tnum",
            ),
            color = Color.White,
        )
        Text(
            text = dateText,
            style = MaterialTheme.typography.labelSmall.copy(
                letterSpacing = 1.2.sp,
            ),
            color = Color.White.copy(alpha = 0.72f),
        )
    }
}

@Composable
fun LiveClockCard(
    compact: Boolean = false,
    locationLabel: String? = null,
    modifier: Modifier = Modifier,
) {
    val nowMillis = rememberCurrentTimeMillis()
    val trLocale = remember { Locale.forLanguageTag("tr-TR") }
    val timeFormatter = remember { SimpleDateFormat("HH:mm", trLocale) }
    val secFormatter = remember { SimpleDateFormat("ss", trLocale) }
    val dateFormatter = remember { SimpleDateFormat("d MMMM EEEE", trLocale) }

    val date = Date(nowMillis)
    val hhmm = timeFormatter.format(date)
    val ss = secFormatter.format(date)
    val dateText = dateFormatter.format(date).replaceFirstChar { it.titlecase(trLocale) }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = if (compact) 10.dp else 14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = hhmm,
                        style = MaterialTheme.typography.displayMedium.copy(
                            fontSize = if (compact) 30.sp else 38.sp,
                            lineHeight = if (compact) 32.sp else 40.sp,
                            fontWeight = FontWeight.Bold,
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = ":$ss",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontFamily = TelemetryMonoFontFamily,
                            fontSize = if (compact) 16.sp else 20.sp,
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 4.dp),
                    )
                }

                Icon(
                    imageVector = Icons.Outlined.Schedule,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.8f),
                    modifier = Modifier.size(18.dp),
                )
            }

            Text(
                text = if (!locationLabel.isNullOrBlank()) "$dateText • $locationLabel" else dateText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
