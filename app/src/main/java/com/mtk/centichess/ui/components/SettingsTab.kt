package com.mtk.centichess.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.mtk.centichess.data.AppSettings
import com.mtk.centichess.data.BoardThemePreset
import com.mtk.centichess.data.SettingsDataStore
import com.mtk.centichess.evaluation.EngineType
import com.mtk.centichess.ui.theme.CentichessColors
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SettingsTab(
    settings: AppSettings,
    onSelectBoardTheme: (BoardThemePreset) -> Unit,
    onSetCustomBoardColors: (Color, Color) -> Unit,
    onSelectPieceTheme: (String) -> Unit,
    onSelectEngineType: (EngineType) -> Unit,
    onSetEngineDepth: (Int) -> Unit,
    onSetVariationDepth: (Int) -> Unit,
    onToggleBoardLabels: (Boolean) -> Unit,
    onToggleAudio: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    var editingLightColor by remember { mutableStateOf(false) }
    var editingDarkColor by remember { mutableStateOf(false) }
    var engineDropdownExpanded by remember { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(12.dp)
            .testTag("settings_tab"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Section 1: Board Appearance
        SettingsSection(title = "Board Appearance") {
            Text(
                text = "Board Theme",
                style = MaterialTheme.typography.titleSmall,
                color = CentichessColors.TextPrimary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SettingsDataStore.BOARD_THEMES.forEach { preset ->
                    val selected = settings.boardThemeId == preset.id
                    Column(
                        modifier = Modifier
                            .width(86.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) CentichessColors.SelectedBlue else CentichessColors.TurnBg)
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) CentichessColors.AccentCyan else CentichessColors.BorderSubtle,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { onSelectBoardTheme(preset) }
                            .padding(8.dp)
                            .testTag("board_theme_${preset.id}"),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Column(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(4.dp))
                        ) {
                            Row(modifier = Modifier.weight(1f)) {
                                Box(modifier = Modifier.weight(1f).fillMaxSize().background(preset.lightColor))
                                Box(modifier = Modifier.weight(1f).fillMaxSize().background(preset.darkColor))
                            }
                            Row(modifier = Modifier.weight(1f)) {
                                Box(modifier = Modifier.weight(1f).fillMaxSize().background(preset.darkColor))
                                Box(modifier = Modifier.weight(1f).fillMaxSize().background(preset.lightColor))
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = CentichessColors.TextPrimary,
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Custom Square Colors
            Text(
                text = "Custom Board Colors",
                style = MaterialTheme.typography.titleSmall,
                color = CentichessColors.TextPrimary
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                ColorSquarePickerButton(
                    label = "Light Squares",
                    color = settings.lightSquareColor,
                    onClick = { editingLightColor = true },
                    modifier = Modifier.weight(1f).testTag("light_color_picker")
                )
                ColorSquarePickerButton(
                    label = "Dark Squares",
                    color = settings.darkSquareColor,
                    onClick = { editingDarkColor = true },
                    modifier = Modifier.weight(1f).testTag("dark_color_picker")
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Piece Set (all 36 sets)
            Text(
                text = "Piece Set",
                style = MaterialTheme.typography.titleSmall,
                color = CentichessColors.TextPrimary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SettingsDataStore.PIECE_THEMES.forEach { preset ->
                    val selected = settings.pieceTheme == preset.folder
                    Column(
                        modifier = Modifier
                            .width(92.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(if (selected) CentichessColors.SelectedBlue else CentichessColors.TurnBg)
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) CentichessColors.AccentCyan else CentichessColors.BorderSubtle,
                                shape = RoundedCornerShape(8.dp)
                            )
                            .clickable { onSelectPieceTheme(preset.folder) }
                            .padding(8.dp)
                            .testTag("piece_theme_${preset.folder}"),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = "file:///android_asset/pieces/${preset.folder}/wK.svg",
                                contentDescription = "${preset.label} white king",
                                modifier = Modifier.size(24.dp)
                            )
                            AsyncImage(
                                model = "file:///android_asset/pieces/${preset.folder}/bQ.svg",
                                contentDescription = "${preset.label} black queen",
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = preset.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = CentichessColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        // Section 2: Engine & Quick Settings
        SettingsSection(title = "Engine & Quick Settings") {
            Text(
                text = "Engine Type",
                style = MaterialTheme.typography.titleSmall,
                color = CentichessColors.TextPrimary
            )
            ExposedDropdownMenuBox(
                expanded = engineDropdownExpanded,
                onExpandedChange = { engineDropdownExpanded = it }
            ) {
                OutlinedTextField(
                    value = settings.engineType.displayName,
                    onValueChange = {},
                    readOnly = true,
                    trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = engineDropdownExpanded) },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = CentichessColors.LightBtn,
                        unfocusedBorderColor = CentichessColors.BorderSubtle,
                        focusedTextColor = CentichessColors.TextPrimary,
                        unfocusedTextColor = CentichessColors.TextPrimary,
                        focusedContainerColor = CentichessColors.InputBg,
                        unfocusedContainerColor = CentichessColors.InputBg
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                        .testTag("engine_type_dropdown")
                )
                ExposedDropdownMenu(
                    expanded = engineDropdownExpanded,
                    onDismissRequest = { engineDropdownExpanded = false },
                    containerColor = CentichessColors.SidebarBase
                ) {
                    EngineType.entries.forEach { engineType ->
                        DropdownMenuItem(
                            text = { Text(engineType.displayName, color = CentichessColors.TextPrimary) },
                            onClick = {
                                engineDropdownExpanded = false
                                onSelectEngineType(engineType)
                            }
                        )
                    }
                }
            }

            DepthSliderRow(
                label = "Engine Depth",
                value = settings.engineDepth,
                onValueChange = onSetEngineDepth,
                testTagName = "engine_depth_slider"
            )

            DepthSliderRow(
                label = "Variation Engine Depth",
                value = settings.variationEngineDepth,
                onValueChange = onSetVariationDepth,
                testTagName = "variation_depth_slider"
            )

            ToggleSettingRow(
                label = "Show Board Labels",
                description = "Display file and rank labels around the board",
                checked = settings.showBoardLabels,
                onCheckedChange = onToggleBoardLabels,
                testTagName = "toggle_board_labels"
            )

            ToggleSettingRow(
                label = "Sound Effects",
                description = "Play sounds for moves and captures",
                checked = settings.audioEnabled,
                onCheckedChange = onToggleAudio,
                testTagName = "toggle_audio"
            )
        }
    }

    if (editingLightColor) {
        RgbColorPickerDialog(
            title = "Light Square Color",
            initialColor = settings.lightSquareColor,
            onConfirm = { newLight ->
                editingLightColor = false
                onSetCustomBoardColors(newLight, settings.darkSquareColor)
            },
            onDismiss = { editingLightColor = false }
        )
    }

    if (editingDarkColor) {
        RgbColorPickerDialog(
            title = "Dark Square Color",
            initialColor = settings.darkSquareColor,
            onConfirm = { newDark ->
                editingDarkColor = false
                onSetCustomBoardColors(settings.lightSquareColor, newDark)
            },
            onDismiss = { editingDarkColor = false }
        )
    }
}

@Composable
private fun SettingsSection(
    title: String,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(8.dp))
            .background(CentichessColors.SidebarInnerBase)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = CentichessColors.TextPrimary
        )
        content()
    }
}

@Composable
private fun ColorSquarePickerButton(
    label: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(8.dp))
            .background(CentichessColors.TurnBg)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = CentichessColors.TextPrimary)
        Box(
            modifier = Modifier
                .size(26.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(color)
                .border(1.dp, CentichessColors.BorderSubtle, RoundedCornerShape(4.dp))
        )
    }
}

@Composable
private fun DepthSliderRow(
    label: String,
    value: Int,
    onValueChange: (Int) -> Unit,
    testTagName: String
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = CentichessColors.TextPrimary)
            Text(
                text = value.toString(),
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Bold,
                color = CentichessColors.AccentCyan
            )
        }
        Slider(
            value = value.toFloat(),
            onValueChange = { onValueChange(it.roundToInt().coerceIn(2, 24)) },
            valueRange = 2f..24f,
            steps = 21,
            colors = SliderDefaults.colors(
                thumbColor = CentichessColors.LightBtn,
                activeTrackColor = CentichessColors.EngineProgress,
                inactiveTrackColor = CentichessColors.TurnBg
            ),
            modifier = Modifier.testTag(testTagName)
        )
    }
}

