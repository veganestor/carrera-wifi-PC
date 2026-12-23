package com.example.pc.engine

import com.example.data.PcSavePaths
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption
import java.time.Instant

/**
 * Canonical PC Edition release identity.
 */
object PcAppReleaseInfo {
    const val COMMERCIAL_NAME = "Carrera WiFi – Edición PC"
    const val EXECUTABLE_NAME = "CarreraWiFiPC"
    const val APP_VERSION = "1.0.0"
    const val SAVE_SCHEMA_VERSION = 1
    const val SETTINGS_SCHEMA_VERSION = 1
    const val STATS_SCHEMA_VERSION = 1
    const val DEFAULT_PUBLISHER = "Nestor Vega"
    const val DEFAULT_COPYRIGHT = "Copyright (c) 2026 Nestor Vega - Carrera WiFi"
}

@Serializable
data class PcVersionMetadata(
    val appVersion: String = PcAppReleaseInfo.APP_VERSION,
    val saveSchemaVersion: Int = PcAppReleaseInfo.SAVE_SCHEMA_VERSION,
    val settingsSchemaVersion: Int = PcAppReleaseInfo.SETTINGS_SCHEMA_VERSION,
    val statsSchemaVersion: Int = PcAppReleaseInfo.STATS_SCHEMA_VERSION,
    val lastUpdatedUtc: String = "",
    val seenAppVersions: List<String> = emptyList()
)

data class MigrationReport(
    val saveDir: Path,
    val migratedFiles: List<String>,
    val backupsCreated: List<Path>,
    val previousAppVersion: String?,
    val currentAppVersion: String
)

/**
 * Safe, non-destructive save-data and schema migration engine for Carrera WiFi - Edicion PC.
 *
 * Guarantees:
 * 1. Resolves user save directory OUTSIDE the installation directory (%APPDATA%\CarreraWiFiPC\ on Windows,
 *    with safe %USERPROFILE%\AppData\Roaming\CarreraWiFiPC fallback if APPDATA is unset).
 * 2. Before modifying any older schema file (save.json, pc_settings.json, pc_stats.json), writes an
 *    immutable pre-migration backup under <saveDir>/backups/.
 * 3. Preserves 100% of user progress (coins, records, characters, outfits, accessories, vehicle upgrades,
 *    vehicle skins, campaigns, missions, achievements, statistics, and settings) across updates.
 * 4. Never downgrades or wipes data if a file from a newer future version is encountered.
 */
object PcSaveMigrationManager {

    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    const val VERSION_META_FILE = "version_meta.json"

    fun resolveWindowsSafeSaveDir(
        osName: String = System.getProperty("os.name", ""),
        appDataEnv: String? = System.getenv("APPDATA"),
        xdgDataHomeEnv: String? = System.getenv("XDG_DATA_HOME"),
        userHome: String = System.getProperty("user.home", ".")
    ): Path {
        val isWindows = osName.lowercase().contains("win")
        if (isWindows) {
            if (!appDataEnv.isNullOrBlank()) {
                return Paths.get(appDataEnv, PcSavePaths.APP_FOLDER_NAME)
            }
            return Paths.get(userHome, "AppData", "Roaming", PcSavePaths.APP_FOLDER_NAME)
        }
        return PcSavePaths.resolveDefaultSaveDir(osName, appDataEnv, xdgDataHomeEnv, userHome)
    }

