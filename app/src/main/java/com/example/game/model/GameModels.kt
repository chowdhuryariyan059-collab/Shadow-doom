package com.example.game.model

import androidx.annotation.DrawableRes
import androidx.compose.ui.graphics.Color
import com.example.R
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.MoltenGold
import com.example.ui.theme.TacticalCrimson

enum class AppScreen {
    LOBBY, OUTFITS, ARMORY, HUD_SETTINGS, BATTLE
}

enum class GameMode(val label: String, val squadSize: Int, val subtitle: String, val botDifficulty: Float) {
    SOLO("SOLO", 1, "50 Fighters • Every one for themselves", 0.95f),
    DUO("DUO", 2, "25 Teams • 1 Smart AI Partner", 1.0f),
    SQUAD("SQUAD", 4, "12+ Squads • 3 Smart AI Allies", 1.05f),
    OFFLINE("OFFLINE", 1, "Offline Survival • Fast Zone", 0.78f)
}

enum class WeaponType(
    val id: String,
    val displayName: String,
    val category: String,
    val damage: Int,
    val fireIntervalSec: Float,
    val magSize: Int,
    val reloadSec: Float,
    val rangeUnits: Float,
    val spreadDeg: Float,
    val pellets: Int,
    val scopeFov: Float,
    val headshotMult: Float,
    val recoilKick: Float,
    val moveSpeedMult: Float,
    val accentColor: Color,
    val glColorRgb: FloatArray,
    val statDamage: Float,
    val statRate: Float,
    val statRange: Float,
    val statMobility: Float
) {
    AK47(
        id = "ak47",
        displayName = "AK47",
        category = "ASSAULT RIFLE",
        damage = 36,
        fireIntervalSec = 0.145f,
        magSize = 30,
        reloadSec = 1.9f,
        rangeUnits = 155f,
        spreadDeg = 1.55f,
        pellets = 1,
        scopeFov = 38f,
        headshotMult = 2.1f,
        recoilKick = 0.95f,
        moveSpeedMult = 0.92f,
        accentColor = MoltenGold,
        glColorRgb = floatArrayOf(0.55f, 0.36f, 0.18f),
        statDamage = 0.78f,
        statRate = 0.68f,
        statRange = 0.76f,
        statMobility = 0.68f
    ),
    M4A1(
        id = "m4a1",
        displayName = "M4A1",
        category = "TACTICAL AR",
        damage = 28,
        fireIntervalSec = 0.105f,
        magSize = 32,
        reloadSec = 1.6f,
        rangeUnits = 165f,
        spreadDeg = 0.95f,
        pellets = 1,
        scopeFov = 34f,
        headshotMult = 2.0f,
        recoilKick = 0.55f,
        moveSpeedMult = 0.95f,
        accentColor = ElectricCyan,
        glColorRgb = floatArrayOf(0.24f, 0.31f, 0.38f),
        statDamage = 0.64f,
        statRate = 0.84f,
        statRange = 0.82f,
        statMobility = 0.78f
    ),
    AWM(
        id = "awm",
        displayName = "AWM",
        category = "SNIPER RIFLE",
        damage = 115,
        fireIntervalSec = 1.15f,
        magSize = 6,
        reloadSec = 2.3f,
        rangeUnits = 280f,
        spreadDeg = 0.18f,
        pellets = 1,
        scopeFov = 18f,
        headshotMult = 2.6f,
        recoilKick = 2.4f,
        moveSpeedMult = 0.86f,
        accentColor = Color(0xFF4BFF8C),
        glColorRgb = floatArrayOf(0.25f, 0.42f, 0.28f),
        statDamage = 1.0f,
        statRate = 0.22f,
        statRange = 1.0f,
        statMobility = 0.52f
    ),
    MP40(
        id = "mp40",
        displayName = "MP40",
        category = "SUBMACHINE GUN",
        damage = 22,
        fireIntervalSec = 0.068f,
        magSize = 36,
        reloadSec = 1.4f,
        rangeUnits = 78f,
        spreadDeg = 2.2f,
        pellets = 1,
        scopeFov = 46f,
        headshotMult = 1.8f,
        recoilKick = 0.42f,
        moveSpeedMult = 1.05f,
        accentColor = TacticalCrimson,
        glColorRgb = floatArrayOf(0.18f, 0.20f, 0.24f),
        statDamage = 0.48f,
        statRate = 1.0f,
        statRange = 0.42f,
        statMobility = 0.96f
    ),
    M1887(
        id = "m1887",
        displayName = "M1887",
        category = "SHOTGUN",
        damage = 19,
        fireIntervalSec = 0.68f,
        magSize = 6,
        reloadSec = 1.8f,
        rangeUnits = 42f,
        spreadDeg = 7.2f,
        pellets = 7,
        scopeFov = 50f,
        headshotMult = 1.75f,
        recoilKick = 2.1f,
        moveSpeedMult = 1.02f,
        accentColor = Color(0xFFFF8833),
        glColorRgb = floatArrayOf(0.32f, 0.28f, 0.24f),
        statDamage = 0.94f,
        statRate = 0.36f,
        statRange = 0.26f,
        statMobility = 0.90f
    )
}

