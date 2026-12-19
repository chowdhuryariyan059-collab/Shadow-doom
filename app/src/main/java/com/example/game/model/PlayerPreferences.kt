package com.example.game.model

import android.content.Context
import android.content.SharedPreferences

class PlayerPreferences(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("shadow_arhan_max_prefs", Context.MODE_PRIVATE)

    fun loadSkin(): SkinId {
        val raw = prefs.getString("selected_skin", SkinId.SHADOW_ARHAN.name)
        return runCatching { SkinId.valueOf(raw ?: "") }.getOrDefault(SkinId.SHADOW_ARHAN)
    }

    fun saveSkin(skin: SkinId) {
        prefs.edit().putString("selected_skin", skin.name).apply()
    }

    fun loadMode(): GameMode {
        val raw = prefs.getString("selected_mode", GameMode.SOLO.name)
        return runCatching { GameMode.valueOf(raw ?: "") }.getOrDefault(GameMode.SOLO)
    }

    fun saveMode(mode: GameMode) {
        prefs.edit().putString("selected_mode", mode.name).apply()
    }

    fun loadStarterWeapon(): WeaponType {
        val raw = prefs.getString("starter_weapon", WeaponType.AK47.name)
        return runCatching { WeaponType.valueOf(raw ?: "") }.getOrDefault(WeaponType.AK47)
    }

    fun saveStarterWeapon(weapon: WeaponType) {
        prefs.edit().putString("starter_weapon", weapon.name).apply()
    }

    fun loadHudSettings(): HudSettings = HudSettings(
        hudScale = prefs.getFloat("hud_scale", 1.0f),
        joystickOpacity = prefs.getFloat("joystick_opacity", 0.72f),
        aimSensitivity = prefs.getFloat("aim_sensitivity", 1.0f),
        autoPickup = prefs.getBoolean("auto_pickup", true),
        sfxEnabled = prefs.getBoolean("sfx_enabled", true),
        showFps = prefs.getBoolean("show_fps", true),
        ultraGraphics = prefs.getBoolean("ultra_graphics", true)
    )

    fun saveHudSettings(settings: HudSettings) {
        prefs.edit()
            .putFloat("hud_scale", settings.hudScale)
            .putFloat("joystick_opacity", settings.joystickOpacity)
            .putFloat("aim_sensitivity", settings.aimSensitivity)
            .putBoolean("auto_pickup", settings.autoPickup)
            .putBoolean("sfx_enabled", settings.sfxEnabled)
            .putBoolean("show_fps", settings.showFps)
            .putBoolean("ultra_graphics", settings.ultraGraphics)
            .apply()
    }

    fun loadStats(): CareerStats = CareerStats(
        coins = prefs.getInt("coins", 2450),
        level = prefs.getInt("level", 12),
        xp = prefs.getInt("xp", 340),
        matchesPlayed = prefs.getInt("matches", 0),
        wins = prefs.getInt("wins", 0),
        totalKills = prefs.getInt("total_kills", 0),
        bestKills = prefs.getInt("best_kills", 0)
    )

    fun recordMatchResult(result: MatchResult): CareerStats {
        val cur = loadStats()
        var newXp = cur.xp + result.xpEarned
        var newLevel = cur.level
        while (newXp >= 1000) {
            newXp -= 1000
            newLevel += 1
        }
        val updated = CareerStats(
            coins = cur.coins + result.coinsEarned,
            level = newLevel,
            xp = newXp,
            matchesPlayed = cur.matchesPlayed + 1,
            wins = cur.wins + if (result.victory) 1 else 0,
            totalKills = cur.totalKills + result.kills,
            bestKills = maxOf(cur.bestKills, result.kills)
        )
        prefs.edit()
            .putInt("coins", updated.coins)
            .putInt("level", updated.level)
            .putInt("xp", updated.xp)
            .putInt("matches", updated.matchesPlayed)
            .putInt("wins", updated.wins)
            .putInt("total_kills", updated.totalKills)
            .putInt("best_kills", updated.bestKills)
            .apply()
        return updated
    }
}
