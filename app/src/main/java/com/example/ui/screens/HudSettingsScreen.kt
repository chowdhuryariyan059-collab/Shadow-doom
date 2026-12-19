package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.game.model.AppScreen
import com.example.game.model.CareerStats
import com.example.game.model.HudSettings
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.MoltenGold
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.ShadowCardBorder
import com.example.ui.theme.ShadowObsidian
import com.example.ui.theme.ShadowSurface

@Composable
fun HudSettingsScreen(
    settings: HudSettings,
    stats: CareerStats,
    onUpdateSettings: (HudSettings) -> Unit,
    onNavigate: (AppScreen) -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        LobbyBackdrop(accent = ElectricCyan)

        Column(modifier = Modifier.fillMaxSize()) {
            LobbyTopBar(
                stats = stats,
                sfxEnabled = settings.sfxEnabled,
                onToggleSfx = { onUpdateSettings(settings.copy(sfxEnabled = !settings.sfxEnabled)) }
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column {
                    Text(
                        text = "CUSTOM HUD & CONTROLS",
                        style = MaterialTheme.typography.headlineLarge,
                        color = FrostWhite
                    )
                    Text(
                        text = "Tune sensitivity, control scale, and graphics quality for 60 FPS gameplay.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MutedSlate
                    )
                }

                SettingsCard(title = "TOUCH SENSITIVITY & LAYOUT") {
                    SettingSlider(
                        label = "AIM SENSITIVITY",
                        valueText = "${(settings.aimSensitivity * 100).toInt()}%",
                        value = settings.aimSensitivity,
                        range = 0.5f..1.8f,
                        onChange = { onUpdateSettings(settings.copy(aimSensitivity = it)) },
                        testTag = "slider_sensitivity"
                    )
                    SettingSlider(
                        label = "HUD BUTTON SCALE",
                        valueText = "${(settings.hudScale * 100).toInt()}%",
                        value = settings.hudScale,
                        range = 0.8f..1.25f,
                        onChange = { onUpdateSettings(settings.copy(hudScale = it)) },
                        testTag = "slider_hud_scale"
                    )
                    SettingSlider(
                        label = "JOYSTICK OPACITY",
                        valueText = "${(settings.joystickOpacity * 100).toInt()}%",
                        value = settings.joystickOpacity,
                        range = 0.35f..1.0f,
                        onChange = { onUpdateSettings(settings.copy(joystickOpacity = it)) },
                        testTag = "slider_joystick_opacity"
                    )
                }

                SettingsCard(title = "COMBAT & PERFORMANCE") {
                    SettingToggle(
                        label = "AUTO-PICKUP SUPPLIES",
                        desc = "Automatically loot medkits, armor, upgrade chips & ammo",
                        checked = settings.autoPickup,
                        onChange = { onUpdateSettings(settings.copy(autoPickup = it)) },
                        testTag = "toggle_autopickup"
                    )
                    SettingToggle(
                        label = "ULTRA HD ATMOSPHERE",
                        desc = "Extended fog draw distance and richer lighting",
                        checked = settings.ultraGraphics,
                        onChange = { onUpdateSettings(settings.copy(ultraGraphics = it)) },
                        testTag = "toggle_graphics"
                    )
                    SettingToggle(
                        label = "GUNSHOT & COMBAT SFX",
                        desc = "Synthesized AK47, AWM, M4A1, MP40 & Shotgun audio",
                        checked = settings.sfxEnabled,
                        onChange = { onUpdateSettings(settings.copy(sfxEnabled = it)) },
                        testTag = "toggle_sfx"
                    )
                    SettingToggle(
                        label = "LIVE FPS COUNTER",
                        desc = "Display real-time frame rate during matches",
                        checked = settings.showFps,
                        onChange = { onUpdateSettings(settings.copy(showFps = it)) },
                        testTag = "toggle_fps"
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            LobbyBottomNav(current = AppScreen.HUD_SETTINGS, onSelect = onNavigate)
        }
    }
}

@Composable
private fun SettingsCard(title: String, content: @Composable () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ShadowSurface.copy(alpha = 0.88f))
            .border(1.dp, ShadowCardBorder, RoundedCornerShape(14.dp))
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text(text = title, style = MaterialTheme.typography.labelLarge, color = MoltenGold)
        content()
    }
}

@Composable
private fun SettingSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
    testTag: String
) {
    Column {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = FrostWhite)
            Text(valueText, style = MaterialTheme.typography.labelMedium, color = ElectricCyan)
        }
        Slider(
            value = value,
            onValueChange = onChange,
            valueRange = range,
            colors = SliderDefaults.colors(
                thumbColor = MoltenGold,
                activeTrackColor = ElectricCyan,
                inactiveTrackColor = ShadowObsidian
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}

@Composable
private fun SettingToggle(
    label: String,
    desc: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(label, style = MaterialTheme.typography.labelMedium, color = FrostWhite)
            Text(desc, style = MaterialTheme.typography.bodyMedium, color = MutedSlate)
        }
        Switch(
            checked = checked,
            onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = ShadowObsidian,
                checkedTrackColor = ElectricCyan,
                uncheckedTrackColor = ShadowObsidian
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
