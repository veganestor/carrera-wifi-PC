package com.example.pc

import com.example.audio.FamilyVoiceEngine
import com.example.audio.GameAudioEngine
import com.example.audio.HeadlessAudioSink
import com.example.audio.SyntheticOnlySpeechAdapter
import com.example.data.GamePreferences
import com.example.game.AccessoryStyle
import com.example.game.CampaignCatalog
import com.example.game.ChaserType
import com.example.game.EntityType
import com.example.game.EscapeVehicleType
import com.example.game.FamilyCharacter
import com.example.game.GamePhase
import com.example.game.GameRunMode
import com.example.game.OutfitStyle
import com.example.game.PcGameController
import com.example.game.PcSimulationBridge
import com.example.game.RoadEntity
import com.example.game.VehicleSkinStyle
import com.example.game.VehicleUpgradeStat
import com.example.pc.engine.MasterVolumeAudioSink
import com.example.pc.engine.PcDesktopSettings
import com.example.pc.engine.PcFpsLimit
import com.example.pc.engine.PcGraphicsQuality
import com.example.pc.engine.PcResolutionPreset
import com.example.pc.engine.PcRunTelemetryTracker
import com.example.pc.engine.PcSettingsStore
import com.example.pc.engine.PcTelemetryStore
import com.example.pc.engine.PcWindowMode
import com.example.pc.input.JoystickSnapshot
import com.example.pc.input.PcControlBindings
import com.example.pc.input.PcGameAction
import com.example.pc.input.PcJoystickManager
import com.example.pc.input.SimulatedJoystickProvider
import com.example.pc.scenarios.PcScenarioRegistry
import com.example.pc.ui.MainMenuEntry
import com.example.pc.ui.PcScreen
import com.example.pc.ui.PcShopTransactionGuard
import com.example.pc.ui.PcStage3InputRouter
import com.example.pc.ui.PcUiNavigationState
import com.example.pc.ui.PendingShopPurchase
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.awt.event.KeyEvent
import java.nio.file.Files
import java.nio.file.Path

class PcStage3UiAndFlowTest {

    private data class TestHarness(
        val dir: Path,
        val prefs: GamePreferences,
        val controller: PcGameController,
        val sink: HeadlessAudioSink
    )

    private fun createIsolatedSetup(initialExtraCoins: Int = 0): TestHarness {
        val dir = Files.createTempDirectory("carrera_wifi_pc_stage3_test")
        val sink = HeadlessAudioSink()
        val prefs = GamePreferences(dir)
        if (initialExtraCoins > 0) {
            kotlinx.coroutines.runBlocking {
                prefs.saveRunAndMissionProgress(
                    runScore = 0,
                    runLevel = 1,
                    runPhones = 0,
                    coinsEarned = initialExtraCoins,
                    deltaPhones = 0,
                    deltaWifi = 0,
                    deltaPowerUps = 0,
                    deltaHomeRecharges = 0,
                    deltaChores = 0,
                    deltaScore = 0
                )
            }
        }
        val audio = GameAudioEngine(sinkFactory = { sink })
        val voices = FamilyVoiceEngine(audioEngine = audio, speechAdapter = SyntheticOnlySpeechAdapter())
        val controller = PcGameController(
            preferences = prefs,
            audioEngine = audio,
            voiceEngine = voices,
            preloadSprites = false
        )
        return TestHarness(dir, prefs, controller, sink)
    }

