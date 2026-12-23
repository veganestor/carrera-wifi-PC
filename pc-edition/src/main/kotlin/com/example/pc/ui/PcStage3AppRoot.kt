package com.example.pc.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.example.game.GameDifficulty
import com.example.game.GamePhase
import com.example.game.GameRunMode
import com.example.game.GameUiState
import com.example.game.PcGameController
import com.example.pc.engine.PcDesktopSettings
import com.example.pc.engine.PcFpsLimit
import com.example.pc.engine.PcGraphicsQuality
import com.example.pc.engine.PcPlayerStatistics
import com.example.pc.engine.PcResolutionPreset
import com.example.pc.engine.PcSettingsStore
import com.example.pc.input.JoystickStatus
import com.example.pc.input.PcControlBindings
import com.example.pc.input.PcGameAction
import com.example.pc.input.PcInputDispatcher
import com.example.pc.render.PcRunnerCanvasView
import com.example.pc.scenarios.PcScenarioRegistry
import com.example.pc.scenarios.PcScenarioSpec
import com.example.pc.scenarios.ScenarioTransitionState
import com.example.ui.theme.OnDarkMuted
import com.example.ui.theme.SunsetCoral
import java.awt.event.KeyEvent

/**
 * Pure keyboard / joystick router uniting all 11 PC screens with zero dead ends.
 * Tested directly in automated tests to guarantee full keyboard & joystick navigation.
 */
object PcStage3InputRouter {
    fun handleKeyPress(
        awtKeyCode: Int,
        navState: PcUiNavigationState,
        settings: PcDesktopSettings,
        controller: PcGameController,
        onUpdateNav: (PcUiNavigationState) -> Unit,
        onStartGameplay: () -> Unit,
        onToggleFullscreen: () -> Unit,
        onRequestExit: () -> Unit
    ): Boolean {
        // Always allow F11 fullscreen toggle globally
        val fullscreenKey = settings.keyBindings[PcGameAction.TOGGLE_FULLSCREEN] ?: KeyEvent.VK_F11
        if (awtKeyCode == fullscreenKey) {
            onToggleFullscreen()
            return true
        }

        // Exit confirmation modal shortcuts
        if (navState.showExitConfirmation) {
            return when (awtKeyCode) {
                KeyEvent.VK_ENTER -> {
                    onRequestExit()
                    true
                }
                KeyEvent.VK_ESCAPE -> {
                    onUpdateNav(navState.copy(showExitConfirmation = false))
                    true
                }
                else -> false
            }
        }

        // Gameplay screen routes directly into PcInputDispatcher
        if (navState.currentScreen == PcScreen.GAMEPLAY) {
            if (PcInputDispatcher.dispatchQuestionOptionKey(awtKeyCode, controller)) return true
            val action = PcControlBindings.resolveAction(settings.keyBindings, awtKeyCode)
            if (action != null) {
                return PcInputDispatcher.dispatch(action, controller, onToggleFullscreen)
            }
            return false
        }

        // Non-gameplay menu screens: ESC goes back cleanly without losing selections
        if (awtKeyCode == KeyEvent.VK_ESCAPE) {
            onUpdateNav(navState.navigateBack())
            return true
        }

        // Main Menu keyboard navigation across all 11 entries
        if (navState.currentScreen == PcScreen.MAIN_MENU) {
            return when (awtKeyCode) {
                KeyEvent.VK_DOWN, KeyEvent.VK_RIGHT, KeyEvent.VK_TAB -> {
                    onUpdateNav(navState.moveMainMenuFocus(+1))
                    true
                }
                KeyEvent.VK_UP, KeyEvent.VK_LEFT -> {
                    onUpdateNav(navState.moveMainMenuFocus(-1))
                    true
                }
                KeyEvent.VK_ENTER, KeyEvent.VK_SPACE -> {
                    val entry = navState.focusedMainMenuEntry
                    if (entry.targetScreen == null) {
                        onUpdateNav(navState.copy(showExitConfirmation = true))
                    } else if (entry.targetScreen == PcScreen.GAMEPLAY) {
                        onStartGameplay()
                    } else {
                        onUpdateNav(navState.navigateTo(entry.targetScreen))
                    }
                    true
                }
                else -> false
            }
        }

        return false
    }

