package com.example.pc.engine

import com.example.data.PcSavePaths
import com.example.pc.input.PcControlBindings
import com.example.pc.input.PcGameAction
import com.example.pc.scenarios.PcScenarioRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.nio.ByteBuffer
import java.nio.channels.FileChannel
import java.nio.charset.StandardCharsets
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption

/**
 * Persistent PC-only configuration isolated from Android save data and from
 * Etapa 1's save.json progression file (stored in pc_settings.json).
 */
data class PcDesktopSettings(
    val resolution: PcResolutionPreset = PcResolutionPreset.HD_1366X768,
    val windowMode: PcWindowMode = PcWindowMode.WINDOWED,
    val fpsLimit: PcFpsLimit = PcFpsLimit.FPS_60,
    val graphicsQuality: PcGraphicsQuality = PcGraphicsQuality.HIGH,
    val selectedScenarioId: String = PcScenarioRegistry.DEFAULT_SCENARIO_ID,
    val showControlHints: Boolean = true,
    val showFpsCounter: Boolean = true,
    val joystickEnabled: Boolean = true,
    val joystickDeadzone: Float = 0.28f,
    val masterVolume: Float = 1.0f,
    val keyBindings: Map<PcGameAction, Int> = PcControlBindings.defaultBindings()
)

@Serializable
private data class PcDesktopSettingsDto(
    val schemaVersion: Int = 1,
    val resolutionId: String = PcResolutionPreset.HD_1366X768.id,
    val windowModeId: String = PcWindowMode.WINDOWED.id,
    val fpsLimit: Int = PcFpsLimit.FPS_60.fps,
    val graphicsQualityId: String = PcGraphicsQuality.HIGH.id,
    val selectedScenarioId: String = PcScenarioRegistry.DEFAULT_SCENARIO_ID,
    val showControlHints: Boolean = true,
    val showFpsCounter: Boolean = true,
    val joystickEnabled: Boolean = true,
    val joystickDeadzone: Float = 0.28f,
    val masterVolume: Float = 1.0f,
    val keyBindings: Map<String, Int> = emptyMap()
)

class PcSettingsStore(
    private val settingsDir: Path = PcSavePaths.resolveDefaultSaveDir()
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val fileMutex = Mutex()
    private val settingsFile: Path = settingsDir.resolve("pc_settings.json")
    private val backupFile: Path = settingsDir.resolve("pc_settings.json.bak")
    private val tempFile: Path = settingsDir.resolve("pc_settings.json.tmp")

    private val _settingsFlow = MutableStateFlow(loadInitialSettings())
    val settingsFlow: StateFlow<PcDesktopSettings> = _settingsFlow.asStateFlow()

    val current: PcDesktopSettings
        get() = _settingsFlow.value

    fun getSettingsFilePath(): Path = settingsFile

    suspend fun update(transform: (PcDesktopSettings) -> PcDesktopSettings): PcDesktopSettings =
        withContext(Dispatchers.IO) {
            fileMutex.withLock {
                val updated = transform(_settingsFlow.value)
                _settingsFlow.value = updated
                writeAtomically(updated)
                updated
            }
        }

    fun updateBlocking(transform: (PcDesktopSettings) -> PcDesktopSettings): PcDesktopSettings {
        val updated = transform(_settingsFlow.value)
        _settingsFlow.value = updated
        writeAtomically(updated)
        return updated
    }

    private fun loadInitialSettings(): PcDesktopSettings {
        readFromPath(settingsFile)?.let { return it }
        readFromPath(backupFile)?.let { recovered ->
            runCatching { writeAtomically(recovered) }
            return recovered
        }
        return PcDesktopSettings()
    }

    private fun readFromPath(path: Path): PcDesktopSettings? {
        if (!Files.exists(path)) return null
        return runCatching {
            val content = Files.readString(path, StandardCharsets.UTF_8)
            val dto = json.decodeFromString<PcDesktopSettingsDto>(content)
            dto.toDomain()
        }.getOrNull()
    }

    private fun writeAtomically(settings: PcDesktopSettings) {
        Files.createDirectories(settingsDir)
        val encoded = json.encodeToString(settings.toDto())
        val bytes = encoded.toByteArray(StandardCharsets.UTF_8)

        FileChannel.open(
            tempFile,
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

        if (Files.exists(settingsFile)) {
            Files.copy(settingsFile, backupFile, StandardCopyOption.REPLACE_EXISTING)
        }
        try {
            Files.move(tempFile, settingsFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (_: Exception) {
            Files.move(tempFile, settingsFile, StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private fun PcDesktopSettings.toDto(): PcDesktopSettingsDto = PcDesktopSettingsDto(
        schemaVersion = 1,
        resolutionId = resolution.id,
        windowModeId = windowMode.id,
        fpsLimit = fpsLimit.fps,
        graphicsQualityId = graphicsQuality.id,
        selectedScenarioId = selectedScenarioId,
        showControlHints = showControlHints,
        showFpsCounter = showFpsCounter,
        joystickEnabled = joystickEnabled,
        joystickDeadzone = joystickDeadzone.coerceIn(0.10f, 0.75f),
        masterVolume = masterVolume.coerceIn(0f, 1f),
        keyBindings = keyBindings.mapKeys { it.key.id }
    )

    private fun PcDesktopSettingsDto.toDomain(): PcDesktopSettings {
        val resolvedBindings = PcControlBindings.defaultBindings().toMutableMap()
        keyBindings.forEach { (actionId, keyCode) ->
            val action = PcGameAction.fromId(actionId)
            if (action != null && keyCode > 0) {
                resolvedBindings[action] = keyCode
            }
        }
        return PcDesktopSettings(
            resolution = PcResolutionPreset.fromId(resolutionId),
            windowMode = PcWindowMode.fromId(windowModeId),
            fpsLimit = PcFpsLimit.fromFps(fpsLimit),
            graphicsQuality = PcGraphicsQuality.fromId(graphicsQualityId),
            selectedScenarioId = PcScenarioRegistry.resolveById(selectedScenarioId).id,
            showControlHints = showControlHints,
            showFpsCounter = showFpsCounter,
            joystickEnabled = joystickEnabled,
            joystickDeadzone = joystickDeadzone.coerceIn(0.10f, 0.75f),
            masterVolume = masterVolume.coerceIn(0f, 1f),
            keyBindings = PcControlBindings.sanitizeBindings(resolvedBindings)
        )
    }
}