    @Test
    fun allElevenMainMenuOptionsNavigateAndReturnWithoutDeadEndsViaKeyboardAndJoystick() {
        val setup = createIsolatedSetup()
        val controller = setup.controller
        try {
            assertEquals(11, MainMenuEntry.entries.size)
            var nav = PcUiNavigationState()
            val settings = PcDesktopSettings()
            var exitRequested = false
            var fullscreenToggled = false

            // Visit every single menu destination via MainMenuEntry and confirm clean ESC back navigation
            for (entry in MainMenuEntry.entries) {
                if (entry.targetScreen == null) {
                    // Exit entry shows confirmation modal, ESC cancels cleanly
                    nav = nav.copy(showExitConfirmation = true)
                    assertTrue(nav.showExitConfirmation)
                    val handledEsc = PcStage3InputRouter.handleKeyPress(
                        awtKeyCode = KeyEvent.VK_ESCAPE,
                        navState = nav,
                        settings = settings,
                        controller = controller,
                        onUpdateNav = { nav = it },
                        onStartGameplay = { nav = nav.navigateTo(PcScreen.GAMEPLAY) },
                        onToggleFullscreen = { fullscreenToggled = true },
                        onRequestExit = { exitRequested = true }
                    )
                    assertTrue(handledEsc)
                    assertFalse(nav.showExitConfirmation)
                    assertFalse(exitRequested)
                } else {
                    nav = nav.navigateTo(entry.targetScreen)
                    assertEquals(entry.targetScreen, nav.currentScreen)
                    nav = nav.navigateBack()
                    assertEquals(PcScreen.MAIN_MENU, nav.currentScreen)
                }
            }

            // Verify keyboard cycling through Main Menu (Down/Up/Enter) + F11 fullscreen
            assertTrue(
                PcStage3InputRouter.handleKeyPress(
                    KeyEvent.VK_DOWN, nav, settings, controller,
                    onUpdateNav = { nav = it }, onStartGameplay = {}, onToggleFullscreen = {}, onRequestExit = {}
                )
            )
            assertEquals(MainMenuEntry.CAMPAIGNS, nav.focusedMainMenuEntry)
            assertTrue(
                PcStage3InputRouter.handleKeyPress(
                    KeyEvent.VK_ENTER, nav, settings, controller,
                    onUpdateNav = { nav = it }, onStartGameplay = {}, onToggleFullscreen = {}, onRequestExit = {}
                )
            )
            assertEquals(PcScreen.CAMPAIGNS, nav.currentScreen)

            // Verify F11 toggles fullscreen globally
            assertTrue(
                PcStage3InputRouter.handleKeyPress(
                    KeyEvent.VK_F11, nav, settings, controller,
                    onUpdateNav = { nav = it }, onStartGameplay = {}, onToggleFullscreen = { fullscreenToggled = true }, onRequestExit = {}
                )
            )
            assertTrue(fullscreenToggled)

            // Verify simulated joystick navigates back to Main Menu and enters Scenarios
            val simJoy = SimulatedJoystickProvider()
            val joyMgr = PcJoystickManager(simJoy)
            simJoy.connect("Mando Simulado Etapa 3")
            joyMgr.pollActions()

            // Press B / Back to return from Campaigns -> Main Menu
            simJoy.setSnapshot(JoystickSnapshot(connected = true, deviceName = "Mando Simulado Etapa 3", buttonB = true))
            joyMgr.pollActions().forEach { act ->
                PcStage3InputRouter.handleJoystickAction(
                    act, nav, controller,
                    onUpdateNav = { nav = it },
                    onStartGameplay = { nav = nav.navigateTo(PcScreen.GAMEPLAY) },
                    onToggleFullscreen = {}
                )
            }
            assertEquals(PcScreen.MAIN_MENU, nav.currentScreen)

            // Move right 3 times (CAMPAIGNS -> RUNNERS -> CHASERS -> SCENARIOS) and confirm with A
            repeat(3) {
                simJoy.setSnapshot(JoystickSnapshot(connected = true, deviceName = "Mando Simulado Etapa 3", axisX = 0.9f))
                joyMgr.pollActions().forEach { act ->
                    PcStage3InputRouter.handleJoystickAction(act, nav, controller, { nav = it }, {}, {})
                }
                simJoy.setSnapshot(JoystickSnapshot(connected = true, deviceName = "Mando Simulado Etapa 3", axisX = 0f))
                joyMgr.pollActions()
            }
            assertEquals(MainMenuEntry.SCENARIOS, nav.focusedMainMenuEntry)
            simJoy.setSnapshot(JoystickSnapshot(connected = true, deviceName = "Mando Simulado Etapa 3", buttonA = true))
            joyMgr.pollActions().forEach { act ->
                PcStage3InputRouter.handleJoystickAction(act, nav, controller, { nav = it }, {}, {})
            }
            assertEquals(PcScreen.SCENARIOS, nav.currentScreen)
        } finally {
            controller.close()
        }
    }

