package com.example.pc.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.ChaserType
import com.example.game.FamilyCharacter
import com.example.game.GameDifficulty
import com.example.game.GamePhase
import com.example.game.GameUiState
import com.example.game.HomeRechargeMode
import com.example.game.QuestionChallengeOutcome
import com.example.game.QuickChallengeState
import com.example.pc.engine.PcDesktopSettings
import com.example.pc.engine.PcFpsLimit
import com.example.pc.engine.PcGraphicsQuality
import com.example.pc.engine.PcResolutionPreset
import com.example.pc.engine.PcWindowMode
import com.example.pc.input.JoystickStatus
import com.example.pc.input.PcControlBindings
import com.example.pc.input.PcGameAction
import com.example.pc.scenarios.PcScenarioRegistry
import com.example.pc.scenarios.PcScenarioSpec

/**
 * Compact Etapa 2 HUD, Scenario Transition Banner, Visual Control Hints,
 * Question Challenge Pause Modal, and Desktop Engine Configuration Drawer.
 * (Dedicated full 12-screen PC menu navigation belongs to Etapa 3.)
 */
@Composable
fun PcStage2HudOverlay(
    state: GameUiState,
    scenario: PcScenarioSpec,
    settings: PcDesktopSettings,
    joystickStatus: JoystickStatus,
    measuredFps: Int,
    bannerRemainingSec: Float,
    showConfigDrawer: Boolean,
    remappingAction: PcGameAction?,
    remapNotice: String?,
    onToggleConfigDrawer: () -> Unit,
    onSelectRunner: (FamilyCharacter) -> Unit,
    onSelectChaser: (ChaserType) -> Unit,
    onSelectDifficulty: (GameDifficulty) -> Unit,
    onSelectScenario: (PcScenarioSpec) -> Unit,
    onSelectResolution: (PcResolutionPreset) -> Unit,
    onToggleFullscreen: () -> Unit,
    onSelectFpsLimit: (PcFpsLimit) -> Unit,
    onSelectQuality: (PcGraphicsQuality) -> Unit,
    onToggleHints: () -> Unit,
    onStartRemap: (PcGameAction) -> Unit,
    onResetBindings: () -> Unit,
    onStartRun: () -> Unit,
    onPause: () -> Unit,
    onResume: () -> Unit,
    onReturnLobby: () -> Unit,
    onAnswerChallenge: (Int) -> Unit,
    onContinueChallenge: () -> Unit,
    onSelectHomeMode: (HomeRechargeMode) -> Unit,
    onTapHomeBoost: () -> Unit,
    onLeaveHome: () -> Unit,
    onTapChore: () -> Unit,
    onResumeAfterChore: () -> Unit,
    onNextStage: () -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Top HUD Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .padding(horizontal = 18.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Score, Energy, Chaser Distance & Scenario badge
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                HudPill(
                    title = "${state.selectedRunner.displayName} vs ${state.activeChaser.shortName}",
                    value = "Puntos: ${state.score}  •  Nv ${state.level}  •  ❤️ ${state.lives}/${state.maxLives}",
                    accent = state.selectedRunner.accentColor
                )
                HudPill(
                    title = "Energía WiFi / Distancia",
                    value = "⚡ ${state.energy.toInt()}%  •  🏃 ${state.caroDistance.toInt()}m",
                    accent = if (state.caroDistance < 28f) Color(0xFFFF5252) else Color(0xFF00E5FF)
                )
                HudPill(
                    title = "Escenario activo",
                    value = "${scenario.badgeEmoji} ${scenario.name}",
                    accent = scenario.accentGlowColor
                )
            }

            // Right: FPS Telemetry, Joystick Badge, Engine Controls button
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (settings.showFpsCounter) {
                    HudPill(
                        title = "Rendimiento PC",
                        value = "$measuredFps / ${settings.fpsLimit.fps} FPS • ${settings.graphicsQuality.displayLabel}",
                        accent = Color(0xFF69F0AE)
                    )
                }
                HudPill(
                    title = if (joystickStatus.connected) "🎮 Mando conectado" else "⌨️ Teclado + Mouse",
                    value = if (joystickStatus.connected) joystickStatus.deviceName else settings.resolution.id,
                    accent = if (joystickStatus.connected) Color(0xFFFFD166) else Color(0xFF90CAF9)
                )
                if (state.phase == GamePhase.RUNNING) {
                    Button(
                        onClick = onPause,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xCC1E293B))
                    ) {
                        Text("Pausa (${PcControlBindings.formatKeyLabel(settings.keyBindings[PcGameAction.PAUSE] ?: 27)})", color = Color.White, fontSize = 12.sp)
                    }
                }
                Button(
                    onClick = onToggleConfigDrawer,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xDD0284C7))
                ) {
                    Text(if (showConfigDrawer) "Cerrar Motor PC" else "Motor PC & Controles", color = Color.White, fontSize = 12.sp)
                }
            }
        }

        // Scenario Transition Announcement Banner
        if (bannerRemainingSec > 0.05f) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .padding(top = 74.dp),
                color = Color(0xDD0F172A),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(
                    text = "${scenario.badgeEmoji}  Escenario: ${scenario.name} — ${scenario.subtitle}",
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 8.dp)
                )
            }
        }

        // Bottom Visual Control Hints Bar (toggleable)
        if (settings.showControlHints && state.phase == GamePhase.RUNNING) {
            val b = settings.keyBindings
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp),
                color = Color(0xBB0B1220),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    KeyHintChip(PcControlBindings.formatKeyLabel(b[PcGameAction.MOVE_LEFT] ?: 37), "Izq")
                    KeyHintChip(PcControlBindings.formatKeyLabel(b[PcGameAction.MOVE_RIGHT] ?: 39), "Der")
                    KeyHintChip(PcControlBindings.formatKeyLabel(b[PcGameAction.JUMP] ?: 32), "Saltar")
                    KeyHintChip(PcControlBindings.formatKeyLabel(b[PcGameAction.SLIDE] ?: 40), "Deslizar")
                    KeyHintChip(
                        PcControlBindings.formatKeyLabel(b[PcGameAction.ACTIVATE_ABILITY_OR_VEHICLE] ?: 69),
                        if (state.isSelectedVehicleActive) "Bajar vehículo" else if (state.isSelectedVehicleReady) "Vehículo" else "Habilidad"
                    )
                    KeyHintChip(PcControlBindings.formatKeyLabel(b[PcGameAction.PAUSE] ?: 27), "Pausa")
                    KeyHintChip(PcControlBindings.formatKeyLabel(b[PcGameAction.TOGGLE_FULLSCREEN] ?: 122), "Pantalla")
                }
            }
        }

        // Phase-Specific Overlays
        when (state.phase) {
            GamePhase.LOBBY -> {
                CenterModalCard(
                    title = "CARRERA WIFI — EDICIÓN PC (ETAPA 2)",
                    subtitle = "${scenario.badgeEmoji} ${scenario.name}  •  Dificultad: ${state.selectedDifficulty.displayName}"
                ) {
                    Text(
                        text = "Corredor: ${state.selectedRunner.displayName}  |  Perseguidor: ${state.activeChaser.displayName}",
                        color = Color(0xFFE2E8F0),
                        fontSize = 14.sp
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onStartRun,
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00C896))
                        ) {
                            Text("▶ Iniciar Carrera (Enter)", fontWeight = FontWeight.Bold, color = Color(0xFF042118))
                        }
                        OutlinedButton(onClick = onToggleConfigDrawer) {
                            Text("Escenarios, Video y Controles", color = Color.White)
                        }
                    }
                }
            }

            GamePhase.PAUSED -> {
                CenterModalCard(
                    title = "JUEGO EN PAUSA",
                    subtitle = "Pulsa ESC o Enter para reanudar la carrera"
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = onResume, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00C896))) {
                            Text("Reanudar", color = Color(0xFF042118), fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(onClick = onToggleConfigDrawer) {
                            Text("Ajustes PC", color = Color.White)
                        }
                        OutlinedButton(onClick = onReturnLobby) {
                            Text("Salir al inicio", color = Color(0xFFFF8A80))
                        }
                    }
                }
            }

            GamePhase.RESUMING -> {
                CenterModalCard(
                    title = "REANUDANDO CARRERA...",
                    subtitle = "¡Prepárate! ${state.resumingCountdownSec.toInt().coerceAtLeast(1)}"
                ) {}
            }

            GamePhase.PAUSED_FOR_QUESTION -> {
                val challenge = state.activeQuickChallenge
                if (challenge != null) {
                    QuestionChallengeOverlay(
                        challenge = challenge,
                        onAnswer = onAnswerChallenge,
                        onContinue = onContinueChallenge
                    )
                }
            }

            GamePhase.HOME_RECHARGE -> {
                CenterModalCard(
                    title = "REFUGIO EN CASA",
                    subtitle = "Recarga energía WiFi antes de que suba la sospecha (${state.homeCaroSuspicion.toInt()}%)"
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { onSelectHomeMode(HomeRechargeMode.BED_WITH_PHONE) }) {
                            Text("🛏️ Cama + Celular")
                        }
                        Button(onClick = { onSelectHomeMode(HomeRechargeMode.WATCHING_TV) }) {
                            Text("📺 Ver TV")
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = onTapHomeBoost, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00C896))) {
                            Text("⚡ Recargar (Enter)", color = Color(0xFF042118))
                        }
                        OutlinedButton(onClick = onLeaveHome) {
                            Text("Volver a la calle", color = Color.White)
                        }
                    }
                }
            }

            GamePhase.GROUNDED_CHORE -> {
                CenterModalCard(
                    title = "TAREA EN CASA: ${state.currentChore.emoji} ${state.currentChore.title}",
                    subtitle = "${state.currentChore.caroQuote} (${state.choreTapsDone}/${state.currentChore.requiredTaps})"
                ) {
                    Button(
                        onClick = if (state.choreCompleted) onResumeAfterChore else onTapChore,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFFB703))
                    ) {
                        Text(
                            if (state.choreCompleted) "¡Listo! Volver a correr (Enter)" else "Avanzar tarea (Enter)",
                            color = Color(0xFF1F1300),
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            GamePhase.STAGE_VICTORY -> {
                CenterModalCard(
                    title = "🏆 ¡ETAPA COMPLETADA!",
                    subtitle = "Puntaje: ${state.score}  •  Monedas ganadas: +${state.runCoinsEarned}"
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = onNextStage, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00C896))) {
                            Text("Siguiente Etapa (Enter)", color = Color(0xFF042118), fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(onClick = onReturnLobby) {
                            Text("Inicio", color = Color.White)
                        }
                    }
                }
            }

            GamePhase.GAME_OVER -> {
                CenterModalCard(
                    title = "¡FIN DE LA CARRERA!",
                    subtitle = "Puntaje final: ${state.score}  •  Récord: ${state.bestScore}  •  Monedas: ${state.coins}"
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(onClick = onStartRun, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00C896))) {
                            Text("Volver a correr (Enter)", color = Color(0xFF042118), fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(onClick = onReturnLobby) {
                            Text("Inicio", color = Color.White)
                        }
                    }
                }
            }

            else -> Unit
        }

        // Collapsible Etapa 2 Engine Configuration Side Drawer
        if (showConfigDrawer) {
            PcEngineConfigDrawer(
                modifier = Modifier.align(Alignment.CenterEnd),
                state = state,
                settings = settings,
                joystickStatus = joystickStatus,
                remappingAction = remappingAction,
                remapNotice = remapNotice,
                onSelectRunner = onSelectRunner,
                onSelectChaser = onSelectChaser,
                onSelectDifficulty = onSelectDifficulty,
                onSelectScenario = onSelectScenario,
                onSelectResolution = onSelectResolution,
                onToggleFullscreen = onToggleFullscreen,
                onSelectFpsLimit = onSelectFpsLimit,
                onSelectQuality = onSelectQuality,
                onToggleHints = onToggleHints,
                onStartRemap = onStartRemap,
                onResetBindings = onResetBindings,
                onClose = onToggleConfigDrawer
            )
        }
    }
}

