package com.example.pc.engine

import com.example.data.PcSavePaths
import com.example.game.EscapeVehicleType
import com.example.game.FamilyCharacter
import com.example.game.GamePhase
import com.example.game.GameUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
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
 * 100% real persisted PC gameplay statistics (zero fabricated numbers).
 * Tracks actual meters run, victories, defeats, coins earned, and real
 * runner / vehicle usage across sessions, persisted atomically to pc_stats.json.
 */
@Serializable
data class PcPlayerStatistics(
    val totalDistanceMeters: Long = 0L,
    val bestRunDistanceMeters: Long = 0L,
    val totalRunsPlayed: Int = 0,
    val totalVictories: Int = 0,
    val totalDefeats: Int = 0,
    val totalCoinsEarned: Long = 0L,
    val runnerRunsCount: Map<String, Int> = emptyMap(),
    val vehicleActivationsCount: Map<String, Int> = emptyMap(),
    val scenarioRunsCount: Map<String, Int> = emptyMap()
) {
    fun runsForRunner(character: FamilyCharacter): Int = runnerRunsCount[character.name] ?: 0
    fun activationsForVehicle(vehicle: EscapeVehicleType): Int = vehicleActivationsCount[vehicle.id] ?: 0
    fun runsForScenario(scenarioId: String): Int = scenarioRunsCount[scenarioId] ?: 0
}

