package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.example.game.audio.GunSoundEngine
import com.example.game.model.AppScreen
import com.example.game.model.PlayerPreferences
import com.example.ui.screens.ArmoryScreen
import com.example.ui.screens.BattleScreen
import com.example.ui.screens.HudSettingsScreen
import com.example.ui.screens.LobbyScreen
import com.example.ui.screens.OutfitsScreen
import com.example.ui.theme.ShadowArhanTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = false
            isAppearanceLightNavigationBars = false
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }

        val prefs = PlayerPreferences(applicationContext)

        setContent {
            val soundEngine = remember { GunSoundEngine() }
            DisposableEffect(Unit) {
                onDispose { soundEngine.release() }
            }

            var currentScreen by remember { mutableStateOf(AppScreen.LOBBY) }
            var selectedSkin by remember { mutableStateOf(prefs.loadSkin()) }
            var selectedMode by remember { mutableStateOf(prefs.loadMode()) }
            var starterWeapon by remember { mutableStateOf(prefs.loadStarterWeapon()) }
            var hudSettings by remember { mutableStateOf(prefs.loadHudSettings()) }
            var careerStats by remember { mutableStateOf(prefs.loadStats()) }
            var matchInstanceKey by remember { mutableIntStateOf(0) }

            soundEngine.enabled = hudSettings.sfxEnabled

            ShadowArhanTheme {
                Crossfade(targetState = currentScreen to matchInstanceKey, label = "screen_nav") { (screen, _) ->
                    when (screen) {
                        AppScreen.LOBBY -> LobbyScreen(
                            selectedSkin = selectedSkin,
                            selectedMode = selectedMode,
                            starterWeapon = starterWeapon,
                            stats = careerStats,
                            sfxEnabled = hudSettings.sfxEnabled,
                            onSelectMode = {
                                selectedMode = it
                                prefs.saveMode(it)
                            },
                            onToggleSfx = {
                                val next = hudSettings.copy(sfxEnabled = !hudSettings.sfxEnabled)
                                hudSettings = next
                                soundEngine.enabled = next.sfxEnabled
                                prefs.saveHudSettings(next)
                            },
                            onNavigate = { currentScreen = it },
                            onDropIn = {
                                matchInstanceKey += 1
                                currentScreen = AppScreen.BATTLE
                            }
                        )

                        AppScreen.OUTFITS -> OutfitsScreen(
                            equippedSkin = selectedSkin,
                            stats = careerStats,
                            sfxEnabled = hudSettings.sfxEnabled,
                            onToggleSfx = {
                                val next = hudSettings.copy(sfxEnabled = !hudSettings.sfxEnabled)
                                hudSettings = next
                                soundEngine.enabled = next.sfxEnabled
                                prefs.saveHudSettings(next)
                            },
                            onEquipSkin = {
                                selectedSkin = it
                                prefs.saveSkin(it)
                                soundEngine.playLoot()
                            },
                            onNavigate = { currentScreen = it }
                        )

                        AppScreen.ARMORY -> ArmoryScreen(
                            starterWeapon = starterWeapon,
                            stats = careerStats,
                            sfxEnabled = hudSettings.sfxEnabled,
                            onToggleSfx = {
                                val next = hudSettings.copy(sfxEnabled = !hudSettings.sfxEnabled)
                                hudSettings = next
                                soundEngine.enabled = next.sfxEnabled
                                prefs.saveHudSettings(next)
                            },
                            onSelectStarter = {
                                starterWeapon = it
                                prefs.saveStarterWeapon(it)
                                soundEngine.playReload()
                            },
                            onPreviewShot = { soundEngine.playShot(it, 0.9f) },
                            onNavigate = { currentScreen = it }
                        )

                        AppScreen.HUD_SETTINGS -> HudSettingsScreen(
                            settings = hudSettings,
                            stats = careerStats,
                            onUpdateSettings = {
                                hudSettings = it
                                soundEngine.enabled = it.sfxEnabled
                                prefs.saveHudSettings(it)
                            },
                            onNavigate = { currentScreen = it }
                        )

                        AppScreen.BATTLE -> BattleScreen(
                            mode = selectedMode,
                            skin = selectedSkin,
                            starterWeapon = starterWeapon,
                            settings = hudSettings,
                            soundEngine = soundEngine,
                            onMatchFinished = { result ->
                                careerStats = prefs.recordMatchResult(result)
                            },
                            onExitToLobby = { currentScreen = AppScreen.LOBBY },
                            onPlayAgain = {
                                matchInstanceKey += 1
                                currentScreen = AppScreen.BATTLE
                            }
                        )
                    }
                }
            }
        }
    }
}
