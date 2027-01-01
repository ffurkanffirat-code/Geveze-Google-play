package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Snooze
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AiChatMessage
import com.example.data.AiUiState
import com.example.data.BreakReminderState
import com.example.ui.MainUiState
import com.example.ui.theme.ActiveEmerald
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.LiveCrimson
import com.example.ui.theme.NavBlue
import com.example.ui.theme.PopularAmber
import com.example.ui.theme.TelemetryCyan
import kotlin.math.roundToInt

private val QUICK_PROMPTS = listOf(
    "Mola önerisi ver" to "Şu anki sürüş süreme ve hava durumuma göre kısa bir mola planı öner.",
    "Hava & yol güvenliği" to "Bulunduğum hava ve rüzgar koşullarında sürüş güvenliği için nelere dikkat etmeliyim?",
    "Yorgunluk kontrolü" to "Direksiyon başında uykum veya dikkat dağınıklığım olmaması için hızlı kontroller ver.",
    "Radyo/müzik öner" to "Uzun yolda uyanık ve keyifli kalmak için nasıl bir radyo veya müzik tarzı seçmeliyim?",
    "Nefes egzersizi" to "Park edip mola verdiğimde yapabileceğim 2 dakikalık rahatlama ve esneme hareketleri öner.",
)

private val INTERVAL_OPTIONS = listOf(30, 45, 60, 90, 120)