    fun handleJoystickAction(
        action: PcGameAction,
        navState: PcUiNavigationState,
        controller: PcGameController,
        onUpdateNav: (PcUiNavigationState) -> Unit,
        onStartGameplay: () -> Unit,
        onToggleFullscreen: () -> Unit
    ): Boolean {
        if (navState.currentScreen == PcScreen.GAMEPLAY) {
            return PcInputDispatcher.dispatch(action, controller, onToggleFullscreen)
        }
        return when (action) {
            PcGameAction.MOVE_LEFT -> {
                if (navState.currentScreen == PcScreen.MAIN_MENU) {
                    onUpdateNav(navState.moveMainMenuFocus(-1))
                    true
                } else {
                    false
                }
            }
            PcGameAction.MOVE_RIGHT -> {
                if (navState.currentScreen == PcScreen.MAIN_MENU) {
                    onUpdateNav(navState.moveMainMenuFocus(+1))
                    true
                } else {
                    false
                }
            }
            PcGameAction.JUMP, PcGameAction.CONFIRM -> {
                if (navState.currentScreen == PcScreen.MAIN_MENU) {
                    val entry = navState.focusedMainMenuEntry
                    if (entry.targetScreen == null) {
                        onUpdateNav(navState.copy(showExitConfirmation = true))
                    } else if (entry.targetScreen == PcScreen.GAMEPLAY) {
                        onStartGameplay()
                    } else {
                        onUpdateNav(navState.navigateTo(entry.targetScreen))
                    }
                    true
                } else {
                    false
                }
            }
            PcGameAction.PAUSE, PcGameAction.SLIDE -> {
                onUpdateNav(navState.navigateBack())
                true
            }
            else -> false
        }
    }
}

/**
 * Root Compose UI uniting the live 16:9 panoramic engine with all 11 PC Etapa 3 screens.
 */
