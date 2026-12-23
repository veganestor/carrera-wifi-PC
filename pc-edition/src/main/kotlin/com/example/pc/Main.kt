package com.example.pc

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.type
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import com.example.PcAssetCatalog
import com.example.R
import com.example.audio.FamilyVoiceEngine
import com.example.audio.GameAudioEngine
import com.example.audio.JavaSoundAudioSink
import com.example.data.GamePreferences
import com.example.game.PcGameController
import com.example.pc.engine.MasterVolumeAudioSink
import com.example.pc.engine.PcAppReleaseInfo
import com.example.pc.engine.PcDesktopSettings
import com.example.pc.engine.PcFramePacer
import com.example.pc.engine.PcRunTelemetryTracker
import com.example.pc.engine.PcSaveMigrationManager
import com.example.pc.engine.PcSettingsStore
import com.example.pc.engine.PcTelemetryStore
import com.example.pc.engine.PcWindowMode
import com.example.pc.input.PcControlBindings
import com.example.pc.input.PcGameAction
import com.example.pc.input.PcJoystickManager
import com.example.pc.scenarios.PcScenarioRegistry
import com.example.pc.scenarios.ScenarioTransitionState
import com.example.pc.ui.MainMenuEntry
import com.example.pc.ui.PcScreen
import com.example.pc.ui.PcStage3AppRoot
import com.example.pc.ui.PcStage3InputRouter
import com.example.pc.ui.PcUiNavigationState
import com.example.ui.components.SpriteSheet3DCache
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import java.awt.GraphicsEnvironment
import java.awt.event.KeyEvent

/**
 * Carrera WiFi - Edicion PC v1.0.0 (Etapa 4: Empaquetado nativo Windows x64,
 * migracion segura de guardados en %APPDATA%\CarreraWiFiPC\ y verificacion CLI).
 */
