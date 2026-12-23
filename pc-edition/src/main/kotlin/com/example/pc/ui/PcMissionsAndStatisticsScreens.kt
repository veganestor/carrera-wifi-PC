package com.example.pc.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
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
import com.example.game.CampaignCatalog
import com.example.game.ChallengeItemUi
import com.example.game.ChaserType
import com.example.game.EscapeVehicleType
import com.example.game.FamilyCharacter
import com.example.game.GameUiState
import com.example.game.MissionCatalog
import com.example.pc.engine.PcPlayerStatistics
import com.example.ui.theme.EnergyHigh
import com.example.ui.theme.MangoGold
import com.example.ui.theme.OnDarkMuted
import com.example.ui.theme.SunsetCoral
import com.example.ui.theme.WifiCyan

/**
 * Daily Missions & Achievements screen backed 100% by real persisted game progress.
 */
@Composable
fun PcMissionsAndAchievementsScreen(
    state: GameUiState,
    showAchievementsTab: Boolean,
    onSelectTab: (Boolean) -> Unit,
    onClaimDailyMission: (String) -> Unit,
    onClaimDailyBonusChest: () -> Unit,
    onClaimAchievement: (String) -> Unit,
    onBack: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xE8081122), Color(0xF2101A34))))
            .padding(24.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            PcScreenHeader(
                title = "MISIONES DIARIAS Y LOGROS",
                subtitle = "Progreso real de tus partidas · Día ${state.missionDayKey}",
                coins = state.coins,
                accent = EnergyHigh,
                onBack = onBack
            )

            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                PcArcadeButton(
                    label = "Misiones Diarias (${state.claimableDailyCount} por reclamar)",
                    emoji = "📅",
                    accent = WifiCyan,
                    selected = !showAchievementsTab,
                    onClick = { onSelectTab(false) },
                    modifier = Modifier.weight(1f)
                )
                PcArcadeButton(
                    label = "Logros Permanentes (${state.claimableAchievementsCount} por reclamar)",
                    emoji = "🏆",
                    accent = MangoGold,
                    selected = showAchievementsTab,
                    onClick = { onSelectTab(true) },
                    modifier = Modifier.weight(1f)
                )
            }

            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (!showAchievementsTab) {
                    // Daily Bonus Chest card
                    Surface(
                        color = Color(0xDF1B1D3B),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.5.dp, MangoGold.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(14.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "🎁 Cofre Diario Bonus (+${MissionCatalog.DAILY_BONUS_CHEST_COINS} 🪙)",
                                    fontFamily = PcGameFonts.Fredoka,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = MangoGold
                                )
                                Text(
                                    text = "Reclama ${MissionCatalog.DAILY_BONUS_CHEST_REQUIRED} misiones diarias (${state.dailyMissionsClaimedCount}/${MissionCatalog.DAILY_BONUS_CHEST_REQUIRED})",
                                    fontFamily = PcGameFonts.Nunito,
                                    fontSize = 12.sp,
                                    color = OnDarkMuted
                                )
                            }
                            PcArcadeButton(
                                label = when {
                                    state.dailyBonusChestClaimed -> "✓ Reclamado"
                                    state.dailyBonusChestReady -> "Abrir Cofre"
                                    else -> "Bloqueado"
                                },
                                accent = MangoGold,
                                enabled = state.dailyBonusChestReady,
                                onClick = onClaimDailyBonusChest
                            )
                        }
                    }

                    state.dailyMissions.forEach { mission ->
                        ChallengeProgressCard(
                            item = mission,
                            onClaim = { onClaimDailyMission(mission.id) }
                        )
                    }
                } else {
                    state.achievements.forEach { ach ->
                        ChallengeProgressCard(
                            item = ach,
                            onClaim = { onClaimAchievement(ach.id) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChallengeProgressCard(
    item: ChallengeItemUi,
    onClaim: () -> Unit
) {
    Surface(
        color = Color(0xDF101933),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.3.dp, if (item.isClaimable) EnergyHigh else item.accentColor.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(item.emoji, fontSize = 20.sp)
                    Text(item.title, fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
                    if (item.rewardOutfit != null) {
                        Surface(color = MangoGold.copy(alpha = 0.22f), shape = RoundedCornerShape(8.dp)) {
                            Text(
                                text = "👕 ${item.rewardOutfit.displayName}",
                                fontFamily = PcGameFonts.Nunito,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = MangoGold,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Text(item.description, fontFamily = PcGameFonts.Nunito, fontSize = 12.sp, color = OnDarkMuted)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    LinearProgressIndicator(
                        progress = { item.progress },
                        modifier = Modifier.weight(1f).height(8.dp).clip(RoundedCornerShape(4.dp)),
                        color = if (item.isCompleted) EnergyHigh else item.accentColor,
                        trackColor = Color(0xFF1E293B)
                    )
                    Text(
                        text = "${item.current.coerceAtMost(item.target)} / ${item.target}",
                        fontFamily = PcGameFonts.Fredoka,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = Color.White
                    )
                }
            }
            Spacer(Modifier.width(14.dp))
            PcArcadeButton(
                label = when {
                    item.claimed -> "✓ Listo"
                    item.isClaimable -> "Reclamar +${item.rewardCoins}🪙"
                    else -> "+${item.rewardCoins} 🪙"
                },
                accent = if (item.isClaimable) EnergyHigh else MangoGold,
                enabled = item.isClaimable,
                onClick = onClaim
            )
        }
    }
}

/**
 * 100% Real Statistics screen displaying saved records, campaign progress, distance run,
 * coins earned, victories/defeats, and visual bar charts of real runner & vehicle usage.
 */
@Composable
fun PcStatisticsScreen(
    state: GameUiState,
    stats: PcPlayerStatistics,
    onBack: () -> Unit
) {
    val totalCampaignCoins = ChaserType.entries.sumOf { state.campaignProgressFor(it).totalCoinsEarned }
    val realCoinsObtained = maxOf(stats.totalCoinsEarned, totalCampaignCoins.toLong())

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xE8080F22), Color(0xF2121832))))
            .padding(24.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            PcScreenHeader(
                title = "ESTADÍSTICAS Y RÉCORDS REALES",
                subtitle = "Datos reales guardados de tus partidas en Carrera WiFi PC (sin valores simulados)",
                coins = state.coins,
                accent = Color(0xFFB388FF),
                onBack = onBack
            )

            // Top KPI Grid
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PcStatPill("RÉCORD DE PUNTOS", "🏆 ${state.bestScore}", MangoGold, Modifier.weight(1f))
                PcStatPill("NIVEL MÁXIMO", "⭐ Nv.${state.bestLevel}", WifiCyan, Modifier.weight(1f))
                PcStatPill("MEJOR CELULARES", "📱 ${state.bestPhones}", EnergyHigh, Modifier.weight(1f))
                PcStatPill("DISTANCIA TOTAL", "📏 ${stats.totalDistanceMeters} m", Color(0xFF38BDF8), Modifier.weight(1f))
                PcStatPill("MONEDAS OBTENIDAS", "🪙 $realCoinsObtained", MangoGold, Modifier.weight(1f))
                PcStatPill("VICTORIAS / DERROTAS", "✅ ${stats.totalVictories}  /  ❌ ${stats.totalDefeats}", SunsetCoral, Modifier.weight(1f))
            }

            Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                // Left column: Campaign Progress + Win/Loss ratio
                Surface(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    color = Color(0xDC0F1830),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.2.dp, WifiCyan.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("🏆 Progreso de Campañas", fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color.White)
                        ChaserType.entries.forEach { chaser ->
                            val prog = state.campaignProgressFor(chaser)
                            val def = CampaignCatalog.forChaser(chaser)
                            StatBarRow(
                                label = "${def.emoji} ${def.shortTitle}",
                                valueText = "${prog.highestStageCleared}/4 etapas · ${prog.bossDefeats} jefes · Mejor ${prog.bestScore}",
                                fraction = prog.completionFraction,
                                barColor = def.accentColor
                            )
                        }

                        Spacer(Modifier.height(6.dp))
                        Text("⚖️ Balance de Partidas (${stats.totalRunsPlayed} jugadas)", fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
                        val decided = (stats.totalVictories + stats.totalDefeats).coerceAtLeast(1)
                        val winRate = stats.totalVictories.toFloat() / decided.toFloat()
                        StatBarRow(
                            label = "Victorias",
                            valueText = "${stats.totalVictories} (${(winRate * 100).toInt()}%)",
                            fraction = if (stats.totalVictories + stats.totalDefeats == 0) 0f else winRate,
                            barColor = EnergyHigh
                        )
                        StatBarRow(
                            label = "Derrotas",
                            valueText = "${stats.totalDefeats}",
                            fraction = if (stats.totalVictories + stats.totalDefeats == 0) 0f else 1f - winRate,
                            barColor = SunsetCoral
                        )
                        Text(
                            text = "Mejor distancia en una sola partida: ${stats.bestRunDistanceMeters} m",
                            fontFamily = PcGameFonts.Nunito,
                            fontSize = 12.sp,
                            color = OnDarkMuted
                        )
                    }
                }

                // Right column: Runner & Vehicle real usage charts
                Surface(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    color = Color(0xDC0F1830),
                    shape = RoundedCornerShape(18.dp),
                    border = BorderStroke(1.2.dp, MangoGold.copy(alpha = 0.4f))
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(16.dp).verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("🏃 Uso Real de Corredores", fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color.White)
                        val runners = listOf(FamilyCharacter.NESTOR, FamilyCharacter.GIULY, FamilyCharacter.LUDMA)
                        val maxRunnerUses = runners.maxOf { stats.runsForRunner(it) }.coerceAtLeast(1)
                        runners.forEach { r ->
                            val count = stats.runsForRunner(r)
                            StatBarRow(
                                label = r.displayName,
                                valueText = "$count partidas",
                                fraction = if (count == 0) 0f else count.toFloat() / maxRunnerUses.toFloat(),
                                barColor = r.accentColor
                            )
                        }

                        Spacer(Modifier.height(6.dp))
                        Text("🚗 Activaciones Reales de Vehículos", fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 17.sp, color = Color.White)
                        val maxVehUses = EscapeVehicleType.entries.maxOf { stats.activationsForVehicle(it) }.coerceAtLeast(1)
                        EscapeVehicleType.entries.forEach { v ->
                            val count = stats.activationsForVehicle(v)
                            StatBarRow(
                                label = "${v.emoji} ${v.displayName}",
                                valueText = "$count activaciones",
                                fraction = if (count == 0) 0f else count.toFloat() / maxVehUses.toFloat(),
                                barColor = v.accentColor
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatBarRow(label: String, valueText: String, fraction: Float, barColor: Color) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text(label, fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color.White)
            Text(valueText, fontFamily = PcGameFonts.Nunito, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = OnDarkMuted)
        }
        LinearProgressIndicator(
            progress = { fraction.coerceIn(0f, 1f) },
            modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(5.dp)),
            color = barColor,
            trackColor = Color(0xFF1E293B)
        )
    }
}