data class WeaponSlotState(
    val type: WeaponType,
    val level: Int = 1, // 1..4 (LV1, LV2, LV3, MAX)
    val magAmmo: Int = type.magSize,
    val reserveAmmo: Int = type.magSize * 4
) {
    val damageMultiplier: Float get() = 1f + (level - 1) * 0.14f
    val levelBadge: String get() = if (level >= 4) "MAX" else "LV$level"
}

enum class SkinId(
    val displayName: String,
    val rarity: String,
    val perkTitle: String,
    val perkDesc: String,
    @DrawableRes val portraitRes: Int,
    val accentColor: Color,
    val bodyRgb: FloatArray,
    val trimRgb: FloatArray,
    val visorRgb: FloatArray,
    val coinCost: Int
) {
    SHADOW_ARHAN(
        displayName = "Shadow Arhan",
        rarity = "MYTHIC",
        perkTitle = "Shadow Surge",
        perkDesc = "+8% sprint speed & gilded tracer glow",
        portraitRes = R.drawable.img_skin_shadow_arhan_1797685525663,
        accentColor = MoltenGold,
        bodyRgb = floatArrayOf(0.11f, 0.12f, 0.15f),
        trimRgb = floatArrayOf(1.0f, 0.68f, 0.12f),
        visorRgb = floatArrayOf(1.0f, 0.78f, 0.20f),
        coinCost = 0
    ),
    FROST_VIPER(
        displayName = "Frost Viper",
        rarity = "LEGENDARY",
        perkTitle = "Cryo Precision",
        perkDesc = "-12% weapon recoil & arctic cyan optics",
        portraitRes = R.drawable.img_skin_frost_viper_1797685525087,
        accentColor = ElectricCyan,
        bodyRgb = floatArrayOf(0.84f, 0.90f, 0.95f),
        trimRgb = floatArrayOf(0.0f, 0.88f, 1.0f),
        visorRgb = floatArrayOf(0.15f, 0.95f, 1.0f),
        coinCost = 0
    ),
    CRIMSON_RONIN(
        displayName = "Crimson Ronin",
        rarity = "LEGENDARY",
        perkTitle = "Iron Blade",
        perkDesc = "+15 max armor capacity & crimson trim",
        portraitRes = R.drawable.img_skin_crimson_ronin_1797685524267,
        accentColor = TacticalCrimson,
        bodyRgb = floatArrayOf(0.14f, 0.12f, 0.14f),
        trimRgb = floatArrayOf(1.0f, 0.22f, 0.34f),
        visorRgb = floatArrayOf(1.0f, 0.28f, 0.32f),
        coinCost = 0
    )
}

enum class MatchPhase {
    PLANE, PARACHUTE, COMBAT, VICTORY, DEFEAT
}

enum class LootKind {
    WEAPON, MEDKIT, ARMOR_PLATE, UPGRADE_CHIP, SHIELD_WALL, AMMO
}

