package com.example.pc

import com.example.audio.FamilyVoiceEngine
import com.example.audio.GameAudioEngine
import com.example.audio.HeadlessAudioSink
import com.example.audio.SyntheticOnlySpeechAdapter
import com.example.data.GamePreferences
import com.example.game.ChaserType
import com.example.game.EntityType
import com.example.game.FamilyCharacter
import com.example.game.GameDifficulty
import com.example.game.GamePhase
import com.example.game.PcGameController
import com.example.game.PcSimulationBridge
import com.example.game.RoadEntity
import com.example.pc.engine.FixedTimestepClock
import com.example.pc.engine.PcFpsLimit
import com.example.pc.engine.PcFramePacer
import com.example.pc.engine.PcGraphicsQuality
import com.example.pc.engine.PcResolutionPreset
import com.example.pc.engine.PcSettingsStore
import com.example.pc.engine.PcWindowMode
import com.example.pc.engine.WidescreenViewportScaler
import com.example.pc.input.JoystickSnapshot
import com.example.pc.input.PcControlBindings
import com.example.pc.input.PcGameAction
import com.example.pc.input.PcInputDispatcher
import com.example.pc.input.PcJoystickManager
import com.example.pc.input.SimulatedJoystickProvider
import com.example.pc.render.Perspective3DPc
import com.example.pc.render.SpriteGridCell
import com.example.pc.scenarios.PcScenarioRegistry
import com.example.pc.scenarios.ScenarioTransitionState
import com.example.ui.components.SpriteSheet3DCache
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.event.KeyEvent
import java.nio.file.Files

class PcStage2EngineTest {

    private fun createIsolatedController(): PcGameController {
        val tempDir = Files.createTempDirectory("carrera_wifi_pc_stage2_test")
        val prefs = GamePreferences(tempDir)
        val audio = GameAudioEngine(sinkFactory = { HeadlessAudioSink() })
        val voices = FamilyVoiceEngine(audioEngine = audio, speechAdapter = SyntheticOnlySpeechAdapter())
        return PcGameController(
            preferences = prefs,
            audioEngine = audio,
            voiceEngine = voices,
            preloadSprites = false
        )
    }

    @Test
    fun resolutions16x9ScalingAndAtomicPcSettingsPersistence() {
        // 1920x1080 & 1366x768 native 16:9 presets
        assertEquals(1920, PcResolutionPreset.FHD_1920X1080.widthPx)
        assertEquals(1080, PcResolutionPreset.FHD_1920X1080.heightPx)
        assertEquals(1366, PcResolutionPreset.HD_1366X768.widthPx)
        assertEquals(768, PcResolutionPreset.HD_1366X768.heightPx)

        // Zero aspect-ratio distortion across 16:9, 4:3, 16:10, and 21:9 containers
        val testContainers = listOf(
            1920f to 1080f,
            1366f to 768f,
            1280f to 1024f,
            1440f to 900f,
            2560f to 1080f
        )
        for ((w, h) in testContainers) {
            val rect = WidescreenViewportScaler.compute(w, h)
            assertFalse("Distortion detected for ${w}x${h}", WidescreenViewportScaler.isAspectDistorted(rect))
            assertTrue(rect.scaledWidth <= w + 0.5f)
            assertTrue(rect.scaledHeight <= h + 0.5f)
            val roundTripX = rect.toVirtualX(rect.toScreenX(960f))
            val roundTripY = rect.toVirtualY(rect.toScreenY(540f))
            assertEquals(960f, roundTripX, 0.05f)
            assertEquals(540f, roundTripY, 0.05f)
        }

        // Atomic persistence & corruption recovery via .bak
        val dir = Files.createTempDirectory("pc_settings_test")
        val store1 = PcSettingsStore(dir)
        store1.updateBlocking {
            it.copy(
                resolution = PcResolutionPreset.FHD_1920X1080,
                windowMode = PcWindowMode.FULLSCREEN,
                fpsLimit = PcFpsLimit.FPS_120,
                graphicsQuality = PcGraphicsQuality.MEDIUM,
                selectedScenarioId = PcScenarioRegistry.AVENIDA_NEON.id
            )
        }
        // Second write creates .bak backup
        store1.updateBlocking {
            it.copy(fpsLimit = PcFpsLimit.FPS_60)
        }

        val storeReloaded = PcSettingsStore(dir)
        assertEquals(PcResolutionPreset.FHD_1920X1080, storeReloaded.current.resolution)
        assertEquals(PcWindowMode.FULLSCREEN, storeReloaded.current.windowMode)
        assertEquals(PcFpsLimit.FPS_60, storeReloaded.current.fpsLimit)
        assertEquals(PcGraphicsQuality.MEDIUM, storeReloaded.current.graphicsQuality)
        assertEquals(PcScenarioRegistry.AVENIDA_NEON.id, storeReloaded.current.selectedScenarioId)

        // Corrupt main file and confirm clean recovery from .bak
        Files.writeString(store1.getSettingsFilePath(), "{corrupt json!!!")
        val storeRecovered = PcSettingsStore(dir)
        assertEquals(PcResolutionPreset.FHD_1920X1080, storeRecovered.current.resolution)
        assertEquals(PcWindowMode.FULLSCREEN, storeRecovered.current.windowMode)
    }

