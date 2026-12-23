package com.example.pc.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.CharacterAbility
import com.example.game.ChaserType
import com.example.game.EscapeVehicleType
import com.example.game.FamilyCharacter
import com.example.game.GameUiState
import com.example.game.VehicleUpgradeStat
import com.example.ui.theme.EnergyHigh
import com.example.ui.theme.MangoGold
import com.example.ui.theme.OnDarkMuted
import com.example.ui.theme.WifiCyan

/**
 * Independent Runner Selection screen (Nestor, Giuly, Ludma).
 * Shows authentic portraits, live animated spritesheet, bio, passive perk, active ability,
 * exclusive vehicle + upgrade levels, equipped loadout, and unlock status.
 */
@Composable
fun PcRunnersScreen(
    state: GameUiState,
    animClockSec: Float,
    onSelectRunner: (FamilyCharacter) -> Unit,
    onOpenShop: () -> Unit,
    onOpenChasers: () -> Unit,
    onPlayNow: () -> Unit,
    onBack: () -> Unit
) {
    val runners = listOf(FamilyCharacter.NESTOR, FamilyCharacter.GIULY, FamilyCharacter.LUDMA)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xE6080E20), Color(0xF00B142C))))
            .padding(24.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            PcScreenHeader(
                title = "SELECCIÓN DE CORREDORES",
                subtitle = "Elige libremente entre Néstor, Giuly o Ludma (independiente del perseguidor)",
                coins = state.coins,
                accent = state.selectedRunner.accentColor,
                onBack = onBack
            ) {
                PcArcadeButton("Elegir Perseguidor", onClick = onOpenChasers, emoji = "🚨", accent = state.activeChaser.accentColor)
                PcArcadeButton("▶ Correr", onClick = onPlayNow, isPrimaryHero = false, accent = EnergyHigh)
            }

            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                runners.forEach { runner ->
                    val isSelected = state.selectedRunner == runner
                    val ability = CharacterAbility.forCharacter(runner)
                    val vehicle = EscapeVehicleType.forRunner(runner)
                    val vehicleUpgrades = vehicle?.let { state.vehicleUpgradeFor(it) }
                    val totalUpgradeLv = if (vehicleUpgrades != null) {
                        VehicleUpgradeStat.entries.sumOf { vehicleUpgrades.levelFor(it) }
                    } else {
                        0
                    }
                    val maxUpgradeLv = VehicleUpgradeStat.entries.sumOf { it.maxLevel }
                    val loadout = state.loadoutFor(runner)

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable { onSelectRunner(runner) },
                        color = if (isSelected) runner.accentColor.copy(alpha = 0.16f) else Color(0xE2101A34),
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(
                            width = if (isSelected) 3.dp else 1.3.dp,
                            color = if (isSelected) runner.accentColor else Color(0x38FFFFFF)
                        )
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(18.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                // Top row: status badge + portrait + animated sprite
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = if (isSelected) EnergyHigh else Color(0xFF1E293B),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(
                                            text = if (isSelected) "✓ SELECCIONADO" else "DESBLOQUEADO",
                                            fontFamily = PcGameFonts.Fredoka,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = if (isSelected) Color(0xFF042217) else Color(0xFF94A3B8),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    Text(runner.roleLabel, fontFamily = PcGameFonts.Nunito, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = runner.accentColor)
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    PcArtworkImage(
                                        drawableRes = runner.imageRes,
                                        contentDescription = runner.displayName,
                                        modifier = Modifier
                                            .size(106.dp)
                                            .clip(CircleShape)
                                            .border(3.dp, runner.accentColor, CircleShape)
                                    )
                                    LiveSpriteMiniPreview(
                                        spriteRes = runner.rearSpriteSheetRes,
                                        animClockSec = animClockSec,
                                        isChaser = false,
                                        modifier = Modifier.size(102.dp)
                                    )
                                }

                                Text(
                                    text = runner.displayName,
                                    fontFamily = PcGameFonts.Fredoka,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 26.sp,
                                    color = Color.White
                                )
                                Text(
                                    text = runner.bio,
                                    fontFamily = PcGameFonts.Nunito,
                                    fontSize = 13.sp,
                                    color = OnDarkMuted
                                )

                                // Passive perk & Active ability
                                Surface(color = Color(0xBB0A1124), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text("✨ Ventaja: ${runner.perkLabel}", fontFamily = PcGameFonts.Nunito, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MangoGold)
                                        if (ability != null) {
                                            Text(
                                                "${ability.emoji} Habilidad: ${ability.displayName} (${ability.durationSec.toInt()}s)",
                                                fontFamily = PcGameFonts.Fredoka,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                color = ability.accentColor
                                            )
                                            Text(ability.description, fontFamily = PcGameFonts.Nunito, fontSize = 11.sp, color = OnDarkMuted)
                                        }
                                    }
                                }

                                // Vehicle & Upgrades summary
                                if (vehicle != null) {
                                    Surface(color = Color(0xBB0A1124), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                "${vehicle.emoji} Vehículo: ${vehicle.displayName}",
                                                fontFamily = PcGameFonts.Fredoka,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                color = WifiCyan
                                            )
                                            Text(
                                                "Mejoras instaladas: $totalUpgradeLv/$maxUpgradeLv  •  Skin: ${vehicleUpgrades?.equippedSkin?.displayName ?: "Clásico"}",
                                                fontFamily = PcGameFonts.Nunito,
                                                fontSize = 11.sp,
                                                color = OnDarkMuted
                                            )
                                            Text(
                                                "Atuendo: ${loadout.outfit.displayName}  •  Accesorio: ${loadout.accessory.displayName}",
                                                fontFamily = PcGameFonts.Nunito,
                                                fontSize = 11.sp,
                                                color = Color(0xFFCBD5E1)
                                            )
                                        }
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                PcArcadeButton(
                                    label = if (isSelected) "Corredor Activo" else "Elegir a ${runner.displayName}",
                                    accent = runner.accentColor,
                                    selected = isSelected,
                                    onClick = { onSelectRunner(runner) },
                                    modifier = Modifier.weight(1f)
                                )
                                PcArcadeButton(
                                    label = "Mejorar",
                                    emoji = "🔧",
                                    accent = MangoGold,
                                    onClick = {
                                        onSelectRunner(runner)
                                        onOpenShop()
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Independent Chaser Selection screen (Caro, La Nutriologa, La CaniVare).
 * Zero mandatory runner-chaser lock: any runner can face any chaser freely.
 */
@Composable
fun PcChasersScreen(
    state: GameUiState,
    animClockSec: Float,
    onSelectChaser: (ChaserType) -> Unit,
    onOpenCampaigns: (ChaserType) -> Unit,
    onPlayNow: () -> Unit,
    onBack: () -> Unit
) {
    val chasers = listOf(ChaserType.CARO, ChaserType.LA_NUTRIOLOGA, ChaserType.LA_CANIVARE)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xE60A0D1E), Color(0xF0170E28))))
            .padding(24.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            PcScreenHeader(
                title = "SELECCIÓN DE PERSEGUIDORES",
                subtitle = "Elige libremente a Caro, La Nutrióloga o La CaníVare para enfrentar con ${state.selectedRunner.displayName}",
                coins = state.coins,
                accent = state.selectedChaser.accentColor,
                onBack = onBack
            ) {
                PcArcadeButton("▶ Jugar vs ${state.selectedChaser.shortName}", onClick = onPlayNow, accent = EnergyHigh)
            }

            Row(
                modifier = Modifier.fillMaxWidth().weight(1f),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                chasers.forEach { chaser ->
                    val isSelected = state.selectedChaser == chaser
                    val progress = state.campaignProgressFor(chaser)

                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable { onSelectChaser(chaser) },
                        color = if (isSelected) chaser.accentColor.copy(alpha = 0.18f) else Color(0xE2121830),
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(
                            width = if (isSelected) 3.dp else 1.3.dp,
                            color = if (isSelected) chaser.accentColor else Color(0x38FFFFFF)
                        )
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize().padding(18.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = if (isSelected) chaser.accentColor else Color(0xFF1E293B),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Text(
                                            text = if (isSelected) "✓ PERSEGUIDOR ACTIVO" else "DESBLOQUEADO",
                                            fontFamily = PcGameFonts.Fredoka,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    Text(chaser.badgeText, fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = chaser.secondaryColor)
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceEvenly,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    PcArtworkImage(
                                        drawableRes = chaser.portraitRes,
                                        contentDescription = chaser.displayName,
                                        modifier = Modifier
                                            .size(106.dp)
                                            .clip(CircleShape)
                                            .border(3.dp, chaser.accentColor, CircleShape)
                                    )
                                    LiveSpriteMiniPreview(
                                        spriteRes = chaser.rearSpriteSheetRes,
                                        animClockSec = animClockSec,
                                        isChaser = true,
                                        modifier = Modifier.size(102.dp)
                                    )
                                }

                                Text(chaser.displayName, fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.ExtraBold, fontSize = 25.sp, color = Color.White)
                                Text("${chaser.roleLabel} • ${chaser.personalityTag}", fontFamily = PcGameFonts.Nunito, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = chaser.secondaryColor)
                                Text(chaser.personalityBio, fontFamily = PcGameFonts.Nunito, fontSize = 12.sp, color = OnDarkMuted)

                                Surface(color = Color(0xBB0A1124), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                        Text(
                                            "⚡ Poder: ${chaser.specialAbility.title}",
                                            fontFamily = PcGameFonts.Fredoka,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = chaser.accentColor
                                        )
                                        Text(chaser.specialTrait, fontFamily = PcGameFonts.Nunito, fontSize = 11.sp, color = Color.White)
                                        Text("💡 ${chaser.tipText}", fontFamily = PcGameFonts.Nunito, fontSize = 11.sp, color = OnDarkMuted)
                                    }
                                }

                                Text(
                                    text = "Progreso de campaña: ${progress.highestStageCleared}/4 etapas  •  Jefes vencidos: ${progress.bossDefeats}",
                                    fontFamily = PcGameFonts.Nunito,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = MangoGold
                                )
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                PcArcadeButton(
                                    label = if (isSelected) "Activo" else "Elegir",
                                    accent = chaser.accentColor,
                                    selected = isSelected,
                                    onClick = { onSelectChaser(chaser) },
                                    modifier = Modifier.weight(1f)
                                )
                                PcArcadeButton(
                                    label = "Ver Campaña",
                                    emoji = "🏆",
                                    accent = MangoGold,
                                    onClick = {
                                        onSelectChaser(chaser)
                                        onOpenCampaigns(chaser)
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