@Composable
private fun ToggleSettingRow(
    label: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTagName: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(label, style = MaterialTheme.typography.bodyMedium, color = CentichessColors.TextPrimary)
            Text(description, style = MaterialTheme.typography.bodySmall, color = CentichessColors.TextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = CentichessColors.LightBtn,
                uncheckedThumbColor = CentichessColors.TextSecondary,
                uncheckedTrackColor = CentichessColors.TurnBg
            ),
            modifier = Modifier.testTag(testTagName)
        )
    }
}

@Composable
private fun RgbColorPickerDialog(
    title: String,
    initialColor: Color,
    onConfirm: (Color) -> Unit,
    onDismiss: () -> Unit
) {
    var r by remember { mutableFloatStateOf(initialColor.red) }
    var g by remember { mutableFloatStateOf(initialColor.green) }
    var b by remember { mutableFloatStateOf(initialColor.blue) }
    val previewColor = Color(r, g, b, 1f)

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(12.dp),
            color = CentichessColors.SidebarBase
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(title, style = MaterialTheme.typography.titleMedium, color = CentichessColors.TextPrimary)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(previewColor)
                        .border(1.dp, CentichessColors.BorderSubtle, RoundedCornerShape(8.dp))
                )
                ColorChannelSlider("R", r, Color.Red) { r = it }
                ColorChannelSlider("G", g, Color.Green) { g = it }
                ColorChannelSlider("B", b, Color.Blue) { b = it }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Cancel", color = CentichessColors.TextSecondary)
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = { onConfirm(previewColor) },
                        colors = ButtonDefaults.buttonColors(containerColor = CentichessColors.LightBtn)
                    ) {
                        Text("Apply")
                    }
                }
            }
        }
    }
}

@Composable
private fun ColorChannelSlider(
    channel: String,
    value: Float,
    tint: Color,
    onChange: (Float) -> Unit
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = "$channel: ${(value * 255).roundToInt()}",
            style = MaterialTheme.typography.bodySmall,
            color = CentichessColors.TextPrimary,
            modifier = Modifier.width(56.dp)
        )
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = 0f..1f,
            colors = SliderDefaults.colors(
                thumbColor = tint,
                activeTrackColor = tint,
                inactiveTrackColor = CentichessColors.TurnBg
            ),
            modifier = Modifier.weight(1f)
        )
    }
}
