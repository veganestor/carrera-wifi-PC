package com.example.pc

import com.example.PcAssetCatalog
import com.example.data.GamePreferences
import com.example.data.PcSavePaths
import com.example.game.ChaserType
import com.example.game.FamilyCharacter
import com.example.pc.engine.PcAppReleaseInfo
import com.example.pc.engine.PcSaveMigrationManager
import com.example.pc.engine.PcSettingsStore
import com.example.pc.engine.PcTelemetryStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths

/**
 * Etapa 4 — Validación automatizada de empaquetado Windows x64,
 * resolución de rutas seguras fuera del directorio de instalación,
 * migración no destructiva entre versiones (1.0.0 -> 1.1.0),
 * integridad del ícono .ico, script Inno Setup y workflow de GitHub Actions.
 */
class PcStage4PackagingAndMigrationTest {

    @Test
    fun windowsSafeSaveDirectoryResolvesOutsideInstallFolder() {
        val withAppData = PcSaveMigrationManager.resolveWindowsSafeSaveDir(
            osName = "Windows 11",
            appDataEnv = "C:\\Users\\Nestor\\AppData\\Roaming",
            xdgDataHomeEnv = null,
            userHome = "C:\\Users\\Nestor"
        )
        val withAppDataStr = withAppData.toString().replace('/', '\\')
        assertTrue(
            "Debe resolver %APPDATA%\\CarreraWiFiPC: $withAppDataStr",
            withAppDataStr.endsWith("AppData\\Roaming\\CarreraWiFiPC")
        )

        val fallbackNoEnv = PcSaveMigrationManager.resolveWindowsSafeSaveDir(
            osName = "Windows 10",
            appDataEnv = "",
            xdgDataHomeEnv = null,
            userHome = "C:\\Users\\Nestor"
        )
        val fallbackStr = fallbackNoEnv.toString().replace('/', '\\')
        assertTrue(
            "Sin APPDATA debe caer en %USERPROFILE%\\AppData\\Roaming\\CarreraWiFiPC: $fallbackStr",
            fallbackStr.endsWith("AppData\\Roaming\\CarreraWiFiPC")
        )
        assertFalse(
            "La ruta de guardado no debe quedar bajo Program Files",
            fallbackStr.contains("Program Files", ignoreCase = true)
        )
    }

