package com.example.game

/**
 * Clean bridge inside com.example.game allowing Etapa 2's fixed-timestep simulation
 * driver and automated engine tests to advance PcGameController deterministically
 * without modifying Etapa 1's PcGameController.kt.
 */
object PcSimulationBridge {
    fun stepFixed(controller: PcGameController, dtSec: Float) {
        controller.stepSimulationForTest(dtSec)
    }

    fun effectiveRoadSpeed(controller: PcGameController): Float =
        controller.getEffectiveRoadSpeedForTest()

    fun triggerChaserAbility(controller: PcGameController) {
        controller.triggerChaserSpecialAbilityNow()
    }

    fun injectEntities(
        controller: PcGameController,
        entities: List<RoadEntity>,
        clearInvulnerability: Boolean = true
    ) {
        controller.injectEntitiesForTest(entities, clearInvulnerability)
    }

    fun setChaserDistance(
        controller: PcGameController,
        distance: Float,
        chaserVisualLane: Float = 1f
    ) {
        controller.setChaserDistanceForTest(distance, chaserVisualLane)
    }

    fun getProximityTension(controller: PcGameController): Float =
        controller.getProximityTensionForTest()

    fun keepRunnerHealthy(controller: PcGameController) {
        controller.keepRunnerHealthyForTest()
    }

    fun grantCoins(controller: PcGameController, amount: Int) {
        controller.grantCoinsForTest(amount)
    }

    fun advanceBossIntro(controller: PcGameController) {
        controller.advanceBossIntroToActiveForTest()
    }

    fun applyBossDamage(controller: PcGameController, damage: Int) {
        controller.applyBossDamageForProgress(damage)
    }
}
