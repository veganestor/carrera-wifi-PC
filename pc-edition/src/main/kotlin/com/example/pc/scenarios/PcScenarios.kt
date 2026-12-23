package com.example.pc.scenarios

import androidx.compose.ui.graphics.Color
import com.example.R
import com.example.game.WeatherCondition
import com.example.game.WeatherPreference
import java.util.concurrent.CopyOnWriteArrayList

enum class ScenarioArchitectureStyle {
    SUBURBAN_HOUSES,
    NEON_WIFI_AVENUE,
    STORMY_BOULEVARD,
    GOLDEN_RESIDENTIAL
}

enum class ScenarioAmbientEffect {
    FLOATING_LEAVES_AND_BIRDS,
    NEON_WIFI_PULSES,
    STORM_RAIN_AND_PUDDLES,
    SUNBEAMS_AND_DUST_MOTES
}

enum class ScenarioAudioMoodProfile(
    val id: String,
    val displayLabel: String,
    val weatherPreferenceHint: WeatherPreference
) {
    BRIGHT_SUBURBS("bright_suburbs", "Brisa suburbana brillante", WeatherPreference.SUNNY),
    ELECTRO_NIGHT("electro_night", "Pulso urbano nocturno 5G", WeatherPreference.NIGHT),
    THUNDER_CHASE("thunder_chase", "Tormenta eléctrica intensa", WeatherPreference.STORM),
    WARM_SUNSET("warm_sunset", "Atardecer cálido residencial", WeatherPreference.SUNSET)
}

/**
 * Complete visual, atmospheric, environmental, and audio specification for a selectable PC scenario.
 * Scenarios enrich visual identity, dynamic lighting, roadside architecture, obstacle styling,
 * weather, and audio mood while preserving 100% identical gameplay physics & fairness.
 */
data class PcScenarioSpec(
    val id: String,
    val name: String,
    val subtitle: String,
    val badgeEmoji: String,
    val description: String,
    val backdropDrawableRes: Int,
    val architectureStyle: ScenarioArchitectureStyle,
    val ambientEffect: ScenarioAmbientEffect,
    val audioMoodProfile: ScenarioAudioMoodProfile,
    val defaultWeather: WeatherCondition,
    val skyTop: Color,
    val skyMid: Color,
    val skyHorizon: Color,
    val celestOrbColor: Color,
    val roadBaseColor: Color,
    val roadShoulderColor: Color,
    val laneMarkingColor: Color,
    val grassNearColor: Color,
    val grassFarColor: Color,
    val sidewalkColor: Color,
    val buildingWallColors: List<Color>,
    val buildingRoofColors: List<Color>,
    val accentGlowColor: Color,
    val obstacleAccentColor: Color,
    val obstacleHazardColor: Color,
    val shadowTintColor: Color,
    val lightConeColor: Color,
    val streetLightsIntensity: Float,
    val roadWetness: Float, // 0f dry -> 1f wet reflections
    val rainOverlayIntensity: Float,
    val windStrength: Float,
    val sunbeamIntensity: Float
)

/**
 * Smooth visual transition state when switching scenarios.
 */
data class ScenarioTransitionState(
    val activeScenario: PcScenarioSpec,
    val previousScenario: PcScenarioSpec? = null,
    val transitionProgress: Float = 1f, // 0f -> 1f
    val bannerRemainingSec: Float = 0f
) {
    val isTransitioning: Boolean
        get() = transitionProgress < 0.999f

    fun step(dtSec: Float): ScenarioTransitionState {
        val safeDt = dtSec.coerceAtLeast(0f)
        val nextProgress = if (transitionProgress < 1f) {
            (transitionProgress + safeDt * 2.2f).coerceAtMost(1f)
        } else {
            1f
        }
        val nextBanner = (bannerRemainingSec - safeDt).coerceAtLeast(0f)
        return copy(
            previousScenario = if (nextProgress >= 1f) null else previousScenario,
            transitionProgress = nextProgress,
            bannerRemainingSec = nextBanner
        )
    }

    fun switchTo(target: PcScenarioSpec): ScenarioTransitionState {
        if (target.id == activeScenario.id) return this
        return ScenarioTransitionState(
            activeScenario = target,
            previousScenario = activeScenario,
            transitionProgress = 0f,
            bannerRemainingSec = 2.6f
        )
    }
}

/**
 * Extensible registry of selectable PC scenarios.
 * Ships with 4 distinct visual worlds and supports registering additional scenarios
 * at runtime or in future updates without changing renderer or gameplay logic.
 */
object PcScenarioRegistry {
    const val DEFAULT_SCENARIO_ID = "barrio_soleado"

