package com.example.pc

import com.example.PcAssetCatalog
import com.example.R
import com.example.audio.FamilyVoiceEngine
import com.example.audio.GameAudioEngine
import com.example.audio.HeadlessAudioSink
import com.example.audio.MusicMood
import com.example.audio.SfxType
import com.example.audio.SynthVoiceContour
import com.example.audio.SyntheticOnlySpeechAdapter
import com.example.audio.VoiceReactionEvent
import com.example.data.GamePreferences
import com.example.data.PcSavePaths
import com.example.game.BossBattlePhase
import com.example.game.CampaignCatalog
import com.example.game.CharacterAbility
import com.example.game.ChaserType
import com.example.game.EntityType
import com.example.game.EscapeVehicleType
import com.example.game.FamilyCharacter
import com.example.game.GameDifficulty
import com.example.game.GamePhase
import com.example.game.GameRunMode
import com.example.game.OutfitStyle
import com.example.game.PcGameController
import com.example.game.QuestionChallengeOutcome
import com.example.game.RoadEntity
import com.example.game.VehicleRidePhase
import com.example.game.VehicleSkinStyle
import com.example.game.VehicleUpgradeStat
import com.example.ui.components.SpriteSheet3DCache
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets
import java.nio.file.Files

class PcStage1CoreTest {

    private fun createIsolatedController(
        saveDir: java.nio.file.Path = Files.createTempDirectory("cw_pc_test_"),
        audioSink: HeadlessAudioSink = HeadlessAudioSink()
    ): PcGameController {
        val prefs = GamePreferences(saveDir)
        val audio = GameAudioEngine(sinkFactory = { audioSink })
        val voices = FamilyVoiceEngine(audioEngine = audio, speechAdapter = SyntheticOnlySpeechAdapter())
        return PcGameController(
            preferences = prefs,
            audioEngine = audio,
            voiceEngine = voices,
            preloadSprites = false
        )
    }

    @Test
    fun `all 35 reused drawables, 6 rear sprite sheets with chroma-keying, and both TTF fonts load cleanly`() {
        assertEquals(35, PcAssetCatalog.drawablePaths.size)
        assertEquals(2, PcAssetCatalog.fontPaths.size)

        // Verify every cataloged drawable loads from classpath resources
        for ((resId, path) in PcAssetCatalog.drawablePaths) {
            val raw = SpriteSheet3DCache.getOrLoadRawArtwork(resId)
            assertNotNull("Expected resource '$path' (id=$resId) to load cleanly", raw)
            assertTrue("Expected positive width for $path", raw!!.width > 0)
            assertTrue("Expected positive height for $path", raw.height > 0)
        }

        // Verify all 6 rear 3D sprite sheets key cleanly (transparent corners + opaque character frames)
        val rearSheets = listOf(
            FamilyCharacter.GIULY.rearSpriteSheetRes,
            FamilyCharacter.LUDMA.rearSpriteSheetRes,
            FamilyCharacter.NESTOR.rearSpriteSheetRes,
            ChaserType.CARO.rearSpriteSheetRes,
            ChaserType.LA_NUTRIOLOGA.rearSpriteSheetRes,
            ChaserType.LA_CANIVARE.rearSpriteSheetRes
        )
        SpriteSheet3DCache.preload(rearSheets)
        for (resId in rearSheets) {
            assertNotNull("Expected cached ImageBitmap after preload for $resId", SpriteSheet3DCache.getCached(resId))
            val bmp = SpriteSheet3DCache.getOrLoadBufferedImage(resId, applyChromaKey = true)!!
            val w = bmp.width
            val h = bmp.height
            assertTrue("High-res rear sheet expected ($w x $h)", w >= 256 && h >= 256)
            assertEquals("Top-left corner must be transparent", 0, (bmp.getRGB(2, 2) ushr 24) and 0xFF)
            assertEquals("Bottom-right corner must be transparent", 0, (bmp.getRGB(w - 3, h - 3) ushr 24) and 0xFF)
            assertEquals("Center seam must be transparent", 0, (bmp.getRGB(w / 2, h / 2) ushr 24) and 0xFF)
        }

        // Verify Fredoka & Nunito TTF fonts load cleanly
        val fredoka = SpriteSheet3DCache.loadFont(R.font.fredoka)
        val nunito = SpriteSheet3DCache.loadFont(R.font.nunito)
        assertNotNull("Fredoka font must load", fredoka)
        assertNotNull("Nunito font must load", nunito)
        assertTrue("Fredoka bytes must be non-empty", (SpriteSheet3DCache.readFontBytes(R.font.fredoka)?.size ?: 0) > 10_000)
        assertTrue("Nunito bytes must be non-empty", (SpriteSheet3DCache.readFontBytes(R.font.nunito)?.size ?: 0) > 10_000)
    }