    @Test
    fun selectableScenariosHaveDistinctIdentityValidAssetsAndExtensibility() {
        val builtIns = PcScenarioRegistry.all()
        assertTrue("Expected at least 4 distinct scenarios", builtIns.size >= 4)

        val uniqueIds = builtIns.map { it.id }.toSet()
        val uniqueSkyTops = builtIns.map { it.skyTop }.toSet()
        assertEquals(builtIns.size, uniqueIds.size)
        assertEquals(builtIns.size, uniqueSkyTops.size)

        // All scenario backdrops must exist and decode cleanly from PC resources
        for (spec in builtIns) {
            val img = SpriteSheet3DCache.getOrLoadBufferedImage(spec.backdropDrawableRes, applyChromaKey = false)
            assertNotNull("Missing backdrop image for scenario ${spec.id}", img)
            assertTrue(img!!.width > 100 && img.height > 100)
        }

        // Smooth scenario transition progression
        var transition = ScenarioTransitionState(activeScenario = PcScenarioRegistry.BARRIO_SOLEADO)
        transition = transition.switchTo(PcScenarioRegistry.TORMENTA_BULEVAR)
        assertTrue(transition.isTransitioning)
        assertEquals(PcScenarioRegistry.TORMENTA_BULEVAR.id, transition.activeScenario.id)
        repeat(40) { transition = transition.step(0.05f) }
        assertFalse(transition.isTransitioning)

        // Extensibility: register a new future scenario dynamically and clean it up
        val customScenario = PcScenarioRegistry.BARRIO_SOLEADO.copy(
            id = "parque_industrial_5g",
            name = "Parque Industrial 5G",
            subtitle = "Escenario futuro extensible"
        )
        PcScenarioRegistry.register(customScenario)
        try {
            assertEquals("Parque Industrial 5G", PcScenarioRegistry.resolveById("parque_industrial_5g").name)
        } finally {
            assertTrue(PcScenarioRegistry.unregisterCustom("parque_industrial_5g"))
        }
    }