data class LootItem(
    val id: Int,
    val kind: LootKind,
    val weaponType: WeaponType? = null,
    val x: Float,
    val y: Float,
    val z: Float,
    val picked: Boolean = false
) {
    val label: String
        get() = when (kind) {
            LootKind.WEAPON -> weaponType?.displayName ?: "RIFLE"
            LootKind.MEDKIT -> "MEDKIT"
            LootKind.ARMOR_PLATE -> "ARMOR +40"
            LootKind.UPGRADE_CHIP -> "UPGRADE CHIP"
            LootKind.SHIELD_WALL -> "GLOO SHIELD"
            LootKind.AMMO -> "AMMO PACK"
        }
}

data class KillFeedEntry(
    val id: Long,
    val killer: String,
    val victim: String,
    val weaponName: String,
    val isHeadshot: Boolean,
    val involvesPlayer: Boolean,
    val timestampMs: Long
)

data class MinimapDot(
    val x: Float,
    val z: Float,
    val kind: Int // 0 = enemy gunfire, 1 = ally, 2 = airdrop, 3 = loot crate
)

data class HudSettings(
    val hudScale: Float = 1.0f,
    val joystickOpacity: Float = 0.72f,
    val aimSensitivity: Float = 1.0f,
    val autoPickup: Boolean = true,
    val sfxEnabled: Boolean = true,
    val showFps: Boolean = true,
    val ultraGraphics: Boolean = true
)

data class CareerStats(
    val coins: Int = 2450,
    val level: Int = 12,
    val xp: Int = 340,
    val matchesPlayed: Int = 0,
    val wins: Int = 0,
    val totalKills: Int = 0,
    val bestKills: Int = 0
)

data class MatchResult(
    val victory: Boolean,
    val placement: Int,
    val totalPlayers: Int,
    val kills: Int,
    val headshots: Int,
    val damageDealt: Int,
    val survivalSeconds: Int,
    val coinsEarned: Int,
    val xpEarned: Int
)

data class HudSnapshot(
    val phase: MatchPhase = MatchPhase.PLANE,
    val aliveCount: Int = 50,
    val totalPlayers: Int = 50,
    val kills: Int = 0,
    val headshots: Int = 0,
    val hp: Float = 100f,
    val maxHp: Float = 100f,
    val shield: Float = 50f,
    val maxShield: Float = 100f,
    val altitude: Float = 140f,
    val planeProgress: Float = 0f,
    val parachuteOpen: Boolean = false,
    val zonePhase: Int = 1,
    val zoneTimerSec: Int = 25,
    val zoneShrinking: Boolean = false,
    val outsideZone: Boolean = false,
    val zoneCenterX: Float = 0f,
    val zoneCenterZ: Float = 0f,
    val zoneRadius: Float = 360f,
    val nextZoneCenterX: Float = 0f,
    val nextZoneCenterZ: Float = 0f,
    val nextZoneRadius: Float = 220f,
    val playerX: Float = 0f,
    val playerZ: Float = 0f,
    val playerYawDeg: Float = 0f,
    val activeSlotIndex: Int = 0,
    val slots: List<WeaponSlotState> = listOf(
        WeaponSlotState(WeaponType.AK47, 1),
        WeaponSlotState(WeaponType.MP40, 1)
    ),
    val medkits: Int = 2,
    val shieldWalls: Int = 2,
    val upgradeChips: Int = 1,
    val isReloading: Boolean = false,
    val reloadProgress: Float = 0f,
    val isHealing: Boolean = false,
    val healProgress: Float = 0f,
    val isScoped: Boolean = false,
    val isCrouching: Boolean = false,
    val isSprinting: Boolean = false,
    val nearbyLootLabel: String? = null,
    val nearbyLootKind: LootKind? = null,
    val hitMarkerStrength: Float = 0f,
    val hitMarkerHeadshot: Boolean = false,
    val damageFlash: Float = 0f,
    val damageAngleDeg: Float = 0f,
    val killBannerText: String? = null,
    val killBannerSub: String? = null,
    val killFeed: List<KillFeedEntry> = emptyList(),
    val minimapDots: List<MinimapDot> = emptyList(),
    val fps: Int = 60,
    val allyStatuses: List<Pair<String, Float>> = emptyList(),
    val result: MatchResult? = null,
    val targetLockedName: String? = null,
    val targetLockedHpRatio: Float = 0f
)