    val BARRIO_SOLEADO = PcScenarioSpec(
        id = "barrio_soleado",
        name = "Barrio Los Robles",
        subtitle = "Día soleado y jardines vibrantes",
        badgeEmoji = "☀️",
        description = "Calles residenciales luminosas con casas coloridas, cercas de madera, árboles frondosos y sombras diurnas definidas.",
        backdropDrawableRes = R.drawable.img_suburbs_hero_1797782312283,
        architectureStyle = ScenarioArchitectureStyle.SUBURBAN_HOUSES,
        ambientEffect = ScenarioAmbientEffect.FLOATING_LEAVES_AND_BIRDS,
        audioMoodProfile = ScenarioAudioMoodProfile.BRIGHT_SUBURBS,
        defaultWeather = WeatherCondition.SUNNY_DAY,
        skyTop = Color(0xFF1F78C8),
        skyMid = Color(0xFF63B3ED),
        skyHorizon = Color(0xFFDDF5E4),
        celestOrbColor = Color(0xFFFFF4B8),
        roadBaseColor = Color(0xFF3A4150),
        roadShoulderColor = Color(0xFF515A6B),
        laneMarkingColor = Color(0xFFF6F7FB),
        grassNearColor = Color(0xFF47B37D),
        grassFarColor = Color(0xFF286B4D),
        sidewalkColor = Color(0xFFDAD1C4),
        buildingWallColors = listOf(Color(0xFFF4E6D2), Color(0xFFE7D8C9), Color(0xFFDCE8E5), Color(0xFFF6DFCA)),
        buildingRoofColors = listOf(Color(0xFFA94B3E), Color(0xFF566673), Color(0xFF835229), Color(0xFF435863)),
        accentGlowColor = Color(0xFF00E5FF),
        obstacleAccentColor = Color(0xFFFF7043),
        obstacleHazardColor = Color(0xFFFFB703),
        shadowTintColor = Color(0x66102030),
        lightConeColor = Color(0x33FFF7CC),
        streetLightsIntensity = 0.08f,
        roadWetness = 0.08f,
        rainOverlayIntensity = 0f,
        windStrength = 0.25f,
        sunbeamIntensity = 0.40f
    )

    val AVENIDA_NEON = PcScenarioSpec(
        id = "avenida_neon",
        name = "Avenida 5G Nocturna",
        subtitle = "Luces neón, routers y asfalto brillante",
        badgeEmoji = "🌃",
        description = "Bulevar nocturno iluminado por torres WiFi holográficas, farolas LED y reflejos cian y magenta sobre el pavimento.",
        backdropDrawableRes = R.drawable.img_suburbs_skyline_backdrop_1797787907530,
        architectureStyle = ScenarioArchitectureStyle.NEON_WIFI_AVENUE,
        ambientEffect = ScenarioAmbientEffect.NEON_WIFI_PULSES,
        audioMoodProfile = ScenarioAudioMoodProfile.ELECTRO_NIGHT,
        defaultWeather = WeatherCondition.NIGHT_MODE,
        skyTop = Color(0xFF060B1E),
        skyMid = Color(0xFF101C3D),
        skyHorizon = Color(0xFF212B5B),
        celestOrbColor = Color(0xFFE6F7FF),
        roadBaseColor = Color(0xFF171D2F),
        roadShoulderColor = Color(0xFF26304C),
        laneMarkingColor = Color(0xFF5BF5FF),
        grassNearColor = Color(0xFF17453F),
        grassFarColor = Color(0xFF0B2322),
        sidewalkColor = Color(0xFF47516F),
        buildingWallColors = listOf(Color(0xFF202A45), Color(0xFF28244A), Color(0xFF1C3048), Color(0xFF2D2745)),
        buildingRoofColors = listOf(Color(0xFF00E5FF), Color(0xFFFF4D8D), Color(0xFF7C4DFF), Color(0xFF00E676)),
        accentGlowColor = Color(0xFF00F0FF),
        obstacleAccentColor = Color(0xFFFF4081),
        obstacleHazardColor = Color(0xFF00E5FF),
        shadowTintColor = Color(0x88040610),
        lightConeColor = Color(0x557CE8FF),
        streetLightsIntensity = 1.0f,
        roadWetness = 0.58f,
        rainOverlayIntensity = 0f,
        windStrength = 0.35f,
        sunbeamIntensity = 0f
    )