@Composable
fun PcStage3AppRoot(
    controller: PcGameController,
    uiState: GameUiState,
    settingsStore: PcSettingsStore,
    settings: PcDesktopSettings,
    stats: PcPlayerStatistics,
    navState: PcUiNavigationState,
    transitionState: ScenarioTransitionState,
    joystickStatus: JoystickStatus,
    animClockSec: Float,
    renderFrameNonce: Long,
    currentRunMeters: Int,
    measuredFps: Int,
    remappingAction: PcGameAction?,
    remapNotice: String?,
    onUpdateNav: (PcUiNavigationState) -> Unit,
    onSelectScenario: (PcScenarioSpec) -> Unit,
    onStartRemap: (PcGameAction) -> Unit,
    onClearRemap: () -> Unit,
    onResetSettingsConfirmed: () -> Unit,
    onExitConfirmed: () -> Unit
) {
    val startLiveRun = {
        controller.startGame()
        onUpdateNav(navState.navigateTo(PcScreen.GAMEPLAY))
    }

    // In menu screens, let the 3D world gently scroll in the background for living panoramic presentation
    val canvasState = if (navState.currentScreen == PcScreen.GAMEPLAY) {
        uiState
    } else {
        uiState.copy(
            scrollOffset = (animClockSec * 0.28f),
            runAnimPhase = animClockSec * 6.5f
        )
    }

    CarreraWiFiPcTheme {
        PcRunnerCanvasView(
            state = canvasState,
            transitionState = transitionState,
            quality = settings.graphicsQuality,
            animClockSec = animClockSec,
            renderFrameNonce = renderFrameNonce
        ) { activeScenario ->
            Crossfade(
                targetState = navState.currentScreen,
                animationSpec = tween(durationMillis = 220)
            ) { screen ->
                when (screen) {
                    PcScreen.MAIN_MENU -> PcMainMenuScreen(
                        state = uiState,
                        scenario = activeScenario,
                        navState = navState,
                        joystickStatus = joystickStatus,
                        animClockSec = animClockSec,
                        onFocusEntry = { entry ->
                            onUpdateNav(navState.copy(mainMenuFocusIndex = MainMenuEntry.entries.indexOf(entry)))
                        },
                        onSelectEntry = { entry ->
                            if (entry.targetScreen == null) {
                                onUpdateNav(navState.copy(showExitConfirmation = true))
                            } else if (entry.targetScreen == PcScreen.GAMEPLAY) {
                                startLiveRun()
                            } else {
                                onUpdateNav(
                                    navState.copy(
                                        shopTargetRunner = uiState.selectedRunner,
                                        inventoryTargetRunner = uiState.selectedRunner,
                                        campaignFocusedChaser = uiState.selectedChaser
                                    ).navigateTo(entry.targetScreen)
                                )
                            }
                        },
                        onSelectDifficulty = { diff: GameDifficulty -> controller.selectDifficulty(diff) }
                    )

                    PcScreen.RUNNERS -> PcRunnersScreen(
                        state = uiState,
                        animClockSec = animClockSec,
                        onSelectRunner = { controller.selectRunner(it) },
                        onOpenShop = {
                            onUpdateNav(
                                navState.copy(
                                    shopTab = ShopCategoryTab.VEHICLE_UPGRADES,
                                    shopTargetRunner = uiState.selectedRunner
                                ).navigateTo(PcScreen.SHOP)
                            )
                        },
                        onOpenChasers = { onUpdateNav(navState.navigateTo(PcScreen.CHASERS)) },
                        onPlayNow = startLiveRun,
                        onBack = { onUpdateNav(navState.navigateBack()) }
                    )

                    PcScreen.CHASERS -> PcChasersScreen(
                        state = uiState,
                        animClockSec = animClockSec,
                        onSelectChaser = { controller.selectChaser(it) },
                        onOpenCampaigns = { chaser ->
                            onUpdateNav(navState.copy(campaignFocusedChaser = chaser).navigateTo(PcScreen.CAMPAIGNS))
                        },
                        onPlayNow = startLiveRun,
                        onBack = { onUpdateNav(navState.navigateBack()) }
                    )

                    PcScreen.CAMPAIGNS -> PcCampaignsScreen(
                        state = uiState,
                        focusedChaser = navState.campaignFocusedChaser,
                        bossIntroChaser = navState.bossIntroChaser,
                        onFocusChaser = { chaser ->
                            controller.selectChaser(chaser)
                            onUpdateNav(navState.copy(campaignFocusedChaser = chaser))
                        },
                        onSelectStageAndPlay = { chaser, stageNum ->
                            controller.selectRunMode(GameRunMode.CAMPAIGN)
                            controller.selectCampaignStage(chaser, stageNum)
                            startLiveRun()
                        },
                        onOpenBossIntro = { chaser ->
                            onUpdateNav(navState.copy(bossIntroChaser = chaser))
                        },
                        onCloseBossIntro = {
                            onUpdateNav(navState.copy(bossIntroChaser = null))
                        },
                        onStartBossBattle = { chaser ->
                            controller.startBossBattle(chaser)
                            onUpdateNav(navState.copy(bossIntroChaser = null).navigateTo(PcScreen.GAMEPLAY))
                        },
                        onStartFreeRun = {
                            controller.selectRunMode(GameRunMode.ENDLESS)
                            startLiveRun()
                        },
                        onBack = { onUpdateNav(navState.navigateBack()) }
                    )

                    PcScreen.SCENARIOS -> PcScenariosScreen(
                        state = uiState,
                        activeScenarioId = settings.selectedScenarioId,
                        onConfirmScenario = { chosen -> onSelectScenario(chosen) },
                        onConfirmAndPlay = { chosen ->
                            onSelectScenario(chosen)
                            startLiveRun()
                        },
                        onBack = { onUpdateNav(navState.navigateBack()) }
                    )

                    PcScreen.SHOP -> PcShopScreen(
                        state = uiState,
                        activeTab = navState.shopTab,
                        targetRunner = navState.shopTargetRunner,
                        pendingPurchase = navState.pendingPurchase,
                        statusMessage = navState.statusBannerMessage,
                        animClockSec = animClockSec,
                        onSelectTab = { tab -> onUpdateNav(navState.copy(shopTab = tab, statusBannerMessage = null)) },
                        onSelectTargetRunner = { r -> onUpdateNav(navState.copy(shopTargetRunner = r)) },
                        onEquipOutfitDirectly = { r, outfit ->
                            controller.unlockOrEquipOutfit(r, outfit)
                            onUpdateNav(navState.copy(statusBannerMessage = "Equipado en ${r.displayName}: ${outfit.displayName}"))
                        },
                        onEquipAccessoryDirectly = { r, acc ->
                            controller.unlockOrEquipAccessory(r, acc)
                            onUpdateNav(navState.copy(statusBannerMessage = "Equipado en ${r.displayName}: ${acc.displayName}"))
                        },
                        onEquipVehicleSkinDirectly = { v, skin ->
                            controller.unlockOrEquipVehicleSkin(v, skin)
                            onUpdateNav(navState.copy(statusBannerMessage = "Skin equipada en ${v.shortLabel}: ${skin.displayName}"))
                        },
                        onRequestPurchase = { pending ->
                            onUpdateNav(navState.copy(pendingPurchase = pending, statusBannerMessage = null))
                        },
                        onConfirmPurchase = {
                            val pending = navState.pendingPurchase
                            if (pending != null) {
                                val (_, msg) = PcShopTransactionGuard.executeConfirmedPurchase(pending, controller)
                                onUpdateNav(navState.copy(pendingPurchase = null, statusBannerMessage = msg))
                            }
                        },
                        onCancelPurchase = {
                            onUpdateNav(navState.copy(pendingPurchase = null))
                        },
                        onOpenInventory = {
                            onUpdateNav(navState.copy(inventoryTargetRunner = navState.shopTargetRunner).navigateTo(PcScreen.INVENTORY))
                        },
                        onBack = { onUpdateNav(navState.navigateBack()) }
                    )

                    PcScreen.INVENTORY -> PcInventoryScreen(
                        state = uiState,
                        targetRunner = navState.inventoryTargetRunner,
                        onSelectTargetRunner = { r -> onUpdateNav(navState.copy(inventoryTargetRunner = r)) },
                        onEquipOutfit = { r, outfit -> controller.unlockOrEquipOutfit(r, outfit) },
                        onEquipAccessory = { r, acc -> controller.unlockOrEquipAccessory(r, acc) },
                        onEquipVehicleSkin = { v, skin -> controller.unlockOrEquipVehicleSkin(v, skin) },
                        onOpenShop = { onUpdateNav(navState.navigateTo(PcScreen.SHOP)) },
                        onBack = { onUpdateNav(navState.navigateBack()) }
                    )

                    PcScreen.MISSIONS_AND_ACHIEVEMENTS -> PcMissionsAndAchievementsScreen(
                        state = uiState,
                        showAchievementsTab = navState.missionsShowAchievementsTab,
                        onSelectTab = { showAch -> onUpdateNav(navState.copy(missionsShowAchievementsTab = showAch)) },
                        onClaimDailyMission = { controller.claimDailyMission(it) },
                        onClaimDailyBonusChest = { controller.claimDailyBonusChest() },
                        onClaimAchievement = { controller.claimAchievement(it) },
                        onBack = { onUpdateNav(navState.navigateBack()) }
                    )

                    PcScreen.STATISTICS -> PcStatisticsScreen(
                        state = uiState,
                        stats = stats,
                        onBack = { onUpdateNav(navState.navigateBack()) }
                    )

                    PcScreen.SETTINGS -> PcSettingsScreen(
                        state = uiState,
                        settings = settings,
                        joystickStatus = joystickStatus,
                        remappingAction = remappingAction,
                        remapNotice = remapNotice,
                        showResetConfirmation = navState.showResetSettingsConfirmation,
                        onSelectResolution = { p: PcResolutionPreset -> settingsStore.updateBlocking { it.copy(resolution = p) } },
                        onToggleFullscreen = { settingsStore.updateBlocking { it.copy(windowMode = it.windowMode.toggled()) } },
                        onSelectFpsLimit = { f: PcFpsLimit -> settingsStore.updateBlocking { it.copy(fpsLimit = f) } },
                        onSelectQuality = { q: PcGraphicsQuality -> settingsStore.updateBlocking { it.copy(graphicsQuality = q) } },
                        onToggleFpsCounter = { settingsStore.updateBlocking { it.copy(showFpsCounter = !it.showFpsCounter) } },
                        onToggleControlHints = { settingsStore.updateBlocking { it.copy(showControlHints = !it.showControlHints) } },
                        onChangeMasterVolume = { vol -> settingsStore.updateBlocking { it.copy(masterVolume = vol.coerceIn(0f, 1f)) } },
                        onToggleMusic = { controller.toggleMusic() },
                        onToggleSound = { controller.toggleSound() },
                        onToggleVoices = { controller.toggleVoices() },
                        onToggleJoystick = { settingsStore.updateBlocking { it.copy(joystickEnabled = !it.joystickEnabled) } },
                        onChangeDeadzone = { dz -> settingsStore.updateBlocking { it.copy(joystickDeadzone = dz.coerceIn(0.12f, 0.65f)) } },
                        onStartRemap = onStartRemap,
                        onRequestResetDefaults = { onUpdateNav(navState.copy(showResetSettingsConfirmation = true)) },
                        onConfirmResetDefaults = {
                            onClearRemap()
                            onResetSettingsConfirmed()
                            onUpdateNav(navState.copy(showResetSettingsConfirmation = false))
                        },
                        onCancelResetDefaults = { onUpdateNav(navState.copy(showResetSettingsConfirmation = false)) },
                        onBack = {
                            onClearRemap()
                            onUpdateNav(navState.navigateBack())
                        }
                    )

                    PcScreen.GAMEPLAY -> PcGameplayHudScreen(
                        state = uiState,
                        scenario = activeScenario,
                        settings = settings,
                        currentRunMeters = currentRunMeters,
                        measuredFps = measuredFps,
                        bannerRemainingSec = transitionState.bannerRemainingSec,
                        onPause = { controller.pauseGame() },
                        onResume = { controller.resumeGame() },
                        onOpenSettingsFromPause = { onUpdateNav(navState.navigateTo(PcScreen.SETTINGS)) },
                        onRestartRun = { controller.startGame() },
                        onReturnMainMenu = {
                            controller.returnToLobby()
                            onUpdateNav(navState.navigateTo(PcScreen.MAIN_MENU))
                        },
                        onOpenShopFromEnd = {
                            controller.returnToLobby()
                            onUpdateNav(navState.navigateTo(PcScreen.MAIN_MENU).navigateTo(PcScreen.SHOP))
                        },
                        onOpenCampaignsFromEnd = {
                            controller.returnToLobby()
                            onUpdateNav(navState.navigateTo(PcScreen.MAIN_MENU).navigateTo(PcScreen.CAMPAIGNS))
                        },
                        onTriggerVehicleOrAbility = {
                            PcInputDispatcher.dispatch(PcGameAction.ACTIVATE_ABILITY_OR_VEHICLE, controller)
                        },
                        onTriggerDirectAbility = {
                            PcInputDispatcher.dispatch(PcGameAction.ACTIVATE_ABILITY_DIRECT, controller)
                        },
                        onAnswerChallenge = { controller.answerQuickChallenge(it) },
                        onContinueChallenge = { controller.continueAfterQuestionFeedback() },
                        onSelectHomeMode = { controller.selectHomeRechargeMode(it) },
                        onTapHomeBoost = { controller.tapHomeBoost() },
                        onLeaveHome = { controller.leaveHomeRecharge() },
                        onTapChore = { controller.tapHouseChore() },
                        onResumeAfterChore = { controller.resumeAfterChore() },
                        onNextStage = { controller.startNextCampaignStage() }
                    )
                }
            }

            // Global Exit Confirmation Modal
            if (navState.showExitConfirmation) {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color(0xC2050814)),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        modifier = Modifier.widthIn(max = 430.dp).padding(20.dp),
                        color = Color(0xF6111A33),
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(2.dp, SunsetCoral)
                    ) {
                        Column(modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("¿SALIR DE CARRERA WIFI PC?", fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, color = Color.White)
                            Text("Tu progreso, monedas, inventario y configuración están guardados de forma segura.", fontFamily = PcGameFonts.Nunito, fontSize = 13.sp, color = OnDarkMuted)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                                PcArcadeButton("Cancelar (ESC)", accent = Color(0xFF94A3B8), onClick = {
                                    onUpdateNav(navState.copy(showExitConfirmation = false))
                                })
                                Spacer(Modifier.width(10.dp))
                                PcArcadeButton("🚪 Salir (Enter)", accent = SunsetCoral, selected = true, onClick = onExitConfirmed)
                            }
                        }
                    }
                }
            }
        }
    }
}