fun main(args: Array<String>) {
    val verifyReportPath = args
        .firstOrNull { it.startsWith("--verify-report=", ignoreCase = true) }
        ?.substringAfter("=")
        ?.takeIf { it.isNotBlank() }

    if (args.any { it.equals("--version", ignoreCase = true) }) {
        val versionLine = "${PcAppReleaseInfo.COMMERCIAL_NAME} v${PcAppReleaseInfo.APP_VERSION}"
        println(versionLine)
        if (verifyReportPath != null) {
            java.nio.file.Files.writeString(
                java.nio.file.Paths.get(verifyReportPath),
                versionLine + System.lineSeparator(),
                java.nio.charset.StandardCharsets.UTF_8
            )
        }
        return
    }

    val verifyInstallFlag = args.any { it.equals("--verify-install", ignoreCase = true) }
    val headlessFlag = verifyInstallFlag ||
        args.any { it.equals("--headless-smoke", ignoreCase = true) } ||
        GraphicsEnvironment.isHeadless()

    if (headlessFlag) {
        runHeadlessVerification(strictVerify = verifyInstallFlag, reportPath = verifyReportPath)
        return
    }

    val saveDir = PcSaveMigrationManager.resolveWindowsSafeSaveDir()
    PcSaveMigrationManager.ensureMigrated(saveDir)

    val settingsStore = PcSettingsStore(saveDir)
    val telemetryStore = PcTelemetryStore(saveDir)
    val telemetryTracker = PcRunTelemetryTracker(telemetryStore)

    val audioEngine = GameAudioEngine(
        sinkFactory = {
            MasterVolumeAudioSink(
                delegate = JavaSoundAudioSink(),
                volumeProvider = { settingsStore.current.masterVolume }
            )
        }
    )
    val voiceEngine = FamilyVoiceEngine(audioEngine = audioEngine)
    val controller = PcGameController(
        preferences = GamePreferences(saveDir),
        audioEngine = audioEngine,
        voiceEngine = voiceEngine,
        preloadSprites = true
    )
    val joystickManager = PcJoystickManager(initialDeadzone = settingsStore.current.joystickDeadzone)
    val framePacer = PcFramePacer(initialLimit = settingsStore.current.fpsLimit)

    val initialScenario = PcScenarioRegistry.resolveById(settingsStore.current.selectedScenarioId)
    controller.selectWeatherPreference(initialScenario.audioMoodProfile.weatherPreferenceHint)

    val windowIconPainter = SpriteSheet3DCache
        .getOrLoadRawArtwork(R.drawable.img_app_icon_fg)
        ?.let { BitmapPainter(it) }

    application {
        val settings by settingsStore.settingsFlow.collectAsState()
        val uiState by controller.uiState.collectAsState()
        val stats by telemetryStore.statsFlow.collectAsState()
        val joystickStatus by joystickManager.status.collectAsState()

        var navState by remember { mutableStateOf(PcUiNavigationState()) }
        var transitionState by remember {
            mutableStateOf(ScenarioTransitionState(activeScenario = initialScenario))
        }
        var remappingAction by remember { mutableStateOf<PcGameAction?>(null) }
        var remapNotice by remember { mutableStateOf<String?>(null) }
        var animClockSec by remember { mutableStateOf(0f) }
        var renderFrameNonce by remember { mutableLongStateOf(0L) }
        var measuredFps by remember { mutableIntStateOf(settings.fpsLimit.fps) }
        var currentRunMeters by remember { mutableIntStateOf(0) }

        val windowState = rememberWindowState(
            placement = if (settings.windowMode == PcWindowMode.FULLSCREEN) {
                WindowPlacement.Fullscreen
            } else {
                WindowPlacement.Floating
            },
            size = DpSize(settings.resolution.widthPx.dp, settings.resolution.heightPx.dp)
        )

        LaunchedEffect(uiState.phase, uiState.scrollOffset, uiState.activeVehicleState.phase) {
            telemetryTracker.observe(uiState, settings.selectedScenarioId)
            currentRunMeters = telemetryTracker.currentRunMeters.toInt()
        }

        LaunchedEffect(settings.windowMode, settings.resolution) {
            windowState.placement = if (settings.windowMode == PcWindowMode.FULLSCREEN) {
                WindowPlacement.Fullscreen
            } else {
                WindowPlacement.Floating
            }
            if (settings.windowMode == PcWindowMode.WINDOWED) {
                windowState.size = DpSize(settings.resolution.widthPx.dp, settings.resolution.heightPx.dp)
            }
        }

        LaunchedEffect(settings.fpsLimit, settings.joystickEnabled, settings.joystickDeadzone) {
            framePacer.fpsLimit = settings.fpsLimit
            joystickManager.enabled = settings.joystickEnabled
            joystickManager.deadzone = settings.joystickDeadzone
        }

        LaunchedEffect(settings.fpsLimit) {
            var lastTickNs = System.nanoTime()
            while (isActive) {
                val nowNs = System.nanoTime()
                if (framePacer.shouldRenderFrame(nowNs)) {
                    val dt = ((nowNs - lastTickNs) / 1_000_000_000f).coerceIn(0f, 0.05f)
                    lastTickNs = nowNs
                    animClockSec += dt
                    transitionState = transitionState.step(dt)
                    renderFrameNonce += 1L
                    measuredFps = framePacer.measuredFps
                }
                delay(if (settings.fpsLimit.fps >= 120) 4L else 8L)
            }
        }

        LaunchedEffect(Unit) {
            while (isActive) {
                val actions = joystickManager.pollActions()
                for (action in actions) {
                    PcStage3InputRouter.handleJoystickAction(
                        action = action,
                        navState = navState,
                        controller = controller,
                        onUpdateNav = { navState = it },
                        onStartGameplay = {
                            controller.startGame()
                            navState = navState.navigateTo(PcScreen.GAMEPLAY)
                        },
                        onToggleFullscreen = {
                            settingsStore.updateBlocking { it.copy(windowMode = it.windowMode.toggled()) }
                        }
                    )
                }
                delay(16L)
            }
        }

        val exitCleanly = {
            controller.close()
            exitApplication()
        }

        Window(
            onCloseRequest = exitCleanly,
            state = windowState,
            title = "${PcAppReleaseInfo.COMMERCIAL_NAME} v${PcAppReleaseInfo.APP_VERSION}",
            icon = windowIconPainter,
            onPreviewKeyEvent = { keyEvent ->
                if (keyEvent.type != KeyEventType.KeyDown) {
                    false
                } else {
                    val awtKeyCode = (keyEvent.nativeKeyEvent as? KeyEvent)?.keyCode ?: KeyEvent.VK_UNDEFINED
                    val targetRemap = remappingAction
                    if (targetRemap != null && awtKeyCode != KeyEvent.VK_UNDEFINED) {
                        val res = PcControlBindings.remap(settings.keyBindings, targetRemap, awtKeyCode)
                        if (res.isSuccess) {
                            settingsStore.updateBlocking { it.copy(keyBindings = res.updatedBindings) }
                            remapNotice = if (res.swappedWithAction != null) {
                                "Asignado ${PcControlBindings.formatKeyLabel(awtKeyCode)} (intercambiado con ${res.swappedWithAction.shortHintLabel})"
                            } else {
                                "Tecla actualizada: ${targetRemap.shortHintLabel} → ${PcControlBindings.formatKeyLabel(awtKeyCode)}"
                            }
                        } else {
                            remapNotice = res.rejectedReason
                        }
                        remappingAction = null
                        true
                    } else {
                        PcStage3InputRouter.handleKeyPress(
                            awtKeyCode = awtKeyCode,
                            navState = navState,
                            settings = settings,
                            controller = controller,
                            onUpdateNav = { navState = it },
                            onStartGameplay = {
                                controller.startGame()
                                navState = navState.navigateTo(PcScreen.GAMEPLAY)
                            },
                            onToggleFullscreen = {
                                settingsStore.updateBlocking { it.copy(windowMode = it.windowMode.toggled()) }
                            },
                            onRequestExit = exitCleanly
                        )
                    }
                }
            }
        ) {
            PcStage3AppRoot(
                controller = controller,
                uiState = uiState,
                settingsStore = settingsStore,
                settings = settings,
                stats = stats,
                navState = navState,
                transitionState = transitionState,
                joystickStatus = joystickStatus,
                animClockSec = animClockSec,
                renderFrameNonce = renderFrameNonce,
                currentRunMeters = currentRunMeters,
                measuredFps = measuredFps,
                remappingAction = remappingAction,
                remapNotice = remapNotice,
                onUpdateNav = { navState = it },
                onSelectScenario = { chosen ->
                    transitionState = transitionState.switchTo(chosen)
                    settingsStore.updateBlocking { it.copy(selectedScenarioId = chosen.id) }
                    controller.selectWeatherPreference(chosen.audioMoodProfile.weatherPreferenceHint)
                },
                onStartRemap = { action ->
                    remappingAction = action
                    remapNotice = null
                },
                onClearRemap = {
                    remappingAction = null
                    remapNotice = null
                },
                onResetSettingsConfirmed = {
                    val defaults = PcDesktopSettings()
                    settingsStore.updateBlocking { defaults }
                    val defaultScenario = PcScenarioRegistry.resolveById(defaults.selectedScenarioId)
                    transitionState = transitionState.switchTo(defaultScenario)
                    controller.selectWeatherPreference(defaultScenario.audioMoodProfile.weatherPreferenceHint)
                    remapNotice = "Configuración restaurada a valores predeterminados."
                },
                onExitConfirmed = exitCleanly
            )
        }
    }
}

