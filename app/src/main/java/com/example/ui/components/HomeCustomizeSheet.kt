package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.HomeCustomization
import com.example.data.HomeShortcut
import com.example.data.MapDisplayMode
import com.example.data.MapPaletteMode
import com.example.ui.theme.SmokedGlassBorder

/**
 * Interactive full-screen personalizer sheet letting the driver customize:
 * - Apple Maps projection (2B / 3B / Uydu) and palette (Oto / Açık / Koyu)
 * - Personal cockpit title and accent color swatch
 * - Individual visibility of every Home screen widget
 * - Order and visibility of every dock shortcut icon
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeCustomizeSheet(
    customization: HomeCustomization,
    baseAccentHex: Long,
    mapDisplayMode: MapDisplayMode,
    mapPaletteMode: MapPaletteMode,
    onSelectMapDisplayMode: (MapDisplayMode) -> Unit,
    onSelectMapPaletteMode: (MapPaletteMode) -> Unit,
    onUpdateCustomization: ((HomeCustomization) -> HomeCustomization) -> Unit,
    onMoveShortcut: (HomeShortcut, Int) -> Unit,
    onToggleShortcut: (HomeShortcut) -> Unit,
    onResetAll: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val accent = Color(customization.accentOverrideHex ?: baseAccentHex)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color(0xFF0D1117),
        contentColor = Color.White,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
                .padding(bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Ana Ekranı Özelleştir",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = Color.White,
                    )
                    Text(
                        text = "Haritayı, simgeleri ve tüm öğeleri kişisel hale getirin",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.7f),
                    )
                }
                IconButton(
                    onClick = onResetAll,
                    modifier = Modifier.testTag("home_customize_reset_btn"),
                ) {
                    Icon(Icons.Outlined.RestartAlt, contentDescription = "Varsayılanlara sıfırla", tint = Color.White.copy(alpha = 0.85f))
                }
            }

            // 1. Apple Maps Projection: 2B / 3B / Uydu
            Text(
                text = "Harita Görünümü (Apple Haritalar Tarzı)",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
            )
            SegmentedOptionRow(
                options = MapDisplayMode.entries,
                selected = mapDisplayMode,
                labelOf = { it.labelTr },
                accent = accent,
                tagPrefix = "customize_map_mode",
                onSelect = onSelectMapDisplayMode,
            )

            // 2. Map Palette: Oto / Açık / Koyu
            Text(
                text = "Harita Teması",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
            )
            SegmentedOptionRow(
                options = MapPaletteMode.entries,
                selected = mapPaletteMode,
                labelOf = { it.labelTr },
                accent = accent,
                tagPrefix = "customize_map_palette",
                onSelect = onSelectMapPaletteMode,
            )

            // 3. Personal Title / Car Name
            Text(
                text = "Kişisel Başlık / Araç Adı",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
            )
            OutlinedTextField(
                value = customization.customTitle,
                onValueChange = { value ->
                    onUpdateCustomization { it.copy(customTitle = value.take(28)) }
                },
                placeholder = { Text("Örn. Furkan'ın Aracı") },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = accent,
                    unfocusedBorderColor = SmokedGlassBorder,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    cursorColor = accent,
                ),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("customize_title_input"),
            )

            // 4. Personal Accent Color Swatches
            Text(
                text = "Kişisel Vurgu Rengi",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                HomeCustomization.ACCENT_PRESETS.forEach { (label, hex) ->
                    val swatchColor = Color(hex ?: baseAccentHex)
                    val isSelected = customization.accentOverrideHex == hex
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onUpdateCustomization { it.copy(accentOverrideHex = hex) }
                            }
                            .padding(4.dp)
                            .testTag("customize_accent_${hex?.toString(16) ?: "theme"}"),
                    ) {
                        Box(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(swatchColor),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "Seçili",
                                    tint = Color(0xFF070B11),
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isSelected) Color.White else Color.White.copy(alpha = 0.7f),
                            maxLines = 1,
                        )
                    }
                }
            }

            // 5. Widget Visibility Switches
            Text(
                text = "Ana Ekran Öğeleri",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
            )
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF151C28),
                border = BorderStroke(1.dp, SmokedGlassBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)) {
                    CustomizeSwitchRow("Dijital Hız Göstergesi", customization.showSpeedometer, accent, "toggle_speed") { v ->
                        onUpdateCustomization { it.copy(showSpeedometer = v) }
                    }
                    CustomizeSwitchRow("POWER / SÜRÜŞ Yan Barları", customization.showPowerBars, accent, "toggle_bars") { v ->
                        onUpdateCustomization { it.copy(showPowerBars = v) }
                    }
                    CustomizeSwitchRow("Vites & OBD Rozeti", customization.showGearBadge, accent, "toggle_gear") { v ->
                        onUpdateCustomization { it.copy(showGearBadge = v) }
                    }
                    CustomizeSwitchRow("Arama & Hey Geveze Çubuğu", customization.showSearchPill, accent, "toggle_search") { v ->
                        onUpdateCustomization { it.copy(showSearchPill = v) }
                    }
                    CustomizeSwitchRow("Hızlı Harita Araçları", customization.showMapTools, accent, "toggle_map_tools") { v ->
                        onUpdateCustomization { it.copy(showMapTools = v) }
                    }
                    CustomizeSwitchRow("Sıcaklık Daireleri", customization.showWeatherPills, accent, "toggle_weather") { v ->
                        onUpdateCustomization { it.copy(showWeatherPills = v) }
                    }
                    CustomizeSwitchRow("Alt Araç Navigasyon Çubuğu", customization.showBottomDockBar, accent, "toggle_bottom_dock") { v ->
                        onUpdateCustomization { it.copy(showBottomDockBar = v) }
                    }
                    CustomizeSwitchRow("En Alt Saat & Durum Satırı", customization.showStatusLine, accent, "toggle_status_line") { v ->
                        onUpdateCustomization { it.copy(showStatusLine = v) }
                    }
                }
            }

            // 6. Reorderable & Hideable Shortcut Icons
            Text(
                text = "Kısayol Simgeleri (Sırala / Gizle)",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
            )
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFF151C28),
                border = BorderStroke(1.dp, SmokedGlassBorder),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    customization.dockOrder.forEachIndexed { index, shortcut ->
                        val visible = shortcut !in customization.hiddenShortcuts
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${index + 1}. ${shortcut.labelTr}",
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                color = if (visible) Color.White else Color.White.copy(alpha = 0.42f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(start = 6.dp),
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onMoveShortcut(shortcut, -1) },
                                    enabled = index > 0,
                                    modifier = Modifier.testTag("shortcut_up_${shortcut.name.lowercase()}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.ArrowBack,
                                        contentDescription = "Sola taşı",
                                        tint = if (index > 0) accent else Color.White.copy(alpha = 0.25f),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { onMoveShortcut(shortcut, 1) },
                                    enabled = index < customization.dockOrder.lastIndex,
                                    modifier = Modifier.testTag("shortcut_down_${shortcut.name.lowercase()}"),
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Outlined.ArrowForward,
                                        contentDescription = "Sağa taşı",
                                        tint = if (index < customization.dockOrder.lastIndex) accent else Color.White.copy(alpha = 0.25f),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { onToggleShortcut(shortcut) },
                                    modifier = Modifier.testTag("shortcut_vis_${shortcut.name.lowercase()}"),
                                ) {
                                    Icon(
                                        imageVector = if (visible) Icons.Outlined.Visibility else Icons.Outlined.VisibilityOff,
                                        contentDescription = if (visible) "Gizle" else "Göster",
                                        tint = if (visible) accent else Color.White.copy(alpha = 0.45f),
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onDismiss,
                border = BorderStroke(1.dp, accent),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("home_customize_done_btn"),
            ) {
                Text("Tamam", color = accent, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun <T> SegmentedOptionRow(
    options: List<T>,
    selected: T,
    labelOf: (T) -> String,
    accent: Color,
    tagPrefix: String,
    onSelect: (T) -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = Color(0xFF151C28),
        border = BorderStroke(1.dp, SmokedGlassBorder),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            options.forEach { option ->
                val isSelected = option == selected
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = if (isSelected) accent else Color.Transparent,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onSelect(option) }
                        .testTag("${tagPrefix}_${labelOf(option).lowercase()}"),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(
                            text = labelOf(option),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = if (isSelected) Color(0xFF070B11) else Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CustomizeSwitchRow(
    label: String,
    checked: Boolean,
    accent: Color,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White,
            modifier = Modifier.weight(1f),
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color(0xFF06080B),
                checkedTrackColor = accent,
            ),
            modifier = Modifier.testTag(testTag),
        )
    }
}
