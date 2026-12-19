package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.model.AppScreen
import com.example.game.model.CareerStats
import com.example.game.model.WeaponType
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.MedGreen
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.ShadowCardBorder
import com.example.ui.theme.ShadowObsidian
import com.example.ui.theme.ShadowSurface

@Composable
fun ArmoryScreen(
    starterWeapon: WeaponType,
    stats: CareerStats,
    sfxEnabled: Boolean,
    onToggleSfx: () -> Unit,
    onSelectStarter: (WeaponType) -> Unit,
    onPreviewShot: (WeaponType) -> Unit,
    onNavigate: (AppScreen) -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        LobbyBackdrop(accent = starterWeapon.accentColor)

        Column(modifier = Modifier.fillMaxSize()) {
            LobbyTopBar(stats = stats, sfxEnabled = sfxEnabled, onToggleSfx = onToggleSfx)

            Column(modifier = Modifier.padding(horizontal = 18.dp)) {
                Text(
                    text = "TACTICAL ARMORY",
                    style = MaterialTheme.typography.headlineLarge,
                    color = FrostWhite
                )
                Text(
                    text = "Choose your primary drop weapon and tap speaker to test gunshot SFX.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSlate
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(WeaponType.entries) { weapon ->
                    val selected = weapon == starterWeapon
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(ShadowSurface.copy(alpha = 0.88f))
                            .border(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) weapon.accentColor else ShadowCardBorder,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { onSelectStarter(weapon) }
                            .padding(14.dp)
                            .testTag("weapon_card_${weapon.id}")
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = weapon.category,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = weapon.accentColor
                                )
                                Text(
                                    text = weapon.displayName,
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = FrostWhite
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { onPreviewShot(weapon) },
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(weapon.accentColor.copy(alpha = 0.16f))
                                        .testTag("test_sfx_${weapon.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = "Test ${weapon.displayName} gunshot sound",
                                        tint = weapon.accentColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                if (selected) {
                                    Row(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(MedGreen.copy(alpha = 0.18f))
                                            .border(1.dp, MedGreen, RoundedCornerShape(8.dp))
                                            .padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(Icons.Filled.CheckCircle, null, tint = MedGreen, modifier = Modifier.size(14.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("PRIMARY", style = MaterialTheme.typography.labelSmall, color = MedGreen)
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(ShadowCardBorder.copy(alpha = 0.6f))
                                            .padding(horizontal = 10.dp, vertical = 5.dp)
                                    ) {
                                        Text("EQUIP", style = MaterialTheme.typography.labelSmall, color = FrostWhite)
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                        WeaponSilhouette(
                            weapon = weapon,
                            tint = weapon.accentColor,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatBar("DMG", weapon.statDamage, weapon.accentColor, Modifier.weight(1f))
                            StatBar("RATE", weapon.statRate, weapon.accentColor, Modifier.weight(1f))
                        }
                        Spacer(modifier = Modifier.height(5.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatBar("RANGE", weapon.statRange, weapon.accentColor, Modifier.weight(1f))
                            StatBar("MOBILITY", weapon.statMobility, weapon.accentColor, Modifier.weight(1f))
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "DMG ${weapon.damage}${if (weapon.pellets > 1) "x${weapon.pellets}" else ""}  •  MAG ${weapon.magSize}  •  HEADSHOT ${weapon.headshotMult}x",
                            style = MaterialTheme.typography.labelSmall,
                            color = MutedSlate,
                            fontSize = 10.sp
                        )
                    }
                }
                item { Spacer(modifier = Modifier.height(8.dp)) }
            }

            LobbyBottomNav(current = AppScreen.ARMORY, onSelect = onNavigate)
        }
    }
}

@Composable
private fun StatBar(label: String, value: Float, color: Color, modifier: Modifier = Modifier) {
    Column(modifier = modifier) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MutedSlate, fontSize = 9.sp)
            Text("${(value * 100).toInt()}", style = MaterialTheme.typography.labelSmall, color = FrostWhite, fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(2.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp))
                .background(ShadowObsidian)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(value.coerceIn(0.05f, 1f))
                    .height(6.dp)
                    .clip(RoundedCornerShape(3.dp))
                    .background(color)
            )
        }
    }
}