    @Test
    fun runnersChasersCampaignsBossesAndScenariosWorkIndependently() {
        val setup = createIsolatedSetup()
        val dir = setup.dir
        val controller = setup.controller
        val settingsStore = PcSettingsStore(dir)
        try {
            // Independent combinations: zero forced runner-chaser lock
            controller.selectRunner(FamilyCharacter.NESTOR)
            controller.selectChaser(ChaserType.LA_NUTRIOLOGA)
            assertEquals(FamilyCharacter.NESTOR, controller.uiState.value.selectedRunner)
            assertEquals(ChaserType.LA_NUTRIOLOGA, controller.uiState.value.selectedChaser)

            controller.selectRunner(FamilyCharacter.LUDMA)
            controller.selectChaser(ChaserType.CARO)
            assertEquals(FamilyCharacter.LUDMA, controller.uiState.value.selectedRunner)
            assertEquals(ChaserType.CARO, controller.uiState.value.selectedChaser)

            controller.selectRunner(FamilyCharacter.GIULY)
            controller.selectChaser(ChaserType.LA_CANIVARE)
            assertEquals(FamilyCharacter.GIULY, controller.uiState.value.selectedRunner)
            assertEquals(ChaserType.LA_CANIVARE, controller.uiState.value.selectedChaser)

            // Verify all 3 campaigns have 4 stages and unique final bosses
            assertEquals(3, ChaserType.entries.size)
            ChaserType.entries.forEach { chaser ->
                val def = CampaignCatalog.forChaser(chaser)
                assertEquals(4, def.stages.size)
                assertTrue(def.stages.last().isBossStage)
                assertNotNull(def.boss)
            }

            // Select and persist all 4 scenarios cleanly
            val allScenarios = PcScenarioRegistry.all()
            assertEquals(4, allScenarios.size)
            for (spec in allScenarios) {
                settingsStore.updateBlocking { it.copy(selectedScenarioId = spec.id) }
                controller.selectWeatherPreference(spec.audioMoodProfile.weatherPreferenceHint)
                assertEquals(spec.id, PcSettingsStore(dir).current.selectedScenarioId)
            }
        } finally {
            controller.close()
        }
    }

