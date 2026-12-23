package com.example.data

import com.example.game.AccessoryStyle
import com.example.game.CampaignProgress
import com.example.game.CharacterLoadout
import com.example.game.ChaserType
import com.example.game.ControlSizeMode
import com.example.game.EscapeVehicleType
import com.example.game.FamilyCharacter
import com.example.game.GameDifficulty
import com.example.game.GameRunMode
import com.example.game.MissionCatalog
import com.example.game.MissionProgressStats
import com.example.game.OutfitStyle
import com.example.game.VehicleSkinStyle
import com.example.game.VehicleUpgradeStat
import com.example.game.VehicleUpgradeState
import com.example.game.WeatherPreference
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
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
import java.nio.file.Paths
import java.nio.file.StandardCopyOption
import java.nio.file.StandardOpenOption

data class SavedRecords(
    val bestScore: Int = 0,
    val bestLevel: Int = 1,
    val bestPhones: Int = 0,
    val coins: Int = 60,
    val unlockedItemIds: Set<String> = setOf(OutfitStyle.ORIGINAL.id, AccessoryStyle.NONE.id),
    val characterLoadouts: Map<FamilyCharacter, CharacterLoadout> = FamilyCharacter.entries.associateWith { CharacterLoadout() },
    val dailyDayKey: String = MissionCatalog.currentDayKey(),
    val dailyStats: MissionProgressStats = MissionProgressStats(),
    val claimedDailyMissionIds: Set<String> = emptySet(),
    val dailyBonusChestClaimed: Boolean = false,
    val lifetimeStats: MissionProgressStats = MissionProgressStats(),
    val claimedAchievementIds: Set<String> = emptySet(),
    val weatherPreference: WeatherPreference = WeatherPreference.DYNAMIC,
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val voicesEnabled: Boolean = true,
    val selectedRunner: FamilyCharacter = FamilyCharacter.GIULY,
    val selectedChaser: ChaserType = ChaserType.LA_NUTRIOLOGA,
    val runMode: GameRunMode = GameRunMode.CAMPAIGN,
    val campaignProgressMap: Map<ChaserType, CampaignProgress> = ChaserType.entries.associateWith { CampaignProgress(it) },
    val vehicleUpgrades: Map<EscapeVehicleType, VehicleUpgradeState> = EscapeVehicleType.entries.associateWith { VehicleUpgradeState(it) },
    val unlockedVehicleSkinIds: Set<String> = setOf(VehicleSkinStyle.CLASSIC.id),
    val gameDifficulty: GameDifficulty = GameDifficulty.NORMAL,
    val controlSizeMode: ControlSizeMode = ControlSizeMode.LARGE
)

/**
 * Resolves the dedicated PC save directory completely isolated from Android:
 * - Windows: %APPDATA%\CarreraWiFiPC\
 * - Linux/macOS fallback: $XDG_DATA_HOME/CarreraWiFiPC or ~/.local/share/CarreraWiFiPC
 */
object PcSavePaths {
    const val APP_FOLDER_NAME = "CarreraWiFiPC"
    const val SAVE_FILE_NAME = "save.json"
    const val BACKUP_FILE_NAME = "save.json.bak"
    const val TEMP_FILE_NAME = "save.json.tmp"

    fun resolveDefaultSaveDir(
        osName: String = System.getProperty("os.name", ""),
        appDataEnv: String? = System.getenv("APPDATA"),
        xdgDataHomeEnv: String? = System.getenv("XDG_DATA_HOME"),
        userHome: String = System.getProperty("user.home", ".")
    ): Path {
        val isWindows = osName.lowercase().contains("win")
        if (isWindows && !appDataEnv.isNullOrBlank()) {
            return Paths.get(appDataEnv, APP_FOLDER_NAME)
        }
        if (!xdgDataHomeEnv.isNullOrBlank()) {
            return Paths.get(xdgDataHomeEnv, APP_FOLDER_NAME)
        }
        return Paths.get(userHome, ".local", "share", APP_FOLDER_NAME)
    }
}

