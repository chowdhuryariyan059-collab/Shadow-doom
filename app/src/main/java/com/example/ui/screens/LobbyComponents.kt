package com.example.ui.screens

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.game.model.AppScreen
import com.example.game.model.CareerStats
import com.example.game.model.WeaponType
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.MoltenAmber
import com.example.ui.theme.MoltenGold
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.ShadowCardBorder
import com.example.ui.theme.ShadowObsidian
import com.example.ui.theme.ShadowSurface
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun LobbyBackdrop(accent: Color = MoltenGold) {
    val inf = rememberInfiniteTransition(label = "embers")
    val phase by inf.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(9000, easing = LinearEasing), RepeatMode.Restart),
        label = "ember_phase"
    )
    val embers = remember {
        val rng = Random(77)
        List(26) {
            Triple(rng.nextFloat(), rng.nextFloat(), 1.5f + rng.nextFloat() * 3.0f)
        }
    }
    Box(modifier = Modifier.fillMaxSize()) {
        Image(
            painter = painterResource(id = R.drawable.img_lobby_bg_1797685522294),
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        // Atmospheric dark vignette for razor-sharp UI contrast
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to ShadowObsidian.copy(alpha = 0.72f),
                        0.32f to ShadowObsidian.copy(alpha = 0.28f),
                        0.68f to ShadowObsidian.copy(alpha = 0.56f),
                        1f to ShadowObsidian.copy(alpha = 0.94f)
                    )
                )
        )
        // Ambient rising ember sparks
        Canvas(modifier = Modifier.fillMaxSize()) {
            embers.forEachIndexed { idx, (bx, by, rad) ->
                val y = ((by - phase * (0.4f + (idx % 3) * 0.25f)) % 1f + 1f) % 1f
                val drift = sin((phase * 6.28f + idx) * 1.4f) * 14f
                val px = bx * size.width + drift
                val py = y * size.height
                val alpha = (sin(y * 3.14f)).coerceIn(0f, 1f) * 0.65f
                drawCircle(
                    color = if (idx % 4 == 0) ElectricCyan.copy(alpha = alpha * 0.75f) else accent.copy(alpha = alpha),
                    radius = rad * density * 0.7f,
                    center = Offset(px, py)
                )
            }
        }
    }
}

@Composable
fun LobbyTopBar(
    stats: CareerStats,
    sfxEnabled: Boolean,
    onToggleSfx: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.statusBars)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        // Player rank pill
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(ShadowSurface.copy(alpha = 0.85f))
                .border(1.dp, ShadowCardBorder, RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(MoltenGold, MoltenAmber))),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "L${stats.level}",
                    style = MaterialTheme.typography.labelSmall,
                    color = ShadowObsidian,
                    fontSize = 11.sp
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column {
                Text(
                    text = "SHADOW ARHAN",
                    style = MaterialTheme.typography.labelLarge,
                    color = FrostWhite,
                    fontSize = 13.sp
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .width(64.dp)
                            .height(4.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(ShadowCardBorder)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth((stats.xp / 1000f).coerceIn(0.08f, 1f))
                                .height(4.dp)
                                .background(ElectricCyan)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.Filled.EmojiEvents,
                        contentDescription = null,
                        tint = MoltenGold,
                        modifier = Modifier.size(11.dp)
                    )
                    Spacer(modifier = Modifier.width(2.dp))
                    Text(
                        text = "${stats.wins}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MoltenGold
                    )
                }
            }
        }

        // Right cluster: coins + SFX button
        Row(verticalAlignment = Alignment.CenterVertically) {
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(ShadowSurface.copy(alpha = 0.85f))
                    .border(1.dp, MoltenGold.copy(alpha = 0.45f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.MonetizationOn,
                    contentDescription = "Coins",
                    tint = MoltenGold,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(5.dp))
                Text(
                    text = "${stats.coins}",
                    style = MaterialTheme.typography.labelLarge,
                    color = FrostWhite
                )
            }
            Spacer(modifier = Modifier.width(6.dp))
            IconButton(
                onClick = onToggleSfx,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .background(ShadowSurface.copy(alpha = 0.85f))
                    .border(1.dp, ShadowCardBorder, RoundedCornerShape(10.dp))
                    .testTag("sfx_toggle_button")
            ) {
                Icon(
                    imageVector = if (sfxEnabled) Icons.AutoMirrored.Filled.VolumeUp else Icons.AutoMirrored.Filled.VolumeOff,
                    contentDescription = if (sfxEnabled) "Mute sound" else "Enable sound",
                    tint = if (sfxEnabled) ElectricCyan else MutedSlate,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
fun LobbyBottomNav(
    current: AppScreen,
    onSelect: (AppScreen) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(ShadowObsidian.copy(alpha = 0.94f))
            .border(width = 1.dp, color = ShadowCardBorder.copy(alpha = 0.7f))
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        NavPill("LOBBY", AppScreen.LOBBY, current == AppScreen.LOBBY, Icons.Filled.Home, Icons.Outlined.Home) { onSelect(AppScreen.LOBBY) }
        NavPill("OUTFITS", AppScreen.OUTFITS, current == AppScreen.OUTFITS, Icons.Filled.Person, Icons.Outlined.Person) { onSelect(AppScreen.OUTFITS) }
        NavPill("ARMORY", AppScreen.ARMORY, current == AppScreen.ARMORY, Icons.Filled.Security, Icons.Outlined.Security) { onSelect(AppScreen.ARMORY) }
        NavPill("HUD", AppScreen.HUD_SETTINGS, current == AppScreen.HUD_SETTINGS, Icons.Filled.Tune, Icons.Outlined.Tune) { onSelect(AppScreen.HUD_SETTINGS) }
    }
}

@Composable
private fun NavPill(
    label: String,
    screen: AppScreen,
    selected: Boolean,
    filledIcon: ImageVector,
    outlinedIcon: ImageVector,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) MoltenGold.copy(alpha = 0.16f) else Color.Transparent)
            .border(1.dp, if (selected) MoltenGold.copy(alpha = 0.65f) else Color.Transparent, RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
            .testTag("nav_${screen.name.lowercase()}"),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = if (selected) filledIcon else outlinedIcon,
            contentDescription = label,
            tint = if (selected) MoltenGold else MutedSlate,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) MoltenGold else MutedSlate,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal
        )
    }
}