    @Test
    fun legacySaveSettingsAndStatsMigrateSafelyWithPreMigrationBackups() = runBlocking {
        val tempDir = Files.createTempDirectory("cwifi_stage4_legacy_mig_")
        try {
            // 1. Legacy v0 save.json (sin schemaVersion ni controlSizeModeId)
            val legacySaveJson = """
                {
                  "bestScore": 14500,
                  "bestLevel": 7,
                  "bestPhones": 28,
                  "coins": 3250,
                  "selectedRunnerName": "LUDMA",
                  "selectedChaserId": "la_canivare",
                  "unlockedItemIds": ["outfit_original", "acc_none", "outfit_sport"],
                  "unlockedVehicleSkinIds": ["classic", "neon_pulse"],
                  "campaignProgressByChaser": {
                    "la_canivare": {
                      "highestStageCleared": 3,
                      "missionsCompleted": 5,
                      "bossDefeats": 1,
                      "bestScore": 14500,
                      "totalCoinsEarned": 2200,
                      "unlockedRewards": ["badge_canivare_1"]
                    }
                  }
                }
            """.trimIndent()
            Files.writeString(tempDir.resolve(PcSavePaths.SAVE_FILE_NAME), legacySaveJson, StandardCharsets.UTF_8)

            // 2. Legacy pc_settings.json (sin schemaVersion ni masterVolume)
            val legacySettingsJson = """
                {
                  "resolutionId": "1920x1080",
                  "windowModeId": "fullscreen",
                  "graphicsQualityId": "ultra",
                  "selectedScenarioId": "atardecer_dorado"
                }
            """.trimIndent()
            Files.writeString(tempDir.resolve("pc_settings.json"), legacySettingsJson, StandardCharsets.UTF_8)

            // 3. Legacy pc_stats.json (sin totalDistanceMeters ni schemaVersion)
            val legacyStatsJson = """
                {
                  "totalRunsPlayed": 12,
                  "totalVictories": 4,
                  "totalCoinsEarned": 6400
                }
            """.trimIndent()
            Files.writeString(tempDir.resolve("pc_stats.json"), legacyStatsJson, StandardCharsets.UTF_8)

            val report = PcSaveMigrationManager.ensureMigrated(tempDir, targetAppVersion = "1.0.0")
            assertEquals("1.0.0", report.currentAppVersion)
            assertTrue("Debe migrar save.json", report.migratedFiles.contains(PcSavePaths.SAVE_FILE_NAME))
            assertTrue("Debe migrar pc_settings.json", report.migratedFiles.contains("pc_settings.json"))
            assertTrue("Debe crear respaldos previos en backups/", report.backupsCreated.size >= 2)
            for (backup in report.backupsCreated) {
                assertTrue("Archivo de respaldo debe existir: $backup", Files.exists(backup))
            }

            // Verificar que GamePreferences, PcSettingsStore y PcTelemetryStore cargan el 100% intacto
            val prefs = GamePreferences(tempDir)
            val records = prefs.recordsFlow.first()
            assertEquals(14500, records.bestScore)
            assertEquals(7, records.bestLevel)
            assertEquals(28, records.bestPhones)
            assertEquals(3250, records.coins)
            assertEquals(FamilyCharacter.LUDMA, records.selectedRunner)
            assertEquals(ChaserType.LA_CANIVARE, records.selectedChaser)
            assertTrue(records.unlockedItemIds.contains("outfit_sport"))
            assertTrue(records.unlockedVehicleSkinIds.contains("neon_pulse"))
            assertEquals(3, records.campaignProgressMap[ChaserType.LA_CANIVARE]?.highestStageCleared)
            assertEquals(1, records.campaignProgressMap[ChaserType.LA_CANIVARE]?.bossDefeats)

            val settings = PcSettingsStore(tempDir).current
            assertEquals("atardecer_dorado", settings.selectedScenarioId)
            assertEquals(1.0f, settings.masterVolume, 0.001f)

            val stats = PcTelemetryStore(tempDir).current
            assertEquals(12, stats.totalRunsPlayed)
            assertEquals(4, stats.totalVictories)
            assertEquals(6400, stats.totalCoinsEarned)
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }

    @Test
    fun upgradeFrom100To110PreservesAllDataAndTracksVersionHistory() = runBlocking {
        val tempDir = Files.createTempDirectory("cwifi_stage4_upgrade_")
        try {
            // Simular instalación y uso en v1.0.0
            PcSaveMigrationManager.ensureMigrated(tempDir, targetAppVersion = "1.0.0")
            val prefsV1 = GamePreferences(tempDir)
            prefsV1.saveRunAndMissionProgress(
                runScore = 7777,
                runLevel = 5,
                runPhones = 14,
                coinsEarned = 1234,
                deltaPhones = 14,
                deltaWifi = 4,
                deltaPowerUps = 3,
                deltaHomeRecharges = 2,
                deltaChores = 5,
                deltaScore = 7777,
                chaserForCampaignScore = ChaserType.LA_NUTRIOLOGA
            )
            val coinsAfterV1 = prefsV1.currentRecords.coins

            // Simular actualización a v1.1.0 sin borrar %APPDATA%\CarreraWiFiPC
            val upgradeReport = PcSaveMigrationManager.ensureMigrated(tempDir, targetAppVersion = "1.1.0")
            assertEquals("1.0.0", upgradeReport.previousAppVersion)
            assertEquals("1.1.0", upgradeReport.currentAppVersion)

            val metaRaw = Files.readString(tempDir.resolve(PcSaveMigrationManager.VERSION_META_FILE), StandardCharsets.UTF_8)
            assertTrue(metaRaw.contains("1.0.0"))
            assertTrue(metaRaw.contains("1.1.0"))

            val prefsV11 = GamePreferences(tempDir)
            val recordsAfter = prefsV11.recordsFlow.first()
            assertEquals(7777, recordsAfter.bestScore)
            assertEquals(5, recordsAfter.bestLevel)
            assertEquals(coinsAfterV1, recordsAfter.coins)
            assertEquals(7777, recordsAfter.campaignProgressMap[ChaserType.LA_NUTRIOLOGA]?.bestScore)
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }

    @Test
    fun futureSchemaVersionIsNeverDowngradedOrWiped() {
        val tempDir = Files.createTempDirectory("cwifi_stage4_future_")
        try {
            val futureSave = """{"schemaVersion":99,"bestScore":99999,"coins":88888,"futureField":"keep_me"}"""
            val saveFile = tempDir.resolve(PcSavePaths.SAVE_FILE_NAME)
            Files.writeString(saveFile, futureSave, StandardCharsets.UTF_8)

            val report = PcSaveMigrationManager.ensureMigrated(tempDir, targetAppVersion = PcAppReleaseInfo.APP_VERSION)
            assertFalse("No debe migrar ni degradar un esquema futuro", report.migratedFiles.contains(PcSavePaths.SAVE_FILE_NAME))

            val afterRaw = Files.readString(saveFile, StandardCharsets.UTF_8)
            val parsed = Json.parseToJsonElement(afterRaw).jsonObject
            assertEquals(99, parsed["schemaVersion"]!!.jsonPrimitive.int)
            assertEquals("keep_me", parsed["futureField"]!!.jsonPrimitive.content)
        } finally {
            tempDir.toFile().deleteRecursively()
        }
    }

    @Test
    fun packagingAssetsInnoSetupAndWindowsWorkflowAreCompleteAndHonest() {
        val pcRoot: Path = Paths.get("").toAbsolutePath()
        val icoPath = pcRoot.resolve("packaging/icons/carrera_wifi_pc.ico")
        val pngPath = pcRoot.resolve("packaging/icons/carrera_wifi_pc.png")
        val issPath = pcRoot.resolve("packaging/windows/CarreraWiFiPC.iss")
        val ps1Path = pcRoot.resolve("packaging/windows/build-windows-installer.ps1")
        val guidePath = pcRoot.resolve("INSTALACION_WINDOWS.md")
        val workflowPath = pcRoot.resolve("../.github/workflows/pc-windows-release.yml").normalize()

        // 1. Validar cabecera binaria real de archivo Windows ICO (00 00 01 00) y multi-tamaño
        assertTrue("Debe existir carrera_wifi_pc.ico", Files.exists(icoPath))
        val icoBytes = Files.readAllBytes(icoPath)
        assertTrue("Ícono .ico demasiado pequeño", icoBytes.size > 4096)
        assertEquals(0, icoBytes[0].toInt())
        assertEquals(0, icoBytes[1].toInt())
        assertEquals(1, icoBytes[2].toInt())
        assertEquals(0, icoBytes[3].toInt())
        val iconCount = (icoBytes[4].toInt() and 0xFF) or ((icoBytes[5].toInt() and 0xFF) shl 8)
        assertTrue("El .ico debe incluir múltiples resoluciones (actual=$iconCount)", iconCount >= 5)

        assertTrue("Debe existir carrera_wifi_pc.png", Files.exists(pngPath))
        assertTrue("Debe existir build-windows-installer.ps1", Files.exists(ps1Path))
        assertTrue("Debe existir INSTALACION_WINDOWS.md", Files.exists(guidePath))

        // 2. Validar script Inno Setup 6
        assertTrue("Debe existir CarreraWiFiPC.iss", Files.exists(issPath))
        val issText = Files.readString(issPath, StandardCharsets.UTF_8)
        assertTrue(issText.contains("Carrera WiFi – Edición PC"))
        assertTrue(issText.contains("8E4B7C2A-9D31-4F62-B5C8-2D4E9A7F1034"))
        assertTrue(issText.contains("ArchitecturesAllowed=x64compatible"))
        assertTrue(issText.contains("DisableDirPage=no"))
        assertTrue(issText.contains("desktopicon"))
        assertTrue(issText.contains("uninstallexe"))
        assertTrue(issText.contains("{userappdata}\\CarreraWiFiPC"))
        assertFalse(
            "No debe declarar SignTool falso sin certificado real",
            issText.lines().any { it.trimStart().startsWith("SignTool=", ignoreCase = true) }
        )

        // 3. Validar workflow GitHub Actions windows-latest
        assertTrue("Debe existir .github/workflows/pc-windows-release.yml", Files.exists(workflowPath))
        val wfText = Files.readString(workflowPath, StandardCharsets.UTF_8)
        assertTrue(wfText.contains("runs-on: windows-latest"))
        assertTrue(wfText.contains("java-version: \"21\""))
        assertTrue(wfText.contains("ISCC.exe"))
        assertTrue(wfText.contains("actions/upload-artifact@v4"))
        assertTrue(wfText.contains("--verify-install"))
    }

    @Test
    fun cliVerifyInstallAndVersionReportWorkWithoutExternalDevPaths() {
        val tempReport = Files.createTempFile("cwifi_verify_report_", ".txt")
        val tempVersion = Files.createTempFile("cwifi_version_report_", ".txt")
        try {
            main(arrayOf("--version", "--verify-report=$tempVersion"))
            val versionOut = Files.readString(tempVersion, StandardCharsets.UTF_8).trim()
            assertEquals("${PcAppReleaseInfo.COMMERCIAL_NAME} v${PcAppReleaseInfo.APP_VERSION}", versionOut)

            main(arrayOf("--verify-install", "--verify-report=$tempReport"))
            val verifyOut = Files.readString(tempReport, StandardCharsets.UTF_8)
            assertTrue(verifyOut.contains("Verificacion de empaquetado/arranque OK (strict=true)"))
            assertTrue(verifyOut.contains("Recursos graficos verificados: ${PcAssetCatalog.drawablePaths.size}"))
            assertTrue(verifyOut.contains("Tipografias: ${PcAssetCatalog.fontPaths.size}"))
        } finally {
            Files.deleteIfExists(tempReport)
            Files.deleteIfExists(tempVersion)
        }
    }
}