    @Test
    fun shopPurchasesPreventDuplicatesAndDoubleChargesAndSyncInventory() {
        val setup = createIsolatedSetup(initialExtraCoins = 500)
        val controller = setup.controller
        try {
            Thread.sleep(60)
            val startCoins = controller.uiState.value.coins
            assertTrue("Expected seeded coins >= 500, got $startCoins", startCoins >= 500)

            // 1. Purchase Outfit (NEON_GAMER, price 50)
            val buyOutfit = PendingShopPurchase.BuyOutfit(FamilyCharacter.GIULY, OutfitStyle.NEON_GAMER)
            val (ok1, _) = PcShopTransactionGuard.executeConfirmedPurchase(buyOutfit, controller)
            assertTrue(ok1)
            assertEquals(startCoins - OutfitStyle.NEON_GAMER.price, controller.uiState.value.coins)
            assertTrue(OutfitStyle.NEON_GAMER.id in controller.uiState.value.unlockedItemIds)
            assertEquals(OutfitStyle.NEON_GAMER, controller.uiState.value.loadoutFor(FamilyCharacter.GIULY).outfit)

            // Attempt duplicate purchase -> must NOT double-charge!
            val coinsAfterOutfit = controller.uiState.value.coins
            val (dupOk, _) = PcShopTransactionGuard.executeConfirmedPurchase(buyOutfit, controller)
            assertFalse(dupOk)
            assertEquals(coinsAfterOutfit, controller.uiState.value.coins)
            Thread.sleep(40)

            // 2. Purchase Accessory (COOL_SHADES, price 40)
            val buyAcc = PendingShopPurchase.BuyAccessory(FamilyCharacter.NESTOR, AccessoryStyle.COOL_SHADES)
            val (ok2, _) = PcShopTransactionGuard.executeConfirmedPurchase(buyAcc, controller)
            assertTrue(ok2)
            assertEquals(coinsAfterOutfit - AccessoryStyle.COOL_SHADES.price, controller.uiState.value.coins)
            assertEquals(AccessoryStyle.COOL_SHADES, controller.uiState.value.loadoutFor(FamilyCharacter.NESTOR).accessory)
            Thread.sleep(40)

            // 3. Purchase Vehicle Skin (NEON_PULSE, price 75) + duplicate protection
            val coinsBeforeSkin = controller.uiState.value.coins
            val buySkin = PendingShopPurchase.BuyVehicleSkin(EscapeVehicleType.ELECTRIC_SCOOTER, VehicleSkinStyle.NEON_PULSE)
            val (ok3, _) = PcShopTransactionGuard.executeConfirmedPurchase(buySkin, controller)
            assertTrue(ok3)
            assertEquals(coinsBeforeSkin - VehicleSkinStyle.NEON_PULSE.price, controller.uiState.value.coins)
            val coinsAfterSkin = controller.uiState.value.coins
            val (dupSkinOk, _) = PcShopTransactionGuard.executeConfirmedPurchase(buySkin, controller)
            assertFalse(dupSkinOk)
            assertEquals(coinsAfterSkin, controller.uiState.value.coins)
            Thread.sleep(40)

            // 4. Purchase Vehicle Upgrade Lv.1 (price 45) + stale duplicate attempt blocked
            val upgradeCost = VehicleUpgradeStat.ENERGY_CAPACITY.costForNextLevel(0)!!
            val buyUpg = PendingShopPurchase.BuyVehicleUpgrade(
                EscapeVehicleType.ELECTRIC_SCOOTER,
                VehicleUpgradeStat.ENERGY_CAPACITY,
                nextLevel = 1,
                price = upgradeCost
            )
            val (ok4, _) = PcShopTransactionGuard.executeConfirmedPurchase(buyUpg, controller)
            assertTrue(ok4)
            assertEquals(1, controller.uiState.value.vehicleUpgradeFor(EscapeVehicleType.ELECTRIC_SCOOTER).energyLevel)
            val coinsAfterUpg = controller.uiState.value.coins
            assertEquals(coinsAfterSkin - upgradeCost, coinsAfterUpg)

            // Re-submitting same level-1 upgrade is rejected with zero double-charge
            val (dupUpgOk, _) = PcShopTransactionGuard.executeConfirmedPurchase(buyUpg, controller)
            assertFalse(dupUpgOk)
            assertEquals(coinsAfterUpg, controller.uiState.value.coins)

            // Achievement-exclusive outfit cannot be bought with coins
            val exclusiveBuy = PendingShopPurchase.BuyOutfit(FamilyCharacter.GIULY, OutfitStyle.GOLDEN_CHAMPION)
            val (exclOk, _) = PcShopTransactionGuard.executeConfirmedPurchase(exclusiveBuy, controller)
            assertFalse(exclOk)
            assertEquals(coinsAfterUpg, controller.uiState.value.coins)
        } finally {
            controller.close()
        }
    }