    val TORMENTA_BULEVAR = PcScenarioSpec(
        id = "tormenta_bulevar",
        name = "Tormenta en el Bulevar",
        subtitle = "Lluvia intensa, relámpagos y charcos",
        badgeEmoji = "⛈️",
        description = "Persecución bajo lluvia diagonal, reflejos en charcos, ráfagas de viento sobre los árboles y destellos eléctricos en el cielo.",
        backdropDrawableRes = R.drawable.img_suburbs_skyline_backdrop_1797787907530,
        architectureStyle = ScenarioArchitectureStyle.STORMY_BOULEVARD,
        ambientEffect = ScenarioAmbientEffect.STORM_RAIN_AND_PUDDLES,
        audioMoodProfile = ScenarioAudioMoodProfile.THUNDER_CHASE,
        defaultWeather = WeatherCondition.NIGHT_STORM,
        skyTop = Color(0xFF09101E),
        skyMid = Color(0xFF1A283F),
        skyHorizon = Color(0xFF394D65),
        celestOrbColor = Color(0xFFB5C7DA),
        roadBaseColor = Color(0xFF151C2B),
        roadShoulderColor = Color(0xFF27344A),
        laneMarkingColor = Color(0xFFD6E7F8),
        grassNearColor = Color(0xFF1E4C3E),
        grassFarColor = Color(0xFF0F2B24),
        sidewalkColor = Color(0xFF566275),
        buildingWallColors = listOf(Color(0xFF344054), Color(0xFF3F485B), Color(0xFF2E3B4E), Color(0xFF434D5E)),
        buildingRoofColors = listOf(Color(0xFF1F2937), Color(0xFF2B3748), Color(0xFF1C2736), Color(0xFF303A4A)),
        accentGlowColor = Color(0xFF69F0AE),
        obstacleAccentColor = Color(0xFFFFCA28),
        obstacleHazardColor = Color(0xFF40C4FF),
        shadowTintColor = Color(0x8A050A14),
        lightConeColor = Color(0x4AD4ECFF),
        streetLightsIntensity = 0.92f,
        roadWetness = 0.92f,
        rainOverlayIntensity = 0.95f,
        windStrength = 0.90f,
        sunbeamIntensity = 0f
    )

    val ATARDECER_DORADO = PcScenarioSpec(
        id = "atardecer_dorado",
        name = "Atardecer Residencial",
        subtitle = "Cielo dorado, haces de luz y sombras largas",
        badgeEmoji = "🌅",
        description = "Luz cálida de última hora de la tarde, fachadas bañadas en ámbar, haces solares cruzando la avenida y motas flotantes.",
        backdropDrawableRes = R.drawable.img_suburbs_home_1797782309988,
        architectureStyle = ScenarioArchitectureStyle.GOLDEN_RESIDENTIAL,
        ambientEffect = ScenarioAmbientEffect.SUNBEAMS_AND_DUST_MOTES,
        audioMoodProfile = ScenarioAudioMoodProfile.WARM_SUNSET,
        defaultWeather = WeatherCondition.GOLDEN_SUNSET,
        skyTop = Color(0xFF432366),
        skyMid = Color(0xFFD96459),
        skyHorizon = Color(0xFFFFC170),
        celestOrbColor = Color(0xFFFFC857),
        roadBaseColor = Color(0xFF322D40),
        roadShoulderColor = Color(0xFF4D4258),
        laneMarkingColor = Color(0xFFFFE5B8),
        grassNearColor = Color(0xFF64884B),
        grassFarColor = Color(0xFF384F2A),
        sidewalkColor = Color(0xFFD7B59B),
        buildingWallColors = listOf(Color(0xFFF3CFA4), Color(0xFFE9BF9B), Color(0xFFE0C2B5), Color(0xFFEDD2AF)),
        buildingRoofColors = listOf(Color(0xFF8C2F39), Color(0xFF5D3418), Color(0xFF4C4563), Color(0xFF703B2C)),
        accentGlowColor = Color(0xFFFFB703),
        obstacleAccentColor = Color(0xFFFF6D5A),
        obstacleHazardColor = Color(0xFFFFD166),
        shadowTintColor = Color(0x7024122B),
        lightConeColor = Color(0x4AFFC971),
        streetLightsIntensity = 0.56f,
        roadWetness = 0.24f,
        rainOverlayIntensity = 0f,
        windStrength = 0.42f,
        sunbeamIntensity = 0.85f
    )

    private val scenarios = CopyOnWriteArrayList<PcScenarioSpec>(
        listOf(BARRIO_SOLEADO, AVENIDA_NEON, TORMENTA_BULEVAR, ATARDECER_DORADO)
    )

    fun all(): List<PcScenarioSpec> = scenarios.toList()

    fun resolveById(id: String?): PcScenarioSpec {
        if (id.isNullOrBlank()) return BARRIO_SOLEADO
        return scenarios.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: BARRIO_SOLEADO
    }

    fun nextAfter(currentId: String): PcScenarioSpec {
        val list = scenarios.toList()
        if (list.isEmpty()) return BARRIO_SOLEADO
        val idx = list.indexOfFirst { it.id == currentId }
        return list[(idx + 1).mod(list.size)]
    }

    /**
     * Extensibility hook allowing new custom or future-update scenarios to be registered
     * cleanly without altering engine internals.
     */
    fun register(spec: PcScenarioSpec) {
        val existingIndex = scenarios.indexOfFirst { it.id.equals(spec.id, ignoreCase = true) }
        if (existingIndex >= 0) {
            scenarios[existingIndex] = spec
        } else {
            scenarios.add(spec)
        }
    }

    fun unregisterCustom(id: String): Boolean {
        val builtInIds = setOf(
            BARRIO_SOLEADO.id,
            AVENIDA_NEON.id,
            TORMENTA_BULEVAR.id,
            ATARDECER_DORADO.id
        )
        if (id in builtInIds) return false
        return scenarios.removeIf { it.id.equals(id, ignoreCase = true) }
    }
}