    fun ensureMigrated(
        saveDir: Path = resolveWindowsSafeSaveDir(),
        targetAppVersion: String = PcAppReleaseInfo.APP_VERSION
    ): MigrationReport {
        Files.createDirectories(saveDir)
        val backupsDir = saveDir.resolve("backups")
        val migrated = mutableListOf<String>()
        val backups = mutableListOf<Path>()

        val previousMeta = readVersionMetadata(saveDir.resolve(VERSION_META_FILE))

        // 1. Migrate save.json (Etapa 1 progression, coins, purchases, campaigns, missions, achievements)
        migrateJsonFileIfNeeded(
            file = saveDir.resolve(PcSavePaths.SAVE_FILE_NAME),
            backupsDir = backupsDir,
            targetSchemaVersion = PcAppReleaseInfo.SAVE_SCHEMA_VERSION,
            migratedAccumulator = migrated,
            backupsAccumulator = backups
        ) { obj, fromVersion ->
            val map = obj.toMutableMap()
            if (fromVersion < 1) {
                map["schemaVersion"] = JsonPrimitive(1)
                if (!map.containsKey("gameDifficultyId")) {
                    map["gameDifficultyId"] = JsonPrimitive("normal")
                }
                if (!map.containsKey("controlSizeModeId")) {
                    map["controlSizeModeId"] = JsonPrimitive("large")
                }
            }
            JsonObject(map)
        }

        // 2. Migrate pc_settings.json (Etapa 2/3 video, FPS, quality, masterVolume, scenario, controls)
        migrateJsonFileIfNeeded(
            file = saveDir.resolve("pc_settings.json"),
            backupsDir = backupsDir,
            targetSchemaVersion = PcAppReleaseInfo.SETTINGS_SCHEMA_VERSION,
            migratedAccumulator = migrated,
            backupsAccumulator = backups
        ) { obj, fromVersion ->
            val map = obj.toMutableMap()
            if (fromVersion < 1) {
                map["schemaVersion"] = JsonPrimitive(1)
            }
            if (!map.containsKey("masterVolume")) {
                map["masterVolume"] = JsonPrimitive(1.0)
            }
            if (!map.containsKey("fpsLimit")) {
                map["fpsLimit"] = JsonPrimitive(60)
            }
            JsonObject(map)
        }

        // 3. Migrate pc_stats.json (Etapa 3 real gameplay statistics)
        migrateJsonFileIfNeeded(
            file = saveDir.resolve("pc_stats.json"),
            backupsDir = backupsDir,
            targetSchemaVersion = PcAppReleaseInfo.STATS_SCHEMA_VERSION,
            migratedAccumulator = migrated,
            backupsAccumulator = backups
        ) { obj, _ ->
            val map = obj.toMutableMap()
            if (!map.containsKey("totalDistanceMeters")) {
                map["totalDistanceMeters"] = JsonPrimitive(0L)
            }
            JsonObject(map)
        }

        // Update version_meta.json atomically to record install/upgrade history
        val seen = (previousMeta?.seenAppVersions.orEmpty() + targetAppVersion).distinct()
        val updatedMeta = PcVersionMetadata(
            appVersion = targetAppVersion,
            saveSchemaVersion = PcAppReleaseInfo.SAVE_SCHEMA_VERSION,
            settingsSchemaVersion = PcAppReleaseInfo.SETTINGS_SCHEMA_VERSION,
            statsSchemaVersion = PcAppReleaseInfo.STATS_SCHEMA_VERSION,
            lastUpdatedUtc = Instant.now().toString(),
            seenAppVersions = seen
        )
        writeStringAtomically(
            target = saveDir.resolve(VERSION_META_FILE),
            content = json.encodeToString(updatedMeta)
        )

        return MigrationReport(
            saveDir = saveDir,
            migratedFiles = migrated,
            backupsCreated = backups,
            previousAppVersion = previousMeta?.appVersion,
            currentAppVersion = targetAppVersion
        )
    }

    private fun migrateJsonFileIfNeeded(
        file: Path,
        backupsDir: Path,
        targetSchemaVersion: Int,
        migratedAccumulator: MutableList<String>,
        backupsAccumulator: MutableList<Path>,
        transform: (JsonObject, Int) -> JsonObject
    ) {
        if (!Files.exists(file)) return
        val raw = runCatching { Files.readString(file, StandardCharsets.UTF_8) }.getOrNull() ?: return
        val parsedObj = runCatching { json.parseToJsonElement(raw).jsonObject }.getOrNull() ?: return
        val currentVersion = parsedObj["schemaVersion"]?.jsonPrimitive?.intOrNull ?: 0

        // Never downgrade a newer future schema
        if (currentVersion > targetSchemaVersion) return

        val needsMigration = currentVersion < targetSchemaVersion ||
            (file.fileName.toString() == "pc_settings.json" && !parsedObj.containsKey("masterVolume"))
        if (!needsMigration) return

        Files.createDirectories(backupsDir)
        val stamp = System.currentTimeMillis()
        val backupPath = backupsDir.resolve("pre_v${currentVersion}_to_v${targetSchemaVersion}_${stamp}_${file.fileName}")
        Files.copy(file, backupPath, StandardCopyOption.REPLACE_EXISTING)
        backupsAccumulator.add(backupPath)

        val upgradedObj = transform(parsedObj, currentVersion)
        val encoded = json.encodeToString(JsonObject.serializer(), upgradedObj)
        writeStringAtomically(file, encoded)
        migratedAccumulator.add(file.fileName.toString())
    }

    private fun readVersionMetadata(path: Path): PcVersionMetadata? {
        if (!Files.exists(path)) return null
        return runCatching {
            val raw = Files.readString(path, StandardCharsets.UTF_8)
            json.decodeFromString<PcVersionMetadata>(raw)
        }.getOrNull()
    }

    private fun writeStringAtomically(target: Path, content: String) {
        val parent = target.parent ?: return
        Files.createDirectories(parent)
        val temp = parent.resolve("${target.fileName}.tmp")
        val bytes = content.toByteArray(StandardCharsets.UTF_8)
        FileChannel.open(
            temp,
            StandardOpenOption.CREATE,
            StandardOpenOption.WRITE,
            StandardOpenOption.TRUNCATE_EXISTING
        ).use { channel ->
            val buf = ByteBuffer.wrap(bytes)
            while (buf.hasRemaining()) {
                channel.write(buf)
            }
            channel.force(true)
        }
        try {
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (_: Exception) {
            Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING)
        }
    }
}
