package com.example.pc.engine

import kotlin.math.abs
import kotlin.math.min

/**
 * Supported native 16:9 desktop resolution presets for Carrera WiFi - Edicion PC.
 */
enum class PcResolutionPreset(
    val id: String,
    val widthPx: Int,
    val heightPx: Int,
    val displayLabel: String
) {
    FHD_1920X1080(
        id = "1920x1080",
        widthPx = 1920,
        heightPx = 1080,
        displayLabel = "1920 × 1080 (Full HD 16:9)"
    ),
    HD_1366X768(
        id = "1366x768",
        widthPx = 1366,
        heightPx = 768,
        displayLabel = "1366 × 768 (HD 16:9)"
    );

    val aspectRatio: Float
        get() = widthPx.toFloat() / heightPx.toFloat()

    companion object {
        fun fromId(id: String?): PcResolutionPreset =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: HD_1366X768
    }
}

enum class PcWindowMode(val id: String, val displayLabel: String) {
    WINDOWED("windowed", "Modo Ventana"),
    FULLSCREEN("fullscreen", "Pantalla Completa");

    fun toggled(): PcWindowMode = if (this == WINDOWED) FULLSCREEN else WINDOWED

    companion object {
        fun fromId(id: String?): PcWindowMode =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: WINDOWED
    }
}

/**
 * Selectable render FPS limiter.
 * Render cadence is strictly decoupled from game simulation speed.
 */
enum class PcFpsLimit(
    val fps: Int,
    val displayLabel: String
) {
    FPS_30(30, "30 FPS (Ahorro)"),
    FPS_60(60, "60 FPS (Estándar)"),
    FPS_120(120, "120 FPS (Alta Fluidez)");

    val frameDurationNanos: Long
        get() = 1_000_000_000L / fps.toLong()

    val frameDurationMillis: Long
        get() = (1000L / fps.toLong()).coerceAtLeast(1L)

    val frameDurationSec: Float
        get() = 1f / fps.toFloat()

    companion object {
        fun fromFps(fps: Int?): PcFpsLimit =
            entries.firstOrNull { it.fps == fps } ?: FPS_60
    }
}

/**
 * Scalable visual fidelity presets that modulate purely cosmetic effects
 * (particle density, dynamic lighting passes, reflections, clouds/props detail)
 * without ever altering gameplay physics, hitboxes, or timers.
 */
enum class PcGraphicsQuality(
    val id: String,
    val displayLabel: String,
    val particleMultiplier: Float,
    val enableRoadReflections: Boolean,
    val enableDynamicLightCones: Boolean,
    val enableSpeedLines: Boolean,
    val roadsidePropDensity: Int,
    val cloudCount: Int
) {
    LOW(
        id = "low",
        displayLabel = "Bajo",
        particleMultiplier = 0.45f,
        enableRoadReflections = false,
        enableDynamicLightCones = false,
        enableSpeedLines = false,
        roadsidePropDensity = 6,
        cloudCount = 3
    ),
    MEDIUM(
        id = "medium",
        displayLabel = "Medio",
        particleMultiplier = 0.78f,
        enableRoadReflections = true,
        enableDynamicLightCones = true,
        enableSpeedLines = true,
        roadsidePropDensity = 10,
        cloudCount = 5
    ),
    HIGH(
        id = "high",
        displayLabel = "Alto",
        particleMultiplier = 1.0f,
        enableRoadReflections = true,
        enableDynamicLightCones = true,
        enableSpeedLines = true,
        roadsidePropDensity = 14,
        cloudCount = 8
    );

    companion object {
        fun fromId(id: String?): PcGraphicsQuality =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) } ?: HIGH
    }
}

/**
 * Aspect-preserving 16:9 viewport layout computed from any desktop window size.
 * Guarantees uniform X/Y scaling (scaleX == scaleY) so characters, sprites,
 * vehicles, and scenery never stretch or distort.
 */
data class WidescreenViewportRect(
    val virtualWidth: Float,
    val virtualHeight: Float,
    val containerWidth: Float,
    val containerHeight: Float,
    val offsetX: Float,
    val offsetY: Float,
    val scaledWidth: Float,
    val scaledHeight: Float,
    val uniformScale: Float
) {
    val aspectRatio: Float
        get() = if (scaledHeight > 0f) scaledWidth / scaledHeight else 16f / 9f

    fun toScreenX(virtualX: Float): Float = offsetX + virtualX * uniformScale
    fun toScreenY(virtualY: Float): Float = offsetY + virtualY * uniformScale
    fun toVirtualX(screenX: Float): Float = if (uniformScale > 0f) (screenX - offsetX) / uniformScale else 0f
    fun toVirtualY(screenY: Float): Float = if (uniformScale > 0f) (screenY - offsetY) / uniformScale else 0f
}