private fun runHeadlessVerification(strictVerify: Boolean, reportPath: String? = null) {
    val saveDir = PcSaveMigrationManager.resolveWindowsSafeSaveDir()
    val migration = PcSaveMigrationManager.ensureMigrated(saveDir)
    val settingsStore = PcSettingsStore(saveDir)
    val telemetryStore = PcTelemetryStore(saveDir)
    val controller = PcGameController(preferences = GamePreferences(saveDir), preloadSprites = false)
    try {
        if (strictVerify) {
            // Verify every single bundled drawable and TTF font loads strictly from packaged JAR resources
            for ((resId, path) in PcAssetCatalog.drawablePaths) {
                val img = SpriteSheet3DCache.getOrLoadBufferedImage(resId, applyChromaKey = false)
                require(img != null && img.width > 0 && img.height > 0) { "Recurso grafico faltante o dañado: $path" }
            }
            for ((fontId, path) in PcAssetCatalog.fontPaths) {
                val fontBytes = SpriteSheet3DCache.readFontBytes(fontId)
                require(fontBytes != null && fontBytes.size > 1000) { "Tipografia faltante o dañada: $path" }
            }
        }
        val lines = listOf(
            "${PcAppReleaseInfo.COMMERCIAL_NAME} v${PcAppReleaseInfo.APP_VERSION}",
            "Verificacion de empaquetado/arranque OK (strict=$strictVerify)",
            "Directorio de guardado seguro: ${migration.saveDir}",
            "Pantallas activas: ${PcScreen.entries.size} | Opciones Menu Principal: ${MainMenuEntry.entries.size}",
            "Resolucion: ${settingsStore.current.resolution.displayLabel} | FPS: ${settingsStore.current.fpsLimit.fps} | Volumen: ${(settingsStore.current.masterVolume * 100).toInt()}%",
            "Estadisticas reales: ${telemetryStore.current.totalRunsPlayed} partidas, ${telemetryStore.current.totalDistanceMeters} m",
            "Recursos graficos verificados: ${PcAssetCatalog.drawablePaths.size} | Tipografias: ${PcAssetCatalog.fontPaths.size}"
        )
        val report = lines.joinToString(System.lineSeparator())
        println(report)
        if (reportPath != null) {
            val outPath = java.nio.file.Paths.get(reportPath)
            outPath.parent?.let { java.nio.file.Files.createDirectories(it) }
            java.nio.file.Files.writeString(
                outPath,
                report + System.lineSeparator(),
                java.nio.charset.StandardCharsets.UTF_8
            )
        }
    } finally {
        controller.close()
    }
}
