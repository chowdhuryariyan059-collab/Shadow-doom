package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.model.HudSnapshot
import com.example.game.model.MatchResult
import com.example.game.model.WeaponType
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
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

@Composable
fun MinimapRadar(
    snap: HudSnapshot,
    sizeDp: Dp = 96.dp
) {
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(CircleShape)
            .background(ShadowObsidian.copy(alpha = 0.80f))
            .border(1.5.dp, if (snap.outsideZone) ZoneBlue else ElectricCyan.copy(alpha = 0.7f), CircleShape)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val cx = w * 0.5f
            val cy = w * 0.5f
            val worldScale = w / 580f // spans -290..+290

            // Island silhouette circle
            drawCircle(
                color = Color(0xFF214232),
                radius = 255f * worldScale,
                center = Offset(cx, cy)
            )
            // Subtle tactical radar rings
            drawCircle(
                color = FrostWhite.copy(alpha = 0.1f),
                radius = w * 0.34f,
                center = Offset(cx, cy),
                style = Stroke(width = 1f)
            )
            drawLine(FrostWhite.copy(alpha = 0.08f), Offset(cx, 0f), Offset(cx, w))
            drawLine(FrostWhite.copy(alpha = 0.08f), Offset(0f, cy), Offset(w, cy))

            // Next safe zone white circle
            drawCircle(
                color = FrostWhite.copy(alpha = 0.78f),
                radius = (snap.nextZoneRadius * worldScale).coerceAtLeast(3f),
                center = Offset(cx + snap.nextZoneCenterX * worldScale, cy + snap.nextZoneCenterZ * worldScale),
                style = Stroke(width = 1.6f)
            )

            // Current shrinking blue zone circle
            drawCircle(
                color = ZoneBlue,
                radius = (snap.zoneRadius * worldScale).coerceAtLeast(4f),
                center = Offset(cx + snap.zoneCenterX * worldScale, cy + snap.zoneCenterZ * worldScale),
                style = Stroke(width = 2.6f)
            )

            // Entities: gunfire pings, allies, airdrops
            snap.minimapDots.forEach { dot ->
                val dx = cx + dot.x * worldScale
                val dz = cy + dot.z * worldScale
                when (dot.kind) {
                    0 -> drawCircle(TacticalCrimson, radius = 3.2f, center = Offset(dx, dz))
                    1 -> drawCircle(MedGreen, radius = 3.8f, center = Offset(dx, dz))
                    2 -> drawRect(MoltenAmber, topLeft = Offset(dx - 3.5f, dz - 3.5f), size = androidx.compose.ui.geometry.Size(7f, 7f))
                }
            }

            // Player directional chevron
            val px = cx + snap.playerX * worldScale
            val py = cy + snap.playerZ * worldScale
            rotate(degrees = -snap.playerYawDeg, pivot = Offset(px, py)) {
                val p = Path().apply {
                    moveTo(px, py - 6.5f)
                    lineTo(px + 4.8f, py + 4.5f)
                    lineTo(px, py + 1.8f)
                    lineTo(px - 4.8f, py + 4.5f)
                    close()
                }
                drawPath(p, MoltenGold)
            }
        }
    }
}

@Composable
fun VirtualJoystick(
    opacity: Float,
    sizeDp: Dp,
    onMove: (Float, Float) -> Unit
) {
    var knobX by remember { mutableStateOf(0f) }
    var knobY by remember { mutableStateOf(0f) }

    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(CircleShape)
            .background(ShadowObsidian.copy(alpha = 0.36f * opacity))
            .border(2.dp, ElectricCyan.copy(alpha = 0.55f * opacity), CircleShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val radius = size.width * 0.42f
                    val center = Offset(size.width / 2f, size.height / 2f)

                    fun update(pos: Offset) {
                        var dx = pos.x - center.x
                        var dy = pos.y - center.y
                        val dist = sqrt(dx * dx + dy * dy)
                        if (dist > radius && dist > 0.001f) {
                            dx = dx / dist * radius
                            dy = dy / dist * radius
                        }
                        knobX = dx
                        knobY = dy
                        onMove((dx / radius).coerceIn(-1f, 1f), (-dy / radius).coerceIn(-1f, 1f))
                    }

                    update(down.position)
                    while (true) {
                        val event = awaitPointerEvent()
                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                        if (!change.pressed) break
                        update(change.position)
                        change.consume()
                    }
                    knobX = 0f
                    knobY = 0f
                    onMove(0f, 0f)
                }
            }
            .testTag("virtual_joystick"),
        contentAlignment = Alignment.Center
    ) {
        // Cardinal ticks
        Box(
            modifier = Modifier
                .offset { IntOffset(knobX.roundToInt(), knobY.roundToInt()) }
                .size(sizeDp * 0.42f)
                .clip(CircleShape)
                .background(Brush.radialGradient(listOf(ElectricCyan.copy(alpha = 0.85f * opacity), ShadowSurface.copy(alpha = 0.9f * opacity))))
                .border(1.5.dp, FrostWhite.copy(alpha = 0.7f * opacity), CircleShape)
        )
    }
}