@Composable
private fun QuestionChallengeOverlay(
    challenge: QuickChallengeState,
    onAnswer: (Int) -> Unit,
    onContinue: () -> Unit
) {
    val progress = (challenge.remainingSec / challenge.maxDurationSec.coerceAtLeast(0.5f)).coerceIn(0f, 1f)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xAA050A14)),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .widthIn(max = 580.dp)
                .padding(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xF0111A2E)),
            shape = RoundedCornerShape(18.dp)
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "⏸ PAUSA DE DESAFÍO • ${challenge.badgeTitle}",
                        color = challenge.chaser.accentColor,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp
                    )
                    Text(
                        text = "⏱ ${"%.1f".format(challenge.remainingSec)}s",
                        color = if (challenge.remainingSec < 3f) Color(0xFFFF5252) else Color(0xFFFFD166),
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp
                    )
                }
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth().height(8.dp),
                    color = if (progress < 0.3f) Color(0xFFFF5252) else Color(0xFF00E5FF),
                    trackColor = Color(0xFF1E293B)
                )
                Text(
                    text = challenge.prompt,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    fontSize = 17.sp
                )
                challenge.options.forEachIndexed { idx, opt ->
                    val bg = when {
                        !challenge.isLocked -> Color(0xFF1E293B)
                        idx == challenge.correctIndex -> Color(0xFF15803D)
                        idx == challenge.selectedOptionIndex -> Color(0xFFB91C1C)
                        else -> Color(0xFF1E293B)
                    }
                    Button(
                        onClick = { if (!challenge.isLocked) onAnswer(idx) },
                        enabled = !challenge.isLocked,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = bg,
                            disabledContainerColor = bg
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "[${idx + 1}]  $opt",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
                if (challenge.isLocked) {
                    val outcomeText = when (challenge.outcome) {
                        QuestionChallengeOutcome.CORRECT -> "✅ ¡Correcto! ${challenge.explanationText}"
                        QuestionChallengeOutcome.WRONG -> "❌ Incorrecto. Correcta: ${challenge.correctAnswerText}"
                        QuestionChallengeOutcome.TIMEOUT -> "⌛ ¡Tiempo agotado! Correcta: ${challenge.correctAnswerText}"
                        QuestionChallengeOutcome.PENDING -> ""
                    }
                    Text(text = outcomeText, color = Color(0xFFFFE082), fontSize = 13.sp)
                    Button(
                        onClick = onContinue,
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF00C896)),
                        modifier = Modifier.align(Alignment.End)
                    ) {
                        Text("Continuar (Enter)", color = Color(0xFF042118), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PcEngineConfigDrawer(
    modifier: Modifier,
    state: GameUiState,
    settings: PcDesktopSettings,
    joystickStatus: JoystickStatus,
    remappingAction: PcGameAction?,
    remapNotice: String?,
    onSelectRunner: (FamilyCharacter) -> Unit,
    onSelectChaser: (ChaserType) -> Unit,
    onSelectDifficulty: (GameDifficulty) -> Unit,
    onSelectScenario: (PcScenarioSpec) -> Unit,
    onSelectResolution: (PcResolutionPreset) -> Unit,
    onToggleFullscreen: () -> Unit,
    onSelectFpsLimit: (PcFpsLimit) -> Unit,
    onSelectQuality: (PcGraphicsQuality) -> Unit,
    onToggleHints: () -> Unit,
    onStartRemap: (PcGameAction) -> Unit,
    onResetBindings: () -> Unit,
    onClose: () -> Unit
) {
    Surface(
        modifier = modifier
            .fillMaxHeight()
            .width(420.dp)
            .padding(12.dp),
        color = Color(0xF20C1426),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("MOTOR PC — ETAPA 2", color = Color(0xFF38BDF8), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                OutlinedButton(onClick = onClose) { Text("Cerrar", color = Color.White, fontSize = 12.sp) }
            }

            SectionTitle("1. Escenarios Seleccionables")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PcScenarioRegistry.all().forEach { spec ->
                    val selected = spec.id == settings.selectedScenarioId
                    SelectChip(
                        label = "${spec.badgeEmoji} ${spec.name}",
                        selected = selected,
                        onClick = { onSelectScenario(spec) }
                    )
                }
            }

            SectionTitle("2. Video 16:9, Pantalla y Rendimiento")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PcResolutionPreset.entries.forEach { preset ->
                    SelectChip(preset.id, settings.resolution == preset) { onSelectResolution(preset) }
                }
                SelectChip(
                    label = if (settings.windowMode == PcWindowMode.FULLSCREEN) "Pantalla Completa ✓" else "Ventana (F11)",
                    selected = settings.windowMode == PcWindowMode.FULLSCREEN,
                    onClick = onToggleFullscreen
                )
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PcFpsLimit.entries.forEach { fps ->
                    SelectChip("${fps.fps} FPS", settings.fpsLimit == fps) { onSelectFpsLimit(fps) }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                PcGraphicsQuality.entries.forEach { q ->
                    SelectChip("Calidad: ${q.displayLabel}", settings.graphicsQuality == q) { onSelectQuality(q) }
                }
                SelectChip(
                    label = if (settings.showControlHints) "Ayudas HUD: Sí" else "Ayudas HUD: No",
                    selected = settings.showControlHints,
                    onClick = onToggleHints
                )
            }

            SectionTitle("3. Personajes y Dificultad (Núcleo Etapa 1)")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                FamilyCharacter.playableRunners.forEach { r ->
                    SelectChip(r.displayName, state.selectedRunner == r) { onSelectRunner(r) }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                ChaserType.entries.forEach { c ->
                    SelectChip(c.shortName, state.selectedChaser == c) { onSelectChaser(c) }
                }
            }
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                GameDifficulty.entries.forEach { d ->
                    SelectChip(d.displayName, state.selectedDifficulty == d) { onSelectDifficulty(d) }
                }
            }

            SectionTitle("4. Controles de Teclado y Joystick")
            Text(
                text = "Joystick: ${if (joystickStatus.connected) "Conectado (${joystickStatus.deviceName})" else "No conectado (teclado y mouse activos)"}",
                color = Color(0xFFCBD5E1),
                fontSize = 12.sp
            )
            if (remappingAction != null) {
                Text(
                    text = "⌨️ Pulsa una nueva tecla para: ${remappingAction.displayLabel}...",
                    color = Color(0xFFFFD166),
                    fontWeight = FontWeight.Bold,
                    fontSize = 12.sp
                )
            } else if (!remapNotice.isNullOrBlank()) {
                Text(text = remapNotice, color = Color(0xFF69F0AE), fontSize = 12.sp)
            }

            PcGameAction.entries.forEach { action ->
                val code = settings.keyBindings[action] ?: action.defaultKeyCode
                val isListening = remappingAction == action
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(action.displayLabel, color = Color(0xFFE2E8F0), fontSize = 12.sp)
                    OutlinedButton(onClick = { onStartRemap(action) }) {
                        Text(
                            text = if (isListening) "Pulsa tecla..." else PcControlBindings.formatKeyLabel(code),
                            color = if (isListening) Color(0xFFFFD166) else Color(0xFF38BDF8),
                            fontSize = 12.sp
                        )
                    }
                }
            }

            OutlinedButton(
                onClick = onResetBindings,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Restaurar controles por defecto", color = Color(0xFFFFB74D), fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun CenterModalCard(
    title: String,
    subtitle: String,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0x7A060A14)),
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier.widthIn(max = 540.dp).padding(20.dp),
            colors = CardDefaults.cardColors(containerColor = Color(0xEE0F172A)),
            shape = RoundedCornerShape(18.dp)
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(title, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
                Text(subtitle, color = Color(0xFF94A3B8), fontSize = 14.sp)
                Spacer(Modifier.height(6.dp))
                content()
            }
        }
    }
}

@Composable
private fun HudPill(title: String, value: String, accent: Color) {
    Surface(
        color = Color(0xCC0B1220),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
            Text(title, color = accent, fontSize = 10.sp, fontWeight = FontWeight.Bold)
            Text(value, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun KeyHintChip(keyLabel: String, actionLabel: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(5.dp)) {
        Surface(color = Color(0xFF1E293B), shape = RoundedCornerShape(6.dp)) {
            Text(
                text = keyLabel,
                color = Color(0xFF38BDF8),
                fontWeight = FontWeight.Bold,
                fontSize = 11.sp,
                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
            )
        }
        Text(actionLabel, color = Color(0xFFE2E8F0), fontSize = 11.sp)
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text = text, color = Color(0xFF93C5FD), fontWeight = FontWeight.Bold, fontSize = 13.sp)
}

@Composable
private fun SelectChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Button(
        onClick = onClick,
        colors = ButtonDefaults.buttonColors(
            containerColor = if (selected) Color(0xFF0284C7) else Color(0xFF1E293B)
        )
    ) {
        Text(label, color = Color.White, fontSize = 11.sp)
    }
}