object WidescreenViewportScaler {
    const val VIRTUAL_WIDTH = 1920f
    const val VIRTUAL_HEIGHT = 1080f
    const val TARGET_ASPECT = VIRTUAL_WIDTH / VIRTUAL_HEIGHT // 16:9 = 1.7777778f

    fun compute(
        containerWidth: Float,
        containerHeight: Float,
        virtualWidth: Float = VIRTUAL_WIDTH,
        virtualHeight: Float = VIRTUAL_HEIGHT
    ): WidescreenViewportRect {
        val safeW = containerWidth.coerceAtLeast(1f)
        val safeH = containerHeight.coerceAtLeast(1f)
        val scaleX = safeW / virtualWidth
        val scaleY = safeH / virtualHeight
        val uniformScale = min(scaleX, scaleY)
        val scaledW = virtualWidth * uniformScale
        val scaledH = virtualHeight * uniformScale
        val offsetX = (safeW - scaledW) * 0.5f
        val offsetY = (safeH - scaledH) * 0.5f
        return WidescreenViewportRect(
            virtualWidth = virtualWidth,
            virtualHeight = virtualHeight,
            containerWidth = safeW,
            containerHeight = safeH,
            offsetX = offsetX,
            offsetY = offsetY,
            scaledWidth = scaledW,
            scaledHeight = scaledH,
            uniformScale = uniformScale
        )
    }

    fun isAspectDistorted(rect: WidescreenViewportRect, tolerance: Float = 0.002f): Boolean {
        val target = rect.virtualWidth / rect.virtualHeight
        return abs(rect.aspectRatio - target) > tolerance
    }
}

/**
 * Decoupled fixed-timestep simulation clock.
 * Regardless of whether the display renders at 30, 60, or 120 FPS,
 * simulation steps execute with an identical fixed delta (1/60 s),
 * ensuring runner speed, jumps, obstacles, vehicle timers, and question
 * countdowns behave identically across all frame rate limits.
 */
class FixedTimestepClock(
    val fixedStepSec: Float = 1f / 60f,
    val maxFrameDeltaSec: Float = 0.10f,
    val maxStepsPerUpdate: Int = 8
) {
    private var accumulatorSec: Float = 0f
    var totalSimulatedSec: Double = 0.0
        private set
    var totalStepsExecuted: Long = 0L
        private set

    /**
     * Feeds an elapsed real-time frame delta and executes as many fixed simulation steps
     * as accumulated. Returns the normalized interpolation alpha [0f..1f) for smooth rendering.
     */
    fun advance(rawDeltaSec: Float, onFixedStep: (Float) -> Unit): Float {
        val clampedDelta = rawDeltaSec.coerceIn(0f, maxFrameDeltaSec)
        accumulatorSec += clampedDelta
        var steps = 0
        while (accumulatorSec + 1e-6f >= fixedStepSec && steps < maxStepsPerUpdate) {
            onFixedStep(fixedStepSec)
            accumulatorSec = (accumulatorSec - fixedStepSec).coerceAtLeast(0f)
            totalSimulatedSec += fixedStepSec.toDouble()
            totalStepsExecuted += 1L
            steps += 1
        }
        return (accumulatorSec / fixedStepSec).coerceIn(0f, 1f)
    }

    fun reset() {
        accumulatorSec = 0f
        totalSimulatedSec = 0.0
        totalStepsExecuted = 0L
    }
}

/**
 * Lightweight frame pacer and FPS telemetry tracker for Desktop rendering.
 */
class PcFramePacer(initialLimit: PcFpsLimit = PcFpsLimit.FPS_60) {
    @Volatile
    var fpsLimit: PcFpsLimit = initialLimit

    private var lastFrameNanos: Long = 0L
    private var sampleWindowStartNanos: Long = 0L
    private var framesInWindow: Int = 0

    @Volatile
    var measuredFps: Int = initialLimit.fps
        private set

    fun shouldRenderFrame(nowNanos: Long): Boolean {
        if (lastFrameNanos == 0L) {
            lastFrameNanos = nowNanos
            sampleWindowStartNanos = nowNanos
            framesInWindow = 1
            return true
        }
        val elapsed = nowNanos - lastFrameNanos
        // 5% tolerance keeps 60/120 Hz vsync ticks from missing alternate frames
        val threshold = (fpsLimit.frameDurationNanos * 95L) / 100L
        if (elapsed < threshold) {
            return false
        }
        lastFrameNanos = nowNanos
        framesInWindow++
        val windowElapsed = nowNanos - sampleWindowStartNanos
        if (windowElapsed >= 500_000_000L) {
            measuredFps = ((framesInWindow * 1_000_000_000.0) / windowElapsed.toDouble()).toInt().coerceAtLeast(1)
            sampleWindowStartNanos = nowNanos
            framesInWindow = 0
        }
        return true
    }

    fun reset() {
        lastFrameNanos = 0L
        sampleWindowStartNanos = 0L
        framesInWindow = 0
        measuredFps = fpsLimit.fps
    }
}
