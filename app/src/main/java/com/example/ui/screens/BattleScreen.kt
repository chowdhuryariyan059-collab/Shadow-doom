package com.example.ui.screens

import android.content.Context
import android.opengl.GLSurfaceView
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.Backpack
import androidx.compose.material.icons.filled.DirectionsRun
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.LocalHospital
import androidx.compose.material.icons.filled.North
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Upgrade
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.game.audio.GunSoundEngine
import com.example.game.engine.BattleRoyaleEngine
import com.example.game.model.GameMode
import com.example.game.model.HudSettings
import com.example.game.model.HudSnapshot
import com.example.game.model.MatchPhase
import com.example.game.model.MatchResult
import com.example.game.model.SkinId
import com.example.game.model.WeaponType
import com.example.game.render.ShadowGlRenderer
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.MedGreen
import com.example.ui.theme.MoltenAmber
import com.example.ui.theme.MoltenGold
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.ShadowCardBorder
import com.example.ui.theme.ShadowObsidian
import com.example.ui.theme.ShadowSurface
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.ZoneBlue

@Composable
fun BattleScreen(
    mode: GameMode,
    skin: SkinId,
    starterWeapon: WeaponType,
    settings: HudSettings,
    soundEngine: GunSoundEngine,
    onMatchFinished: (MatchResult) -> Unit,
    onExitToLobby: () -> Unit,
    onPlayAgain: () -> Unit
) {
    val context = LocalContext.current
    val vibrator = remember(context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    val engine = remember(mode, skin, starterWeapon) {
        BattleRoyaleEngine(
            mode = mode,
            playerSkin = skin,
            starterWeapon = starterWeapon,
            settings = settings,
            soundEngine = soundEngine,
            onHaptic = { strong ->
                try {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                        vibrator?.vibrate(
                            VibrationEffect.createOneShot(
                                if (strong) 45L else 18L,
                                if (strong) 190 else 95
                            )
                        )
                    }
                } catch (_: Throwable) {
                }
            }
        )
    }

    var snap by remember { mutableStateOf(engine.buildSnapshot()) }
    var backpackOpen by remember { mutableStateOf(false) }
    var resultRecorded by remember { mutableStateOf(false) }

    LaunchedEffect(snap.result) {
        val res = snap.result
        if (res != null && !resultRecorded) {
            resultRecorded = true
            onMatchFinished(res)
        }
    }

    BackHandler {
        if (backpackOpen) backpackOpen = false else onExitToLobby()
    }

    val glSurfaceHolder = remember { mutableStateOf<GLSurfaceView?>(null) }
    DisposableEffect(Unit) {
        onDispose {
            glSurfaceHolder.value?.onPause()
        }
    }

    val hudScale = settings.hudScale.coerceIn(0.8f, 1.25f)

    Box(modifier = Modifier.fillMaxSize()) {
        // 3D Hardware-Accelerated OpenGL ES 2.0 Viewport
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                GLSurfaceView(ctx).apply {
                    setEGLContextClientVersion(2)
                    preserveEGLContextOnPause = true
                    setRenderer(ShadowGlRenderer(engine) { next ->
                        post { snap = next }
                    })
                    renderMode = GLSurfaceView.RENDERMODE_CONTINUOUSLY
                    glSurfaceHolder.value = this
                }
            }
        )

        // Full-screen touch drag layer for looking/aiming anywhere not covered by a button
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(engine) {
                    detectDragGestures { change, dragAmount ->
                        change.consume()
                        engine.lookBy(dragAmount.x, dragAmount.y)
                    }
                }
        )

        // Red damage & blue zone edge vignettes
        if (snap.damageFlash > 0.04f || snap.outsideZone) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                if (snap.damageFlash > 0.04f) {
                    drawRect(
                        brush = Brush.radialGradient(
                            colors = listOf(Color.Transparent, TacticalCrimson.copy(alpha = snap.damageFlash * 0.45f)),
                            radius = size.maxDimension * 0.68f
                        )
                    )
                }
                if (snap.outsideZone) {
                    drawRect(
                        color = ZoneBlue.copy(alpha = 0.28f),
                        style = Stroke(width = 24f)
                    )
                }
            }
        }

        // Crosshair, scope reticle & hitmarker during combat
        if (snap.phase == MatchPhase.COMBAT) {
            CrosshairAndHitmarker(snap = snap, activeWeapon = engine.activeSlot.type)
        }

        // --- TOP HUD BAR ---
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 10.dp, vertical = 6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                // Left: Minimap + zone timer + squad ally HP chips
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    MinimapRadar(snap = snap, sizeDp = (92f * hudScale.coerceAtMost(1.1f)).dp)
                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background((if (snap.zoneShrinking || snap.outsideZone) ZoneBlue else ShadowObsidian).copy(alpha = 0.85f))
                            .border(1.dp, ZoneBlue, RoundedCornerShape(6.dp))
                            .padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Z${snap.zonePhase} ${if (snap.zoneShrinking) "CLOSING" else "IN"} ${snap.zoneTimerSec}s",
                            style = MaterialTheme.typography.labelSmall,
                            color = FrostWhite,
                            fontSize = 10.sp
                        )
                    }
                    // Ally status bars (Duo / Squad)
                    snap.allyStatuses.take(3).forEach { (allyName, hpRatio) ->
                        Column(
                            modifier = Modifier
                                .width(92.dp)
                                .clip(RoundedCornerShape(4.dp))
                                .background(ShadowObsidian.copy(alpha = 0.72f))
                                .padding(horizontal = 5.dp, vertical = 2.dp)
                        ) {
                            Text(allyName, style = MaterialTheme.typography.labelSmall, color = MedGreen, fontSize = 8.sp, maxLines = 1)
                            Box(modifier = Modifier.fillMaxWidth().height(3.dp).background(ShadowCardBorder)) {
                                Box(modifier = Modifier.fillMaxWidth(hpRatio).height(3.dp).background(MedGreen))
                            }
                        }
                    }
                }

                // Right: Alive / Kills / FPS / Exit + Kill Feed
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        HudBadge("ALIVE", "${snap.aliveCount}", MoltenGold)
                        HudBadge("KILLS", "${snap.kills}", TacticalCrimson)
                        if (settings.showFps) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(ShadowObsidian.copy(alpha = 0.78f))
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            ) {
                                Text("${snap.fps} FPS", style = MaterialTheme.typography.labelSmall, color = MedGreen, fontSize = 9.sp)
                            }
                        }
                        IconButton(
                            onClick = onExitToLobby,
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(ShadowObsidian.copy(alpha = 0.78f))
                                .border(1.dp, ShadowCardBorder, RoundedCornerShape(8.dp))
                                .testTag("exit_battle_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ExitToApp, "Exit to lobby", tint = FrostWhite, modifier = Modifier.size(18.dp))
                        }
                    }

                    // Compact Kill Feed
                    snap.killFeed.take(3).forEach { entry ->
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(
                                    if (entry.involvesPlayer) MoltenAmber.copy(alpha = 0.85f)
                                    else ShadowObsidian.copy(alpha = 0.72f)
                                )
                                .padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${entry.killer} [${entry.weaponName}${if (entry.isHeadshot) " HS" else ""}] ${entry.victim}",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (entry.involvesPlayer) ShadowObsidian else FrostWhite,
                                fontSize = 9.sp
                            )
                        }
                    }
                }
            }
        }

        // Elimination / Landed center banner
        AnimatedVisibility(
            visible = snap.killBannerText != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 126.dp)
        ) {
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(Brush.horizontalGradient(listOf(ShadowObsidian.copy(0.2f), MoltenAmber.copy(0.92f), ShadowObsidian.copy(0.2f))))
                    .padding(horizontal = 24.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(snap.killBannerText ?: "", style = MaterialTheme.typography.titleLarge, color = FrostWhite, fontWeight = FontWeight.Bold)
                snap.killBannerSub?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = ShadowObsidian)
                }
            }
        }

        // --- PLANE & PARACHUTE DROP CONTROLS ---
        if (snap.phase == MatchPhase.PLANE) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(bottom = 42.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("SUPPLY PLANE OVER SHADOW ISLAND", style = MaterialTheme.typography.titleMedium, color = FrostWhite)
                Box(
                    modifier = Modifier
                        .width(200.dp)
                        .height(6.dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(ShadowObsidian.copy(alpha = 0.8f))
                ) {
                    Box(modifier = Modifier.fillMaxWidth(snap.planeProgress).height(6.dp).background(MoltenGold))
                }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(16.dp))
                        .background(Brush.horizontalGradient(listOf(MoltenGold, MoltenAmber)))
                        .border(2.dp, FrostWhite, RoundedCornerShape(16.dp))
                        .clickable { engine.ejectFromPlane() }
                        .padding(horizontal = 42.dp, vertical = 14.dp)
                        .testTag("eject_plane_button")
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.FlightTakeoff, null, tint = ShadowObsidian, modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("EJECT NOW", style = MaterialTheme.typography.headlineLarge, color = ShadowObsidian)
                    }
                }
            }
        }

        if (snap.phase == MatchPhase.PARACHUTE) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 18.dp, vertical = 22.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                VirtualJoystick(opacity = settings.joystickOpacity, sizeDp = (108f * hudScale).dp) { mx, my ->
                    engine.moveInputX = mx
                    engine.moveInputY = my
                }
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(ShadowObsidian.copy(alpha = 0.82f))
                            .border(1.dp, ElectricCyan, RoundedCornerShape(8.dp))
                            .padding(horizontal = 14.dp, vertical = 6.dp)
                    ) {
                        Text("ALT ${snap.altitude.toInt()}m", style = MaterialTheme.typography.titleLarge, color = ElectricCyan)
                    }
                    if (!snap.parachuteOpen) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .background(ElectricCyan)
                                .clickable { engine.toggleParachute() }
                                .padding(horizontal = 24.dp, vertical = 14.dp)
                                .testTag("open_parachute_button")
                        ) {
                            Text("PARACHUTE", style = MaterialTheme.typography.titleLarge, color = ShadowObsidian)
                        }
                    }
                }
            }
        }

        // --- FULL COMBAT HUD ---
        if (snap.phase == MatchPhase.COMBAT) {
            // Reload / Healing progress bar center-low
            if (snap.isReloading || snap.isHealing) {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(top = 128.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        if (snap.isHealing) "HEALING..." else "RELOADING...",
                        style = MaterialTheme.typography.labelLarge,
                        color = if (snap.isHealing) MedGreen else MoltenGold
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .width(120.dp)
                            .height(6.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(ShadowObsidian.copy(alpha = 0.85f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(if (snap.isHealing) snap.healProgress else snap.reloadProgress)
                                .height(6.dp)
                                .background(if (snap.isHealing) MedGreen else MoltenGold)
                        )
                    }
                }
            }

            // Bottom tactical HUD container
            Column(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Nearby loot pickup prompt chip
                snap.nearbyLootLabel?.let { lootLabel ->
                    Row(
                        modifier = Modifier
                            .align(Alignment.CenterHorizontally)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MoltenGold)
                            .border(1.5.dp, FrostWhite, RoundedCornerShape(10.dp))
                            .clickable { engine.pickupNearbyLoot() }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .testTag("pickup_loot_button"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("PICK UP $lootLabel", style = MaterialTheme.typography.labelLarge, color = ShadowObsidian)
                    }
                }

                // Controls row: Left joystick | Right combat cluster
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    // Left side: sprint + joystick + backpack/medkit
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TacticalMiniButton(
                                icon = Icons.Filled.LocalHospital,
                                badge = "${snap.medkits}",
                                tint = MedGreen,
                                active = snap.isHealing,
                                testTag = "medkit_button"
                            ) { engine.useMedkit() }
                            TacticalMiniButton(
                                icon = Icons.Filled.Security,
                                badge = "${snap.shieldWalls}",
                                tint = ElectricCyan,
                                active = false,
                                testTag = "shield_wall_button"
                            ) { engine.deployShieldWall() }
                            TacticalMiniButton(
                                icon = Icons.Filled.Backpack,
                                badge = null,
                                tint = MoltenGold,
                                active = backpackOpen,
                                testTag = "backpack_button"
                            ) { backpackOpen = true }
                        }
                        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            VirtualJoystick(
                                opacity = settings.joystickOpacity,
                                sizeDp = (106f * hudScale).dp
                            ) { mx, my ->
                                engine.moveInputX = mx
                                engine.moveInputY = my
                            }
                            TacticalMiniButton(
                                icon = Icons.Filled.DirectionsRun,
                                badge = null,
                                tint = if (snap.isSprinting) MoltenGold else FrostWhite,
                                active = snap.isSprinting,
                                testTag = "sprint_button"
                            ) { engine.toggleSprint() }
                        }
                    }

                    // Right side: Scope / Jump / Reload / Crouch + primary Fire button
                    Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            TacticalMiniButton(
                                icon = Icons.Filled.GpsFixed,
                                badge = "ADS",
                                tint = if (snap.isScoped) ElectricCyan else FrostWhite,
                                active = snap.isScoped,
                                testTag = "scope_button"
                            ) { engine.toggleScope() }
                            TacticalMiniButton(
                                icon = Icons.Filled.North,
                                badge = "JMP",
                                tint = FrostWhite,
                                active = false,
                                testTag = "jump_button"
                            ) { engine.jump() }
                        }
                        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                TacticalMiniButton(
                                    icon = Icons.Filled.Refresh,
                                    badge = null,
                                    tint = MoltenGold,
                                    active = snap.isReloading,
                                    testTag = "reload_button"
                                ) { engine.startReload() }
                                Box(
                                    modifier = Modifier
                                        .size(48.dp)
                                        .clip(CircleShape)
                                        .background(if (snap.isCrouching) ElectricCyan.copy(0.28f) else ShadowObsidian.copy(0.76f))
                                        .border(1.5.dp, if (snap.isCrouching) ElectricCyan else ShadowCardBorder, CircleShape)
                                        .clickable { engine.toggleCrouch() }
                                        .testTag("crouch_button"),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(if (snap.isCrouching) "LOW" else "CRH", style = MaterialTheme.typography.labelSmall, color = if (snap.isCrouching) ElectricCyan else FrostWhite, fontSize = 9.sp)
                                }
                            }
                            FireTriggerButton(sizeDp = (80f * hudScale).dp) { held ->
                                engine.firingHeld = held
                            }
                        }
                    }
                }

                // Armor & HP bars + compact weapon switcher slots
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // HP + Shield meter
                    Column(
                        modifier = Modifier
                            .width(128.dp)
                            .clip(RoundedCornerShape(8.dp))
                            .background(ShadowObsidian.copy(alpha = 0.80f))
                            .border(1.dp, ShadowCardBorder, RoundedCornerShape(8.dp))
                            .padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Box(modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(2.dp)).background(ShadowCardBorder)) {
                            Box(modifier = Modifier.fillMaxWidth((snap.shield / snap.maxShield).coerceIn(0f, 1f)).height(5.dp).background(ElectricCyan))
                        }
                        Box(modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(3.dp)).background(ShadowCardBorder)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth((snap.hp / snap.maxHp).coerceIn(0f, 1f))
                                    .height(8.dp)
                                    .background(if (snap.hp < 35f) TacticalCrimson else MedGreen)
                            )
                        }
                        Text(
                            "HP ${snap.hp.toInt()} • SHD ${snap.shield.toInt()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = FrostWhite,
                            fontSize = 9.sp
                        )
                    }

                    // Active weapon slots
                    Row(
                        modifier = Modifier.weight(1f),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        snap.slots.forEachIndexed { idx, slot ->
                            val active = idx == snap.activeSlotIndex
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (active) ShadowSurface.copy(0.95f) else ShadowObsidian.copy(0.76f))
                                    .border(1.5.dp, if (active) slot.type.accentColor else ShadowCardBorder, RoundedCornerShape(8.dp))
                                    .clickable { engine.selectWeaponSlot(idx) }
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                                    .testTag("weapon_slot_$idx")
                            ) {
                                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text(slot.type.displayName, style = MaterialTheme.typography.labelSmall, color = if (active) slot.type.accentColor else MutedSlate, fontSize = 9.sp)
                                    Text(slot.levelBadge, style = MaterialTheme.typography.labelSmall, color = MoltenGold, fontSize = 8.sp)
                                }
                                Text("${slot.magAmmo}/${slot.reserveAmmo}", style = MaterialTheme.typography.labelMedium, color = FrostWhite, fontSize = 11.sp)
                            }
                        }
                    }

                    // Quick upgrade chip trigger if holding chips
                    if (snap.upgradeChips > 0 && engine.activeSlot.level < 4) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFFC85AFF))
                                .border(1.5.dp, FrostWhite, RoundedCornerShape(10.dp))
                                .clickable { engine.upgradeActiveWeapon() }
                                .testTag("upgrade_weapon_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(Icons.Filled.Upgrade, "Upgrade weapon", tint = FrostWhite, modifier = Modifier.size(22.dp))
                        }
                    }
                }
            }
        }

        // Backpack Modal
        if (backpackOpen) {
            BackpackOverlay(
                snap = snap,
                onClose = { backpackOpen = false },
                onSelectSlot = { engine.selectWeaponSlot(it) },
                onUpgradeActive = { engine.upgradeActiveWeapon() },
                onUseMedkit = { engine.useMedkit() },
                onDeployShield = { engine.deployShieldWall() }
            )
        }

        // Victory Royale / Eliminated Celebration Overlay
        snap.result?.let { res ->
            MatchResultOverlay(
                result = res,
                onPlayAgain = onPlayAgain,
                onReturnLobby = onExitToLobby
            )
        }
    }
}

@Composable
private fun HudBadge(label: String, value: String, color: Color) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(ShadowObsidian.copy(alpha = 0.82f))
            .border(1.dp, color.copy(alpha = 0.65f), RoundedCornerShape(8.dp))
            .padding(horizontal = 10.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(value, style = MaterialTheme.typography.titleLarge, color = color, fontSize = 16.sp)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MutedSlate, fontSize = 8.sp)
    }
}

@Composable
private fun TacticalMiniButton(
    icon: ImageVector,
    badge: String?,
    tint: Color,
    active: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .background(if (active) tint.copy(alpha = 0.28f) else ShadowObsidian.copy(alpha = 0.76f))
            .border(1.5.dp, if (active) tint else ShadowCardBorder, CircleShape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        Icon(imageVector = icon, contentDescription = badge ?: testTag, tint = tint, modifier = Modifier.size(20.dp))
        if (badge != null) {
            Text(
                text = badge,
                style = MaterialTheme.typography.labelSmall,
                color = FrostWhite,
                fontSize = 8.sp,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 2.dp)
            )
        }
    }
}
