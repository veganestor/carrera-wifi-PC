package com.example.pc.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.BossBattlePhase
import com.example.game.GamePhase
import com.example.game.GameUiState
import com.example.game.HomeRechargeMode
import com.example.game.QuestionChallengeOutcome
import com.example.game.QuickChallengeState
import com.example.pc.engine.PcDesktopSettings
import com.example.pc.input.PcControlBindings
import com.example.pc.input.PcGameAction
import com.example.pc.scenarios.PcScenarioSpec
import com.example.ui.theme.EnergyHigh
import com.example.ui.theme.EnergyLow
import com.example.ui.theme.EnergyMid
import com.example.ui.theme.MangoGold
import com.example.ui.theme.OnDarkMuted
import com.example.ui.theme.SunsetCoral
import com.example.ui.theme.WifiCyan

/**
 * Unobtrusive PC widescreen Gameplay HUD + Pause, Question Challenge,
 * Home Shelter, Grounded Chore, Victory, and Defeat overlays.
 * All live HUD pods hug outer corners/edges so the central 3 lanes,
 * obstacles, runner, and chaser always remain 100% unobstructed.
 */
@Composable
fun PcGameplayHudScreen(
    state: GameUiState,
    scenario: PcScenarioSpec,
    settings: PcDesktopSettings,
    currentRunMeters: Int,
    measuredFps: Int,
    bannerRemainingSec: Float,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onOpenSettingsFromPause: () -> Unit,
    onRestartRun: () -> Unit,
    onReturnMainMenu: () -> Unit,
    onOpenShopFromEnd: () -> Unit,
    onOpenCampaignsFromEnd: () -> Unit,
    onTriggerVehicleOrAbility: () -> Unit,
    onTriggerDirectAbility: () -> Unit,
    onAnswerChallenge: (Int) -> Unit,
    onContinueChallenge: () -> Unit,
    onSelectHomeMode: (HomeRechargeMode) -> Unit,
    onTapHomeBoost: () -> Unit,
    onLeaveHome: () -> Unit,
    onTapChore: () -> Unit,
    onResumeAfterChore: () -> Unit,
    onNextStage: () -> Unit
) {
    val bindings = settings.keyBindings
    val keyE = PcControlBindings.formatKeyLabel(bindings[PcGameAction.ACTIVATE_ABILITY_OR_VEHICLE] ?: 69)
    val keyQ = PcControlBindings.formatKeyLabel(bindings[PcGameAction.ACTIVATE_ABILITY_DIRECT] ?: 81)
    val keyPause = PcControlBindings.formatKeyLabel(bindings[PcGameAction.PAUSE] ?: 27)

    Box(modifier = Modifier.fillMaxSize()) {
        // TOP CORNERS & SLIM MISSION BAR (never overlaps center lanes)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top
        ) {
            // TOP-LEFT: Runner Status, Distance, Coins, Energy
            Surface(
                color = Color(0xCC091022),
                shape = RoundedCornerShape(16.dp),
                border = BorderStroke(1.2.dp, state.selectedRunner.accentColor.copy(alpha = 0.55f)),
                modifier = Modifier.widthIn(min = 270.dp, max = 330.dp)
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PcArtworkImage(
                            drawableRes = state.selectedRunner.imageRes,
                            contentDescription = state.selectedRunner.displayName,
                            modifier = Modifier.size(34.dp).clip(CircleShape).border(1.5.dp, state.selectedRunner.accentColor, CircleShape)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${state.score} pts  •  ${currentRunMeters} m",
                                fontFamily = PcGameFonts.Fredoka,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 15.sp,
                                color = Color.White
                            )
                            Text(
                                text = "🪙 ${state.coins} (+${state.runCoinsEarned})  •  ❤️ ${state.lives}/${state.maxLives}  •  Nv.${state.level}",
                                fontFamily = PcGameFonts.Nunito,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = MangoGold
                            )
                        }
                    }
                    // Energy bar
                    val energyFrac = (state.energy / 100f).coerceIn(0f, 1f)
                    val energyCol = when {
                        energyFrac > 0.5f -> EnergyHigh
                        energyFrac > 0.25f -> EnergyMid
                        else -> EnergyLow
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("⚡", fontSize = 12.sp)
                        LinearProgressIndicator(
                            progress = { energyFrac },
                            modifier = Modifier.weight(1f).height(7.dp).clip(RoundedCornerShape(4.dp)),
                            color = energyCol,
                            trackColor = Color(0xFF1E293B)
                        )
                        Text("${state.energy.toInt()}%", fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = energyCol)
                    }
                }
            }

            // TOP-CENTER SLIM MISSION / BOSS PROGRESS STRIP
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val activeStage = state.activeCampaignStage
                if (state.bossState.phase == BossBattlePhase.ACTIVE && state.bossState.spec != null) {
                    val boss = state.bossState.spec
                    Surface(
                        color = Color(0xD8200D28),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.4.dp, boss.accentColor)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp).width(300.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${boss.emoji} ${boss.title} (Fase ${state.bossState.currentWavePhase})", fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White)
                                Text("${state.bossState.resistanceCurrent}/${state.bossState.resistanceMax}", fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MangoGold)
                            }
                            LinearProgressIndicator(
                                progress = { state.bossState.resistanceFraction },
                                modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp)),
                                color = SunsetCoral,
                                trackColor = Color(0xFF1E293B)
                            )
                        }
                    }
                } else if (activeStage != null) {
                    val scoreFrac = (state.score.toFloat() / activeStage.targetScore.coerceAtLeast(1)).coerceIn(0f, 1f)
                    Surface(
                        color = Color(0xCC091022),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, WifiCyan.copy(alpha = 0.45f))
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp).width(280.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text("🎯 Etapa ${activeStage.stageNumber}: ${activeStage.missionGoalText}", fontFamily = PcGameFonts.Nunito, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = Color.White, maxLines = 1)
                            LinearProgressIndicator(
                                progress = { scoreFrac },
                                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp)),
                                color = WifiCyan,
                                trackColor = Color(0xFF1E293B)
                            )
                        }
                    }
                }

                if (bannerRemainingSec > 0.05f) {
                    Surface(color = Color(0xCC0B1328), shape = RoundedCornerShape(10.dp)) {
                        Text(
                            text = "${scenario.badgeEmoji} ${scenario.name}  •  ${state.selectedDifficulty.displayName}",
                            fontFamily = PcGameFonts.Fredoka,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = scenario.accentGlowColor,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                        )
                    }
                }
            }

            // TOP-RIGHT: Pursuit Tension Indicator + FPS + Pause
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) {
                val dangerFrac = (1f - (state.caroDistance / 100f)).coerceIn(0f, 1f)
                val dangerCol = when {
                    state.caroDistance < 25f -> EnergyLow
                    state.caroDistance < 50f -> MangoGold
                    else -> WifiCyan
                }
                Surface(
                    color = Color(0xCC091022),
                    shape = RoundedCornerShape(16.dp),
                    border = BorderStroke(1.3.dp, dangerCol.copy(alpha = 0.7f)),
                    modifier = Modifier.width(235.dp)
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PcArtworkImage(
                                drawableRes = state.activeChaser.portraitRes,
                                contentDescription = state.activeChaser.displayName,
                                modifier = Modifier.size(30.dp).clip(CircleShape).border(1.5.dp, dangerCol, CircleShape)
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${state.activeChaser.shortName}: ${state.caroDistance.toInt()}m",
                                    fontFamily = PcGameFonts.Fredoka,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = if (state.caroDistance < 25f) EnergyLow else Color.White
                                )
                                Text(
                                    text = if (state.caroDistance < 25f) "🚨 ¡MUY CERCA!" else "Distancia segura",
                                    fontFamily = PcGameFonts.Nunito,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp,
                                    color = dangerCol
                                )
                            }
                            if (settings.showFpsCounter) {
                                Text("${measuredFps}FPS", fontFamily = PcGameFonts.Nunito, fontWeight = FontWeight.Bold, fontSize = 10.sp, color = EnergyHigh)
                            }
                        }
                        LinearProgressIndicator(
                            progress = { dangerFrac },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                            color = dangerCol,
                            trackColor = Color(0xFF1E293B)
                        )
                    }
                }

                if (state.phase == GamePhase.RUNNING) {
                    PcArcadeButton(
                        label = "⏸ $keyPause",
                        accent = Color(0xFF94A3B8),
                        onClick = onPause
                    )
                }
            }
        }

        // BOTTOM CORNERS: Vehicle Status Pod (Left), Optional Key Hints (Center), Ability Pod (Right)
        if (state.phase == GamePhase.RUNNING) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                // Vehicle Status Pod
                val vehicle = state.selectedVehicle
                if (vehicle != null) {
                    val vActive = state.isSelectedVehicleActive
                    val vReady = state.isSelectedVehicleReady
                    val vCd = state.selectedVehicleCooldownSec
                    Surface(
                        color = Color(0xCC091022),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.3.dp, if (vActive) EnergyHigh else if (vReady) MangoGold else Color(0x44FFFFFF)),
                        modifier = Modifier.width(220.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${vehicle.emoji} ${vehicle.shortLabel}", fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                                Text("[$keyE]", fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = MangoGold)
                            }
                            if (vActive) {
                                val bat = (state.activeVehicleState.energyPercent / 100f).coerceIn(0f, 1f)
                                LinearProgressIndicator(
                                    progress = { bat },
                                    modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                                    color = EnergyHigh,
                                    trackColor = Color(0xFF1E293B)
                                )
                                Text("Batería ${state.activeVehicleState.energyPercent.toInt()}% • Escudos: ${state.activeVehicleState.armorHitsRemaining}", fontFamily = PcGameFonts.Nunito, fontSize = 10.sp, color = EnergyHigh)
                            } else {
                                Text(
                                    text = if (vReady) "✓ ¡Listo para activar!" else "Recargando: ${vCd.toInt() + 1}s",
                                    fontFamily = PcGameFonts.Nunito,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = if (vReady) MangoGold else OnDarkMuted
                                )
                            }
                        }
                    }
                }

                // Ultra-slim configurable Keyboard Hints Bar
                if (settings.showControlHints) {
                    Surface(color = Color(0xB8080F1E), shape = RoundedCornerShape(12.dp)) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            MiniKeyHint(PcControlBindings.formatKeyLabel(bindings[PcGameAction.MOVE_LEFT] ?: 37), "Izq")
                            MiniKeyHint(PcControlBindings.formatKeyLabel(bindings[PcGameAction.MOVE_RIGHT] ?: 39), "Der")
                            MiniKeyHint(PcControlBindings.formatKeyLabel(bindings[PcGameAction.JUMP] ?: 32), "Saltar")
                            MiniKeyHint(PcControlBindings.formatKeyLabel(bindings[PcGameAction.SLIDE] ?: 40), "Deslizar")
                            MiniKeyHint(keyE, "Vehículo")
                            MiniKeyHint(keyQ, "Habilidad")
                        }
                    }
                }

                // Special Ability Pod
                val ability = state.selectedAbility
                if (ability != null) {
                    val aActive = state.isSelectedAbilityActive
                    val aReady = state.isSelectedAbilityReady
                    val blocked = state.isRunnerAbilityBlockedByCaro
                    Surface(
                        color = Color(0xCC091022),
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.3.dp, if (aActive) ability.accentColor else if (aReady) WifiCyan else Color(0x44FFFFFF)),
                        modifier = Modifier.width(220.dp)
                    ) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("${ability.emoji} ${ability.displayName}", fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = Color.White)
                                Text("[$keyQ]", fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = WifiCyan)
                            }
                            Text(
                                text = when {
                                    blocked -> "🚫 Bloqueada por Caro (${state.runnerAbilityBlockedSec.toInt() + 1}s)"
                                    aActive -> "⚡ Activa (${"%.1f".format(state.activeAbilityRemainingSec)}s)"
                                    aReady -> "✓ ¡Disponible ahora!"
                                    else -> "Enfriamiento: ${state.selectedAbilityCooldownSec.toInt() + 1}s"
                                },
                                fontFamily = PcGameFonts.Nunito,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = when {
                                    blocked -> EnergyLow
                                    aActive -> ability.accentColor
                                    aReady -> EnergyHigh
                                    else -> OnDarkMuted
                                }
                            )
                        }
                    }
                }
            }
        }

        // GAMEPLAY PHASE OVERLAYS
        when (state.phase) {
            GamePhase.PAUSED -> {
                GameplayModalOverlay(title = "JUEGO EN PAUSA", subtitle = "Carrera pausada · Pulsa ESC o Enter para continuar", accent = WifiCyan) {
                    PcArcadeButton("▶ Reanudar Carrera", isPrimaryHero = true, onClick = onResume, modifier = Modifier.fillMaxWidth())
                    PcArcadeButton("⚙️ Configuración (Video / Audio / Controles)", accent = WifiCyan, onClick = onOpenSettingsFromPause, modifier = Modifier.fillMaxWidth())
                    PcArcadeButton("🔄 Reiniciar Carrera", accent = MangoGold, onClick = onRestartRun, modifier = Modifier.fillMaxWidth())
                    PcArcadeButton("🏠 Volver al Menú Principal", accent = SunsetCoral, onClick = onReturnMainMenu, modifier = Modifier.fillMaxWidth())
                }
            }

            GamePhase.RESUMING -> {
                GameplayModalOverlay(
                    title = "¡PREPÁRATE!",
                    subtitle = "Reanudando en ${state.resumingCountdownSec.toInt().coerceAtLeast(1)}...",
                    accent = EnergyHigh
                ) {}
            }

            GamePhase.PAUSED_FOR_QUESTION -> {
                val challenge = state.activeQuickChallenge
                if (challenge != null) {
                    PcQuestionChallengeModal(
                        challenge = challenge,
                        onAnswer = onAnswerChallenge,
                        onContinue = onContinueChallenge
                    )
                }
            }

            GamePhase.HOME_RECHARGE -> {
                GameplayModalOverlay(
                    title = "🏠 REFUGIO EN CASA",
                    subtitle = "Recarga energía WiFi antes de que suba la sospecha (${state.homeCaroSuspicion.toInt()}%)",
                    accent = WifiCyan
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        PcArcadeButton("🛏️ Cama + Celu", accent = WifiCyan, selected = state.homeRechargeMode == HomeRechargeMode.BED_WITH_PHONE, onClick = { onSelectHomeMode(HomeRechargeMode.BED_WITH_PHONE) }, modifier = Modifier.weight(1f))
                        PcArcadeButton("📺 Ver TV", accent = MangoGold, selected = state.homeRechargeMode == HomeRechargeMode.WATCHING_TV, onClick = { onSelectHomeMode(HomeRechargeMode.WATCHING_TV) }, modifier = Modifier.weight(1f))
                    }
                    PcArcadeButton("⚡ Recargar Energía (Enter)", isPrimaryHero = true, onClick = onTapHomeBoost, modifier = Modifier.fillMaxWidth())
                    PcArcadeButton("Volver a la calle", accent = SunsetCoral, onClick = onLeaveHome, modifier = Modifier.fillMaxWidth())
                }
            }

            GamePhase.GROUNDED_CHORE -> {
                GameplayModalOverlay(
                    title = "${state.currentChore.emoji} ${state.currentChore.title}",
                    subtitle = "${state.currentChore.caroQuote} (${state.choreTapsDone}/${state.currentChore.requiredTaps})",
                    accent = MangoGold
                ) {
                    LinearProgressIndicator(
                        progress = { (state.choreTapsDone.toFloat() / state.currentChore.requiredTaps.coerceAtLeast(1)).coerceIn(0f, 1f) },
                        modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(5.dp)),
                        color = MangoGold,
                        trackColor = Color(0xFF1E293B)
                    )
                    PcArcadeButton(
                        label = if (state.choreCompleted) "✅ ¡Listo! Volver a correr (Enter)" else "Avanzar tarea (Enter)",
                        isPrimaryHero = true,
                        onClick = if (state.choreCompleted) onResumeAfterChore else onTapChore,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }

            GamePhase.STAGE_VICTORY -> {
                val sum = state.stageVictorySummary
                GameplayModalOverlay(
                    title = if (sum?.isBossVictory == true) "👑 ¡JEFE FINAL DERROTADO!" else "🏆 ¡ETAPA COMPLETADA!",
                    subtitle = "${sum?.stage?.title ?: "Victoria"}  •  ${state.selectedRunner.displayName} venció a ${state.activeChaser.displayName}",
                    accent = EnergyHigh
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        PcStatPill("PUNTAJE", "${state.score}", WifiCyan, Modifier.weight(1f))
                        PcStatPill("DISTANCIA", "${currentRunMeters} m", EnergyHigh, Modifier.weight(1f))
                        PcStatPill("MONEDAS", "+${state.runCoinsEarned + (sum?.stageRewardCoins ?: 0)} 🪙", MangoGold, Modifier.weight(1f))
                    }
                    if (!sum?.unlockedBadgeLabel.isNullOrBlank()) {
                        Text("🏅 Insignia obtenida: ${sum?.unlockedBadgeLabel}", fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MangoGold)
                    }
                    PcArcadeButton("▶ Siguiente Etapa (Enter)", isPrimaryHero = true, onClick = onNextStage, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        PcArcadeButton("🏆 Campañas", accent = MangoGold, onClick = onOpenCampaignsFromEnd, modifier = Modifier.weight(1f))
                        PcArcadeButton("🏠 Menú Principal", accent = WifiCyan, onClick = onReturnMainMenu, modifier = Modifier.weight(1f))
                    }
                }
            }

            GamePhase.GAME_OVER -> {
                GameplayModalOverlay(
                    title = "¡FIN DE LA CARRERA!",
                    subtitle = if (state.isNewRecord) "🌟 ¡NUEVO RÉCORD PERSONAL!" else "${state.activeChaser.displayName} logró frenar tu carrera",
                    accent = SunsetCoral
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        PcStatPill("PUNTAJE", "${state.score}", WifiCyan, Modifier.weight(1f))
                        PcStatPill("RÉCORD", "${state.bestScore}", MangoGold, Modifier.weight(1f))
                        PcStatPill("DISTANCIA", "${currentRunMeters} m", EnergyHigh, Modifier.weight(1f))
                        PcStatPill("MONEDAS", "+${state.runCoinsEarned} 🪙", MangoGold, Modifier.weight(1f))
                    }
                    PcArcadeButton("🔄 Reintentar Carrera (Enter)", isPrimaryHero = true, onClick = onRestartRun, modifier = Modifier.fillMaxWidth())
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        PcArcadeButton("🛍️ Tienda", accent = MangoGold, onClick = onOpenShopFromEnd, modifier = Modifier.weight(1f))
                        PcArcadeButton("🏠 Menú Principal", accent = WifiCyan, onClick = onReturnMainMenu, modifier = Modifier.weight(1f))
                    }
                }
            }

            else -> Unit
        }
    }
}

