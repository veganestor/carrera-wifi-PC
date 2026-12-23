package com.example.pc.ui

import com.example.game.AccessoryStyle
import com.example.game.ChaserType
import com.example.game.EscapeVehicleType
import com.example.game.FamilyCharacter
import com.example.game.OutfitStyle
import com.example.game.VehicleSkinStyle
import com.example.game.VehicleUpgradeStat

/**
 * Complete PC desktop screen graph for Etapa 3.
 * Every screen has clean entry, focus state, and guaranteed back navigation
 * with zero dead-end routes.
 */
enum class PcScreen(val displayTitle: String) {
    MAIN_MENU("Menú Principal"),
    RUNNERS("Selección de Corredores"),
    CHASERS("Selección de Perseguidores"),
    CAMPAIGNS("Campañas y Jefes"),
    SCENARIOS("Escenarios"),
    SHOP("Tienda"),
    INVENTORY("Inventario"),
    MISSIONS_AND_ACHIEVEMENTS("Misiones y Logros"),
    STATISTICS("Estadísticas"),
    SETTINGS("Configuración"),
    GAMEPLAY("En Carrera")
}

/**
 * All 11 required Main Menu entries in exact user-specified order.
 */
enum class MainMenuEntry(
    val id: String,
    val label: String,
    val subtitle: String,
    val emoji: String,
    val targetScreen: PcScreen? // null = Exit confirmation
) {
    PLAY("play", "Jugar", "Iniciar persecución 16:9", "▶", PcScreen.GAMEPLAY),
    CAMPAIGNS("campaigns", "Campañas", "3 campañas y jefes finales", "🏆", PcScreen.CAMPAIGNS),
    RUNNERS("runners", "Personajes", "Néstor, Giuly y Ludma", "🏃", PcScreen.RUNNERS),
    CHASERS("chasers", "Perseguidores", "Caro, Nutrióloga y CaníVare", "🚨", PcScreen.CHASERS),
    SCENARIOS("scenarios", "Escenarios", "4 entornos 16:9 y climas", "🌆", PcScreen.SCENARIOS),
    SHOP("shop", "Tienda", "Atuendos, skins y mejoras", "🛍️", PcScreen.SHOP),
    INVENTORY("inventory", "Inventario", "Equipar tus artículos", "🎒", PcScreen.INVENTORY),
    MISSIONS("missions", "Misiones y Logros", "Retos diarios y trofeos", "🎯", PcScreen.MISSIONS_AND_ACHIEVEMENTS),
    STATISTICS("stats", "Estadísticas", "Récords y datos reales", "📊", PcScreen.STATISTICS),
    SETTINGS("settings", "Configuración", "Video, audio y controles", "⚙️", PcScreen.SETTINGS),
    EXIT("exit", "Salir", "Cerrar Carrera WiFi PC", "🚪", null)
}

enum class ShopCategoryTab(val label: String, val emoji: String) {
    OUTFITS("Atuendos", "👕"),
    ACCESSORIES("Accesorios", "🕶️"),
    VEHICLE_SKINS("Skins Vehículos", "🎨"),
    VEHICLE_UPGRADES("Mejoras Vehículos", "🔧"),
    ABILITIES("Habilidades", "⚡")
}

sealed class PendingShopPurchase {
    abstract val itemName: String
    abstract val itemDescription: String
    abstract val price: Int

    data class BuyOutfit(val runner: FamilyCharacter, val outfit: OutfitStyle) : PendingShopPurchase() {
        override val itemName: String = outfit.displayName
        override val itemDescription: String = "${outfit.subtitle} (se equipará en ${runner.displayName})"
        override val price: Int = outfit.price
    }

    data class BuyAccessory(val runner: FamilyCharacter, val accessory: AccessoryStyle) : PendingShopPurchase() {
        override val itemName: String = accessory.displayName
        override val itemDescription: String = "${accessory.subtitle} (se equipará en ${runner.displayName})"
        override val price: Int = accessory.price
    }

    data class BuyVehicleSkin(val vehicle: EscapeVehicleType, val skin: VehicleSkinStyle) : PendingShopPurchase() {
        override val itemName: String = skin.displayName
        override val itemDescription: String = "${skin.subtitle} (para ${vehicle.displayName})"
        override val price: Int = skin.price
    }

    data class BuyVehicleUpgrade(
        val vehicle: EscapeVehicleType,
        val stat: VehicleUpgradeStat,
        val nextLevel: Int,
        override val price: Int
    ) : PendingShopPurchase() {
        override val itemName: String = "${stat.title} Nv.$nextLevel"
        override val itemDescription: String = "${vehicle.displayName}: ${stat.description}"
    }
}

/**
 * Pure, testable UI navigation state machine managing backstack, keyboard/joystick focus index,
 * modal confirmations (Exit, Purchase, Reset Defaults, Boss Intro), and sub-tabs.
 */
data class PcUiNavigationState(
    val currentScreen: PcScreen = PcScreen.MAIN_MENU,
    val backStack: List<PcScreen> = emptyList(),
    val mainMenuFocusIndex: Int = 0,
    val shopTab: ShopCategoryTab = ShopCategoryTab.OUTFITS,
    val shopTargetRunner: FamilyCharacter = FamilyCharacter.GIULY,
    val inventoryTargetRunner: FamilyCharacter = FamilyCharacter.GIULY,
    val missionsShowAchievementsTab: Boolean = false,
    val campaignFocusedChaser: ChaserType = ChaserType.LA_NUTRIOLOGA,
    val bossIntroChaser: ChaserType? = null,
    val pendingPurchase: PendingShopPurchase? = null,
    val showExitConfirmation: Boolean = false,
    val showResetSettingsConfirmation: Boolean = false,
    val statusBannerMessage: String? = null
) {
    fun navigateTo(target: PcScreen): PcUiNavigationState {
        if (target == currentScreen) return this
        val nextStack = if (target == PcScreen.MAIN_MENU) {
            emptyList()
        } else {
            backStack + currentScreen
        }
        return copy(
            currentScreen = target,
            backStack = nextStack,
            bossIntroChaser = null,
            pendingPurchase = null,
            showExitConfirmation = false,
            showResetSettingsConfirmation = false,
            statusBannerMessage = null
        )
    }

    fun navigateBack(): PcUiNavigationState {
        // Close active modals first without leaving the screen
        if (pendingPurchase != null) return copy(pendingPurchase = null)
        if (bossIntroChaser != null) return copy(bossIntroChaser = null)
        if (showResetSettingsConfirmation) return copy(showResetSettingsConfirmation = false)
        if (showExitConfirmation) return copy(showExitConfirmation = false)

        if (currentScreen == PcScreen.MAIN_MENU) {
            return copy(showExitConfirmation = true)
        }
        val previous = backStack.lastOrNull() ?: PcScreen.MAIN_MENU
        val remaining = if (backStack.isNotEmpty()) backStack.dropLast(1) else emptyList()
        return copy(
            currentScreen = previous,
            backStack = remaining,
            statusBannerMessage = null
        )
    }

    fun moveMainMenuFocus(delta: Int): PcUiNavigationState {
        val count = MainMenuEntry.entries.size
        val next = (mainMenuFocusIndex + delta).mod(count)
        return copy(mainMenuFocusIndex = next)
    }

    val focusedMainMenuEntry: MainMenuEntry
        get() = MainMenuEntry.entries[mainMenuFocusIndex.coerceIn(0, MainMenuEntry.entries.lastIndex)]
}
