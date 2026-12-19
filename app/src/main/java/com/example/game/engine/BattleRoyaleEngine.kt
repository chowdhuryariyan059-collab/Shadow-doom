package com.example.game.engine

import com.example.game.audio.GunSoundEngine
import com.example.game.model.GameMode
import com.example.game.model.HudSettings
import com.example.game.model.HudSnapshot
import com.example.game.model.KillFeedEntry
import com.example.game.model.LootItem
import com.example.game.model.LootKind
import com.example.game.model.MatchPhase
import com.example.game.model.MatchResult
import com.example.game.model.MinimapDot
import com.example.game.model.SkinId
import com.example.game.model.WeaponSlotState
import com.example.game.model.WeaponType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

class Fighter(
    val id: Int,
    val name: String,
    val teamId: Int,
    val isPlayer: Boolean,
    val skin: SkinId,
    var weapon: WeaponType,
    var weaponLevel: Int = 1,
    var x: Float = 0f,
    var y: Float = 0f,
    var z: Float = 0f,
    var vy: Float = 0f,
    var yawRad: Float = 0f,
    var hp: Float = 100f,
    var maxHp: Float = 100f,
    var shield: Float = 50f,
    var maxShield: Float = 100f,
    var alive: Boolean = true,
    var landed: Boolean = false,
    var kills: Int = 0,
    var movePhase: Float = 0f,
    var shootCooldown: Float = 0f,
    var hitFlash: Float = 0f,
    var strafeDir: Float = 1f,
    var aiDecisionTimer: Float = 0f,
    var targetX: Float = 0f,
    var targetZ: Float = 0f,
    var targetFighterId: Int = -1,
    var lastGunshotTime: Long = 0L,
    var muzzleFlash: Float = 0f
)

data class BulletTracer(
    val sx: Float, val sy: Float, val sz: Float,
    val ex: Float, val ey: Float, val ez: Float,
    val r: Float, val g: Float, val b: Float,
    var ttl: Float = 0.095f,
    val maxTtl: Float = 0.095f
)

data class SparkParticle(
    var x: Float, var y: Float, var z: Float,
    var vx: Float, var vy: Float, var vz: Float,
    val r: Float, val g: Float, val b: Float,
    var ttl: Float,
    val size: Float = 0.22f
)

/**
 * Full 50-player Battle Royale simulation engine.
 * Driven from the GL render thread for buttery 60 FPS lockstep combat while publishing
 * lightweight HudSnapshots to Compose UI at ~20 Hz.
 */