/**
 * Crisp vector-drawn iconic weapon silhouette for Armory cards and active HUD weapon slots.
 */
@Composable
fun WeaponSilhouette(
    weapon: WeaponType,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val stroke = Stroke(width = (h * 0.09f).coerceAtLeast(2.2f), cap = StrokeCap.Round)
        val path = Path()
        when (weapon) {
            WeaponType.AK47 -> {
                // Stock, receiver, curved banana mag, long barrel + gas tube
                path.moveTo(w * 0.06f, h * 0.56f)
                path.lineTo(w * 0.24f, h * 0.48f)
                path.lineTo(w * 0.62f, h * 0.46f)
                path.lineTo(w * 0.94f, h * 0.46f)
                drawPath(path, tint, style = stroke)
                drawLine(tint, Offset(w * 0.44f, h * 0.50f), Offset(w * 0.50f, h * 0.80f), strokeWidth = h * 0.10f, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.30f, h * 0.50f), Offset(w * 0.26f, h * 0.72f), strokeWidth = h * 0.08f, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.56f, h * 0.38f), Offset(w * 0.80f, h * 0.38f), strokeWidth = h * 0.06f, cap = StrokeCap.Round)
            }
            WeaponType.M4A1 -> {
                path.moveTo(w * 0.08f, h * 0.50f)
                path.lineTo(w * 0.92f, h * 0.46f)
                drawPath(path, tint, style = stroke)
                drawLine(tint, Offset(w * 0.46f, h * 0.50f), Offset(w * 0.48f, h * 0.78f), strokeWidth = h * 0.09f, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.34f, h * 0.50f), Offset(w * 0.31f, h * 0.72f), strokeWidth = h * 0.08f, cap = StrokeCap.Round)
                drawRect(tint, topLeft = Offset(w * 0.38f, h * 0.30f), size = androidx.compose.ui.geometry.Size(w * 0.16f, h * 0.10f))
            }
            WeaponType.AWM -> {
                drawLine(tint, Offset(w * 0.04f, h * 0.54f), Offset(w * 0.96f, h * 0.46f), strokeWidth = h * 0.08f, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.32f, h * 0.34f), Offset(w * 0.58f, h * 0.34f), strokeWidth = h * 0.12f, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.42f, h * 0.52f), Offset(w * 0.42f, h * 0.72f), strokeWidth = h * 0.08f, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.74f, h * 0.50f), Offset(w * 0.80f, h * 0.74f), strokeWidth = h * 0.06f, cap = StrokeCap.Round)
            }
            WeaponType.MP40 -> {
                drawLine(tint, Offset(w * 0.16f, h * 0.46f), Offset(w * 0.84f, h * 0.46f), strokeWidth = h * 0.11f, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.52f, h * 0.50f), Offset(w * 0.52f, h * 0.84f), strokeWidth = h * 0.09f, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.32f, h * 0.50f), Offset(w * 0.28f, h * 0.74f), strokeWidth = h * 0.08f, cap = StrokeCap.Round)
            }
            WeaponType.M1887 -> {
                drawLine(tint, Offset(w * 0.06f, h * 0.58f), Offset(w * 0.30f, h * 0.46f), strokeWidth = h * 0.12f, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.30f, h * 0.44f), Offset(w * 0.90f, h * 0.44f), strokeWidth = h * 0.10f, cap = StrokeCap.Round)
                drawLine(tint, Offset(w * 0.34f, h * 0.54f), Offset(w * 0.74f, h * 0.54f), strokeWidth = h * 0.07f, cap = StrokeCap.Round)
            }
        }
    }
}