    @Test
    fun `pc save paths resolve to APPDATA CarreraWiFiPC on Windows and recover atomically from corrupted save`() = runBlocking {
        val winPath = PcSavePaths.resolveDefaultSaveDir(
            osName = "Windows 11",
            appDataEnv = "C:\\Users\\Nestor\\AppData\\Roaming",
            xdgDataHomeEnv = null,
            userHome = "C:\\Users\\Nestor"
        )
        assertTrue(
            "Windows save path must live inside %APPDATA%\\CarreraWiFiPC (got $winPath)",
            winPath.toString().replace('/', '\\').endsWith("AppData\\Roaming\\CarreraWiFiPC")
        )

        val tempDir = Files.createTempDirectory("cw_pc_atomic_")
        val prefs = GamePreferences(tempDir)
        prefs.saveRunAndMissionProgress(
            runScore = 480,
            runLevel = 4,
            runPhones = 22,
            coinsEarned = 240,
            deltaPhones = 22,
            deltaWifi = 3,
            deltaPowerUps = 2,
            deltaHomeRecharges = 1,
            deltaChores = 1,
            deltaScore = 480
        )
        prefs.setSelectedRunner(FamilyCharacter.NESTOR)
        prefs.setSelectedChaser(ChaserType.CARO)
        prefs.setGameDifficulty(GameDifficulty.HARD)
        assertTrue(prefs.upgradeVehicleStat(EscapeVehicleType.COMPACT_CAR, VehicleUpgradeStat.PROTECTION))
        assertTrue(prefs.unlockOrEquipVehicleSkin(EscapeVehicleType.BICYCLE, VehicleSkinStyle.NEON_PULSE))
        assertTrue(prefs.unlockAndEquipOutfit(FamilyCharacter.GIULY, OutfitStyle.NEON_GAMER))
        prefs.saveCampaignStageCompletion(
            chaser = ChaserType.CARO,
            stageNumber = 4,
            runScore = 550,
            totalCoinsEarned = 160,
            isBossDefeat = true,
            rewardBadgeId = ChaserType.CARO.bossSpec.rewardBadgeId
        )

        assertTrue("Primary save.json must exist", Files.exists(prefs.saveFile))
        assertTrue("Backup save.json.bak must exist after updates", Files.exists(prefs.backupFile))

        // Reload fresh instance from save.json
        val reloaded = GamePreferences(tempDir).currentRecords
        assertEquals(480, reloaded.bestScore)
        assertEquals(FamilyCharacter.NESTOR, reloaded.selectedRunner)
        assertEquals(ChaserType.CARO, reloaded.selectedChaser)
        assertEquals(GameDifficulty.HARD, reloaded.gameDifficulty)
        assertEquals(1, reloaded.vehicleUpgrades[EscapeVehicleType.COMPACT_CAR]?.protectionLevel)
        assertEquals(VehicleSkinStyle.NEON_PULSE, reloaded.vehicleUpgrades[EscapeVehicleType.BICYCLE]?.equippedSkin)
        assertEquals(4, reloaded.campaignProgressMap[ChaserType.CARO]?.highestStageCleared)
        assertTrue(ChaserType.CARO.bossSpec.rewardBadgeId in (reloaded.campaignProgressMap[ChaserType.CARO]?.unlockedRewards ?: emptySet()))

        // Simulate abrupt power loss corrupting save.json -> must auto-recover cleanly from save.json.bak
        Files.writeString(prefs.saveFile, "{corrupted_truncated_json", StandardCharsets.UTF_8)
        val recovered = GamePreferences(tempDir).currentRecords
        assertEquals("Recovered bestScore must match last valid backup", 480, recovered.bestScore)
        assertEquals("Recovered runner must match backup", FamilyCharacter.NESTOR, recovered.selectedRunner)
        assertEquals("Recovered chaser must match backup", ChaserType.CARO, recovered.selectedChaser)
        assertEquals("Recovered difficulty must match backup", GameDifficulty.HARD, recovered.gameDifficulty)
    }

