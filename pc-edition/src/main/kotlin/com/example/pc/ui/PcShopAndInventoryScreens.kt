package com.example.pc.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.AccessoryStyle
import com.example.game.CharacterAbility
import com.example.game.EscapeVehicleType
import com.example.game.FamilyCharacter
import com.example.game.GameUiState
import com.example.game.OutfitStyle
import com.example.game.PcGameController
import com.example.game.VehicleSkinStyle
import com.example.game.VehicleUpgradeStat
import com.example.ui.theme.EnergyHigh
import com.example.ui.theme.MangoGold
import com.example.ui.theme.OnDarkMuted
import com.example.ui.theme.SunsetCoral
import com.example.ui.theme.WifiCyan

/**
 * Pure transaction guard preventing duplicate purchases, double charges,
 * or buying achievement-exclusive / maxed-out items.
 */
object PcShopTransactionGuard {
    fun executeConfirmedPurchase(
        purchase: PendingShopPurchase,
        controller: PcGameController
    ): Pair<Boolean, String> {
        val state = controller.uiState.value
        val coinsBefore = state.coins
        return when (purchase) {
            is PendingShopPurchase.BuyOutfit -> {
                if (purchase.outfit.isAchievementExclusive) {
                    return false to "Este atuendo se desbloquea exclusivamente mediante logros."
                }
                if (purchase.outfit.id in state.unlockedItemIds) {
                    controller.unlockOrEquipOutfit(purchase.runner, purchase.outfit)
                    return false to "Ya posees ${purchase.outfit.displayName}. Se ha equipado sin cobrar de nuevo."
                }
                if (coinsBefore < purchase.price) {
                    return false to "Monedas insuficientes (necesitas ${purchase.price} 🪙)."
                }
                controller.unlockOrEquipOutfit(purchase.runner, purchase.outfit)
                val unlocked = purchase.outfit.id in controller.uiState.value.unlockedItemIds
                unlocked to if (unlocked) "¡Comprado y equipado: ${purchase.outfit.displayName}!" else "No se pudo completar la compra."
            }

            is PendingShopPurchase.BuyAccessory -> {
                if (purchase.accessory.id in state.unlockedItemIds) {
                    controller.unlockOrEquipAccessory(purchase.runner, purchase.accessory)
                    return false to "Ya posees ${purchase.accessory.displayName}. Se ha equipado sin cobrar de nuevo."
                }
                if (coinsBefore < purchase.price) {
                    return false to "Monedas insuficientes (necesitas ${purchase.price} 🪙)."
                }
                controller.unlockOrEquipAccessory(purchase.runner, purchase.accessory)
                val unlocked = purchase.accessory.id in controller.uiState.value.unlockedItemIds
                unlocked to if (unlocked) "¡Comprado y equipado: ${purchase.accessory.displayName}!" else "No se pudo completar la compra."
            }

            is PendingShopPurchase.BuyVehicleSkin -> {
                if (purchase.skin.id in state.unlockedVehicleSkinIds) {
                    controller.unlockOrEquipVehicleSkin(purchase.vehicle, purchase.skin)
                    return false to "Ya posees la skin ${purchase.skin.displayName}. Se ha equipado sin cobrar."
                }
                if (coinsBefore < purchase.price) {
                    return false to "Monedas insuficientes (necesitas ${purchase.price} 🪙)."
                }
                controller.unlockOrEquipVehicleSkin(purchase.vehicle, purchase.skin)
                val unlocked = purchase.skin.id in controller.uiState.value.unlockedVehicleSkinIds
                unlocked to if (unlocked) "¡Skin adquirida y equipada: ${purchase.skin.displayName}!" else "No se pudo completar la compra."
            }

            is PendingShopPurchase.BuyVehicleUpgrade -> {
                val currentLv = state.vehicleUpgradeFor(purchase.vehicle).levelFor(purchase.stat)
                val expectedCost = purchase.stat.costForNextLevel(currentLv)
                if (expectedCost == null || currentLv >= purchase.stat.maxLevel) {
                    return false to "Esta mejora ya está al nivel máximo."
                }
                if (currentLv + 1 != purchase.nextLevel) {
                    return false to "Esta mejora ya fue aplicada anteriormente (sin cobro doble)."
                }
                if (coinsBefore < expectedCost) {
                    return false to "Monedas insuficientes (necesitas $expectedCost 🪙)."
                }
                controller.upgradeVehicleStat(purchase.vehicle, purchase.stat)
                val newLv = controller.uiState.value.vehicleUpgradeFor(purchase.vehicle).levelFor(purchase.stat)
                val upgraded = newLv == currentLv + 1
                upgraded to if (upgraded) "¡${purchase.stat.title} mejorada a Nv.$newLv!" else "No se pudo aplicar la mejora."
            }
        }
    }
}