@Composable
fun FireTriggerButton(
    sizeDp: Dp,
    onFiringChanged: (Boolean) -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .size(sizeDp)
            .clip(CircleShape)
            .background(
                Brush.radialGradient(
                    if (pressed) listOf(MoltenGold, TacticalCrimson)
                    else listOf(MoltenAmber.copy(alpha = 0.9f), MoltenGold.copy(alpha = 0.72f))
                )
            )
            .border(if (pressed) 3.dp else 2.dp, FrostWhite.copy(alpha = 0.88f), CircleShape)
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    onFiringChanged(true)
                    waitForUpOrCancellation()
                    pressed = false
                    onFiringChanged(false)
                }
            }
            .testTag("fire_button"),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(sizeDp * 0.52f)) {
            val c = Offset(size.width / 2f, size.height / 2f)
            val r = size.width * 0.34f
            drawCircle(ShadowObsidian, radius = r, center = c, style = Stroke(width = 4.2f))
            drawCircle(ShadowObsidian, radius = 4.5f, center = c)
            drawLine(ShadowObsidian, Offset(c.x, 0f), Offset(c.x, size.height * 0.24f), strokeWidth = 4f, cap = StrokeCap.Round)
            drawLine(ShadowObsidian, Offset(c.x, size.height * 0.76f), Offset(c.x, size.height), strokeWidth = 4f, cap = StrokeCap.Round)
            drawLine(ShadowObsidian, Offset(0f, c.y), Offset(size.width * 0.24f, c.y), strokeWidth = 4f, cap = StrokeCap.Round)
            drawLine(ShadowObsidian, Offset(size.width * 0.76f, c.y), Offset(size.width, c.y), strokeWidth = 4f, cap = StrokeCap.Round)
        }
    }
}

