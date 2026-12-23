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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.CampaignCatalog
import com.example.game.ChaserType
import com.example.game.GameRunMode
import com.example.game.GameUiState
import com.example.pc.scenarios.PcScenarioRegistry
import com.example.pc.scenarios.PcScenarioSpec
import com.example.ui.theme.EnergyHigh
import com.example.ui.theme.MangoGold
import com.example.ui.theme.OnDarkMuted
import com.example.ui.theme.SunsetCoral
import com.example.ui.theme.WifiCyan

/**
 * Visual Campaigns & Final Bosses screen for all 3 independent chaser campaigns.
 * Displays differentiated stage cards, real unlock state, progress, rewards,
 * and a dedicated Boss Introduction modal before launching Stage 4 Boss Fights.
 */
@Composable
fun PcCampaignsScreen(
    state: GameUiState,
    focusedChaser: ChaserType,
    bossIntroChaser: ChaserType?,
    onFocusChaser: (ChaserType) -> Unit,
    onSelectStageAndPlay: (ChaserType, Int) -> Unit,
    onOpenBossIntro: (ChaserType) -> Unit,
    onCloseBossIntro: () -> Unit,
    onStartBossBattle: (ChaserType) -> Unit,
    onStartFreeRun: () -> Unit,
    onBack: () -> Unit
) {
    val activeCampaign = CampaignCatalog.forChaser(focusedChaser)
    val activeProgress = state.campaignProgressFor(focusedChaser)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xE6080E22), Color(0xF2101530))))
            .padding(24.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            PcScreenHeader(
                title = "CAMPAÑAS Y JEFES FINALES",
                subtitle = "3 campañas completas con etapas progresivas, desafíos rápidos y batallas de jefe",
                coins = state.coins,
                accent = activeCampaign.accentColor,
                onBack = onBack
            ) {
                PcArcadeButton("Modo Infinito Libre", emoji = "♾️", accent = WifiCyan, onClick = onStartFreeRun)
            }

            // 3 Campaign Selector Tabs
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                ChaserType.entries.forEach { chaser ->
                    val def = CampaignCatalog.forChaser(chaser)
                    val prog = state.campaignProgressFor(chaser)
                    val selected = chaser == focusedChaser
                    Surface(
                        modifier = Modifier.weight(1f).clickable { onFocusChaser(chaser) },
                        color = if (selected) def.accentColor.copy(alpha = 0.22f) else Color(0xDE101830),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(if (selected) 2.5.dp else 1.dp, if (selected) def.accentColor else Color(0x33FFFFFF))
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            PcArtworkImage(
                                drawableRes = chaser.portraitRes,
                                contentDescription = chaser.displayName,
                                modifier = Modifier.size(56.dp).clip(CircleShape).border(2.dp, def.accentColor, CircleShape)
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Text("${def.emoji} ${def.title}", fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White, maxLines = 1)
                                Text("${prog.highestStageCleared}/4 etapas  •  Récord: ${prog.bestScore}", fontFamily = PcGameFonts.Nunito, fontSize = 11.sp, color = OnDarkMuted)
                                LinearProgressIndicator(
                                    progress = { prog.completionFraction },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                                    color = def.accentColor,
                                    trackColor = Color(0xFF1E293B)
                                )
                            }
                        }
                    }
                }
            }

            // Active Campaign Banner + 4 Differentiated Stages
            Surface(
                modifier = Modifier.fillMaxWidth().weight(1f),
                color = Color(0xD80D152C),
                shape = RoundedCornerShape(20.dp),
                border = BorderStroke(1.3.dp, activeCampaign.accentColor.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.fillMaxSize().padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${activeCampaign.emoji} ${activeCampaign.title}",
                                fontFamily = PcGameFonts.Fredoka,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 22.sp,
                                color = Color.White
                            )
                            Text(activeCampaign.tagline, fontFamily = PcGameFonts.Nunito, fontSize = 13.sp, color = OnDarkMuted)
                        }
                        PcArcadeButton(
                            label = "Presentación Jefe Final",
                            emoji = activeCampaign.boss.emoji,
                            accent = SunsetCoral,
                            onClick = { onOpenBossIntro(focusedChaser) }
                        )
                    }

                    Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        activeCampaign.stages.forEach { stage ->
                            val isCleared = activeProgress.highestStageCleared >= stage.stageNumber
                            val isUnlocked = stage.stageNumber <= (activeProgress.highestStageCleared + 1).coerceAtMost(4)
                            val stageAccent = if (stage.isBossStage) SunsetCoral else activeCampaign.accentColor

                            Surface(
                                modifier = Modifier.weight(1f).fillMaxHeight(),
                                color = when {
                                    stage.isBossStage -> Color(0xDF23122A)
                                    isCleared -> Color(0xDF11282C)
                                    isUnlocked -> Color(0xDF141F3D)
                                    else -> Color(0xAA0C1120)
                                },
                                shape = RoundedCornerShape(18.dp),
                                border = BorderStroke(
                                    width = if (isUnlocked) 1.8.dp else 1.dp,
                                    color = if (isUnlocked) stageAccent.copy(alpha = 0.8f) else Color(0x28FFFFFF)
                                )
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize().padding(14.dp),
                                    verticalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = if (stage.isBossStage) "JEFE FINAL" else "ETAPA ${stage.stageNumber}",
                                                fontFamily = PcGameFonts.Fredoka,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 12.sp,
                                                color = stageAccent
                                            )
                                            Text(
                                                text = when {
                                                    isCleared -> "✅ Completada"
                                                    isUnlocked -> "🔓 Disponible"
                                                    else -> "🔒 Bloqueada"
                                                },
                                                fontFamily = PcGameFonts.Nunito,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 11.sp,
                                                color = if (isCleared) EnergyHigh else if (isUnlocked) MangoGold else Color(0xFF64748B)
                                            )
                                        }
                                        Text(stage.title, fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
                                        Text(stage.subtitle, fontFamily = PcGameFonts.Nunito, fontSize = 11.sp, color = OnDarkMuted)
                                        Surface(color = Color(0x99080E1E), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                                            Column(modifier = Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                                Text("🎯 Meta: ${stage.missionGoalText}", fontFamily = PcGameFonts.Nunito, fontSize = 11.sp, color = Color.White)
                                                Text("🪙 Recompensa: +${stage.rewardCoins} monedas", fontFamily = PcGameFonts.Nunito, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MangoGold)
                                            }
                                        }
                                    }

                                    PcArcadeButton(
                                        label = if (stage.isBossStage) "Ver Jefe y Pelear" else "Jugar Etapa ${stage.stageNumber}",
                                        emoji = if (stage.isBossStage) activeCampaign.boss.emoji else "▶",
                                        accent = stageAccent,
                                        enabled = isUnlocked,
                                        onClick = {
                                            if (stage.isBossStage) {
                                                onOpenBossIntro(focusedChaser)
                                            } else {
                                                onSelectStageAndPlay(focusedChaser, stage.stageNumber)
                                            }
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Boss Introduction Modal
        if (bossIntroChaser != null) {
            val bossDef = CampaignCatalog.forChaser(bossIntroChaser)
            val boss = bossDef.boss
            val prog = state.campaignProgressFor(bossIntroChaser)
            val bossUnlocked = prog.highestStageCleared >= 3

            Box(
                modifier = Modifier.fillMaxSize().background(Color(0xC0040710)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier.widthIn(max = 660.dp).padding(20.dp),
                    color = Color(0xF514122B),
                    shape = RoundedCornerShape(24.dp),
                    border = BorderStroke(2.2.dp, boss.accentColor)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                            PcArtworkImage(
                                drawableRes = bossIntroChaser.portraitRes,
                                contentDescription = boss.title,
                                modifier = Modifier.size(110.dp).clip(CircleShape).border(3.dp, boss.accentColor, CircleShape)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("👑 PRESENTACIÓN DE JEFE FINAL", fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MangoGold)
                                Text("${boss.emoji} ${boss.title}", fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp, color = Color.White)
                                Text(boss.subtitle, fontFamily = PcGameFonts.Nunito, fontSize = 13.sp, color = boss.accentColor, fontWeight = FontWeight.Bold)
                                Text("«${boss.introLine}»", fontFamily = PcGameFonts.Nunito, fontSize = 13.sp, color = Color(0xFFE2E8F0))
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            PcStatPill("RESISTENCIA", "🛡️ ${boss.maxResistance} HP", boss.accentColor, Modifier.weight(1f))
                            PcStatPill("RECOMPENSA", "🪙 +${boss.rewardCoins}", MangoGold, Modifier.weight(1f))
                            PcStatPill("INSIGNIA", boss.rewardBadgeLabel, WifiCyan, Modifier.weight(1f))
                        }

                        Text(
                            text = "Características: 3 fases crecientes, ataques especiales de ${bossIntroChaser.displayName} y desafíos rápidos con pausa inteligente para reducir su resistencia.",
                            fontFamily = PcGameFonts.Nunito,
                            fontSize = 12.sp,
                            color = OnDarkMuted
                        )

                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            PcArcadeButton("Cerrar", accent = Color(0xFF94A3B8), onClick = onCloseBossIntro)
                            Spacer(Modifier.size(10.dp))
                            PcArcadeButton(
                                label = if (bossUnlocked) "⚔️ Enfrentar Jefe Final" else "Completa Etapa 3 para desbloquear",
                                isPrimaryHero = bossUnlocked,
                                enabled = bossUnlocked,
                                accent = boss.accentColor,
                                onClick = { onStartBossBattle(bossIntroChaser) }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Visual Panoramic Scenario Selector screen with real artwork previews, climate badges,
 * atmospheric characteristics, selection confirmation, and direct launch.
 */
@Composable
fun PcScenariosScreen(
    state: GameUiState,
    activeScenarioId: String,
    onConfirmScenario: (PcScenarioSpec) -> Unit,
    onConfirmAndPlay: (PcScenarioSpec) -> Unit,
    onBack: () -> Unit
) {
    val scenarios = remember { PcScenarioRegistry.all() }
    var previewScenario by remember(activeScenarioId) {
        mutableStateOf(PcScenarioRegistry.resolveById(activeScenarioId))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xE6081020), Color(0xF20D182F))))
            .padding(24.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            PcScreenHeader(
                title = "SELECTOR VISUAL DE ESCENARIOS 16:9",
                subtitle = "Elige y confirma el entorno panorámico antes de iniciar tu carrera",
                coins = state.coins,
                accent = previewScenario.accentGlowColor,
                onBack = onBack
            )

            // Large panoramic preview card of currently focused scenario
            Surface(
                modifier = Modifier.fillMaxWidth().weight(0.46f),
                shape = RoundedCornerShape(22.dp),
                border = BorderStroke(2.dp, previewScenario.accentGlowColor.copy(alpha = 0.7f)),
                color = Color(0xFF0E172E)
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    PcArtworkImage(
                        drawableRes = previewScenario.backdropDrawableRes,
                        contentDescription = previewScenario.name,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier.fillMaxSize().background(
                            Brush.horizontalGradient(listOf(Color(0xE8070D1D), Color(0x99091326), Color(0x44070D1D)))
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxSize().padding(22.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(0.65f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "${previewScenario.badgeEmoji} ${previewScenario.name}",
                                fontFamily = PcGameFonts.Fredoka,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 30.sp,
                                color = Color.White
                            )
                            Text(previewScenario.subtitle, fontFamily = PcGameFonts.Fredoka, fontSize = 15.sp, color = previewScenario.accentGlowColor)
                            Text(previewScenario.description, fontFamily = PcGameFonts.Nunito, fontSize = 13.sp, color = Color(0xFFE2E8F0))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.padding(top = 4.dp)) {
                                PcStatPill("CLIMA", "${previewScenario.defaultWeather.emoji} ${previewScenario.defaultWeather.displayName}", WifiCyan)
                                PcStatPill("AMBIENTE", previewScenario.audioMoodProfile.displayLabel, MangoGold)
                                PcStatPill("REFLEJOS / LUZ", "${(previewScenario.roadWetness * 100).toInt()}% / ${(previewScenario.streetLightsIntensity * 100).toInt()}%", EnergyHigh)
                            }
                        }

                        Column(
                            horizontalAlignment = Alignment.End,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            val isAlreadyActive = previewScenario.id == activeScenarioId
                            PcArcadeButton(
                                label = if (isAlreadyActive) "✓ Escenario Confirmado" else "Confirmar Escenario",
                                accent = previewScenario.accentGlowColor,
                                selected = isAlreadyActive,
                                onClick = { onConfirmScenario(previewScenario) }
                            )
                            PcArcadeButton(
                                label = "▶ Jugar en ${previewScenario.name}",
                                isPrimaryHero = true,
                                onClick = { onConfirmAndPlay(previewScenario) }
                            )
                        }
                    }
                }
            }

            // 4 Panoramic Scenario Cards Grid
            Row(modifier = Modifier.fillMaxWidth().weight(0.54f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                scenarios.forEach { spec ->
                    val isPreviewed = spec.id == previewScenario.id
                    val isActive = spec.id == activeScenarioId
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable { previewScenario = spec },
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(if (isPreviewed) 2.8.dp else 1.2.dp, if (isPreviewed) spec.accentGlowColor else Color(0x38FFFFFF)),
                        color = Color(0xE2101A33)
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            Box(modifier = Modifier.fillMaxWidth().weight(0.54f)) {
                                PcArtworkImage(
                                    drawableRes = spec.backdropDrawableRes,
                                    contentDescription = spec.name,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier.fillMaxSize().background(
                                        Brush.verticalGradient(listOf(spec.skyTop.copy(alpha = 0.42f), Color(0xCC0A1124)))
                                    )
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(spec.badgeEmoji, fontSize = 22.sp)
                                    if (isActive) {
                                        Surface(color = EnergyHigh, shape = RoundedCornerShape(8.dp)) {
                                            Text("ACTIVO", fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = Color(0xFF042217), modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp))
                                        }
                                    }
                                }
                            }
                            Column(
                                modifier = Modifier.fillMaxWidth().weight(0.46f).padding(12.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(spec.name, fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White, maxLines = 1)
                                    Text(spec.subtitle, fontFamily = PcGameFonts.Nunito, fontSize = 11.sp, color = OnDarkMuted, maxLines = 2)
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    PcColorSwatchBadge(spec.skyTop, 14.dp)
                                    PcColorSwatchBadge(spec.accentGlowColor, 14.dp)
                                    PcColorSwatchBadge(spec.obstacleAccentColor, 14.dp)
                                    Spacer(Modifier.weight(1f))
                                    Text(spec.defaultWeather.shortLabel, fontFamily = PcGameFonts.Nunito, fontSize = 11.sp, color = spec.accentGlowColor, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