/**
 * Full PC Shop with 5 real categories, visual character/item previews,
 * real pricing, coin balance, and anti-duplicate purchase confirmation dialog.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PcShopScreen(
    state: GameUiState,
    activeTab: ShopCategoryTab,
    targetRunner: FamilyCharacter,
    pendingPurchase: PendingShopPurchase?,
    statusMessage: String?,
    animClockSec: Float,
    onSelectTab: (ShopCategoryTab) -> Unit,
    onSelectTargetRunner: (FamilyCharacter) -> Unit,
    onEquipOutfitDirectly: (FamilyCharacter, OutfitStyle) -> Unit,
    onEquipAccessoryDirectly: (FamilyCharacter, AccessoryStyle) -> Unit,
    onEquipVehicleSkinDirectly: (EscapeVehicleType, VehicleSkinStyle) -> Unit,
    onRequestPurchase: (PendingShopPurchase) -> Unit,
    onConfirmPurchase: () -> Unit,
    onCancelPurchase: () -> Unit,
    onOpenInventory: () -> Unit,
    onBack: () -> Unit
) {
    val runnerVehicle = EscapeVehicleType.forRunner(targetRunner) ?: EscapeVehicleType.ELECTRIC_SCOOTER
    val vehicleState = state.vehicleUpgradeFor(runnerVehicle)
    val loadout = state.loadoutFor(targetRunner)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xE8090F22), Color(0xF2121832))))
            .padding(24.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            PcScreenHeader(
                title = "TIENDA DE CARRERA WIFI",
                subtitle = "Personaliza atuendos, accesorios, skins y mejoras con precios reales",
                coins = state.coins,
                accent = MangoGold,
                onBack = onBack
            ) {
                PcArcadeButton("Ver Inventario", emoji = "🎒", accent = WifiCyan, onClick = onOpenInventory)
            }

            if (!statusMessage.isNullOrBlank()) {
                Surface(color = Color(0xDD112A2A), shape = RoundedCornerShape(12.dp), border = BorderStroke(1.dp, EnergyHigh)) {
                    Text(
                        text = statusMessage,
                        fontFamily = PcGameFonts.Nunito,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = EnergyHigh,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }
            }

            // Category Tabs
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ShopCategoryTab.entries.forEach { tab ->
                    PcArcadeButton(
                        label = tab.label,
                        emoji = tab.emoji,
                        accent = MangoGold,
                        selected = tab == activeTab,
                        onClick = { onSelectTab(tab) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                // Left Live Preview Panel
                Surface(
                    modifier = Modifier.width(280.dp).fillMaxHeight(),
                    color = Color(0xDC0E162E),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(1.4.dp, targetRunner.accentColor.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text("VISTA PREVIA", fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = WifiCyan)
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(FamilyCharacter.NESTOR, FamilyCharacter.GIULY, FamilyCharacter.LUDMA).forEach { r ->
                                    val active = r == targetRunner
                                    Surface(
                                        color = if (active) r.accentColor.copy(alpha = 0.3f) else Color(0xFF1A2340),
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(if (active) 1.8.dp else 1.dp, if (active) r.accentColor else Color(0x33FFFFFF)),
                                        modifier = Modifier.clickable { onSelectTargetRunner(r) }
                                    ) {
                                        Text(
                                            text = r.displayName,
                                            fontFamily = PcGameFonts.Fredoka,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                        )
                                    }
                                }
                            }
                            PcArtworkImage(
                                drawableRes = targetRunner.imageRes,
                                contentDescription = targetRunner.displayName,
                                modifier = Modifier.size(96.dp).clip(CircleShape).border(2.5.dp, targetRunner.accentColor, CircleShape)
                            )
                            LiveSpriteMiniPreview(
                                spriteRes = targetRunner.rearSpriteSheetRes,
                                animClockSec = animClockSec,
                                isChaser = false,
                                modifier = Modifier.size(88.dp)
                            )
                        }

                        Surface(color = Color(0xBB080D1C), shape = RoundedCornerShape(14.dp), modifier = Modifier.fillMaxWidth()) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Equipado en ${targetRunner.displayName}", fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = MangoGold)
                                Text("👕 Atuendo: ${loadout.outfit.displayName}", fontFamily = PcGameFonts.Nunito, fontSize = 12.sp, color = Color.White)
                                Text("🕶️ Accesorio: ${loadout.accessory.displayName}", fontFamily = PcGameFonts.Nunito, fontSize = 12.sp, color = Color.White)
                                Text("${runnerVehicle.emoji} Vehículo: ${runnerVehicle.shortLabel}", fontFamily = PcGameFonts.Nunito, fontSize = 12.sp, color = WifiCyan)
                                Text("🎨 Skin: ${vehicleState.equippedSkin.displayName}", fontFamily = PcGameFonts.Nunito, fontSize = 12.sp, color = OnDarkMuted)
                            }
                        }
                    }
                }

                // Right Catalog Scroll Grid
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (activeTab) {
                        ShopCategoryTab.OUTFITS -> {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutfitStyle.entries.forEach { outfit ->
                                    val owned = outfit.id in state.unlockedItemIds
                                    val equipped = loadout.outfit == outfit
                                    ShopItemCard(
                                        title = outfit.displayName,
                                        description = outfit.exclusiveAchievementHint ?: outfit.subtitle,
                                        swatchColor = outfit.previewColor,
                                        price = outfit.price,
                                        owned = owned,
                                        equipped = equipped,
                                        lockedByAchievement = !owned && outfit.isAchievementExclusive,
                                        canAfford = state.coins >= outfit.price,
                                        onAction = {
                                            if (owned) {
                                                onEquipOutfitDirectly(targetRunner, outfit)
                                            } else if (!outfit.isAchievementExclusive) {
                                                onRequestPurchase(PendingShopPurchase.BuyOutfit(targetRunner, outfit))
                                            }
                                        }
                                    )
                                }
                            }
                        }

                        ShopCategoryTab.ACCESSORIES -> {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                AccessoryStyle.entries.forEach { acc ->
                                    val owned = acc.id in state.unlockedItemIds
                                    val equipped = loadout.accessory == acc
                                    ShopItemCard(
                                        title = acc.displayName,
                                        description = acc.subtitle,
                                        swatchColor = acc.previewColor,
                                        price = acc.price,
                                        owned = owned,
                                        equipped = equipped,
                                        lockedByAchievement = false,
                                        canAfford = state.coins >= acc.price,
                                        onAction = {
                                            if (owned) {
                                                onEquipAccessoryDirectly(targetRunner, acc)
                                            } else {
                                                onRequestPurchase(PendingShopPurchase.BuyAccessory(targetRunner, acc))
                                            }
                                        }
                                    )
                                }
                            }
                        }

                        ShopCategoryTab.VEHICLE_SKINS -> {
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                VehicleSkinStyle.entries.forEach { skin ->
                                    val owned = skin.id in state.unlockedVehicleSkinIds
                                    val equipped = vehicleState.equippedSkin == skin
                                    ShopItemCard(
                                        title = "${runnerVehicle.emoji} ${skin.displayName}",
                                        description = skin.subtitle,
                                        swatchColor = skin.primaryColor ?: runnerVehicle.accentColor,
                                        price = skin.price,
                                        owned = owned,
                                        equipped = equipped,
                                        lockedByAchievement = false,
                                        canAfford = state.coins >= skin.price,
                                        onAction = {
                                            if (owned) {
                                                onEquipVehicleSkinDirectly(runnerVehicle, skin)
                                            } else {
                                                onRequestPurchase(PendingShopPurchase.BuyVehicleSkin(runnerVehicle, skin))
                                            }
                                        }
                                    )
                                }
                            }
                        }

                        ShopCategoryTab.VEHICLE_UPGRADES -> {
                            Text(
                                text = "Mejoras reales para ${runnerVehicle.emoji} ${runnerVehicle.displayName} (${targetRunner.displayName})",
                                fontFamily = PcGameFonts.Fredoka,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                color = WifiCyan
                            )
                            VehicleUpgradeStat.entries.forEach { stat ->
                                val lv = vehicleState.levelFor(stat)
                                val cost = stat.costForNextLevel(lv)
                                Surface(
                                    color = Color(0xDE111B36),
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.2.dp, WifiCyan.copy(alpha = 0.35f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text("${stat.emoji} ${stat.title}  (Nivel $lv / ${stat.maxLevel})", fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White)
                                            Text(stat.description, fontFamily = PcGameFonts.Nunito, fontSize = 12.sp, color = OnDarkMuted)
                                            LinearProgressIndicator(
                                                progress = { lv.toFloat() / stat.maxLevel.toFloat() },
                                                modifier = Modifier.fillMaxWidth(0.75f).height(7.dp).clip(RoundedCornerShape(4.dp)),
                                                color = EnergyHigh,
                                                trackColor = Color(0xFF1E293B)
                                            )
                                        }
                                        Spacer(Modifier.width(12.dp))
                                        if (cost == null) {
                                            Surface(color = EnergyHigh.copy(alpha = 0.2f), shape = RoundedCornerShape(10.dp)) {
                                                Text("✓ NIVEL MÁXIMO", fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = EnergyHigh, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                                            }
                                        } else {
                                            PcArcadeButton(
                                                label = "Mejorar ($cost 🪙)",
                                                accent = MangoGold,
                                                enabled = state.coins >= cost,
                                                onClick = {
                                                    onRequestPurchase(
                                                        PendingShopPurchase.BuyVehicleUpgrade(
                                                            vehicle = runnerVehicle,
                                                            stat = stat,
                                                            nextLevel = lv + 1,
                                                            price = cost
                                                        )
                                                    )
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        ShopCategoryTab.ABILITIES -> {
                            Text(
                                text = "Habilidades especiales de los corredores (incluidas y activables con E / Q)",
                                fontFamily = PcGameFonts.Fredoka,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = MangoGold
                            )
                            CharacterAbility.entries.forEach { ability ->
                                Surface(
                                    color = Color(0xDE111B36),
                                    shape = RoundedCornerShape(16.dp),
                                    border = BorderStroke(1.3.dp, ability.accentColor.copy(alpha = 0.55f)),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        PcArtworkImage(
                                            drawableRes = ability.owner.imageRes,
                                            contentDescription = ability.owner.displayName,
                                            modifier = Modifier.size(64.dp).clip(CircleShape).border(2.dp, ability.accentColor, CircleShape)
                                        )
                                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                            Text("${ability.emoji} ${ability.displayName} — ${ability.owner.displayName}", fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
                                            Text(ability.description, fontFamily = PcGameFonts.Nunito, fontSize = 12.sp, color = OnDarkMuted)
                                            Text("Duración: ${ability.durationSec}s  •  Enfriamiento: ${ability.cooldownSec}s", fontFamily = PcGameFonts.Nunito, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = ability.accentColor)
                                        }
                                        Surface(color = EnergyHigh.copy(alpha = 0.22f), shape = RoundedCornerShape(10.dp)) {
                                            Text("✓ DESBLOQUEADA", fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 11.sp, color = EnergyHigh, modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Purchase Confirmation Dialog
        if (pendingPurchase != null) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color(0xBC050814)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier.widthIn(max = 460.dp).padding(20.dp),
                    color = Color(0xF5121B36),
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(2.dp, MangoGold)
                ) {
                    Column(modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("CONFIRMAR COMPRA", fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp, color = MangoGold)
                        Text(pendingPurchase.itemName, fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = Color.White)
                        Text(pendingPurchase.itemDescription, fontFamily = PcGameFonts.Nunito, fontSize = 13.sp, color = OnDarkMuted)
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            PcStatPill("PRECIO", "🪙 ${pendingPurchase.price}", MangoGold, Modifier.weight(1f))
                            PcStatPill("SALDO RESTANTE", "🪙 ${(state.coins - pendingPurchase.price).coerceAtLeast(0)}", WifiCyan, Modifier.weight(1f))
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            PcArcadeButton("Cancelar", accent = Color(0xFF94A3B8), onClick = onCancelPurchase)
                            Spacer(Modifier.width(10.dp))
                            PcArcadeButton("✓ Confirmar Compra", isPrimaryHero = true, onClick = onConfirmPurchase)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ShopItemCard(
    title: String,
    description: String,
    swatchColor: Color,
    price: Int,
    owned: Boolean,
    equipped: Boolean,
    lockedByAchievement: Boolean,
    canAfford: Boolean,
    onAction: () -> Unit
) {
    Surface(
        modifier = Modifier.width(255.dp),
        color = if (equipped) swatchColor.copy(alpha = 0.20f) else Color(0xDF101933),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(if (equipped) 2.2.dp else 1.2.dp, if (equipped) EnergyHigh else swatchColor.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PcColorSwatchBadge(swatchColor, 26.dp)
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = Color.White, maxLines = 1)
                    Text(description, fontFamily = PcGameFonts.Nunito, fontSize = 11.sp, color = OnDarkMuted, maxLines = 2)
                }
            }
            val buttonLabel = when {
                equipped -> "✓ Equipado"
                owned -> "Equipar"
                lockedByAchievement -> "🏆 Solo por Logro"
                else -> "Comprar ($price 🪙)"
            }
            PcArcadeButton(
                label = buttonLabel,
                accent = if (owned) EnergyHigh else MangoGold,
                selected = equipped,
                enabled = owned || (!lockedByAchievement && canAfford),
                onClick = onAction,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

/**
 * Dedicated PC Inventory screen showing strictly acquired items and currently equipped gear.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PcInventoryScreen(
    state: GameUiState,
    targetRunner: FamilyCharacter,
    onSelectTargetRunner: (FamilyCharacter) -> Unit,
    onEquipOutfit: (FamilyCharacter, OutfitStyle) -> Unit,
    onEquipAccessory: (FamilyCharacter, AccessoryStyle) -> Unit,
    onEquipVehicleSkin: (EscapeVehicleType, VehicleSkinStyle) -> Unit,
    onOpenShop: () -> Unit,
    onBack: () -> Unit
) {
    val loadout = state.loadoutFor(targetRunner)
    val vehicle = EscapeVehicleType.forRunner(targetRunner) ?: EscapeVehicleType.ELECTRIC_SCOOTER
    val vState = state.vehicleUpgradeFor(vehicle)
    val ownedOutfits = OutfitStyle.entries.filter { it.id in state.unlockedItemIds }
    val ownedAccessories = AccessoryStyle.entries.filter { it.id in state.unlockedItemIds }
    val ownedSkins = VehicleSkinStyle.entries.filter { it.id in state.unlockedVehicleSkinIds }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xE8081122), Color(0xF20D1A32))))
            .padding(24.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            PcScreenHeader(
                title = "INVENTARIO Y EQUIPAMIENTO",
                subtitle = "Artículos adquiridos y equipamiento activo para ${targetRunner.displayName}",
                coins = state.coins,
                accent = WifiCyan,
                onBack = onBack
            ) {
                PcArcadeButton("Ir a la Tienda", emoji = "🛍️", accent = MangoGold, onClick = onOpenShop)
            }

            // Runner selector bar
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                listOf(FamilyCharacter.NESTOR, FamilyCharacter.GIULY, FamilyCharacter.LUDMA).forEach { r ->
                    PcArcadeButton(
                        label = r.displayName,
                        subtitle = "${state.loadoutFor(r).outfit.displayName} · ${state.loadoutFor(r).accessory.displayName}",
                        accent = r.accentColor,
                        selected = r == targetRunner,
                        onClick = { onSelectTargetRunner(r) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                InventorySection("👕 Atuendos Adquiridos (${ownedOutfits.size}/${OutfitStyle.entries.size})") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ownedOutfits.forEach { outfit ->
                            val equipped = loadout.outfit == outfit
                            PcArcadeButton(
                                label = if (equipped) "✓ ${outfit.displayName}" else outfit.displayName,
                                subtitle = if (equipped) "Equipado" else "Clic para equipar",
                                accent = outfit.previewColor,
                                selected = equipped,
                                onClick = { onEquipOutfit(targetRunner, outfit) }
                            )
                        }
                    }
                }

                InventorySection("🕶️ Accesorios Adquiridos (${ownedAccessories.size}/${AccessoryStyle.entries.size})") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ownedAccessories.forEach { acc ->
                            val equipped = loadout.accessory == acc
                            PcArcadeButton(
                                label = if (equipped) "✓ ${acc.displayName}" else acc.displayName,
                                subtitle = if (equipped) "Equipado" else "Clic para equipar",
                                accent = acc.previewColor,
                                selected = equipped,
                                onClick = { onEquipAccessory(targetRunner, acc) }
                            )
                        }
                    }
                }

                InventorySection("${vehicle.emoji} Skins y Mejoras de ${vehicle.displayName}") {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ownedSkins.forEach { skin ->
                            val equipped = vState.equippedSkin == skin
                            PcArcadeButton(
                                label = if (equipped) "✓ ${skin.displayName}" else skin.displayName,
                                subtitle = if (equipped) "Skin activa" else "Aplicar skin",
                                accent = skin.glowColor,
                                selected = equipped,
                                onClick = { onEquipVehicleSkin(vehicle, skin) }
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        VehicleUpgradeStat.entries.forEach { stat ->
                            PcStatPill(
                                label = "${stat.emoji} ${stat.title.take(11)}",
                                value = "Nv.${vState.levelFor(stat)}/${stat.maxLevel}",
                                accent = WifiCyan,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun InventorySection(title: String, content: @Composable () -> Unit) {
    Surface(
        color = Color(0xDC0F1830),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.2.dp, Color(0x36FFFFFF)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
            content()
        }
    }
}