@Serializable
private data class PcMissionStatsDto(
    val phonesCollected: Int = 0,
    val wifiZonesUsed: Int = 0,
    val powerUpsCollected: Int = 0,
    val homeRecharges: Int = 0,
    val choresCompleted: Int = 0,
    val scoreAccumulated: Int = 0,
    val bestLevelReached: Int = 1,
    val bestSingleRunScore: Int = 0
)

@Serializable
private data class PcLoadoutDto(
    val outfitId: String = OutfitStyle.ORIGINAL.id,
    val accessoryId: String = AccessoryStyle.NONE.id
)

@Serializable
private data class PcCampaignProgressDto(
    val highestStageCleared: Int = 0,
    val missionsCompleted: Int = 0,
    val bossDefeats: Int = 0,
    val bestScore: Int = 0,
    val totalCoinsEarned: Int = 0,
    val unlockedRewards: Set<String> = emptySet()
)

@Serializable
private data class PcVehicleUpgradeDto(
    val energyLevel: Int = 0,
    val rechargeLevel: Int = 0,
    val accelerationLevel: Int = 0,
    val handlingLevel: Int = 0,
    val protectionLevel: Int = 0,
    val equippedSkinId: String = VehicleSkinStyle.CLASSIC.id
)

@Serializable
private data class PcSaveFileDto(
    val schemaVersion: Int = 1,
    val bestScore: Int = 0,
    val bestLevel: Int = 1,
    val bestPhones: Int = 0,
    val coins: Int = 60,
    val unlockedItemIds: Set<String> = setOf(OutfitStyle.ORIGINAL.id, AccessoryStyle.NONE.id),
    val characterLoadouts: Map<String, PcLoadoutDto> = emptyMap(),
    val dailyDayKey: String = MissionCatalog.currentDayKey(),
    val dailyStats: PcMissionStatsDto = PcMissionStatsDto(),
    val claimedDailyMissionIds: Set<String> = emptySet(),
    val dailyBonusChestClaimed: Boolean = false,
    val lifetimeStats: PcMissionStatsDto = PcMissionStatsDto(),
    val claimedAchievementIds: Set<String> = emptySet(),
    val weatherPreferenceId: String = WeatherPreference.DYNAMIC.id,
    val soundEnabled: Boolean = true,
    val musicEnabled: Boolean = true,
    val voicesEnabled: Boolean = true,
    val selectedRunnerName: String = FamilyCharacter.GIULY.name,
    val selectedChaserId: String = ChaserType.LA_NUTRIOLOGA.id,
    val runModeId: String = GameRunMode.CAMPAIGN.id,
    val campaignProgressByChaser: Map<String, PcCampaignProgressDto> = emptyMap(),
    val vehicleUpgradesById: Map<String, PcVehicleUpgradeDto> = emptyMap(),
    val unlockedVehicleSkinIds: Set<String> = setOf(VehicleSkinStyle.CLASSIC.id),
    val gameDifficultyId: String = GameDifficulty.NORMAL.id,
    val controlSizeModeId: String = ControlSizeMode.LARGE.id
)

/**
 * Atomic, crash-safe local PC save manager implementing full behavioral parity with
 * Android's GamePreferences. Writes to save.json.tmp with fsync, backs up the last known
 * good save to save.json.bak, atomically swaps save.json, and auto-recovers from backup
 * if save.json is ever truncated or corrupted by an unexpected crash or power loss.
 */