    @Test
    fun keyboardDefaultsRemappingConflictSwapRestoreAndGameplayDispatch() {
        val defaults = PcControlBindings.defaultBindings()
        assertEquals(KeyEvent.VK_LEFT, defaults[PcGameAction.MOVE_LEFT])
        assertEquals(KeyEvent.VK_RIGHT, defaults[PcGameAction.MOVE_RIGHT])
        assertEquals(KeyEvent.VK_SPACE, defaults[PcGameAction.JUMP])
        assertEquals(KeyEvent.VK_DOWN, defaults[PcGameAction.SLIDE])
        assertEquals(KeyEvent.VK_E, defaults[PcGameAction.ACTIVATE_ABILITY_OR_VEHICLE])
        assertEquals(KeyEvent.VK_ESCAPE, defaults[PcGameAction.PAUSE])
        assertEquals(KeyEvent.VK_ENTER, defaults[PcGameAction.CONFIRM])

        // Remap Move Left -> A and verify
        val remapA = PcControlBindings.remap(defaults, PcGameAction.MOVE_LEFT, KeyEvent.VK_A)
        assertTrue(remapA.isSuccess)
        assertEquals(KeyEvent.VK_A, remapA.updatedBindings[PcGameAction.MOVE_LEFT])

        // Remap Move Right -> A triggers clean conflict swap (Move Left takes VK_RIGHT)
        val remapConflict = PcControlBindings.remap(remapA.updatedBindings, PcGameAction.MOVE_RIGHT, KeyEvent.VK_A)
        assertTrue(remapConflict.isSuccess)
        assertEquals(PcGameAction.MOVE_LEFT, remapConflict.swappedWithAction)
        assertEquals(KeyEvent.VK_A, remapConflict.updatedBindings[PcGameAction.MOVE_RIGHT])
        assertEquals(KeyEvent.VK_RIGHT, remapConflict.updatedBindings[PcGameAction.MOVE_LEFT])

        // Invalid key rejected
        val invalid = PcControlBindings.remap(defaults, PcGameAction.JUMP, KeyEvent.VK_PRINTSCREEN)
        assertFalse(invalid.isSuccess)

        // Dispatch full control flow into PcGameController
        val controller = createIsolatedController()
        try {
            assertEquals(GamePhase.LOBBY, controller.uiState.value.phase)
            assertTrue(PcInputDispatcher.dispatch(PcGameAction.CONFIRM, controller))
            assertEquals(GamePhase.RUNNING, controller.uiState.value.phase)

            val startLane = controller.uiState.value.playerLane
            assertTrue(PcInputDispatcher.dispatch(PcGameAction.MOVE_LEFT, controller))
            assertEquals((startLane - 1).coerceAtLeast(0), controller.uiState.value.playerLane)

            assertTrue(PcInputDispatcher.dispatch(PcGameAction.MOVE_RIGHT, controller))
            assertEquals(startLane, controller.uiState.value.playerLane)

            assertTrue(PcInputDispatcher.dispatch(PcGameAction.JUMP, controller))
            PcSimulationBridge.stepFixed(controller, 1f / 60f)
            assertTrue("Runner should lift off the ground on JUMP", controller.uiState.value.playerJumpHeight > 0f)

            // Land then test slide
            repeat(60) { PcSimulationBridge.stepFixed(controller, 1f / 60f) }
            assertTrue(PcInputDispatcher.dispatch(PcGameAction.SLIDE, controller))
            assertTrue("Runner should enter slide timer on SLIDE", controller.uiState.value.playerSlideSec > 0f)

            // Activate vehicle / ability with E
            assertTrue(PcInputDispatcher.dispatch(PcGameAction.ACTIVATE_ABILITY_OR_VEHICLE, controller))
            assertTrue(
                "E should activate vehicle or character ability",
                controller.uiState.value.isVehicleRidingOrTransitioning || controller.uiState.value.isSelectedAbilityActive
            )

            // Pause & Resume with ESC
            assertTrue(PcInputDispatcher.dispatch(PcGameAction.PAUSE, controller))
            assertEquals(GamePhase.PAUSED, controller.uiState.value.phase)
            assertTrue(PcInputDispatcher.dispatch(PcGameAction.PAUSE, controller))
            assertEquals(GamePhase.RUNNING, controller.uiState.value.phase)
        } finally {
            controller.close()
        }
    }

    @Test
    fun optionalJoystickHotPlugDeadzoneAndActionMappingSimulated() {
        val simulated = SimulatedJoystickProvider()
        val manager = PcJoystickManager(provider = simulated, initialDeadzone = 0.30f)

        // Disconnected initially -> safe, no actions
        assertTrue(manager.pollActions().isEmpty())
        assertFalse(manager.status.value.connected)

        // Hot-plug connect
        simulated.connect("Control USB Simulado")
        assertTrue(manager.pollActions().isEmpty())
        assertTrue(manager.status.value.connected)
        assertEquals("Control USB Simulado", manager.status.value.deviceName)

        // Within deadzone -> ignored
        simulated.setSnapshot(JoystickSnapshot(connected = true, deviceName = "Control USB Simulado", axisX = -0.15f))
        assertTrue(manager.pollActions().isEmpty())

        // Past deadzone left + Jump A -> rising-edge triggers both once
        simulated.setSnapshot(
            JoystickSnapshot(connected = true, deviceName = "Control USB Simulado", axisX = -0.85f, buttonA = true)
        )
        val firstPoll = manager.pollActions()
        assertTrue(PcGameAction.MOVE_LEFT in firstPoll)
        assertTrue(PcGameAction.JUMP in firstPoll)

        // Holding same inputs does not spam duplicate rising edges
        assertTrue(manager.pollActions().isEmpty())

        // Ability/Vehicle (X) and Pause (Start)
        simulated.setSnapshot(
            JoystickSnapshot(connected = true, deviceName = "Control USB Simulado", buttonX = true, buttonStart = true)
        )
        val secondPoll = manager.pollActions()
        assertTrue(PcGameAction.ACTIVATE_ABILITY_OR_VEHICLE in secondPoll)
        assertTrue(PcGameAction.PAUSE in secondPoll)

        // Hot-plug disconnect safely resets state without throwing
        simulated.disconnect()
        assertTrue(manager.pollActions().isEmpty())
        assertFalse(manager.status.value.connected)
    }

