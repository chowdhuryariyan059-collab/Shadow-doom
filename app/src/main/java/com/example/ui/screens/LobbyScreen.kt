package com.example.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.FlightTakeoff
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.model.AppScreen
import com.example.game.model.CareerStats
import com.example.game.model.GameMode
import com.example.game.model.SkinId
import com.example.game.model.WeaponType
import com.example.ui.theme.ElectricCyan
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.MoltenAmber
import com.example.ui.theme.MoltenGold
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.ShadowCardBorder
import com.example.ui.theme.ShadowObsidian
import com.example.ui.theme.ShadowSurface

@Composable
fun LobbyScreen(
    selectedSkin: SkinId,
    selectedMode: GameMode,
    starterWeapon: WeaponType,
    stats: CareerStats,
    sfxEnabled: Boolean,
    onSelectMode: (GameMode) -> Unit,
    onToggleSfx: () -> Unit,
    onNavigate: (AppScreen) -> Unit,
    onDropIn: () -> Unit
) {
    val inf = rememberInfiniteTransition(label = "hero_float")
    val floatY by inf.animateFloat(
        initialValue = -5f,
        targetValue = 5f,
        animationSpec = infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "float_y"
    )

    Box(modifier = Modifier.fillMaxSize()) {
        LobbyBackdrop(accent = selectedSkin.accentColor)

        Column(modifier = Modifier.fillMaxSize()) {
            LobbyTopBar(stats = stats, sfxEnabled = sfxEnabled, onToggleSfx = onToggleSfx)

            // Title badge
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(selectedSkin.accentColor.copy(alpha = 0.16f))
                        .border(1.dp, selectedSkin.accentColor.copy(alpha = 0.55f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 10.dp, vertical = 3.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "50-PLAYER 3D BATTLE ROYALE",
                        style = MaterialTheme.typography.labelSmall,
                        color = selectedSkin.accentColor,
                        letterSpacing = 1.6.sp
                    )
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "SHADOW ARHAN MAX",
                    style = MaterialTheme.typography.displayMedium,
                    color = FrostWhite,
                    textAlign = TextAlign.Center
                )
            }

            // Center hero operator card with breathing motion
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp)
                        .offset(y = floatY.dp)
                        .shadow(24.dp, RoundedCornerShape(20.dp), ambientColor = selectedSkin.accentColor, spotColor = selectedSkin.accentColor)
                        .clip(RoundedCornerShape(20.dp))
                        .border(
                            width = 2.dp,
                            brush = Brush.verticalGradient(listOf(selectedSkin.accentColor, ShadowCardBorder, selectedSkin.accentColor.copy(alpha = 0.6f))),
                            shape = RoundedCornerShape(20.dp)
                        )
                        .clickable { onNavigate(AppScreen.OUTFITS) }
                        .testTag("hero_skin_card")
                ) {
                    Image(
                        painter = painterResource(id = selectedSkin.portraitRes),
                        contentDescription = selectedSkin.displayName,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                    // Bottom info overlay
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(
                                Brush.verticalGradient(listOf(Color.Transparent, ShadowObsidian.copy(alpha = 0.94f)))
                            )
                            .padding(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Bottom
                        ) {
                            Column {
                                Text(
                                    text = selectedSkin.rarity,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = selectedSkin.accentColor,
                                    letterSpacing = 1.4.sp
                                )
                                Text(
                                    text = selectedSkin.displayName.uppercase(),
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = FrostWhite
                                )
                                Text(
                                    text = selectedSkin.perkTitle,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MutedSlate
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "LOADOUT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MutedSlate
                                )
                                WeaponSilhouette(
                                    weapon = starterWeapon,
                                    tint = starterWeapon.accentColor,
                                    modifier = Modifier
                                        .width(64.dp)
                                        .height(24.dp)
                                )
                                Text(
                                    text = starterWeapon.displayName,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = starterWeapon.accentColor
                                )
                            }
                        }
                    }
                }
            }

            // Career mini strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                StatChip("MATCHES", "${stats.matchesPlayed}", FrostWhite, Modifier.weight(1f))
                StatChip("VICTORIES", "${stats.wins}", MoltenGold, Modifier.weight(1f))
                StatChip("ELIMS", "${stats.totalKills}", ElectricCyan, Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Mode selector row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                GameMode.entries.forEach { mode ->
                    val selected = mode == selectedMode
                    val icon = when (mode) {
                        GameMode.SOLO -> Icons.Filled.Person
                        GameMode.DUO -> Icons.Filled.Shield
                        GameMode.SQUAD -> Icons.Filled.Groups
                        GameMode.OFFLINE -> Icons.Filled.WifiOff
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (selected) ElectricCyan.copy(alpha = 0.2f) else ShadowSurface.copy(alpha = 0.85f))
                            .border(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) ElectricCyan else ShadowCardBorder,
                                shape = RoundedCornerShape(10.dp)
                            )
                            .clickable { onSelectMode(mode) }
                            .padding(vertical = 10.dp)
                            .testTag("mode_${mode.name.lowercase()}"),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (selected) ElectricCyan else MutedSlate,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text(
                            text = mode.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = if (selected) FrostWhite else MutedSlate,
                            fontSize = 10.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Primary DROP IN CTA button
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(58.dp)
                    .shadow(18.dp, RoundedCornerShape(14.dp), ambientColor = MoltenGold, spotColor = MoltenAmber)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Brush.horizontalGradient(listOf(MoltenGold, MoltenAmber, MoltenGold)))
                    .border(2.dp, FrostWhite.copy(alpha = 0.4f), RoundedCornerShape(14.dp))
                    .clickable(onClick = onDropIn)
                    .testTag("drop_in_button"),
                contentAlignment = Alignment.Center
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Filled.FlightTakeoff,
                        contentDescription = null,
                        tint = ShadowObsidian,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "DROP IN • ${selectedMode.label}",
                            style = MaterialTheme.typography.headlineLarge,
                            color = ShadowObsidian,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = selectedMode.subtitle.uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = ShadowObsidian.copy(alpha = 0.78f),
                            fontSize = 9.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            LobbyBottomNav(current = AppScreen.LOBBY, onSelect = onNavigate)
        }
    }
}

@Composable
private fun StatChip(label: String, value: String, valueColor: Color, modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(ShadowSurface.copy(alpha = 0.8f))
            .border(1.dp, ShadowCardBorder, RoundedCornerShape(10.dp))
            .padding(vertical = 7.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(text = value, style = MaterialTheme.typography.titleLarge, color = valueColor)
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MutedSlate, fontSize = 9.sp)
    }
}