class GamePreferences(
    val saveDirectory: Path = PcSavePaths.resolveDefaultSaveDir()
) {
    private val json = Json {
        prettyPrint = true
        ignoreUnknownKeys = true
        encodeDefaults = true
    }
    private val writeMutex = Mutex()

    val saveFile: Path = saveDirectory.resolve(PcSavePaths.SAVE_FILE_NAME)
    val backupFile: Path = saveDirectory.resolve(PcSavePaths.BACKUP_FILE_NAME)
    private val tempFile: Path = saveDirectory.resolve(PcSavePaths.TEMP_FILE_NAME)

    private var currentDto: PcSaveFileDto = loadInitialDto()
    private val _recordsFlow = MutableStateFlow(currentDto.toSavedRecords())
    val recordsFlow: Flow<SavedRecords> = _recordsFlow.asStateFlow()

    val currentRecords: SavedRecords
        get() = _recordsFlow.value

    private fun loadInitialDto(): PcSaveFileDto {
        val primary = readDtoOrNull(saveFile)
        if (primary != null) return primary

        val recovered = readDtoOrNull(backupFile)
        if (recovered != null) {
            runCatching { writeAtomically(recovered) }
            return recovered
        }
        return PcSaveFileDto()
    }

    private fun readDtoOrNull(path: Path): PcSaveFileDto? {
        if (!Files.exists(path) || !Files.isRegularFile(path)) return null
        return try {
            val content = Files.readString(path, StandardCharsets.UTF_8)
            if (content.isBlank()) return null
            json.decodeFromString<PcSaveFileDto>(content)
        } catch (_: Throwable) {
            null
        }
    }

    private fun writeAtomically(dto: PcSaveFileDto) {
        Files.createDirectories(saveDirectory)
        val encoded = json.encodeToString(dto).toByteArray(StandardCharsets.UTF_8)

        // 1. Write complete payload to temporary file + fsync to disk
        FileChannel.open(
            tempFile,
            StandardOpenOption.CREATE,
            StandardOpenOption.WRITE,
            StandardOpenOption.TRUNCATE_EXISTING
        ).use { channel ->
            val buf = ByteBuffer.wrap(encoded)
            while (buf.hasRemaining()) {
                channel.write(buf)
            }
            channel.force(true)
        }

        // 2. Preserve previous valid save.json in save.json.bak
        if (Files.exists(saveFile) && Files.size(saveFile) > 0L) {
            runCatching {
                Files.copy(saveFile, backupFile, StandardCopyOption.REPLACE_EXISTING)
            }
        }

        // 3. Atomically replace save.json with verified save.json.tmp
        try {
            Files.move(
                tempFile,
                saveFile,
                StandardCopyOption.ATOMIC_MOVE,
                StandardCopyOption.REPLACE_EXISTING
            )
        } catch (_: Throwable) {
            Files.move(tempFile, saveFile, StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private suspend fun <T> edit(transform: (PcSaveFileDto) -> Pair<PcSaveFileDto, T>): T {
        return writeMutex.withLock {
            val (updated, result) = transform(currentDto)
            if (updated != currentDto) {
                withContext(Dispatchers.IO) {
                    writeAtomically(updated)
                }
                currentDto = updated
                _recordsFlow.value = updated.toSavedRecords()
            }
            result
        }
    }

    private fun PcSaveFileDto.withTodayBucket(todayKey: String): PcSaveFileDto {
        return if (dailyDayKey == todayKey) {
            this
        } else {
            copy(
                dailyDayKey = todayKey,
                dailyStats = PcMissionStatsDto(),
                claimedDailyMissionIds = emptySet(),
                dailyBonusChestClaimed = false
            )
        }
    }

    suspend fun saveRunAndMissionProgress(
        runScore: Int,
        runLevel: Int,
        runPhones: Int,
        coinsEarned: Int,
        deltaPhones: Int,
        deltaWifi: Int,
        deltaPowerUps: Int,
        deltaHomeRecharges: Int,
        deltaChores: Int,
        deltaScore: Int,
        chaserForCampaignScore: ChaserType? = null
    ) {
        val todayKey = MissionCatalog.currentDayKey()
        edit { base ->
            val dto = base.withTodayBucket(todayKey)
            val nextBestScore = maxOf(dto.bestScore, runScore)
            val nextBestLevel = maxOf(dto.bestLevel, runLevel)
            val nextBestPhones = maxOf(dto.bestPhones, runPhones)
            val nextCoins = dto.coins + coinsEarned.coerceAtLeast(0)

            val nextCampaigns = dto.campaignProgressByChaser.toMutableMap()
            if (chaserForCampaignScore != null) {
                val cur = nextCampaigns[chaserForCampaignScore.id] ?: PcCampaignProgressDto()
                nextCampaigns[chaserForCampaignScore.id] = cur.copy(
                    bestScore = maxOf(cur.bestScore, runScore),
                    totalCoinsEarned = cur.totalCoinsEarned + coinsEarned.coerceAtLeast(0)
                )
            }

            val nextDaily = dto.dailyStats.copy(
                phonesCollected = dto.dailyStats.phonesCollected + deltaPhones.coerceAtLeast(0),
                wifiZonesUsed = dto.dailyStats.wifiZonesUsed + deltaWifi.coerceAtLeast(0),
                powerUpsCollected = dto.dailyStats.powerUpsCollected + deltaPowerUps.coerceAtLeast(0),
                homeRecharges = dto.dailyStats.homeRecharges + deltaHomeRecharges.coerceAtLeast(0),
                choresCompleted = dto.dailyStats.choresCompleted + deltaChores.coerceAtLeast(0),
                scoreAccumulated = dto.dailyStats.scoreAccumulated + deltaScore.coerceAtLeast(0),
                bestLevelReached = maxOf(dto.dailyStats.bestLevelReached, runLevel),
                bestSingleRunScore = maxOf(dto.dailyStats.bestSingleRunScore, dto.dailyStats.scoreAccumulated + deltaScore.coerceAtLeast(0))
            )
            val nextLife = dto.lifetimeStats.copy(
                phonesCollected = dto.lifetimeStats.phonesCollected + deltaPhones.coerceAtLeast(0),
                wifiZonesUsed = dto.lifetimeStats.wifiZonesUsed + deltaWifi.coerceAtLeast(0),
                powerUpsCollected = dto.lifetimeStats.powerUpsCollected + deltaPowerUps.coerceAtLeast(0),
                homeRecharges = dto.lifetimeStats.homeRecharges + deltaHomeRecharges.coerceAtLeast(0),
                choresCompleted = dto.lifetimeStats.choresCompleted + deltaChores.coerceAtLeast(0),
                scoreAccumulated = dto.lifetimeStats.scoreAccumulated + deltaScore.coerceAtLeast(0),
                bestLevelReached = nextBestLevel,
                bestSingleRunScore = nextBestScore
            )

            dto.copy(
                bestScore = nextBestScore,
                bestLevel = nextBestLevel,
                bestPhones = nextBestPhones,
                coins = nextCoins,
                dailyStats = nextDaily,
                lifetimeStats = nextLife,
                campaignProgressByChaser = nextCampaigns
            ) to Unit
        }
    }

    suspend fun saveCampaignStageCompletion(
        chaser: ChaserType,
        stageNumber: Int,
        runScore: Int,
        totalCoinsEarned: Int,
        isBossDefeat: Boolean,
        rewardBadgeId: String?
    ) {
        edit { dto ->
            val nextCampaigns = dto.campaignProgressByChaser.toMutableMap()
            val prev = nextCampaigns[chaser.id] ?: PcCampaignProgressDto()
            val updatedRewards = if (!rewardBadgeId.isNullOrBlank()) {
                prev.unlockedRewards + rewardBadgeId
            } else {
                prev.unlockedRewards
            }
            nextCampaigns[chaser.id] = prev.copy(
                highestStageCleared = maxOf(prev.highestStageCleared, stageNumber.coerceIn(1, 4)),
                missionsCompleted = prev.missionsCompleted + 1,
                bossDefeats = prev.bossDefeats + if (isBossDefeat) 1 else 0,
                bestScore = maxOf(prev.bestScore, runScore),
                totalCoinsEarned = prev.totalCoinsEarned + totalCoinsEarned.coerceAtLeast(0),
                unlockedRewards = updatedRewards
            )
            dto.copy(campaignProgressByChaser = nextCampaigns) to Unit
        }
    }

    suspend fun setSelectedRunner(runner: FamilyCharacter) {
        if (!runner.isPlayableRunner) return
        edit { dto -> dto.copy(selectedRunnerName = runner.name) to Unit }
    }

    suspend fun setSelectedChaser(chaser: ChaserType) {
        edit { dto -> dto.copy(selectedChaserId = chaser.id) to Unit }
    }

    suspend fun setSelectedRunMode(mode: GameRunMode) {
        edit { dto -> dto.copy(runModeId = mode.id) to Unit }
    }

    suspend fun claimDailyMission(dayKey: String, missionId: String, rewardCoins: Int) {
        edit { base ->
            val dto = base.withTodayBucket(dayKey)
            if (missionId in dto.claimedDailyMissionIds) {
                dto to Unit
            } else {
                dto.copy(
                    claimedDailyMissionIds = dto.claimedDailyMissionIds + missionId,
                    coins = dto.coins + rewardCoins
                ) to Unit
            }
        }
    }

    suspend fun claimDailyBonusChest(dayKey: String, rewardCoins: Int) {
        edit { base ->
            val dto = base.withTodayBucket(dayKey)
            if (dto.dailyBonusChestClaimed) {
                dto to Unit
            } else {
                dto.copy(
                    dailyBonusChestClaimed = true,
                    coins = dto.coins + rewardCoins
                ) to Unit
            }
        }
    }

    suspend fun claimAchievement(achievementId: String, rewardCoins: Int, rewardOutfit: OutfitStyle?) {
        edit { dto ->
            if (achievementId in dto.claimedAchievementIds) {
                dto to Unit
            } else {
                val baseUnlocked = dto.unlockedItemIds + setOf(OutfitStyle.ORIGINAL.id, AccessoryStyle.NONE.id)
                val nextUnlocked = if (rewardOutfit != null) baseUnlocked + rewardOutfit.id else baseUnlocked
                dto.copy(
                    claimedAchievementIds = dto.claimedAchievementIds + achievementId,
                    coins = dto.coins + rewardCoins,
                    unlockedItemIds = nextUnlocked
                ) to Unit
            }
        }
    }

    suspend fun unlockAndEquipOutfit(character: FamilyCharacter, outfit: OutfitStyle): Boolean {
        return edit { dto ->
            val unlocked = dto.unlockedItemIds + setOf(OutfitStyle.ORIGINAL.id, AccessoryStyle.NONE.id)
            val loadouts = dto.characterLoadouts.toMutableMap()
            val cur = loadouts[character.name] ?: PcLoadoutDto()
            when {
                outfit.id in unlocked -> {
                    loadouts[character.name] = cur.copy(outfitId = outfit.id)
                    dto.copy(characterLoadouts = loadouts, unlockedItemIds = unlocked) to true
                }
                !outfit.isAchievementExclusive && dto.coins >= outfit.price -> {
                    loadouts[character.name] = cur.copy(outfitId = outfit.id)
                    dto.copy(
                        coins = dto.coins - outfit.price,
                        unlockedItemIds = unlocked + outfit.id,
                        characterLoadouts = loadouts
                    ) to true
                }
                else -> dto to false
            }
        }
    }

    suspend fun unlockAndEquipAccessory(character: FamilyCharacter, accessory: AccessoryStyle): Boolean {
        return edit { dto ->
            val unlocked = dto.unlockedItemIds + setOf(OutfitStyle.ORIGINAL.id, AccessoryStyle.NONE.id)
            val loadouts = dto.characterLoadouts.toMutableMap()
            val cur = loadouts[character.name] ?: PcLoadoutDto()
            when {
                accessory.id in unlocked -> {
                    loadouts[character.name] = cur.copy(accessoryId = accessory.id)
                    dto.copy(characterLoadouts = loadouts, unlockedItemIds = unlocked) to true
                }
                dto.coins >= accessory.price -> {
                    loadouts[character.name] = cur.copy(accessoryId = accessory.id)
                    dto.copy(
                        coins = dto.coins - accessory.price,
                        unlockedItemIds = unlocked + accessory.id,
                        characterLoadouts = loadouts
                    ) to true
                }
                else -> dto to false
            }
        }
    }

    suspend fun setSoundEnabled(enabled: Boolean) {
        edit { dto -> dto.copy(soundEnabled = enabled) to Unit }
    }

    suspend fun setMusicEnabled(enabled: Boolean) {
        edit { dto -> dto.copy(musicEnabled = enabled) to Unit }
    }

    suspend fun setVoicesEnabled(enabled: Boolean) {
        edit { dto -> dto.copy(voicesEnabled = enabled) to Unit }
    }

    suspend fun upgradeVehicleStat(
        vehicle: EscapeVehicleType,
        stat: VehicleUpgradeStat
    ): Boolean {
        return edit { dto ->
            val map = dto.vehicleUpgradesById.toMutableMap()
            val cur = map[vehicle.id] ?: PcVehicleUpgradeDto()
            val currentLvl = when (stat) {
                VehicleUpgradeStat.ENERGY_CAPACITY -> cur.energyLevel
                VehicleUpgradeStat.RECHARGE_SPEED -> cur.rechargeLevel
                VehicleUpgradeStat.ACCELERATION -> cur.accelerationLevel
                VehicleUpgradeStat.HANDLING -> cur.handlingLevel
                VehicleUpgradeStat.PROTECTION -> cur.protectionLevel
            }.coerceIn(0, stat.maxLevel)
            val cost = stat.costForNextLevel(currentLvl) ?: return@edit dto to false
            if (dto.coins < cost) return@edit dto to false

            val nextLvl = currentLvl + 1
            map[vehicle.id] = when (stat) {
                VehicleUpgradeStat.ENERGY_CAPACITY -> cur.copy(energyLevel = nextLvl)
                VehicleUpgradeStat.RECHARGE_SPEED -> cur.copy(rechargeLevel = nextLvl)
                VehicleUpgradeStat.ACCELERATION -> cur.copy(accelerationLevel = nextLvl)
                VehicleUpgradeStat.HANDLING -> cur.copy(handlingLevel = nextLvl)
                VehicleUpgradeStat.PROTECTION -> cur.copy(protectionLevel = nextLvl)
            }
            dto.copy(
                coins = dto.coins - cost,
                vehicleUpgradesById = map
            ) to true
        }
    }

    suspend fun unlockOrEquipVehicleSkin(
        vehicle: EscapeVehicleType,
        skin: VehicleSkinStyle
    ): Boolean {
        return edit { dto ->
            val unlocked = dto.unlockedVehicleSkinIds + setOf(VehicleSkinStyle.CLASSIC.id)
            val map = dto.vehicleUpgradesById.toMutableMap()
            val cur = map[vehicle.id] ?: PcVehicleUpgradeDto()
            when {
                skin.id in unlocked -> {
                    map[vehicle.id] = cur.copy(equippedSkinId = skin.id)
                    dto.copy(vehicleUpgradesById = map, unlockedVehicleSkinIds = unlocked) to true
                }
                dto.coins >= skin.price -> {
                    map[vehicle.id] = cur.copy(equippedSkinId = skin.id)
                    dto.copy(
                        coins = dto.coins - skin.price,
                        unlockedVehicleSkinIds = unlocked + skin.id,
                        vehicleUpgradesById = map
                    ) to true
                }
                else -> dto to false
            }
        }
    }

    suspend fun setWeatherPreference(pref: WeatherPreference) {
        edit { dto -> dto.copy(weatherPreferenceId = pref.id) to Unit }
    }

    suspend fun setGameDifficulty(difficulty: GameDifficulty) {
        edit { dto -> dto.copy(gameDifficultyId = difficulty.id) to Unit }
    }

    suspend fun setControlSizeMode(mode: ControlSizeMode) {
        edit { dto -> dto.copy(controlSizeModeId = mode.id) to Unit }
    }

    private fun PcSaveFileDto.toSavedRecords(): SavedRecords {
        val todayKey = MissionCatalog.currentDayKey()
        val isSameDay = dailyDayKey == todayKey
        val unlocked = unlockedItemIds + setOf(OutfitStyle.ORIGINAL.id, AccessoryStyle.NONE.id)
        val loadouts = FamilyCharacter.entries.associateWith { ch ->
            val dto = characterLoadouts[ch.name]
            CharacterLoadout(
                outfit = OutfitStyle.fromId(dto?.outfitId),
                accessory = AccessoryStyle.fromId(dto?.accessoryId)
            )
        }
        val daily = if (isSameDay) {
            MissionProgressStats(
                phonesCollected = dailyStats.phonesCollected,
                wifiZonesUsed = dailyStats.wifiZonesUsed,
                powerUpsCollected = dailyStats.powerUpsCollected,
                homeRecharges = dailyStats.homeRecharges,
                choresCompleted = dailyStats.choresCompleted,
                scoreAccumulated = dailyStats.scoreAccumulated,
                bestLevelReached = dailyStats.bestLevelReached,
                bestSingleRunScore = dailyStats.bestSingleRunScore
            )
        } else {
            MissionProgressStats()
        }
        val lifetime = MissionProgressStats(
            phonesCollected = maxOf(lifetimeStats.phonesCollected, bestPhones),
            wifiZonesUsed = lifetimeStats.wifiZonesUsed,
            powerUpsCollected = lifetimeStats.powerUpsCollected,
            homeRecharges = lifetimeStats.homeRecharges,
            choresCompleted = lifetimeStats.choresCompleted,
            scoreAccumulated = lifetimeStats.scoreAccumulated,
            bestLevelReached = bestLevel,
            bestSingleRunScore = bestScore
        )
        val runner = FamilyCharacter.playableFromName(selectedRunnerName) ?: FamilyCharacter.GIULY
        val chaser = ChaserType.fromId(selectedChaserId) ?: ChaserType.forRunner(runner)
        val mode = GameRunMode.entries.firstOrNull { it.id == runModeId } ?: GameRunMode.CAMPAIGN
        val campaigns = ChaserType.entries.associateWith { ch ->
            val dto = campaignProgressByChaser[ch.id]
            CampaignProgress(
                chaser = ch,
                highestStageCleared = (dto?.highestStageCleared ?: 0).coerceIn(0, 4),
                missionsCompleted = dto?.missionsCompleted ?: 0,
                bossDefeats = dto?.bossDefeats ?: 0,
                bestScore = dto?.bestScore ?: 0,
                totalCoinsEarned = dto?.totalCoinsEarned ?: 0,
                unlockedRewards = dto?.unlockedRewards ?: emptySet()
            )
        }
        val unlockedSkins = unlockedVehicleSkinIds + setOf(VehicleSkinStyle.CLASSIC.id)
        val vehicles = EscapeVehicleType.entries.associateWith { v ->
            val dto = vehicleUpgradesById[v.id]
            VehicleUpgradeState(
                vehicle = v,
                energyLevel = (dto?.energyLevel ?: 0).coerceIn(0, 3),
                rechargeLevel = (dto?.rechargeLevel ?: 0).coerceIn(0, 3),
                accelerationLevel = (dto?.accelerationLevel ?: 0).coerceIn(0, 3),
                handlingLevel = (dto?.handlingLevel ?: 0).coerceIn(0, 3),
                protectionLevel = (dto?.protectionLevel ?: 0).coerceIn(0, 3),
                equippedSkin = VehicleSkinStyle.fromId(dto?.equippedSkinId)
            )
        }
        return SavedRecords(
            bestScore = bestScore,
            bestLevel = bestLevel,
            bestPhones = bestPhones,
            coins = coins,
            unlockedItemIds = unlocked,
            characterLoadouts = loadouts,
            dailyDayKey = todayKey,
            dailyStats = daily,
            claimedDailyMissionIds = if (isSameDay) claimedDailyMissionIds else emptySet(),
            dailyBonusChestClaimed = if (isSameDay) dailyBonusChestClaimed else false,
            lifetimeStats = lifetime,
            claimedAchievementIds = claimedAchievementIds,
            weatherPreference = WeatherPreference.fromId(weatherPreferenceId),
            soundEnabled = soundEnabled,
            musicEnabled = musicEnabled,
            voicesEnabled = voicesEnabled,
            selectedRunner = runner,
            selectedChaser = chaser,
            runMode = mode,
            campaignProgressMap = campaigns,
            vehicleUpgrades = vehicles,
            unlockedVehicleSkinIds = unlockedSkins,
            gameDifficulty = GameDifficulty.fromId(gameDifficultyId),
            controlSizeMode = ControlSizeMode.fromId(controlSizeModeId)
        )
    }
}