    @Test
    fun fpsLimiterAndFixedTimestepKeepSimulationSpeedIdenticalAt30_60_120Fps() {
        // Verify PcFramePacer gates frames per configured FPS cap
        val pacer30 = PcFramePacer(PcFpsLimit.FPS_30)
        val pacer60 = PcFramePacer(PcFpsLimit.FPS_60)
        val pacer120 = PcFramePacer(PcFpsLimit.FPS_120)

        var rendered30 = 0
        var rendered60 = 0
        var rendered120 = 0
        // Simulate 1.0 real second in 1ms increments
        for (ms in 0L..1000L) {
            val ns = ms * 1_000_000L
            if (pacer30.shouldRenderFrame(ns)) rendered30++
            if (pacer60.shouldRenderFrame(ns)) rendered60++
            if (pacer120.shouldRenderFrame(ns)) rendered120++
        }
        assertTrue("30 FPS pacer rendered $rendered30 frames", rendered30 in 28..33)
        assertTrue("60 FPS pacer rendered $rendered60 frames", rendered60 in 57..64)
        assertTrue("120 FPS pacer rendered $rendered120 frames", rendered120 in 114..128)

        // Run identical 2.0-second gameplay scenario under 30, 60, and 120 FPS render loops
        data class RunSnapshot(val steps: Long, val scroll: Float, val roadSpeed: Float, val vehicleRemaining: Float)

        fun simulateAtRenderFps(fpsLimit: PcFpsLimit): RunSnapshot {
            val controller = createIsolatedController()
            try {
                controller.selectDifficulty(GameDifficulty.NORMAL)
                controller.selectRunner(FamilyCharacter.GIULY)
                controller.startGame()
                // Clear random spawns by keeping runner healthy & activating vehicle at t=0
                PcSimulationBridge.injectEntities(controller, emptyList(), clearInvulnerability = false)
                controller.activateOrDismountVehicle()

                val clock = FixedTimestepClock(fixedStepSec = 1f / 60f)
                val frames = fpsLimit.fps * 2 // exactly 2.0 real seconds
                val frameDt = 1f / fpsLimit.fps.toFloat()
                repeat(frames) {
                    clock.advance(frameDt) { fixedDt ->
                        PcSimulationBridge.keepRunnerHealthy(controller)
                        PcSimulationBridge.stepFixed(controller, fixedDt)
                    }
                }
                val s = controller.uiState.value
                return RunSnapshot(
                    steps = clock.totalStepsExecuted,
                    scroll = s.scrollOffset,
                    roadSpeed = PcSimulationBridge.effectiveRoadSpeed(controller),
                    vehicleRemaining = s.activeVehicleState.remainingSec
                )
            } finally {
                controller.close()
            }
        }

        val r30 = simulateAtRenderFps(PcFpsLimit.FPS_30)
        val r60 = simulateAtRenderFps(PcFpsLimit.FPS_60)
        val r120 = simulateAtRenderFps(PcFpsLimit.FPS_120)

        // Exact same 120 simulation steps across 30, 60, and 120 FPS
        assertEquals(120L, r30.steps)
        assertEquals(120L, r60.steps)
        assertEquals(120L, r120.steps)

        // Identical world scroll distance, road speed, and vehicle remaining time!
        assertEquals(r60.scroll, r30.scroll, 0.002f)
        assertEquals(r60.scroll, r120.scroll, 0.002f)
        assertEquals(r60.roadSpeed, r30.roadSpeed, 0.001f)
        assertEquals(r60.roadSpeed, r120.roadSpeed, 0.001f)
        assertEquals(r60.vehicleRemaining, r30.vehicleRemaining, 0.02f)
        assertEquals(r60.vehicleRemaining, r120.vehicleRemaining, 0.02f)
    }

