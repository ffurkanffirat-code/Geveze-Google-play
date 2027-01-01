package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.ui.theme.ActiveEmerald
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.NavBlue
import com.example.voice.VoiceAssistantState
import com.example.voice.VoicePhase

/**
 * Floating translucent pill overlay shown when "Hey Geveze" activates, displaying
 * an audio-reactive pulsing orb, live Turkish transcript, and Geveze's spoken reply.
 */
@Composable
fun GevezeVoiceOverlay(
    voiceState: VoiceAssistantState,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val pulse = rememberInfiniteTransition(label = "geveze_orb_pulse")
    val animScale by pulse.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.12f,
        animationSpec = infiniteRepeatable(
            animation = tween(680, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "orb_scale",
    )

    AnimatedVisibility(
        visible = voiceState.isOverlayVisible,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(),
        modifier = modifier
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 14.dp, vertical = 10.dp),
    ) {
        val accent = when (voiceState.phase) {
            VoicePhase.COMMAND_LISTENING -> NavBlue
            VoicePhase.SPEAKING -> ActiveEmerald
            VoicePhase.ERROR -> LiveCrimson
            else -> Color(0xFF39A9A9)
        }

        Surface(
            shape = RoundedCornerShape(26.dp),
            color = Color(0xEE0B121D),
            border = BorderStroke(1.5.dp, accent.copy(alpha = 0.8f)),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 460.dp)
                .testTag("geveze_voice_overlay"),
        ) {
            Row(
                modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Glowing voice orb reacting to live mic RMS level
                val liveScale = if (voiceState.phase == VoicePhase.COMMAND_LISTENING) {
                    (animScale + voiceState.soundLevel * 0.25f).coerceIn(0.95f, 1.32f)
                } else {
                    1f
                }
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .scale(liveScale)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(accent, accent.copy(alpha = 0.35f)),
                            ),
                        ),
                    contentAlignment = Alignment.Center,
                ) {
                    when (voiceState.phase) {
                        VoicePhase.PROCESSING -> CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.5.dp,
                            modifier = Modifier.size(20.dp),
                        )
                        VoicePhase.SPEAKING -> Icon(
                            imageVector = Icons.Filled.GraphicEq,
                            contentDescription = "Geveze konuşuyor",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                        else -> Icon(
                            imageVector = Icons.Filled.Mic,
                            contentDescription = "Geveze dinliyor",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = when (voiceState.phase) {
                            VoicePhase.COMMAND_LISTENING -> "Geveze Dinliyor…"
                            VoicePhase.PROCESSING -> "Yapılıyor…"
                            VoicePhase.SPEAKING -> "Geveze"
                            VoicePhase.ERROR -> "Geveze"
                            else -> "Hey Geveze"
                        },
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                        color = accent,
                    )
                    Text(
                        text = when (voiceState.phase) {
                            VoicePhase.ERROR -> voiceState.errorMessage ?: "Tekrar deneyin."
                            VoicePhase.SPEAKING -> voiceState.lastReply.ifBlank { "Tamam!" }
                            VoicePhase.COMMAND_LISTENING -> voiceState.liveTranscript.ifBlank {
                                "\"Ankara'ya git\", \"Müzik aç\", \"Radyo aç\"…"
                            }
                            else -> voiceState.liveTranscript.ifBlank { "İşleniyor…" }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.92f),
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("geveze_voice_close_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = "Sesli asistanı kapat",
                        tint = Color.White.copy(alpha = 0.78f),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}