    @Test
    fun `core gameplay supports universal runner-chaser combos, 3 campaigns, final bosses, and question pause freeze`() {
        val controller = createIsolatedController()
        try {
            // 1. Universal selection across all 3 runners and all 3 chasers
            controller.selectRunMode(GameRunMode.ENDLESS)
            controller.selectRunner(FamilyCharacter.GIULY)
            for (chaser in ChaserType.entries) {
                controller.selectChaser(chaser)
                controller.startGame()
                assertEquals(FamilyCharacter.GIULY, controller.uiState.value.selectedRunner)
                assertEquals(chaser, controller.uiState.value.activeChaser)

                // Trigger chaser special ability -> must pause completely for Question Challenge
                controller.triggerChaserSpecialAbilityNow()
                val paused = controller.uiState.value
                assertEquals(GamePhase.PAUSED_FOR_QUESTION, paused.phase)
                val challenge = paused.activeQuickChallenge
                assertNotNull("Expected active question challenge for $chaser", challenge)
                val entityPositionsBefore = paused.entities.map { it.id to it.y }
                val chaserDistBefore = paused.caroDistance

                // Stepping simulation while question is active must NOT move obstacles or chaser
                repeat(5) { controller.stepSimulationForTest(0.10f) }
                val whilePaused = controller.uiState.value
                assertEquals("Obstacles must stay frozen during question", entityPositionsBefore, whilePaused.entities.map { it.id to it.y })
                assertEquals("Chaser distance must stay frozen during question", chaserDistBefore, whilePaused.caroDistance, 0.001f)
                assertTrue("Question timer must count down while paused", whilePaused.activeQuickChallenge!!.remainingSec < challenge!!.remainingSec)

                // Answer correctly -> reward + clean RESUMING -> RUNNING
                val scoreBefore = whilePaused.score
                controller.answerQuickChallenge(challenge.correctIndex)
                assertEquals(QuestionChallengeOutcome.CORRECT, controller.uiState.value.activeQuickChallenge?.outcome)
                assertTrue("Correct answer must award points", controller.uiState.value.score > scoreBefore)
                controller.continueAfterQuestionFeedback()
                assertEquals(GamePhase.RESUMING, controller.uiState.value.phase)
                repeat(25) { controller.stepSimulationForTest(0.05f) }
                assertEquals(GamePhase.RUNNING, controller.uiState.value.phase)
                controller.returnToLobby()
            }

            // 2. Final boss victory across all 3 campaigns
            for (chaser in ChaserType.entries) {
                controller.startBossBattle(chaser)
                assertEquals(BossBattlePhase.INTRO, controller.uiState.value.bossState.phase)
                controller.advanceBossIntroToActiveForTest()
                assertEquals(BossBattlePhase.ACTIVE, controller.uiState.value.bossState.phase)
                controller.applyBossDamageForProgress(controller.uiState.value.bossState.resistanceMax)
                assertEquals(GamePhase.STAGE_VICTORY, controller.uiState.value.phase)
                assertEquals(BossBattlePhase.VICTORY, controller.uiState.value.bossState.phase)
                assertTrue(controller.uiState.value.stageVictorySummary?.isBossVictory == true)
                controller.returnToLobby()
            }
        } finally {
            controller.close()
        }
    }

    @Test
    fun `all 3 exclusive vehicles preserve unique mechanics, finite battery, and non-permanent invulnerability`() {
        val controller = createIsolatedController()
        try {
            assertEquals(EscapeVehicleType.ELECTRIC_SCOOTER, EscapeVehicleType.forRunner(FamilyCharacter.GIULY))
            assertEquals(EscapeVehicleType.BICYCLE, EscapeVehicleType.forRunner(FamilyCharacter.LUDMA))
            assertEquals(EscapeVehicleType.COMPACT_CAR, EscapeVehicleType.forRunner(FamilyCharacter.NESTOR))

            // Giuly: Electric Scooter + Stealth Mode coexist
            controller.selectRunMode(GameRunMode.ENDLESS)
            controller.selectRunner(FamilyCharacter.GIULY)
            controller.startGame()
            controller.activateOrDismountVehicle()
            controller.activateCharacterAbility()
            assertEquals(EscapeVehicleType.ELECTRIC_SCOOTER, controller.uiState.value.activeVehicleState.vehicle)
            assertEquals(VehicleRidePhase.MOUNTING, controller.uiState.value.activeVehicleState.phase)
            assertEquals(CharacterAbility.STEALTH_MODE, controller.uiState.value.activeAbility)
            controller.returnToLobby()

            // Néstor: Compact Car absorbs minor low obstacle via armor, still takes damage from high obstacle
            controller.selectRunner(FamilyCharacter.NESTOR)
            controller.startGame()
            controller.activateOrDismountVehicle()
            repeat(12) {
                controller.injectEntitiesForTest(emptyList(), clearInvulnerability = false)
                controller.stepSimulationForTest(0.04f)
            }
            assertEquals(2, controller.uiState.value.activeVehicleState.armorHitsRemaining)
            controller.injectEntitiesForTest(
                listOf(RoadEntity(id = 101L, type = EntityType.CHORE_OBSTACLE, lane = 1, y = 0.70f, height = 0.09f, label = "Escoba", isHighObstacle = false)),
                clearInvulnerability = true
            )
            controller.stepSimulationForTest(0.02f)
            assertEquals("Low obstacle consumes 1 car armor charge", 1, controller.uiState.value.activeVehicleState.armorHitsRemaining)

            val energyBeforeHigh = controller.uiState.value.energy
            controller.injectEntitiesForTest(
                listOf(RoadEntity(id = 102L, type = EntityType.CHORE_OBSTACLE, lane = 1, y = 0.70f, height = 0.09f, label = "Barrera Alta", isHighObstacle = true)),
                clearInvulnerability = true
            )
            controller.stepSimulationForTest(0.02f)
            assertTrue("Compact car must NOT grant permanent invulnerability against high barriers", controller.uiState.value.energy < energyBeforeHigh - 5f)
            controller.returnToLobby()

            // Ludma: Bicycle recovers battery on skilled jump dodge
            controller.selectRunner(FamilyCharacter.LUDMA)
            controller.startGame()
            controller.activateOrDismountVehicle()
            repeat(60) {
                controller.injectEntitiesForTest(emptyList(), clearInvulnerability = false)
                controller.stepSimulationForTest(0.04f)
            }
            val bikeBefore = controller.uiState.value.activeVehicleState.remainingSec
            controller.triggerJump()
            controller.stepSimulationForTest(0.05f)
            controller.injectEntitiesForTest(
                listOf(RoadEntity(id = 103L, type = EntityType.CHORE_OBSTACLE, lane = 1, y = 0.70f, height = 0.09f, label = "Cono", isHighObstacle = false)),
                clearInvulnerability = true
            )
            controller.stepSimulationForTest(0.02f)
            assertTrue("Bicycle jump dodge must recover battery", controller.uiState.value.activeVehicleState.remainingSec > bikeBefore + 0.5f)
        } finally {
            controller.close()
        }
    }