    @Test
    fun spriteAnimationsCollisionsAudioProximityAndQuestionChallengePauseWorkCleanly() {
        // 1. All 6 authentic character & chaser rear 2x2 spritesheets decode cleanly
        for (runner in FamilyCharacter.playableRunners) {
            val bmp = SpriteSheet3DCache.getOrLoadBufferedImage(Perspective3DPc.runnerSpriteRes(runner), applyChromaKey = true)
            assertNotNull("Runner sheet missing for ${runner.displayName}", bmp)
            assertTrue(bmp!!.width >= 256 && bmp.height >= 256)
        }
        for (chaser in ChaserType.entries) {
            val bmp = SpriteSheet3DCache.getOrLoadBufferedImage(Perspective3DPc.chaserSpriteRes(chaser), applyChromaKey = true)
            assertNotNull("Chaser sheet missing for ${chaser.displayName}", bmp)
            assertTrue(bmp!!.width >= 256 && bmp.height >= 256)
        }

        // 2. 2x2 frame selector state transitions
        assertEquals(SpriteGridCell(0, 0), Perspective3DPc.selectRunnerSpriteFrame(0.5f, false, false, false))
        assertEquals(SpriteGridCell(1, 0), Perspective3DPc.selectRunnerSpriteFrame(4.2f, false, false, false))
        assertEquals(SpriteGridCell(0, 1), Perspective3DPc.selectRunnerSpriteFrame(0.5f, true, false, false))
        assertEquals(SpriteGridCell(1, 1), Perspective3DPc.selectRunnerSpriteFrame(0.5f, false, true, false))
        assertEquals(SpriteGridCell(0, 1), Perspective3DPc.selectChaserSpriteFrame(0.5f, false, true))
        assertEquals(SpriteGridCell(1, 1), Perspective3DPc.selectChaserSpriteFrame(0.5f, true, false))

        // 3. Collision, proximity tension audio, and Question Challenge freeze/timer
        val controller = createIsolatedController()
        try {
            controller.selectRunner(FamilyCharacter.GIULY)
            controller.selectChaser(ChaserType.LA_NUTRIOLOGA)
            controller.startGame()

            // Verify collision with injected obstacle impacts hit reaction / distance
            val beforeDist = controller.uiState.value.caroDistance
            val obstacle = RoadEntity(
                id = 999L,
                type = EntityType.CHORE_OBSTACLE,
                lane = controller.uiState.value.playerLane,
                y = 0.78f,
                isHighObstacle = false
            )
            PcSimulationBridge.injectEntities(controller, listOf(obstacle), clearInvulnerability = true)
            PcSimulationBridge.stepFixed(controller, 1f / 60f)
            val afterHit = controller.uiState.value
            assertTrue(
                "Collision must trigger hit reaction or close chaser distance",
                afterHit.playerHitReactionSec > 0f || afterHit.caroDistance < beforeDist
            )

            // Verify audio proximity tension reacts as chaser closes in
            PcSimulationBridge.setChaserDistance(controller, 14f)
            PcSimulationBridge.stepFixed(controller, 0.05f)
            assertTrue(
                "Proximity tension should rise when chaser is close",
                PcSimulationBridge.getProximityTension(controller) > 0.4f
            )

            // Verify Question Challenge pauses world completely while countdown advances
            PcSimulationBridge.triggerChaserAbility(controller)
            val pausedState = controller.uiState.value
            assertEquals(GamePhase.PAUSED_FOR_QUESTION, pausedState.phase)
            val challenge = pausedState.activeQuickChallenge
            assertNotNull("Expected active question challenge", challenge)
            val frozenScroll = pausedState.scrollOffset
            val frozenChaserDist = pausedState.caroDistance
            val initialTimer = challenge!!.remainingSec

            repeat(30) { PcSimulationBridge.stepFixed(controller, 1f / 60f) } // 0.5s
            val duringQuestion = controller.uiState.value
            assertEquals(GamePhase.PAUSED_FOR_QUESTION, duringQuestion.phase)
            assertEquals(frozenScroll, duringQuestion.scrollOffset, 0.0001f)
            assertEquals(frozenChaserDist, duringQuestion.caroDistance, 0.0001f)
            assertTrue(
                "Question timer must count down while race stays frozen",
                duringQuestion.activeQuickChallenge!!.remainingSec < initialTimer - 0.35f
            )

            // Answer via keyboard shortcut (1..3) and continue
            val correctKey = KeyEvent.VK_1 + challenge.correctIndex
            assertTrue(PcInputDispatcher.dispatchQuestionOptionKey(correctKey, controller))
            assertTrue(controller.uiState.value.activeQuickChallenge!!.isLocked)
            assertNotEquals(GamePhase.RUNNING, controller.uiState.value.phase)
            assertTrue(PcInputDispatcher.dispatch(PcGameAction.CONFIRM, controller))
            assertEquals(GamePhase.RESUMING, controller.uiState.value.phase)
        } finally {
            controller.close()
        }
    }
}