    @Test
    fun realTelemetryStatisticsTrackRunsDistanceVehiclesVictoryDefeatAndPersist() {
        val setup = createIsolatedSetup()
        val dir = setup.dir
        val controller = setup.controller
        val telemetryStore = PcTelemetryStore(dir)
        val tracker = PcRunTelemetryTracker(telemetryStore)
        try {
            // Starts cleanly at zero — zero fabricated statistics!
            assertEquals(0L, telemetryStore.current.totalDistanceMeters)
            assertEquals(0, telemetryStore.current.totalRunsPlayed)
            assertEquals(0, telemetryStore.current.totalVictories)
            assertEquals(0, telemetryStore.current.totalDefeats)

            // Run 1: Boss battle victory with Giuly + Scooter activation
            controller.selectRunner(FamilyCharacter.GIULY)
            controller.selectChaser(ChaserType.LA_NUTRIOLOGA)
            controller.startBossBattle(ChaserType.LA_NUTRIOLOGA)
            tracker.observe(controller.uiState.value, PcScenarioRegistry.BARRIO_SOLEADO.id)

            PcSimulationBridge.advanceBossIntro(controller)
            controller.activateOrDismountVehicle()
            repeat(60) {
                PcSimulationBridge.keepRunnerHealthy(controller)
                PcSimulationBridge.stepFixed(controller, 1f / 60f)
                tracker.observe(controller.uiState.value, PcScenarioRegistry.BARRIO_SOLEADO.id)
            }
            // Defeat boss -> STAGE_VICTORY
            PcSimulationBridge.applyBossDamage(controller, 500)
            PcSimulationBridge.stepFixed(controller, 1f / 60f)
            tracker.observe(controller.uiState.value, PcScenarioRegistry.BARRIO_SOLEADO.id)

            assertEquals(GamePhase.STAGE_VICTORY, controller.uiState.value.phase)
            assertTrue("Real distance must be > 0 meters", telemetryStore.current.totalDistanceMeters > 0L)
            assertEquals(1, telemetryStore.current.totalVictories)
            assertEquals(0, telemetryStore.current.totalDefeats)
            assertEquals(1, telemetryStore.current.runsForRunner(FamilyCharacter.GIULY))
            assertEquals(1, telemetryStore.current.activationsForVehicle(EscapeVehicleType.ELECTRIC_SCOOTER))

            // Reload from disk (simulating app restart) and confirm persistence
            val reloaded = PcTelemetryStore(dir)
            assertEquals(telemetryStore.current.totalDistanceMeters, reloaded.current.totalDistanceMeters)
            assertEquals(1, reloaded.current.totalVictories)
            assertEquals(1, reloaded.current.runsForRunner(FamilyCharacter.GIULY))
            assertEquals(1, reloaded.current.activationsForVehicle(EscapeVehicleType.ELECTRIC_SCOOTER))
        } finally {
            controller.close()
        }
    }