class BattleRoyaleEngine(
    val mode: GameMode,
    val playerSkin: SkinId,
    starterWeapon: WeaponType,
    val settings: HudSettings,
    private val soundEngine: GunSoundEngine,
    private val onHaptic: (Boolean) -> Unit = {}
) {
    val world = IslandWorld(seed = (System.currentTimeMillis() and 0xFFFF).toInt())
    val fighters = ArrayList<Fighter>(50)
    val lootItems = ArrayList<LootItem>()
    val tracers = ArrayList<BulletTracer>()
    val particles = ArrayList<SparkParticle>()

    private val rng = Random(System.nanoTime())
    private val collisionScratch = FloatArray(2)
    private val movementController = PlayerMovementController(
        speed = 5.0f,
        gravity = -9.81f,
        gravityScale = 2.2f,
        jumpHeight = 2.1f
    )
    private val killFeed = ArrayList<KillFeedEntry>()
    private var nextKillId = 1L
    private var nextShieldId = 1

    // Match state
    @Volatile var phase: MatchPhase = MatchPhase.PLANE
    private var matchTimeSec = 0f
    private var planeProgress = 0f
    private var planeStartX = -255f
    private var planeStartZ = -170f
    private var planeEndX = 255f
    private var planeEndZ = 170f
    var planeX = 0f
    var planeY = 128f
    var planeZ = 0f
    var planeYawRad = 0f

    // Player camera & controls
    var playerYawRad = 0.65f
    var playerPitchRad = -0.05f
    var moveInputX = 0f // -1..1 right
    var moveInputY = 0f // -1..1 forward
    var firingHeld = false
    var parachuteOpen = false
    var isScoped = false
    var isCrouching = false
    var isSprinting = false

    // Viewmodel recoil & animations
    var gunRecoil = 0f
    var gunBob = 0f
    var muzzleFlash = 0f
    var screenShake = 0f
    var hitMarkerStrength = 0f
    var hitMarkerHeadshot = false
    var damageFlash = 0f
    var damageAngleDeg = 0f
    var killBannerText: String? = null
    var killBannerSub: String? = null
    private var killBannerTimer = 0f

    // Inventory & Loadout
    private val slots = mutableListOf(
        WeaponSlotState(starterWeapon, 1, starterWeapon.magSize, starterWeapon.magSize * 4),
        WeaponSlotState(
            if (starterWeapon == WeaponType.MP40) WeaponType.M4A1 else WeaponType.MP40,
            1,
            if (starterWeapon == WeaponType.MP40) WeaponType.M4A1.magSize else WeaponType.MP40.magSize,
            (if (starterWeapon == WeaponType.MP40) WeaponType.M4A1.magSize else WeaponType.MP40.magSize) * 4
        )
    )
    private var activeSlotIndex = 0
    private var medkits = 3
    private var shieldWalls = 3
    private var upgradeChips = 1
    private var isReloading = false
    private var reloadTimer = 0f
    private var isHealing = false
    private var healTimer = 0f
    private var headshots = 0
    private var damageDealt = 0
    private var finalPlacement = 50
    private var resultCache: MatchResult? = null

    // Shrinking Blue Safe Zone
    var zonePhase = 1
    var zoneCenterX = 0f
    var zoneCenterZ = 0f
    var zoneRadius = 295f
    var nextZoneCenterX = (rng.nextFloat() - 0.5f) * 90f
    var nextZoneCenterZ = (rng.nextFloat() - 0.5f) * 90f
    var nextZoneRadius = 175f
    private var zoneStartCenterX = 0f
    private var zoneStartCenterZ = 0f
    private var zoneStartRadius = 295f
    private var zoneShrinking = false
    private var zonePhaseTimer = if (mode == GameMode.OFFLINE) 16f else 22f
    private var zoneTickAccum = 0f

    // Nearby loot & locked target
    private var nearbyLoot: LootItem? = null
    private var lockedTargetName: String? = null
    private var lockedTargetHpRatio = 0f

    // FPS tracking
    private var fpsAccumTime = 0f
    private var fpsFrames = 0
    private var currentFps = 60

    val player: Fighter get() = fighters[0]
    val activeSlot: WeaponSlotState get() = slots[activeSlotIndex.coerceIn(0, slots.lastIndex)]

    private val botNames = listOf(
        "ViperX", "KageZero", "NovaStrike", "BlazeBD", "Phantom7", "IronWolf", "StormArhan", "Reaper99",
        "SilentOps", "GhostAK", "FrostByte", "TitanR", "ApexLeo", "ShadowZ", "NeonSniper", "CobraFF",
        "DarkRaven", "RaptorX", "VenomPro", "CyberFox", "Solaris", "ZeroGravity", "PulseAce", "NightHawk",
        "RogueMax", "BulletKid", "FuryOne", "OmegaSam", "Aether", "Havoc", "Striker", "Valkyrie",
        "Ember", "Spectre", "DriftKing", "Thunder", "Bolt", "Onyx", "Lynx", "Mirage",
        "Kobra", "Dante", "Wraith", "Sable", "Jinx", "Kael", "Zephyr", "Orion", "Nyx"
    )

    init {
        soundEngine.enabled = settings.sfxEnabled
        setupPlanePath()
        spawnFighters()
        spawnWorldLoot()
    }

    private fun setupPlanePath() {
        val angle = rng.nextFloat() * (2f * PI.toFloat())
        val dist = 250f
        planeStartX = -cos(angle) * dist
        planeStartZ = -sin(angle) * dist
        planeEndX = cos(angle) * dist
        planeEndZ = sin(angle) * dist
        planeYawRad = atan2(-(planeEndX - planeStartX), -(planeEndZ - planeStartZ))
        planeX = planeStartX
        planeZ = planeStartZ
        planeY = 126f
        playerYawRad = planeYawRad
    }

    private fun spawnFighters() {
        val extraArmor = if (playerSkin == SkinId.CRIMSON_RONIN) 15f else 0f
        val playerObj = Fighter(
            id = 0,
            name = "Arhan (YOU)",
            teamId = 0,
            isPlayer = true,
            skin = playerSkin,
            weapon = activeSlot.type,
            weaponLevel = 1,
            x = planeStartX,
            y = planeY,
            z = planeStartZ,
            yawRad = planeYawRad,
            maxHp = 100f,
            hp = 100f,
            maxShield = 100f + extraArmor,
            shield = 60f,
            landed = false
        )
        fighters.add(playerObj)

        val skins = SkinId.entries
        val weapons = WeaponType.entries
        val allyCount = (mode.squadSize - 1).coerceAtLeast(0)
        for (i in 1 until 50) {
            val isAlly = i <= allyCount
            val teamId = if (isAlly) 0 else if (mode.squadSize > 1) 1 + ((i - 1) / mode.squadSize) else i
            val spawnAngle = rng.nextFloat() * 6.28318f
            val spawnR = if (isAlly) 14f + i * 6f else 48f + sqrt(rng.nextFloat()) * 175f
            val sx = if (isAlly) cos(spawnAngle) * spawnR else cos(spawnAngle) * spawnR
            val sz = if (isAlly) sin(spawnAngle) * spawnR else sin(spawnAngle) * spawnR
            val sy = world.terrainHeight(sx, sz)
            val botName = if (isAlly) "Ally_${botNames[i % botNames.size]}" else botNames[(i - 1) % botNames.size]
            val f = Fighter(
                id = i,
                name = botName,
                teamId = teamId,
                isPlayer = false,
                skin = skins[i % skins.size],
                weapon = weapons[rng.nextInt(weapons.size)],
                weaponLevel = if (rng.nextFloat() < 0.25f) 2 else 1,
                x = sx,
                y = sy,
                z = sz,
                yawRad = rng.nextFloat() * 6.28318f,
                hp = if (isAlly) 115f else 90f,
                maxHp = if (isAlly) 115f else 90f,
                shield = if (rng.nextFloat() < 0.4f) 35f else 0f,
                landed = true,
                strafeDir = if (rng.nextBoolean()) 1f else -1f
            )
            fighters.add(f)
        }
    }

    private fun spawnWorldLoot() {
        var id = 1
        val weapons = WeaponType.entries
        for (i in 0 until 75) {
            val a = rng.nextFloat() * 6.28318f
            val r = 14f + sqrt(rng.nextFloat()) * 195f
            val lx = cos(a) * r
            val lz = sin(a) * r
            val ly = world.terrainHeight(lx, lz)
            if (ly < 0.6f || world.isInsideBox(lx, lz, 2.2f)) continue
            val roll = rng.nextFloat()
            val kind = when {
                roll < 0.34f -> LootKind.WEAPON
                roll < 0.54f -> LootKind.MEDKIT
                roll < 0.70f -> LootKind.ARMOR_PLATE
                roll < 0.84f -> LootKind.UPGRADE_CHIP
                roll < 0.94f -> LootKind.SHIELD_WALL
                else -> LootKind.AMMO
            }
            lootItems.add(
                LootItem(
                    id = id++,
                    kind = kind,
                    weaponType = if (kind == LootKind.WEAPON) weapons[rng.nextInt(weapons.size)] else null,
                    x = lx,
                    y = ly + 0.5f,
                    z = lz
                )
            )
        }
    }

    @Synchronized
    fun lookBy(dxPixels: Float, dyPixels: Float) {
        val sens = settings.aimSensitivity * (if (isScoped) 0.0022f else 0.0046f)
        playerYawRad -= dxPixels * sens
        playerPitchRad = (playerPitchRad - dyPixels * sens).coerceIn(-1.18f, 1.18f)
    }

    @Synchronized
    fun ejectFromPlane() {
        if (phase != MatchPhase.PLANE) return
        phase = MatchPhase.PARACHUTE
        parachuteOpen = false
        player.x = planeX
        player.y = planeY - 4f
        player.z = planeZ
        player.vy = -12f
        player.landed = false
        // Position allies near player drop zone
        fighters.forEach {
            if (!it.isPlayer && it.teamId == 0) {
                it.x = planeX + (rng.nextFloat() - 0.5f) * 28f
                it.z = planeZ + (rng.nextFloat() - 0.5f) * 28f
                it.y = world.terrainHeight(it.x, it.z)
            }
        }
        addKillFeed("SYSTEM", "DROP STARTED", "PARACHUTE", false, true)
    }

    @Synchronized
    fun toggleParachute() {
        if (phase == MatchPhase.PARACHUTE && !parachuteOpen) {
            parachuteOpen = true
            soundEngine.playChuteOpen()
        }
    }

    @Synchronized
    fun jump() {
        if (phase != MatchPhase.COMBAT || !player.alive) return
        val gy = world.terrainHeight(player.x, player.z)
        if (player.y <= gy + 0.25f) {
            player.vy = 10.6f
            isCrouching = false
        }
    }

    @Synchronized
    fun toggleScope() {
        if (phase != MatchPhase.COMBAT) return
        isScoped = !isScoped
    }

    @Synchronized
    fun toggleCrouch() {
        isCrouching = !isCrouching
    }

    @Synchronized
    fun toggleSprint() {
        isSprinting = !isSprinting
    }

    @Synchronized
    fun selectWeaponSlot(index: Int) {
        if (index in slots.indices && index != activeSlotIndex) {
            activeSlotIndex = index
            player.weapon = slots[index].type
            player.weaponLevel = slots[index].level
            isReloading = false
            reloadTimer = 0f
            isScoped = false
        }
    }

    @Synchronized
    fun startReload() {
        if (phase != MatchPhase.COMBAT || isReloading) return
        val slot = activeSlot
        if (slot.magAmmo >= slot.type.magSize || slot.reserveAmmo <= 0) return
        isReloading = true
        reloadTimer = slot.type.reloadSec
        isScoped = false
        soundEngine.playReload()
    }

    @Synchronized
    fun useMedkit() {
        if (phase != MatchPhase.COMBAT || isHealing || medkits <= 0 || player.hp >= player.maxHp) return
        isHealing = true
        healTimer = 2.0f
        soundEngine.playHeal()
    }

    @Synchronized
    fun deployShieldWall() {
        if (phase != MatchPhase.COMBAT || shieldWalls <= 0 || !player.alive) return
        shieldWalls -= 1
        val fx = -sin(playerYawRad)
        val fz = -cos(playerYawRad)
        val wx = player.x + fx * 5.2f
        val wz = player.z + fz * 5.2f
        val wy = world.terrainHeight(wx, wz)
        world.shieldWalls.add(
            ShieldWallEntity(nextShieldId++, wx, wy, wz, playerYawRad, hp = 260f, ttlSec = 24f)
        )
        soundEngine.playShieldDeploy()
        onHaptic(false)
    }

    @Synchronized
    fun upgradeActiveWeapon() {
        val slot = activeSlot
        if (upgradeChips <= 0 || slot.level >= 4) return
        upgradeChips -= 1
        slots[activeSlotIndex] = slot.copy(level = slot.level + 1)
        player.weaponLevel = slot.level + 1
        soundEngine.playLoot()
        showBanner("${slot.type.displayName} UPGRADED", if (slot.level + 1 >= 4) "TIER MAX" else "TIER LV${slot.level + 1}")
    }

    @Synchronized
    fun pickupNearbyLoot() {
        val item = nearbyLoot ?: return
        if (item.picked) return
        applyLoot(item)
        nearbyLoot = null
    }

    private fun applyLoot(item: LootItem) {
        val idx = lootItems.indexOfFirst { it.id == item.id }
        if (idx >= 0) lootItems[idx] = item.copy(picked = true)
        when (item.kind) {
            LootKind.WEAPON -> {
                val w = item.weaponType ?: return
                val existing = slots.indexOfFirst { it.type == w }
                if (existing >= 0) {
                    val s = slots[existing]
                    slots[existing] = s.copy(reserveAmmo = s.reserveAmmo + w.magSize * 2)
                } else if (slots.size < 3) {
                    slots.add(WeaponSlotState(w, 1, w.magSize, w.magSize * 3))
                } else {
                    slots[activeSlotIndex] = WeaponSlotState(w, 1, w.magSize, w.magSize * 3)
                    player.weapon = w
                }
                soundEngine.playLoot()
            }
            LootKind.MEDKIT -> {
                medkits += 1
                soundEngine.playLoot()
            }
            LootKind.ARMOR_PLATE -> {
                player.shield = (player.shield + 40f).coerceAtMost(player.maxShield)
                soundEngine.playShieldDeploy()
            }
            LootKind.UPGRADE_CHIP -> {
                upgradeChips += 1
                soundEngine.playLoot()
            }
            LootKind.SHIELD_WALL -> {
                shieldWalls += 1
                soundEngine.playLoot()
            }
            LootKind.AMMO -> {
                for (i in slots.indices) {
                    val s = slots[i]
                    slots[i] = s.copy(reserveAmmo = s.reserveAmmo + s.type.magSize * 2)
                }
                soundEngine.playLoot()
            }
        }
    }

    /**
     * Core simulation tick executed once per rendered frame.
     */
    @Synchronized
    fun step(rawDt: Float) {
        val dt = rawDt.coerceIn(0.001f, 0.05f)
        fpsAccumTime += rawDt
        fpsFrames++
        if (fpsAccumTime >= 0.45f) {
            currentFps = (fpsFrames / fpsAccumTime).toInt().coerceIn(1, 120)
            fpsAccumTime = 0f
            fpsFrames = 0
        }

        // Decay visual feedback
        gunRecoil = (gunRecoil - dt * 6.5f).coerceAtLeast(0f)
        muzzleFlash = (muzzleFlash - dt * 16f).coerceAtLeast(0f)
        screenShake = (screenShake - dt * 4.8f).coerceAtLeast(0f)
        hitMarkerStrength = (hitMarkerStrength - dt * 4.2f).coerceAtLeast(0f)
        damageFlash = (damageFlash - dt * 2.8f).coerceAtLeast(0f)
        if (killBannerTimer > 0f) {
            killBannerTimer -= dt
            if (killBannerTimer <= 0f) {
                killBannerText = null
                killBannerSub = null
            }
        }

        updateTracersAndParticles(dt)
        updateShieldWalls(dt)

        if (phase == MatchPhase.VICTORY || phase == MatchPhase.DEFEAT) {
            return
        }

        matchTimeSec += dt

        when (phase) {
            MatchPhase.PLANE -> updatePlane(dt)
            MatchPhase.PARACHUTE -> updateParachute(dt)
            MatchPhase.COMBAT -> updatePlayerCombat(dt)
            else -> Unit
        }

        updateZone(dt)
        updateBots(dt)
        updateNearbyLootAndAirdrops()
        updateTargetReticleLock()
        checkMatchOutcome()
    }

    private fun updatePlane(dt: Float) {
        planeProgress += dt * 0.052f
        planeX = planeStartX + (planeEndX - planeStartX) * planeProgress
        planeZ = planeStartZ + (planeEndZ - planeStartZ) * planeProgress
        planeY = 126f
        player.x = planeX
        player.y = planeY
        player.z = planeZ
        if (planeProgress >= 0.78f) {
            ejectFromPlane()
        }
    }

    private fun updateParachute(dt: Float) {
        val fwdX = -sin(playerYawRad)
        val fwdZ = -cos(playerYawRad)
        val rightX = cos(playerYawRad)
        val rightZ = -sin(playerYawRad)
        val airSpeed = if (parachuteOpen) 26f else 18f
        val mx = (fwdX * moveInputY + rightX * moveInputX)
        val mz = (fwdZ * moveInputY + rightZ * moveInputX)
        player.x += (mx + fwdX * 0.45f) * airSpeed * dt
        player.z += (mz + fwdZ * 0.45f) * airSpeed * dt
        world.resolveCollision(player.x, player.z, player.y, 0.8f, collisionScratch)
        player.x = collisionScratch[0]
        player.z = collisionScratch[1]

        val gy = world.terrainHeight(player.x, player.z)
        val alt = player.y - gy
        if (alt < 28f && !parachuteOpen) {
            parachuteOpen = true
            soundEngine.playChuteOpen()
        }
        val descentRate = if (parachuteOpen) -10.5f else -31f
        player.vy += (descentRate - player.vy) * (dt * 4f).coerceAtMost(1f)
        player.y += player.vy * dt
        if (player.y <= gy) {
            player.y = gy
            player.vy = 0f
            movementController.resetVerticalVelocity()
            player.landed = true
            parachuteOpen = false
            phase = MatchPhase.COMBAT
            onHaptic(false)
            showBanner("LANDED", "LOOT & SURVIVE THE ZONE")
        }
    }

    private fun updatePlayerCombat(dt: Float) {
        if (!player.alive) return

        player.shootCooldown = (player.shootCooldown - dt).coerceAtLeast(0f)

        // Reload logic
        if (isReloading) {
            reloadTimer -= dt
            if (reloadTimer <= 0f) {
                isReloading = false
                val s = activeSlot
                val needed = s.type.magSize - s.magAmmo
                val taken = needed.coerceAtMost(s.reserveAmmo)
                slots[activeSlotIndex] = s.copy(
                    magAmmo = s.magAmmo + taken,
                    reserveAmmo = s.reserveAmmo - taken
                )
            }
        }

        // Medkit healing
        if (isHealing) {
            healTimer -= dt
            if (healTimer <= 0f) {
                isHealing = false
                if (medkits > 0) {
                    medkits -= 1
                    player.hp = (player.hp + 60f).coerceAtMost(player.maxHp)
                    soundEngine.playLoot()
                }
            }
        }

        // Movement via PlayerMovementController (mirrors Unity CharacterController pattern)
        val skinBoost = if (playerSkin == SkinId.SHADOW_ARHAN) 1.08f else 1.0f
        val crouchMult = if (isCrouching) 0.56f else 1f
        val sprintMult = if (isSprinting && moveInputY > 0.35f && !isScoped && !firingHeld) 1.32f else 1f
        val tacticalScale = 2.4f // Scales base 5.0 m/s for the large battle royale island
        val speedMult = tacticalScale * activeSlot.type.moveSpeedMult * skinBoost * crouchMult * sprintMult

        val moveMag = movementController.move(
            fighter = player,
            world = world,
            inputRight = moveInputX,
            inputForward = moveInputY,
            yawRad = playerYawRad,
            speedMultiplier = speedMult,
            dt = dt
        )

        if (moveMag > 0.1f && movementController.isGrounded) {
            gunBob += dt * (if (sprintMult > 1.1f) 13.5f else 9.2f)
        } else {
            gunBob += dt * 1.6f
        }

        // Shooting
        if (firingHeld && !isReloading && player.shootCooldown <= 0f) {
            firePlayerWeapon()
        }
    }

    private fun firePlayerWeapon() {
        val slot = activeSlot
        if (slot.magAmmo <= 0) {
            startReload()
            return
        }
        val w = slot.type
        slots[activeSlotIndex] = slot.copy(magAmmo = slot.magAmmo - 1)
        player.shootCooldown = w.fireIntervalSec
        isHealing = false
        val recoilPerk = if (playerSkin == SkinId.FROST_VIPER) 0.88f else 1.0f
        gunRecoil = (gunRecoil + w.recoilKick * 0.42f).coerceAtMost(1.3f)
        muzzleFlash = 1.0f
        screenShake = (screenShake + w.recoilKick * 0.16f).coerceAtMost(0.45f)
        playerPitchRad = (playerPitchRad + w.recoilKick * 0.008f * recoilPerk).coerceAtMost(1.18f)
        player.lastGunshotTime = System.currentTimeMillis()
        soundEngine.playShot(w, 1.0f)
        onHaptic(false)

        val eyeY = player.y + (if (isCrouching) 1.3f else 1.95f)
        val baseDirX = -sin(playerYawRad) * cos(playerPitchRad)
        val baseDirY = sin(playerPitchRad)
        val baseDirZ = -cos(playerYawRad) * cos(playerPitchRad)

        val spreadScale = if (isScoped) 0.25f else 1.0f
        val spreadRad = Math.toRadians((w.spreadDeg * spreadScale).toDouble()).toFloat()

        var anyHit = false
        var anyHeadshot = false

        for (p in 0 until w.pellets) {
            val sx = (rng.nextFloat() * 2f - 1f) * spreadRad
            val sy = (rng.nextFloat() * 2f - 1f) * spreadRad
            val dx = baseDirX + sx
            val dy = baseDirY + sy
            val dz = baseDirZ + sx * 0.25f
            val invLen = 1f / sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(1e-4f)
            val ndx = dx * invLen
            val ndy = dy * invLen
            val ndz = dz * invLen

            val wallDist = world.raycastBuildings(player.x, eyeY, player.z, ndx, ndy, ndz, w.rangeUnits)
            var hitFighter: Fighter? = null
            var hitDist = wallDist
            var hitHead = false

            for (i in 1 until fighters.size) {
                val f = fighters[i]
                if (!f.alive || f.teamId == player.teamId) continue
                val ox = f.x - player.x
                val oz = f.z - player.z
                val proj = ox * ndx + (f.y + 1.25f - eyeY) * ndy + oz * ndz
                if (proj < 0.8f || proj > hitDist) continue
                val px = player.x + ndx * proj
                val py = eyeY + ndy * proj
                val pz = player.z + ndz * proj
                val hDist = sqrt((px - f.x) * (px - f.x) + (pz - f.z) * (pz - f.z))
                // Slightly generous mobile aim-assist capsule
                val capsuleR = if (isScoped) 0.92f else 1.08f
                if (hDist <= capsuleR && py >= f.y - 0.1f && py <= f.y + 2.55f) {
                    hitDist = proj
                    hitFighter = f
                    hitHead = py >= f.y + 1.72f
                }
            }

            val endX = player.x + ndx * hitDist
            val endY = eyeY + ndy * hitDist
            val endZ = player.z + ndz * hitDist

            val tracerR = if (playerSkin == SkinId.SHADOW_ARHAN) 1.0f else w.accentColor.red
            val tracerG = if (playerSkin == SkinId.SHADOW_ARHAN) 0.78f else w.accentColor.green
            val tracerB = if (playerSkin == SkinId.SHADOW_ARHAN) 0.22f else w.accentColor.blue
            tracers.add(
                BulletTracer(
                    sx = player.x + ndx * 1.1f,
                    sy = eyeY - 0.15f + ndy * 0.9f,
                    sz = player.z + ndz * 1.1f,
                    ex = endX, ey = endY, ez = endZ,
                    r = tracerR, g = tracerG, b = tracerB
                )
            )

            if (hitFighter != null) {
                anyHit = true
                if (hitHead) anyHeadshot = true
                val falloff = (1f - (hitDist / w.rangeUnits) * 0.28f).coerceIn(0.65f, 1f)
                val dmg = (w.damage * slot.damageMultiplier * falloff * (if (hitHead) w.headshotMult else 1f))
                damageDealt += dmg.toInt()
                applyDamage(hitFighter, dmg, player, w.displayName, hitHead)
                spawnImpactSparks(endX, endY, endZ, if (hitHead) 1f else 1f, if (hitHead) 0.25f else 0.72f, 0.16f, 6)
            } else if (wallDist < w.rangeUnits) {
                spawnImpactSparks(endX, endY, endZ, 0.95f, 0.85f, 0.65f, 4)
            }
        }

        if (anyHit) {
            hitMarkerStrength = 1.0f
            hitMarkerHeadshot = anyHeadshot
            soundEngine.playHit(anyHeadshot)
        }
        if (slots[activeSlotIndex].magAmmo <= 0) {
            startReload()
        }
    }

    private fun applyDamage(target: Fighter, rawDmg: Float, attacker: Fighter?, weaponName: String, headshot: Boolean) {
        if (!target.alive) return
        var dmg = rawDmg
        if (target.shield > 0f) {
            val absorbed = (dmg * 0.55f).coerceAtMost(target.shield)
            target.shield -= absorbed
            dmg -= absorbed
        }
        target.hp -= dmg
        target.hitFlash = 1.0f

        if (target.isPlayer) {
            damageFlash = (damageFlash + 0.75f).coerceAtMost(1.0f)
            if (attacker != null) {
                val angleToAttacker = atan2(-(attacker.x - player.x), -(attacker.z - player.z))
                damageAngleDeg = Math.toDegrees((angleToAttacker - playerYawRad).toDouble()).toFloat()
            }
            onHaptic(true)
        }

        if (target.hp <= 0f) {
            target.hp = 0f
            target.alive = false
            spawnImpactSparks(target.x, target.y + 1.2f, target.z, 1.0f, 0.55f, 0.12f, 14)

            if (attacker != null) {
                attacker.kills += 1
                if (attacker.isPlayer) {
                    if (headshot) headshots += 1
                    onHaptic(true)
                    showBanner(
                        if (headshot) "HEADSHOT ELIMINATION" else "ELIMINATED ${target.name.uppercase()}",
                        "${attacker.kills} KILLS • $weaponName"
                    )
                }
                addKillFeed(
                    killer = attacker.name,
                    victim = target.name,
                    weaponName = weaponName,
                    isHeadshot = headshot,
                    involvesPlayer = attacker.isPlayer || target.isPlayer
                )
            } else {
                addKillFeed("BLUE ZONE", target.name, "ZONE", false, target.isPlayer)
            }
        }
    }

    private fun updateZone(dt: Float) {
        zonePhaseTimer -= dt
        if (!zoneShrinking) {
            if (zonePhaseTimer <= 0f) {
                zoneShrinking = true
                zoneStartCenterX = zoneCenterX
                zoneStartCenterZ = zoneCenterZ
                zoneStartRadius = zoneRadius
                zonePhaseTimer = if (mode == GameMode.OFFLINE) 18f else 24f
            }
        } else {
            val totalDur = if (mode == GameMode.OFFLINE) 18f else 24f
            val t = (1f - zonePhaseTimer / totalDur).coerceIn(0f, 1f)
            zoneCenterX = zoneStartCenterX + (nextZoneCenterX - zoneStartCenterX) * t
            zoneCenterZ = zoneStartCenterZ + (nextZoneCenterZ - zoneStartCenterZ) * t
            zoneRadius = zoneStartRadius + (nextZoneRadius - zoneStartRadius) * t
            if (zonePhaseTimer <= 0f) {
                zoneShrinking = false
                zonePhase += 1
                zonePhaseTimer = (20f - zonePhase * 2f).coerceAtLeast(8f)
                val shrinkFactor = if (zonePhase >= 5) 0.25f else 0.56f
                nextZoneRadius = (zoneRadius * shrinkFactor).coerceAtLeast(10f)
                val shift = (zoneRadius - nextZoneRadius) * 0.45f
                nextZoneCenterX = zoneCenterX + (rng.nextFloat() * 2f - 1f) * shift
                nextZoneCenterZ = zoneCenterZ + (rng.nextFloat() * 2f - 1f) * shift
            }
        }

        // Zone damage tick every 1 second
        zoneTickAccum += dt
        if (zoneTickAccum >= 1.0f) {
            zoneTickAccum = 0f
            val zoneDmg = (2.2f + zonePhase * 2.1f)
            for (i in fighters.indices) {
                val f = fighters[i]
                if (!f.alive || (f.isPlayer && phase != MatchPhase.COMBAT)) continue
                val d = distXZ(f.x, f.z, zoneCenterX, zoneCenterZ)
                if (d > zoneRadius) {
                    applyDamage(f, zoneDmg, null, "ZONE", false)
                }
            }
        }
    }

    private fun updateBots(dt: Float) {
        val diff = mode.botDifficulty
        for (i in 1 until fighters.size) {
            val bot = fighters[i]
            if (!bot.alive) continue
            bot.hitFlash = (bot.hitFlash - dt * 5f).coerceAtLeast(0f)
            bot.muzzleFlash = (bot.muzzleFlash - dt * 15f).coerceAtLeast(0f)
            bot.shootCooldown = (bot.shootCooldown - dt).coerceAtLeast(0f)
            bot.aiDecisionTimer -= dt

            val distFromZone = distXZ(bot.x, bot.z, zoneCenterX, zoneCenterZ)
            val outsideSafe = distFromZone > zoneRadius * 0.88f

            if (bot.aiDecisionTimer <= 0f) {
                bot.aiDecisionTimer = 0.7f + rng.nextFloat() * 0.9f
                bot.strafeDir = if (rng.nextBoolean()) 1f else -1f
                // Acquire nearest enemy
                var bestId = -1
                var bestDist = 86f
                for (j in fighters.indices) {
                    if (j == i) continue
                    val other = fighters[j]
                    if (!other.alive || other.teamId == bot.teamId) continue
                    if (other.isPlayer && phase != MatchPhase.COMBAT) continue
                    val d = distXZ(bot.x, bot.z, other.x, other.z)
                    if (d < bestDist) {
                        bestDist = d
                        bestId = j
                    }
                }
                bot.targetFighterId = bestId

                if (outsideSafe) {
                    bot.targetX = zoneCenterX + (rng.nextFloat() - 0.5f) * (zoneRadius * 0.4f)
                    bot.targetZ = zoneCenterZ + (rng.nextFloat() - 0.5f) * (zoneRadius * 0.4f)
                } else if (bot.teamId == 0 && phase == MatchPhase.COMBAT && player.alive) {
                    // Squad allies follow player tactically
                    bot.targetX = player.x + (rng.nextFloat() - 0.5f) * 20f
                    bot.targetZ = player.z + (rng.nextFloat() - 0.5f) * 20f
                } else {
                    val a = rng.nextFloat() * 6.28318f
                    val r = rng.nextFloat() * (zoneRadius * 0.75f)
                    bot.targetX = zoneCenterX + cos(a) * r
                    bot.targetZ = zoneCenterZ + sin(a) * r
                }
            }

            val target = fighters.getOrNull(bot.targetFighterId)
            val hasEnemy = target != null && target.alive &&
                !(target.isPlayer && phase != MatchPhase.COMBAT) &&
                distXZ(bot.x, bot.z, target.x, target.z) < 88f

            var moveX = 0f
            var moveZ = 0f
            val speed = 8.4f * (if (outsideSafe) 1.25f else 1.0f)

            if (hasEnemy && target != null) {
                val dx = target.x - bot.x
                val dz = target.z - bot.z
                val d = sqrt(dx * dx + dz * dz).coerceAtLeast(0.1f)
                bot.yawRad = atan2(-dx, -dz)

                // Strafe around target or close in
                val strafeX = -dz / d * bot.strafeDir
                val strafeZ = dx / d * bot.strafeDir
                val approach = if (d > 38f) 0.65f else if (d < 14f) -0.55f else 0.12f
                moveX = (dx / d * approach + strafeX * 0.75f) * speed
                moveZ = (dz / d * approach + strafeZ * 0.75f) * speed

                if (bot.shootCooldown <= 0f) {
                    fireBotWeapon(bot, target, d, diff)
                }
            } else {
                val dx = bot.targetX - bot.x
                val dz = bot.targetZ - bot.z
                val d = sqrt(dx * dx + dz * dz)
                if (d > 2.5f) {
                    bot.yawRad = atan2(-dx, -dz)
                    moveX = dx / d * speed
                    moveZ = dz / d * speed
                }
            }

            world.resolveCollision(bot.x + moveX * dt, bot.z + moveZ * dt, bot.y, 0.75f, collisionScratch)
            bot.x = collisionScratch[0]
            bot.z = collisionScratch[1]
            bot.y = world.terrainHeight(bot.x, bot.z)
            if (abs(moveX) + abs(moveZ) > 0.5f) {
                bot.movePhase += dt * 9.5f
            }
        }
    }

    private fun fireBotWeapon(bot: Fighter, target: Fighter, dist: Float, diff: Float) {
        val w = bot.weapon
        bot.shootCooldown = (w.fireIntervalSec * (2.6f / diff) + rng.nextFloat() * 0.45f).coerceAtLeast(0.28f)
        bot.muzzleFlash = 1.0f
        bot.lastGunshotTime = System.currentTimeMillis()

        val distToPlayer = distXZ(bot.x, bot.z, player.x, player.z)
        if (distToPlayer < 85f && phase == MatchPhase.COMBAT) {
            val vol = (1f - distToPlayer / 85f).coerceIn(0.08f, 0.48f)
            soundEngine.playShot(w, vol)
        }

        val sx = bot.x
        val sy = bot.y + 1.65f
        val sz = bot.z
        val aimErr = (if (target.isPlayer) 2.9f else 2.2f) / diff
        val ex = target.x + (rng.nextFloat() - 0.5f) * aimErr
        val ey = target.y + 1.3f + (rng.nextFloat() - 0.5f) * 0.8f
        val ez = target.z + (rng.nextFloat() - 0.5f) * aimErr

        tracers.add(BulletTracer(sx, sy, sz, ex, ey, ez, 1.0f, 0.65f, 0.25f, 0.08f, 0.08f))

        val dx = ex - sx
        val dy = ey - sy
        val dz = ez - sz
        val len = sqrt(dx * dx + dy * dy + dz * dz).coerceAtLeast(0.1f)
        val wallDist = world.raycastBuildings(sx, sy, sz, dx / len, dy / len, dz / len, len)
        if (wallDist >= len - 0.8f) {
            val hitChance = ((if (target.isPlayer) 0.26f else 0.44f) * diff * (1f - dist / 115f)).coerceIn(0.08f, 0.65f)
            if (rng.nextFloat() < hitChance) {
                val botDmg = (if (target.isPlayer) 6.5f else 13f) * diff
                applyDamage(target, botDmg, bot, w.displayName, false)
            }
        }
    }

    private fun updateNearbyLootAndAirdrops() {
        if (phase != MatchPhase.COMBAT || !player.alive) {
            nearbyLoot = null
            return
        }
        var closest: LootItem? = null
        var bestD = 3.6f
        for (i in lootItems.indices) {
            val item = lootItems[i]
            if (item.picked) continue
            val d = distXZ(player.x, player.z, item.x, item.z)
            if (d < bestD) {
                bestD = d
                closest = item
            }
        }
        nearbyLoot = closest
        if (closest != null && settings.autoPickup && closest.kind != LootKind.WEAPON) {
            applyLoot(closest)
            nearbyLoot = null
        }

        // Open nearby Airdrop Crate for high-tier AWM + Upgrade Chip + Medkit + Armor
        for (i in world.airdrops.indices) {
            val drop = world.airdrops[i]
            if (drop.opened) continue
            if (distXZ(player.x, player.z, drop.x, drop.z) < 4.2f) {
                drop.opened = true
                upgradeChips += 1
                medkits += 2
                shieldWalls += 2
                player.shield = player.maxShield
                val hasAwm = slots.any { it.type == WeaponType.AWM }
                if (!hasAwm && slots.size < 3) {
                    slots.add(WeaponSlotState(WeaponType.AWM, 2, WeaponType.AWM.magSize, 18))
                }
                soundEngine.playLoot()
                showBanner("AIRDROP LOOTED", "AWM • UPGRADE CHIP • ARMOR FULL")
            }
        }
    }

    private fun updateTargetReticleLock() {
        if (phase != MatchPhase.COMBAT) {
            lockedTargetName = null
            return
        }
        val dx = -sin(playerYawRad) * cos(playerPitchRad)
        val dy = sin(playerPitchRad)
        val dz = -cos(playerYawRad) * cos(playerPitchRad)
        val eyeY = player.y + 1.9f
        var bestName: String? = null
        var bestHp = 0f
        var bestD = 115f
        for (i in 1 until fighters.size) {
            val f = fighters[i]
            if (!f.alive || f.teamId == player.teamId) continue
            val ox = f.x - player.x
            val oy = (f.y + 1.2f) - eyeY
            val oz = f.z - player.z
            val proj = ox * dx + oy * dy + oz * dz
            if (proj < 1f || proj > bestD) continue
            val perpSq = (ox - dx * proj) * (ox - dx * proj) +
                (oy - dy * proj) * (oy - dy * proj) +
                (oz - dz * proj) * (oz - dz * proj)
            if (perpSq < 2.1f * 2.1f) {
                bestD = proj
                bestName = f.name
                bestHp = (f.hp / f.maxHp).coerceIn(0f, 1f)
            }
        }
        lockedTargetName = bestName
        lockedTargetHpRatio = bestHp
    }

    private fun updateTracersAndParticles(dt: Float) {
        var i = tracers.size - 1
        while (i >= 0) {
            tracers[i].ttl -= dt
            if (tracers[i].ttl <= 0f) tracers.removeAt(i)
            i--
        }
        i = particles.size - 1
        while (i >= 0) {
            val p = particles[i]
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.z += p.vz * dt
            p.vy -= 14f * dt
            p.ttl -= dt
            if (p.ttl <= 0f) particles.removeAt(i)
            i--
        }
    }

    private fun updateShieldWalls(dt: Float) {
        var i = world.shieldWalls.size - 1
        while (i >= 0) {
            val sw = world.shieldWalls[i]
            sw.ttlSec -= dt
            if (sw.ttlSec <= 0f || sw.hp <= 0f) world.shieldWalls.removeAt(i)
            i--
        }
    }

    private fun spawnImpactSparks(x: Float, y: Float, z: Float, r: Float, g: Float, b: Float, count: Int) {
        if (particles.size > 120) return
        for (k in 0 until count) {
            particles.add(
                SparkParticle(
                    x = x, y = y, z = z,
                    vx = (rng.nextFloat() * 2f - 1f) * 6f,
                    vy = 1.5f + rng.nextFloat() * 5.5f,
                    vz = (rng.nextFloat() * 2f - 1f) * 6f,
                    r = r, g = g, b = b,
                    ttl = 0.25f + rng.nextFloat() * 0.28f
                )
            )
        }
    }

    private fun checkMatchOutcome() {
        val aliveCount = fighters.count { it.alive }
        val aliveEnemies = fighters.count { it.alive && it.teamId != player.teamId }

        if (!player.alive && phase != MatchPhase.DEFEAT) {
            finalPlacement = (aliveCount + 1).coerceIn(2, 50)
            phase = MatchPhase.DEFEAT
            soundEngine.playDefeat()
            resultCache = MatchResult(
                victory = false,
                placement = finalPlacement,
                totalPlayers = 50,
                kills = player.kills,
                headshots = headshots,
                damageDealt = damageDealt,
                survivalSeconds = matchTimeSec.toInt(),
                coinsEarned = (50 - finalPlacement) * 8 + player.kills * 25,
                xpEarned = (50 - finalPlacement) * 10 + player.kills * 35
            )
        } else if (player.alive && aliveEnemies == 0 && phase != MatchPhase.VICTORY) {
            finalPlacement = 1
            phase = MatchPhase.VICTORY
            soundEngine.playVictory()
            resultCache = MatchResult(
                victory = true,
                placement = 1,
                totalPlayers = 50,
                kills = player.kills,
                headshots = headshots,
                damageDealt = damageDealt,
                survivalSeconds = matchTimeSec.toInt(),
                coinsEarned = 500 + player.kills * 40,
                xpEarned = 650 + player.kills * 50
            )
        }
    }

    private fun addKillFeed(killer: String, victim: String, weaponName: String, isHeadshot: Boolean, involvesPlayer: Boolean) {
        killFeed.add(
            0,
            KillFeedEntry(
                id = nextKillId++,
                killer = killer,
                victim = victim,
                weaponName = weaponName,
                isHeadshot = isHeadshot,
                involvesPlayer = involvesPlayer,
                timestampMs = System.currentTimeMillis()
            )
        )
        if (killFeed.size > 4) killFeed.removeAt(killFeed.lastIndex)
    }

    private fun showBanner(title: String, sub: String) {
        killBannerText = title
        killBannerSub = sub
        killBannerTimer = 2.0f
    }

    private fun distXZ(x1: Float, z1: Float, x2: Float, z2: Float): Float {
        val dx = x1 - x2
        val dz = z1 - z2
        return sqrt(dx * dx + dz * dz)
    }

    @Synchronized
    fun buildSnapshot(): HudSnapshot {
        val now = System.currentTimeMillis()
        val dots = ArrayList<MinimapDot>()
        val allies = ArrayList<Pair<String, Float>>()
        for (i in 1 until fighters.size) {
            val f = fighters[i]
            if (!f.alive) continue
            if (f.teamId == player.teamId) {
                dots.add(MinimapDot(f.x, f.z, 1))
                allies.add(f.name to (f.hp / f.maxHp).coerceIn(0f, 1f))
            } else if (now - f.lastGunshotTime < 2200L) {
                dots.add(MinimapDot(f.x, f.z, 0))
            }
        }
        world.airdrops.forEach {
            if (!it.opened) dots.add(MinimapDot(it.x, it.z, 2))
        }

        val gy = world.terrainHeight(player.x, player.z)
        return HudSnapshot(
            phase = phase,
            aliveCount = fighters.count { it.alive },
            totalPlayers = fighters.size,
            kills = player.kills,
            headshots = headshots,
            hp = player.hp,
            maxHp = player.maxHp,
            shield = player.shield,
            maxShield = player.maxShield,
            altitude = (player.y - gy).coerceAtLeast(0f),
            planeProgress = planeProgress.coerceIn(0f, 1f),
            parachuteOpen = parachuteOpen,
            zonePhase = zonePhase,
            zoneTimerSec = zonePhaseTimer.toInt().coerceAtLeast(0),
            zoneShrinking = zoneShrinking,
            outsideZone = distXZ(player.x, player.z, zoneCenterX, zoneCenterZ) > zoneRadius,
            zoneCenterX = zoneCenterX,
            zoneCenterZ = zoneCenterZ,
            zoneRadius = zoneRadius,
            nextZoneCenterX = nextZoneCenterX,
            nextZoneCenterZ = nextZoneCenterZ,
            nextZoneRadius = nextZoneRadius,
            playerX = player.x,
            playerZ = player.z,
            playerYawDeg = Math.toDegrees(playerYawRad.toDouble()).toFloat(),
            activeSlotIndex = activeSlotIndex,
            slots = slots.toList(),
            medkits = medkits,
            shieldWalls = shieldWalls,
            upgradeChips = upgradeChips,
            isReloading = isReloading,
            reloadProgress = if (isReloading) (1f - reloadTimer / activeSlot.type.reloadSec).coerceIn(0f, 1f) else 0f,
            isHealing = isHealing,
            healProgress = if (isHealing) (1f - healTimer / 2.0f).coerceIn(0f, 1f) else 0f,
            isScoped = isScoped,
            isCrouching = isCrouching,
            isSprinting = isSprinting,
            nearbyLootLabel = nearbyLoot?.label,
            nearbyLootKind = nearbyLoot?.kind,
            hitMarkerStrength = hitMarkerStrength,
            hitMarkerHeadshot = hitMarkerHeadshot,
            damageFlash = damageFlash,
            damageAngleDeg = damageAngleDeg,
            killBannerText = killBannerText,
            killBannerSub = killBannerSub,
            killFeed = killFeed.toList(),
            minimapDots = dots,
            fps = currentFps,
            allyStatuses = allies,
            result = resultCache,
            targetLockedName = lockedTargetName,
            targetLockedHpRatio = lockedTargetHpRatio
        )
    }
}