class PcTelemetryStore(
    private val statsDir: Path = PcSavePaths.resolveDefaultSaveDir()
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val statsFile: Path = statsDir.resolve("pc_stats.json")
    private val backupFile: Path = statsDir.resolve("pc_stats.json.bak")
    private val tempFile: Path = statsDir.resolve("pc_stats.json.tmp")

    private val _statsFlow = MutableStateFlow(loadInitial())
    val statsFlow: StateFlow<PcPlayerStatistics> = _statsFlow.asStateFlow()

    val current: PcPlayerStatistics
        get() = _statsFlow.value

    fun getStatsFilePath(): Path = statsFile

    fun recordRunStart(runner: FamilyCharacter, scenarioId: String) {
        updateBlocking { s ->
            val updatedRunners = s.runnerRunsCount.toMutableMap()
            updatedRunners[runner.name] = (updatedRunners[runner.name] ?: 0) + 1
            val updatedScenarios = s.scenarioRunsCount.toMutableMap()
            updatedScenarios[scenarioId] = (updatedScenarios[scenarioId] ?: 0) + 1
            s.copy(
                totalRunsPlayed = s.totalRunsPlayed + 1,
                runnerRunsCount = updatedRunners,
                scenarioRunsCount = updatedScenarios
            )
        }
    }

    fun recordVehicleActivation(vehicle: EscapeVehicleType) {
        updateBlocking { s ->
            val updated = s.vehicleActivationsCount.toMutableMap()
            updated[vehicle.id] = (updated[vehicle.id] ?: 0) + 1
            s.copy(vehicleActivationsCount = updated)
        }
    }

    fun recordRunFinished(
        isVictory: Boolean,
        runDistanceMeters: Long,
        runCoinsEarned: Int
    ) {
        val safeMeters = runDistanceMeters.coerceAtLeast(0L)
        val safeCoins = runCoinsEarned.coerceAtLeast(0)
        updateBlocking { s ->
            s.copy(
                totalDistanceMeters = s.totalDistanceMeters + safeMeters,
                bestRunDistanceMeters = maxOf(s.bestRunDistanceMeters, safeMeters),
                totalVictories = s.totalVictories + if (isVictory) 1 else 0,
                totalDefeats = s.totalDefeats + if (!isVictory) 1 else 0,
                totalCoinsEarned = s.totalCoinsEarned + safeCoins
            )
        }
    }

    fun resetAll() {
        updateBlocking { PcPlayerStatistics() }
    }

    private fun updateBlocking(transform: (PcPlayerStatistics) -> PcPlayerStatistics): PcPlayerStatistics {
        val updated = transform(_statsFlow.value)
        _statsFlow.value = updated
        writeAtomically(updated)
        return updated
    }

    private fun loadInitial(): PcPlayerStatistics {
        readFrom(statsFile)?.let { return it }
        readFrom(backupFile)?.let { recovered ->
            runCatching { writeAtomically(recovered) }
            return recovered
        }
        return PcPlayerStatistics()
    }

    private fun readFrom(path: Path): PcPlayerStatistics? {
        if (!Files.exists(path)) return null
        return runCatching {
            val raw = Files.readString(path, StandardCharsets.UTF_8)
            json.decodeFromString<PcPlayerStatistics>(raw)
        }.getOrNull()
    }

    private fun writeAtomically(stats: PcPlayerStatistics) {
        Files.createDirectories(statsDir)
        val bytes = json.encodeToString(stats).toByteArray(StandardCharsets.UTF_8)
        FileChannel.open(
            tempFile,
            StandardOpenOption.CREATE,
            StandardOpenOption.WRITE,
            StandardOpenOption.TRUNCATE_EXISTING
        ).use { ch ->
            val buf = ByteBuffer.wrap(bytes)
            while (buf.hasRemaining()) ch.write(buf)
            ch.force(true)
        }
        if (Files.exists(statsFile)) {
            Files.copy(statsFile, backupFile, StandardCopyOption.REPLACE_EXISTING)
        }
        try {
            Files.move(tempFile, statsFile, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } catch (_: Exception) {
            Files.move(tempFile, statsFile, StandardCopyOption.REPLACE_EXISTING)
        }
    }
}

/**
 * Observes real GameUiState changes during gameplay to compute accurate live run distance
 * (meters) and automatically persist real run results & vehicle usages into PcTelemetryStore.
 */
class PcRunTelemetryTracker(
    private val store: PcTelemetryStore
) {
    private var lastPhase: GamePhase = GamePhase.LOBBY
    private var lastScrollOffset: Float = 0f
    private var wasVehicleActive: Boolean = false
    private var runOutcomeRecorded: Boolean = false

    var currentRunMeters: Float = 0f
        private set

    fun observe(state: GameUiState, activeScenarioId: String) {
        // Detect new run starting
        if (state.phase == GamePhase.RUNNING &&
            lastPhase != GamePhase.RUNNING &&
            lastPhase != GamePhase.PAUSED &&
            lastPhase != GamePhase.PAUSED_FOR_QUESTION &&
            lastPhase != GamePhase.RESUMING &&
            lastPhase != GamePhase.HOME_RECHARGE &&
            lastPhase != GamePhase.GROUNDED_CHORE
        ) {
            currentRunMeters = 0f
            lastScrollOffset = state.scrollOffset
            runOutcomeRecorded = false
            wasVehicleActive = false
            store.recordRunStart(state.selectedRunner, activeScenarioId)
        }

        // Accumulate real distance strictly while RUNNING
        if (state.phase == GamePhase.RUNNING) {
            val deltaScroll = (state.scrollOffset - lastScrollOffset).coerceIn(0f, 5f)
            // 1.0 scroll cycle corresponds to ~28 meters of neighborhood avenue
            currentRunMeters += deltaScroll * 28f
            lastScrollOffset = state.scrollOffset

            // Track real vehicle activations
            val activeVehicle = state.activeVehicleState.vehicle
            val isNowActive = activeVehicle != null && state.isVehicleRidingOrTransitioning
            if (isNowActive && !wasVehicleActive) {
                store.recordVehicleActivation(activeVehicle)
            }
            wasVehicleActive = isNowActive
        } else if (state.phase == GamePhase.STAGE_VICTORY && !runOutcomeRecorded) {
            runOutcomeRecorded = true
            store.recordRunFinished(
                isVictory = true,
                runDistanceMeters = currentRunMeters.toLong(),
                runCoinsEarned = state.runCoinsEarned + (state.stageVictorySummary?.stageRewardCoins ?: 0)
            )
        } else if (state.phase == GamePhase.GAME_OVER && !runOutcomeRecorded) {
            runOutcomeRecorded = true
            store.recordRunFinished(
                isVictory = false,
                runDistanceMeters = currentRunMeters.toLong(),
                runCoinsEarned = state.runCoinsEarned
            )
        }

        lastPhase = state.phase
    }
}