@Composable
fun CrosshairAndHitmarker(
    snap: HudSnapshot,
    activeWeapon: WeaponType
) {
    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        // Sniper / ADS Scope full reticle mask
        if (snap.isScoped) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val scopeR = minOf(size.width, size.height) * 0.34f
                // Black corners outside scope circle
                drawCircle(
                    color = Color.Black.copy(alpha = if (activeWeapon == WeaponType.AWM) 0.90f else 0.45f),
                    radius = maxOf(size.width, size.height),
                    center = Offset(cx, cy),
                    style = Stroke(width = (maxOf(size.width, size.height) - scopeR) * 2f)
                )
                drawCircle(ElectricCyan.copy(alpha = 0.85f), radius = scopeR, center = Offset(cx, cy), style = Stroke(width = 3f))
                drawLine(ElectricCyan, Offset(cx - scopeR, cy), Offset(cx + scopeR, cy), strokeWidth = 1.6f)
                drawLine(ElectricCyan, Offset(cx, cy - scopeR), Offset(cx, cy + scopeR), strokeWidth = 1.6f)
                drawCircle(TacticalCrimson, radius = 3.5f, center = Offset(cx, cy))
                // Mildot tick marks
                for (i in -3..3) {
                    if (i == 0) continue
                    val off = i * (scopeR * 0.20f)
                    drawLine(ElectricCyan.copy(alpha = 0.8f), Offset(cx + off, cy - 6f), Offset(cx + off, cy + 6f), strokeWidth = 1.8f)
                    drawLine(ElectricCyan.copy(alpha = 0.8f), Offset(cx - 6f, cy + off), Offset(cx + 6f, cy + off), strokeWidth = 1.8f)
                }
            }
        } else {
            // Dynamic hipfire crosshair
            Canvas(modifier = Modifier.size(44.dp)) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val gap = if (snap.targetLockedName != null) 7f else 11f
                val len = 10f
                val col = if (snap.targetLockedName != null) TacticalCrimson else FrostWhite.copy(alpha = 0.92f)
                drawLine(col, Offset(cx - gap - len, cy), Offset(cx - gap, cy), strokeWidth = 2.6f, cap = StrokeCap.Round)
                drawLine(col, Offset(cx + gap, cy), Offset(cx + gap + len, cy), strokeWidth = 2.6f, cap = StrokeCap.Round)
                drawLine(col, Offset(cx, cy - gap - len), Offset(cx, cy - gap), strokeWidth = 2.6f, cap = StrokeCap.Round)
                drawLine(col, Offset(cx, cy + gap), Offset(cx, cy + gap + len), strokeWidth = 2.6f, cap = StrokeCap.Round)
                drawCircle(col, radius = 2.4f, center = Offset(cx, cy))
            }
        }

        // Hitmarker X flash
        if (snap.hitMarkerStrength > 0.05f) {
            Canvas(modifier = Modifier.size(46.dp)) {
                val cx = size.width / 2f
                val cy = size.height / 2f
                val c = (if (snap.hitMarkerHeadshot) TacticalCrimson else MoltenGold).copy(alpha = snap.hitMarkerStrength)
                val inner = 7f
                val outer = if (snap.hitMarkerHeadshot) 22f else 17f
                val sw = if (snap.hitMarkerHeadshot) 4.4f else 3.2f
                drawLine(c, Offset(cx - outer, cy - outer), Offset(cx - inner, cy - inner), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(c, Offset(cx + outer, cy - outer), Offset(cx + inner, cy - inner), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(c, Offset(cx - outer, cy + outer), Offset(cx - inner, cy + inner), strokeWidth = sw, cap = StrokeCap.Round)
                drawLine(c, Offset(cx + outer, cy + outer), Offset(cx + inner, cy + inner), strokeWidth = sw, cap = StrokeCap.Round)
            }
        }

        // Target enemy lock health bar directly below crosshair
        snap.targetLockedName?.let { name ->
            Column(
                modifier = Modifier.offset(y = 42.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = name,
                    style = MaterialTheme.typography.labelSmall,
                    color = TacticalCrimson,
                    fontSize = 10.sp
                )
                Box(
                    modifier = Modifier
                        .width(72.dp)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(ShadowObsidian.copy(alpha = 0.85f))
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(snap.targetLockedHpRatio)
                            .height(4.dp)
                            .background(TacticalCrimson)
                    )
                }
            }
        }
    }
}

@Composable
fun BackpackOverlay(
    snap: HudSnapshot,
    onClose: () -> Unit,
    onSelectSlot: (Int) -> Unit,
    onUpgradeActive: () -> Unit,
    onUseMedkit: () -> Unit,
    onDeployShield: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ShadowObsidian.copy(alpha = 0.72f))
            .clickable(onClick = onClose),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth(0.9f)
                .clip(RoundedCornerShape(18.dp))
                .background(ShadowSurface)
                .border(1.5.dp, ElectricCyan.copy(alpha = 0.65f), RoundedCornerShape(18.dp))
                .clickable(enabled = false) {}
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text("TACTICAL BACKPACK", style = MaterialTheme.typography.headlineLarge, color = FrostWhite)
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, contentDescription = "Close backpack", tint = FrostWhite)
                }
            }
            Text("WEAPONS", style = MaterialTheme.typography.labelSmall, color = MoltenGold)
            snap.slots.forEachIndexed { idx, slot ->
                val active = idx == snap.activeSlotIndex
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) MoltenGold.copy(alpha = 0.16f) else ShadowObsidian)
                        .border(1.dp, if (active) MoltenGold else ShadowCardBorder, RoundedCornerShape(10.dp))
                        .clickable { onSelectSlot(idx); onClose() }
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        WeaponSilhouette(slot.type, slot.type.accentColor, Modifier.width(56.dp).height(22.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("${slot.type.displayName}  [${slot.levelBadge}]", style = MaterialTheme.typography.titleMedium, color = FrostWhite)
                            Text("Ammo ${slot.magAmmo} / ${slot.reserveAmmo}", style = MaterialTheme.typography.bodyMedium, color = MutedSlate)
                        }
                    }
                    if (active && snap.upgradeChips > 0 && slot.level < 4) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xFFC85AFF))
                                .clickable { onUpgradeActive() }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                        ) {
                            Text("UPGRADE", style = MaterialTheme.typography.labelSmall, color = FrostWhite)
                        }
                    }
                }
            }
            Text("CONSUMABLES", style = MaterialTheme.typography.labelSmall, color = ElectricCyan)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BagActionChip("MEDKIT x${snap.medkits}", MedGreen, Modifier.weight(1f)) { onUseMedkit(); onClose() }
                BagActionChip("SHIELD x${snap.shieldWalls}", ElectricCyan, Modifier.weight(1f)) { onDeployShield(); onClose() }
                BagActionChip("CHIPS x${snap.upgradeChips}", Color(0xFFC85AFF), Modifier.weight(1f)) { onUpgradeActive() }
            }
        }
    }
}