    @Test
    fun settingsMasterVolumeAudioTogglesPauseQuestionFreezeAndDefeatFlowPersistCleanly() {
        val setup = createIsolatedSetup()
        val dir = setup.dir
        val controller = setup.controller
        val settingsStore = PcSettingsStore(dir)
        try {
            // 1. Verify MasterVolumeAudioSink scales PCM output cleanly
            val rawSink = HeadlessAudioSink()
            var vol = 0.5f
            val scaledSink = MasterVolumeAudioSink(rawSink) { vol }
            scaledSink.open(22050, 2, 4096)
            val samples = shortArrayOf(10000, -10000, 20000, -20000)
            scaledSink.write(samples, samples.size)
            assertTrue("50% master volume should halve peak amplitude (~10000)", rawSink.peakAbsAmplitude in 9995..10005)
            vol = 0f
            val mutedSink = HeadlessAudioSink()
            val zeroSink = MasterVolumeAudioSink(mutedSink) { vol }
            zeroSink.open(22050, 2, 4096)
            zeroSink.write(samples, samples.size)
            assertEquals(0, mutedSink.peakAbsAmplitude)

            // 2. Persist full settings and confirm reload after restart
            val remapped = PcControlBindings.remap(PcControlBindings.defaultBindings(), PcGameAction.JUMP, KeyEvent.VK_W).updatedBindings
            settingsStore.updateBlocking {
                it.copy(
                    resolution = PcResolutionPreset.FHD_1920X1080,
                    windowMode = PcWindowMode.FULLSCREEN,
                    fpsLimit = PcFpsLimit.FPS_120,
                    graphicsQuality = PcGraphicsQuality.LOW,
                    masterVolume = 0.65f,
                    joystickEnabled = false,
                    joystickDeadzone = 0.42f,
                    keyBindings = remapped
                )
            }
            controller.toggleMusic()
            controller.toggleSound()
            controller.toggleVoices()

            val reloadedSettings = PcSettingsStore(dir).current
            assertEquals(PcResolutionPreset.FHD_1920X1080, reloadedSettings.resolution)
            assertEquals(PcWindowMode.FULLSCREEN, reloadedSettings.windowMode)
            assertEquals(PcFpsLimit.FPS_120, reloadedSettings.fpsLimit)
            assertEquals(PcGraphicsQuality.LOW, reloadedSettings.graphicsQuality)
            assertEquals(0.65f, reloadedSettings.masterVolume, 0.001f)
            assertFalse(reloadedSettings.joystickEnabled)
            assertEquals(0.42f, reloadedSettings.joystickDeadzone, 0.001f)
            assertEquals(KeyEvent.VK_W, reloadedSettings.keyBindings[PcGameAction.JUMP])
            assertFalse(controller.uiState.value.musicEnabled)
            assertFalse(controller.uiState.value.soundEnabled)
            assertFalse(controller.uiState.value.voicesEnabled)

            // 3. Missions & Achievements lists populated with real definitions
            assertTrue(controller.uiState.value.dailyMissions.isNotEmpty())
            assertTrue(controller.uiState.value.achievements.isNotEmpty())

            // 4. Live gameplay Pause -> Resume -> Question Freeze -> Answer -> Defeat (GAME_OVER)
            controller.selectRunMode(GameRunMode.ENDLESS)
            controller.startGame()
            assertEquals(GamePhase.RUNNING, controller.uiState.value.phase)

            controller.pauseGame()
            assertEquals(GamePhase.PAUSED, controller.uiState.value.phase)
            controller.resumeGame()
            assertEquals(GamePhase.RUNNING, controller.uiState.value.phase)

            // Question challenge pauses world completely
            PcSimulationBridge.triggerChaserAbility(controller)
            assertEquals(GamePhase.PAUSED_FOR_QUESTION, controller.uiState.value.phase)
            val q = controller.uiState.value.activeQuickChallenge!!
            val scrollBeforeQ = controller.uiState.value.scrollOffset
            repeat(20) { PcSimulationBridge.stepFixed(controller, 1f / 60f) }
            assertEquals(scrollBeforeQ, controller.uiState.value.scrollOffset, 0.0001f)
            assertTrue(controller.uiState.value.activeQuickChallenge!!.remainingSec < q.remainingSec)
            controller.answerQuickChallenge(q.correctIndex)
            controller.continueAfterQuestionFeedback()
            repeat(90) { PcSimulationBridge.stepFixed(controller, 1f / 60f) }
            assertEquals(GamePhase.RUNNING, controller.uiState.value.phase)

            // Exhaust lives via repeated chaser catches / obstacle hits to verify real GAME_OVER transition
            var safety = 0
            while (controller.uiState.value.phase != GamePhase.GAME_OVER && safety < 60) {
                val cur = controller.uiState.value
                when (cur.phase) {
                    GamePhase.GROUNDED_CHORE -> {
                        repeat(cur.currentChore.requiredTaps + 2) { controller.tapHouseChore() }
                        controller.resumeAfterChore()
                    }
                    GamePhase.PAUSED_FOR_QUESTION -> {
                        val activeQ = cur.activeQuickChallenge
                        if (activeQ != null && !activeQ.isLocked) {
                            controller.answerQuickChallenge(activeQ.correctIndex)
                        }
                        controller.continueAfterQuestionFeedback()
                    }
                    GamePhase.RESUMING -> {
                        repeat(40) { PcSimulationBridge.stepFixed(controller, 1f / 60f) }
                    }
                    else -> {
                        PcSimulationBridge.setChaserDistance(controller, 0.2f)
                        PcSimulationBridge.injectEntities(
                            controller,
                            listOf(RoadEntity(id = 5000L + safety, type = EntityType.CHORE_OBSTACLE, lane = controller.uiState.value.playerLane, y = 0.78f)),
                            clearInvulnerability = true
                        )
                        PcSimulationBridge.stepFixed(controller, 0.05f)
                    }
                }
                safety++
            }
            assertEquals(GamePhase.GAME_OVER, controller.uiState.value.phase)
        } finally {
            controller.close()
        }
    }
}