@Composable
private fun PcQuestionChallengeModal(
    challenge: QuickChallengeState,
    onAnswer: (Int) -> Unit,
    onContinue: () -> Unit
) {
    val progress = (challenge.remainingSec / challenge.maxDurationSec.coerceAtLeast(0.5f)).coerceIn(0f, 1f)
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xBA050814)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 620.dp).padding(20.dp),
            color = Color(0xF5101830),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(2.2.dp, challenge.chaser.accentColor)
        ) {
            Column(modifier = Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PcArtworkImage(
                            drawableRes = challenge.chaser.portraitRes,
                            contentDescription = challenge.chaser.displayName,
                            modifier = Modifier.size(44.dp).clip(CircleShape).border(2.dp, challenge.chaser.accentColor, CircleShape)
                        )
                        Column {
                            Text("⏸ DESAFÍO EN PAUSA", fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = MangoGold)
                            Text(challenge.badgeTitle, fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = challenge.chaser.accentColor)
                        }
                    }
                    Surface(
                        color = if (challenge.remainingSec < 3.5f) EnergyLow.copy(alpha = 0.25f) else Color(0xFF1E293B),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(
                            text = "⏱ ${"%.1f".format(challenge.remainingSec)}s",
                            fontFamily = PcGameFonts.Fredoka,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp,
                            color = if (challenge.remainingSec < 3.5f) EnergyLow else MangoGold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(9.dp).clip(RoundedCornerShape(5.dp)),
                    color = if (progress < 0.28f) EnergyLow else WifiCyan,
                    trackColor = Color(0xFF1E293B)
                )

                Text(
                    text = challenge.prompt,
                    fontFamily = PcGameFonts.Fredoka,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp,
                    color = Color.White
                )

                Text(
                    text = "Selecciona con Mouse o pulsa teclas [1] [2] [3]",
                    fontFamily = PcGameFonts.Nunito,
                    fontSize = 11.sp,
                    color = OnDarkMuted
                )

                challenge.options.forEachIndexed { idx, opt ->
                    val accent = when {
                        !challenge.isLocked -> WifiCyan
                        idx == challenge.correctIndex -> EnergyHigh
                        idx == challenge.selectedOptionIndex -> EnergyLow
                        else -> Color(0xFF475569)
                    }
                    PcArcadeButton(
                        label = "[${idx + 1}]  $opt",
                        accent = accent,
                        selected = challenge.isLocked && (idx == challenge.correctIndex || idx == challenge.selectedOptionIndex),
                        enabled = !challenge.isLocked,
                        onClick = { onAnswer(idx) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (challenge.isLocked) {
                    val outcomeMsg = when (challenge.outcome) {
                        QuestionChallengeOutcome.CORRECT -> "✅ ¡Excelente respuesta! ${challenge.explanationText}"
                        QuestionChallengeOutcome.WRONG -> "❌ Respuesta incorrecta. Correcta: ${challenge.correctAnswerText}"
                        QuestionChallengeOutcome.TIMEOUT -> "⌛ ¡Tiempo agotado! Correcta: ${challenge.correctAnswerText}"
                        QuestionChallengeOutcome.PENDING -> ""
                    }
                    Text(outcomeMsg, fontFamily = PcGameFonts.Nunito, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MangoGold)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        PcArcadeButton("Continuar (Enter)", isPrimaryHero = true, onClick = onContinue)
                    }
                }
            }
        }
    }
}

@Composable
private fun GameplayModalOverlay(
    title: String,
    subtitle: String,
    accent: Color,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize().background(Color(0xB4050814)),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 520.dp).padding(20.dp),
            color = Color(0xF4101830),
            shape = RoundedCornerShape(24.dp),
            border = BorderStroke(2.dp, accent.copy(alpha = 0.85f))
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(title, fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, color = Color.White)
                Text(subtitle, fontFamily = PcGameFonts.Nunito, fontSize = 13.sp, color = OnDarkMuted)
                content()
            }
        }
    }
}

@Composable
private fun MiniKeyHint(keyLabel: String, actionLabel: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Surface(color = Color(0xFF1E293B), shape = RoundedCornerShape(5.dp)) {
            Text(
                text = keyLabel,
                fontFamily = PcGameFonts.Fredoka,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = WifiCyan,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
        Text(actionLabel, fontFamily = PcGameFonts.Nunito, fontSize = 10.sp, color = Color(0xFFE2E8F0))
    }
}