@Composable
private fun BagActionChip(text: String, color: Color, modifier: Modifier, onClick: () -> Unit) {
    Box(
        modifier = modifier
            .height(48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(color.copy(alpha = 0.16f))
            .border(1.dp, color, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Text(text, style = MaterialTheme.typography.labelSmall, color = color)
    }
}

@Composable
fun MatchResultOverlay(
    result: MatchResult,
    onPlayAgain: () -> Unit,
    onReturnLobby: () -> Unit
) {
    val inf = rememberInfiniteTransition(label = "victory_fx")
    val animPhase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "confetti"
    )
    val confetti = remember {
        val rng = Random(303)
        List(36) {
            Triple(rng.nextFloat(), rng.nextFloat(), rng.nextInt(3))
        }
    }
    val primaryColor = if (result.victory) MoltenGold else TacticalCrimson

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ShadowObsidian.copy(alpha = 0.86f))
    ) {
        // Confetti burst animation for Victory Royale
        if (result.victory) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                confetti.forEachIndexed { idx, (bx, by, cIdx) ->
                    val y = ((by + animPhase * (0.65f + (idx % 3) * 0.25f)) % 1f) * size.height
                    val x = bx * size.width + sin(animPhase * 6.28f + idx) * 20f
                    val col = when (cIdx) {
                        0 -> MoltenGold
                        1 -> ElectricCyan
                        else -> FrostWhite
                    }
                    drawCircle(col.copy(alpha = 0.78f), radius = 4f + (idx % 4) * 1.5f, center = Offset(x, y))
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(86.dp)
                    .clip(CircleShape)
                    .background(primaryColor.copy(alpha = 0.18f))
                    .border(2.5.dp, primaryColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (result.victory) Icons.Filled.EmojiEvents else Icons.Filled.Star,
                    contentDescription = null,
                    tint = primaryColor,
                    modifier = Modifier.size(48.dp)
                )
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = if (result.victory) "VICTORY ROYALE" else "ELIMINATED",
                style = MaterialTheme.typography.displayLarge,
                color = primaryColor,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "RANK #${result.placement} / ${result.totalPlayers}",
                style = MaterialTheme.typography.titleLarge,
                color = FrostWhite
            )
            Spacer(modifier = Modifier.height(18.dp))

            // Stats card
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(ShadowSurface)
                    .border(1.5.dp, primaryColor.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                    ResultMetric("KILLS", "${result.kills}", MoltenGold)
                    ResultMetric("HEADSHOTS", "${result.headshots}", TacticalCrimson)
                    ResultMetric("DAMAGE", "${result.damageDealt}", ElectricCyan)
                }
                Row(horizontalArrangement = Arrangement.SpaceEvenly, modifier = Modifier.fillMaxWidth()) {
                    val mm = result.survivalSeconds / 60
                    val ss = result.survivalSeconds % 60
                    ResultMetric("SURVIVED", "%02d:%02d".format(mm, ss), FrostWhite)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.MonetizationOn, null, tint = MoltenGold, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("+${result.coinsEarned}", style = MaterialTheme.typography.titleLarge, color = MoltenGold)
                    }
                    ResultMetric("XP", "+${result.xpEarned}", MedGreen)
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.horizontalGradient(listOf(MoltenGold, MoltenAmber)))
                    .clickable(onClick = onPlayAgain)
                    .testTag("play_again_button"),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Replay, null, tint = ShadowObsidian, modifier = Modifier.size(22.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("PLAY AGAIN", style = MaterialTheme.typography.headlineLarge, color = ShadowObsidian)
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(ShadowSurface)
                    .border(1.5.dp, ShadowCardBorder, RoundedCornerShape(14.dp))
                    .clickable(onClick = onReturnLobby)
                    .testTag("return_lobby_button"),
                contentAlignment = Alignment.Center
            ) {
                Text("RETURN TO LOBBY", style = MaterialTheme.typography.titleMedium, color = FrostWhite)
            }
        }
    }
}

@Composable
private fun ResultMetric(label: String, value: String, color: Color) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(value, style = MaterialTheme.typography.headlineLarge, color = color)
        Text(label, style = MaterialTheme.typography.labelSmall, color = MutedSlate, fontSize = 10.sp)
    }
}