@Composable
fun AiCopilotScreen(
    state: MainUiState,
    isLandscape: Boolean,
    onSendPrompt: (String) -> Unit,
    onRetryLastPrompt: () -> Unit,
    onClearChat: () -> Unit,
    onToggleBreakReminders: (Boolean) -> Unit,
    onSelectBreakInterval: (Int) -> Unit,
    onToggleTripTimer: () -> Unit,
    onMarkBreakTaken: () -> Unit,
    onSnoozeBreak: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var inputText by rememberSaveable { mutableStateOf("") }
    val listState = rememberLazyListState()
    val isBusy = state.aiUiState is AiUiState.Loading || state.aiUiState is AiUiState.Streaming

    LaunchedEffect(state.aiMessages.size, state.aiUiState) {
        val count = state.aiMessages.size + if (state.aiUiState is AiUiState.Streaming || state.aiUiState is AiUiState.Loading) 1 else 0
        if (count > 0) {
            runCatching { listState.animateScrollToItem(count - 1) }
        }
    }

    val breakCard: @Composable (Modifier) -> Unit = { cardMod ->
        BreakReminderCard(
            breakState = state.breakReminder,
            onToggleEnabled = onToggleBreakReminders,
            onSelectInterval = onSelectBreakInterval,
            onToggleTimer = onToggleTripTimer,
            onMarkBreakTaken = onMarkBreakTaken,
            onSnooze = onSnoozeBreak,
            onRequestAiAdvice = {
                onSendPrompt("Şu anki sürüş süreme ve mesafeme göre güvenli mola tavsiyesi ver.")
            },
            isAiBusy = isBusy,
            modifier = cardMod,
        )
    }

    val chatArea: @Composable (Modifier) -> Unit = { chatMod ->
        Column(
            modifier = chatMod.imePadding(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            // Header bar with quick clear action
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(AmberGlow.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.AutoAwesome,
                            contentDescription = null,
                            tint = AmberGlow,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Column {
                        Text(
                            text = stringResource(R.string.ai_assistant_title),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = buildString {
                                append(state.gpsTelemetry.locationLabel ?: "Konum hazır değil")
                                state.weather.temperatureC?.let { append(" • ${it.roundToInt()}°C") }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
                if (state.aiMessages.isNotEmpty()) {
                    IconButton(
                        onClick = onClearChat,
                        enabled = !isBusy,
                        modifier = Modifier.testTag("ai_clear_chat_btn"),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Sohbeti temizle",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            // One-tap driving prompt chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(QUICK_PROMPTS) { (label, prompt) ->
                    FilterChip(
                        selected = false,
                        enabled = !isBusy,
                        onClick = { onSendPrompt(prompt) },
                        label = { Text(label, maxLines = 1) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = AmberGlow,
                                modifier = Modifier.size(14.dp),
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                            labelColor = MaterialTheme.colorScheme.onSurface,
                        ),
                        modifier = Modifier.testTag("ai_chip_${label.take(8)}"),
                    )
                }
            }

            // Streaming conversation list
            Surface(
                modifier = Modifier.fillMaxWidth().weight(1f),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)),
            ) {
                if (state.aiMessages.isEmpty() && state.aiUiState is AiUiState.Idle) {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(20.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.AutoAwesome,
                                contentDescription = null,
                                tint = AmberGlow,
                                modifier = Modifier.size(34.dp),
                            )
                            Text(
                                text = "Yol arkadaşınız hazır",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Yukarıdaki hızlı butonlarla mola, hava durumu ve sürüş güvenliği hakkında anında tavsiye alabilirsiniz.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(state.aiMessages, key = { it.id }) { msg ->
                            ChatBubble(message = msg)
                        }
                        when (val ui = state.aiUiState) {
                            is AiUiState.Loading -> item(key = "ai_loading") {
                                Row(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MaterialTheme.colorScheme.surfaceVariant)
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    CircularProgressIndicator(
                                        color = AmberGlow,
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(16.dp),
                                    )
                                    Text(
                                        text = "Yanıt hazırlanıyor…",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                            is AiUiState.Streaming -> item(key = "ai_streaming") {
                                ChatBubble(
                                    message = AiChatMessage(
                                        id = "streaming",
                                        text = ui.partialText,
                                        isFromUser = false,
                                    ),
                                )
                            }
                            is AiUiState.Error -> item(key = "ai_error") {
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = LiveCrimson.copy(alpha = 0.14f),
                                    border = BorderStroke(1.dp, LiveCrimson.copy(alpha = 0.55f)),
                                    modifier = Modifier.fillMaxWidth().testTag("ai_error_card"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(
                                            text = ui.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f),
                                        )
                                        IconButton(
                                            onClick = onRetryLastPrompt,
                                            modifier = Modifier.testTag("ai_retry_btn"),
                                        ) {
                                            Icon(Icons.Outlined.Refresh, "Tekrar dene", tint = LiveCrimson)
                                        }
                                    }
                                }
                            }
                            AiUiState.Idle -> Unit
                        }
                    }
                }
            }

            // Input bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text(stringResource(R.string.ai_input_hint), maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (inputText.isNotBlank() && !isBusy) {
                                onSendPrompt(inputText.trim())
                                inputText = ""
                            }
                        },
                    ),
                    modifier = Modifier.weight(1f).testTag("ai_prompt_input"),
                )
                Surface(
                    shape = CircleShape,
                    color = if (inputText.isNotBlank() && !isBusy) AmberGlow else MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .clickable(enabled = inputText.isNotBlank() && !isBusy) {
                            onSendPrompt(inputText.trim())
                            inputText = ""
                        }
                        .testTag("ai_send_btn"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Gönder",
                            tint = if (inputText.isNotBlank() && !isBusy) Color(0xFF140D04) else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }

    if (isLandscape) {
        Row(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            breakCard(Modifier.weight(0.88f).fillMaxHeight())
            chatArea(Modifier.weight(1.32f).fillMaxHeight())
        }
    } else {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            breakCard(Modifier.fillMaxWidth())
            chatArea(Modifier.fillMaxWidth().weight(1f))
        }
    }
}

@Composable
private fun BreakReminderCard(
    breakState: BreakReminderState,
    onToggleEnabled: (Boolean) -> Unit,
    onSelectInterval: (Int) -> Unit,
    onToggleTimer: () -> Unit,
    onMarkBreakTaken: () -> Unit,
    onSnooze: () -> Unit,
    onRequestAiAdvice: () -> Unit,
    isAiBusy: Boolean,
    modifier: Modifier = Modifier,
) {
    val drivenMin = (breakState.continuousDriveSeconds / 60L).toInt()
    val drivenSec = (breakState.continuousDriveSeconds % 60L).toInt()
    val remainingMin = (breakState.remainingSeconds / 60L).toInt()
    val progressColor = when {
        breakState.isBreakDue -> LiveCrimson
        breakState.progressFraction > 0.75f -> AmberGlow
        else -> ActiveEmerald
    }

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
        border = BorderStroke(
            width = if (breakState.isBreakDue) 1.5.dp else 1.dp,
            color = if (breakState.isBreakDue) LiveCrimson.copy(alpha = 0.75f) else MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
        ),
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
                        imageVector = Icons.Outlined.LocalCafe,
                        contentDescription = null,
                        tint = progressColor,
                        modifier = Modifier.size(20.dp),
                    )
                    Column {
                        Text(
                            text = "Mola Hatırlatıcısı",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = when {
                                !breakState.enabled -> "Kapalı"
                                breakState.isBreakDue -> "Mola zamanı geldi!"
                                breakState.isCounting -> "Kalan: $remainingMin dk"
                                else -> "Sürüş bekleniyor (${breakState.intervalMinutes} dk hedef)"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = progressColor,
                        )
                    }
                }
                Switch(
                    checked = breakState.enabled,
                    onCheckedChange = onToggleEnabled,
                    colors = SwitchDefaults.colors(checkedTrackColor = ActiveEmerald),
                    modifier = Modifier.testTag("break_enabled_switch"),
                )
            }

            // Metrics row: Elapsed driving time, real trip distance, completed breaks
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                BreakMetric("Sürüş Süresi", "%02d:%02d".format(drivenMin, drivenSec), progressColor)
                BreakMetric("Mesafe", "${"%.1f".format(breakState.tripDistanceKm)} km", NavBlue)
                BreakMetric("Mola Sayısı", "${breakState.completedBreaks}", PopularAmber)
            }

            LinearProgressIndicator(
                progress = { breakState.progressFraction },
                color = progressColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
            )

            // Customizable break interval chips
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(INTERVAL_OPTIONS) { minutes ->
                    val selected = breakState.intervalMinutes == minutes
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectInterval(minutes) },
                        label = { Text("$minutes dk") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = TelemetryCyan.copy(alpha = 0.2f),
                            selectedLabelColor = TelemetryCyan,
                        ),
                        modifier = Modifier.testTag("break_interval_$minutes"),
                    )
                }
            }

            // Action row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OutlinedButton(
                    onClick = onToggleTimer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("break_timer_toggle_btn"),
                    contentPadding = PaddingValues(horizontal = 6.dp),
                ) {
                    Icon(
                        imageVector = if (breakState.isTimerManuallyRunning) Icons.Outlined.Pause else Icons.Outlined.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(3.dp))
                    Text(
                        text = if (breakState.isTimerManuallyRunning) "Duraklat" else "Başlat",
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1,
                    )
                }
                Button(
                    onClick = onMarkBreakTaken,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ActiveEmerald,
                        contentColor = Color(0xFF041A11),
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("break_taken_btn"),
                    contentPadding = PaddingValues(horizontal = 6.dp),
                ) {
                    Text("Mola Verdim", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                OutlinedButton(
                    onClick = onSnooze,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("break_snooze_btn"),
                    contentPadding = PaddingValues(horizontal = 6.dp),
                ) {
                    Icon(Icons.Outlined.Snooze, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("15 dk Ertele", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
                Button(
                    onClick = onRequestAiAdvice,
                    enabled = !isAiBusy,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmberGlow,
                        contentColor = Color(0xFF140D04),
                    ),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("break_ai_advice_btn"),
                    contentPadding = PaddingValues(horizontal = 6.dp),
                ) {
                    Icon(Icons.Outlined.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("AI Tavsiye", style = MaterialTheme.typography.labelMedium, maxLines = 1)
                }
            }
        }
    }
}

@Composable
private fun BreakMetric(label: String, value: String, color: Color) {
    Column {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = color,
        )
    }
}

@Composable
private fun ChatBubble(message: AiChatMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isFromUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            shape = RoundedCornerShape(
                topStart = 16.dp,
                topEnd = 16.dp,
                bottomStart = if (message.isFromUser) 16.dp else 4.dp,
                bottomEnd = if (message.isFromUser) 4.dp else 16.dp,
            ),
            color = when {
                message.isError -> LiveCrimson.copy(alpha = 0.2f)
                message.isFromUser -> TelemetryCyan.copy(alpha = 0.22f)
                else -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)
            },
            border = BorderStroke(
                width = 1.dp,
                color = when {
                    message.isError -> LiveCrimson.copy(alpha = 0.5f)
                    message.isFromUser -> TelemetryCyan.copy(alpha = 0.45f)
                    else -> MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                },
            ),
            modifier = Modifier.fillMaxWidth(0.88f),
        ) {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            )
        }
    }
}
