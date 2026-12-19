package com.example.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.model.AppScreen
import com.example.game.model.CareerStats
import com.example.game.model.SkinId
import com.example.ui.theme.FrostWhite
import com.example.ui.theme.MedGreen
import com.example.ui.theme.MutedSlate
import com.example.ui.theme.ShadowCardBorder
import com.example.ui.theme.ShadowObsidian
import com.example.ui.theme.ShadowSurface

@Composable
fun OutfitsScreen(
    equippedSkin: SkinId,
    stats: CareerStats,
    sfxEnabled: Boolean,
    onToggleSfx: () -> Unit,
    onEquipSkin: (SkinId) -> Unit,
    onNavigate: (AppScreen) -> Unit
) {
    var previewSkin by remember(equippedSkin) { mutableStateOf(equippedSkin) }

    Box(modifier = Modifier.fillMaxSize()) {
        LobbyBackdrop(accent = previewSkin.accentColor)

        Column(modifier = Modifier.fillMaxSize()) {
            LobbyTopBar(stats = stats, sfxEnabled = sfxEnabled, onToggleSfx = onToggleSfx)

            Column(modifier = Modifier.padding(horizontal = 18.dp)) {
                Text(
                    text = "LEGENDARY OUTFITS",
                    style = MaterialTheme.typography.headlineLarge,
                    color = FrostWhite
                )
                Text(
                    text = "Equip tactical armor reflected in 3D combat & weapon trim.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MutedSlate
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Full preview card
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .clip(RoundedCornerShape(20.dp))
                    .border(2.dp, previewSkin.accentColor, RoundedCornerShape(20.dp))
            ) {
                Image(
                    painter = painterResource(id = previewSkin.portraitRes),
                    contentDescription = previewSkin.displayName,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(12.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(previewSkin.accentColor)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = previewSkin.rarity,
                        style = MaterialTheme.typography.labelSmall,
                        color = ShadowObsidian
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .background(Brush.verticalGradient(listOf(Color.Transparent, ShadowObsidian.copy(alpha = 0.95f))))
                        .padding(16.dp)
                ) {
                    Column {
                        Text(
                            text = previewSkin.displayName.uppercase(),
                            style = MaterialTheme.typography.displayMedium,
                            color = FrostWhite
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = previewSkin.accentColor,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${previewSkin.perkTitle}: ${previewSkin.perkDesc}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = FrostWhite
                            )
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        val isEquipped = previewSkin == equippedSkin
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (isEquipped) MedGreen.copy(alpha = 0.22f) else previewSkin.accentColor)
                                .border(1.5.dp, if (isEquipped) MedGreen else FrostWhite.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                .clickable { onEquipSkin(previewSkin) }
                                .testTag("equip_skin_button"),
                            contentAlignment = Alignment.Center
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (isEquipped) {
                                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = MedGreen, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                Text(
                                    text = if (isEquipped) "EQUIPPED" else "EQUIP OUTFIT",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = if (isEquipped) MedGreen else ShadowObsidian,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Horizontal thumbnail strip
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(SkinId.entries) { skin ->
                    val selected = skin == previewSkin
                    val eq = skin == equippedSkin
                    Box(
                        modifier = Modifier
                            .width(110.dp)
                            .height(124.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .border(
                                width = if (selected) 2.5.dp else 1.dp,
                                color = if (selected) skin.accentColor else ShadowCardBorder,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clickable { previewSkin = skin }
                            .testTag("skin_tile_${skin.name.lowercase()}")
                    ) {
                        Image(
                            painter = painterResource(id = skin.portraitRes),
                            contentDescription = skin.displayName,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        if (eq) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(6.dp)
                                    .size(18.dp)
                                    .clip(CircleShape)
                                    .background(MedGreen),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Filled.CheckCircle, contentDescription = "Equipped", tint = ShadowObsidian, modifier = Modifier.size(14.dp))
                            }
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .background(ShadowObsidian.copy(alpha = 0.85f))
                                .padding(vertical = 4.dp, horizontal = 6.dp)
                        ) {
                            Text(
                                text = skin.displayName.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) skin.accentColor else FrostWhite,
                                fontSize = 9.sp,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            LobbyBottomNav(current = AppScreen.OUTFITS, onSelect = onNavigate)
        }
    }
}