    @Test
    fun `desktop pcm audio engine renders stereo waveform and voice engine emits spanish reactions for all characters and chasers`() {
        val sink = HeadlessAudioSink()
        val audio = GameAudioEngine(sinkFactory = { sink })
        val voices = FamilyVoiceEngine(audioEngine = audio, speechAdapter = SyntheticOnlySpeechAdapter())
        try {
            audio.setForeground(true)
            audio.setMusicEnabled(true)
            audio.setSfxEnabled(true)
            audio.setVoicesEnabled(true)
            audio.updateMusicState(MusicMood.CITY_CHASE, level = 2, isCaroClose = true)
            audio.updateProximityTension(tension = 0.75f, pan = -0.5f, chaserToneIndex = 1)
            audio.playSfx(SfxType.SCOOTER_ZAP)
            audio.playSfx(SfxType.BIKE_BELL_RING)
            audio.playSfx(SfxType.CAR_HORN_HONK)
            audio.playChaserVocalStinger(222.0, isLaugh = true)

            // Wait briefly for IO mixer coroutine to synthesize stereo PCM chunks
            val deadline = System.currentTimeMillis() + 1500L
            while (sink.totalSamplesRendered < 2048L && System.currentTimeMillis() < deadline) {
                Thread.sleep(25L)
            }
            assertTrue("Desktop PCM mixer must synthesize stereo samples (${sink.totalSamplesRendered})", sink.totalSamplesRendered >= 2048L)
            assertTrue("Synthesized stereo PCM must contain non-zero audio energy (peak=${sink.peakAbsAmplitude})", sink.peakAbsAmplitude > 100)

            // Verify all runners & chasers produce Spanish voice reactions & vehicle reactions
            for (ch in FamilyCharacter.playableRunners) {
                val bubble = voices.triggerReaction(ch, VoiceReactionEvent.RUN_START, forceImmediate = true)
                assertNotNull("Expected voice bubble for ${ch.displayName}", bubble)
                assertTrue(bubble!!.text.isNotBlank())
            }
            for (chaser in ChaserType.entries) {
                val banter = voices.triggerChaserReaction(chaser, VoiceReactionEvent.CHASER_MOCK_TRIP, forceImmediate = true)
                assertNotNull("Expected mock trip voice bubble for ${chaser.displayName}", banter)
                assertEquals(SynthVoiceContour.GIGGLING, banter!!.emotion)
                for (veh in EscapeVehicleType.entries) {
                    val vehReact = voices.triggerChaserVehicleReaction(chaser, veh, forceImmediate = true)
                    assertNotNull("Expected vehicle reaction for $chaser/$veh", vehReact)
                    assertTrue(vehReact!!.text.isNotBlank())
                }
            }
        } finally {
            voices.release()
            audio.release()
        }
    }
}
