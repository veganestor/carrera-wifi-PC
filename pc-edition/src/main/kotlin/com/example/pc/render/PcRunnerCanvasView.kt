package com.example.pc.render

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import com.example.game.GameUiState
import com.example.pc.engine.PcGraphicsQuality
import com.example.pc.engine.WidescreenViewportScaler
import com.example.pc.scenarios.PcScenarioSpec
import com.example.pc.scenarios.ScenarioTransitionState
import kotlin.math.roundToInt

/**
 * Aspect-preserving 16:9 Skia Canvas container.
 * Scales uniformly from the 1920x1080 logical widescreen viewport to any desktop
 * window size (1920x1080, 1366x768, fullscreen, or resized window) with zero stretching.
 */
@Composable
fun PcRunnerCanvasView(
    state: GameUiState,
    transitionState: ScenarioTransitionState,
    quality: PcGraphicsQuality,
    animClockSec: Float,
    renderFrameNonce: Long,
    modifier: Modifier = Modifier,
    overlayContent: @Composable (scenario: PcScenarioSpec) -> Unit = {}
) {
    val scenario = transitionState.activeScenario
    val density = LocalDensity.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF060913))
    ) {
        val containerW = with(density) { maxWidth.toPx() }
        val containerH = with(density) { maxHeight.toPx() }
        val viewport = WidescreenViewportScaler.compute(containerW, containerH)
        val viewportWidthDp = with(density) { viewport.scaledWidth.toDp() }
        val viewportHeightDp = with(density) { viewport.scaledHeight.toDp() }

        Box(
            modifier = Modifier
                .offset { IntOffset(viewport.offsetX.roundToInt(), viewport.offsetY.roundToInt()) }
                .size(width = viewportWidthDp, height = viewportHeightDp)
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                // Read renderFrameNonce inside Canvas draw scope so Compose redraws strictly at PcFramePacer cadence
                @Suppress("UNUSED_VARIABLE")
                val frameTick = renderFrameNonce

                val speedBoostFactor = when {
                    state.speedBoostSec > 0f -> 1f
                    state.isVehicleRidingOrTransitioning -> 0.65f
                    else -> 0f
                }
                val cam = Perspective3DPc(
                    viewportWidth = size.width,
                    viewportHeight = size.height,
                    cameraLaneOffset = (state.playerVisualLane - 1f).coerceIn(-1.2f, 1.2f),
                    cameraLift = state.playerJumpHeight.coerceIn(0f, 0.6f),
                    speedFovBoost = speedBoostFactor
                )

                PcSceneEnvironmentRenderer.drawEnvironment(
                    scope = this,
                    state = state,
                    scenario = scenario,
                    quality = quality,
                    cam = cam,
                    animClockSec = animClockSec
                )

                PcEntitiesAndCharactersRenderer.drawWorldActors(
                    scope = this,
                    state = state,
                    scenario = scenario,
                    quality = quality,
                    cam = cam,
                    animClockSec = animClockSec
                )

                val transitionVeil = if (transitionState.isTransitioning) {
                    1f - transitionState.transitionProgress
                } else {
                    0f
                }
                PcSceneEnvironmentRenderer.drawForegroundAtmosphere(
                    scope = this,
                    state = state,
                    scenario = scenario,
                    quality = quality,
                    cam = cam,
                    animClockSec = animClockSec,
                    transitionAlpha = transitionVeil
                )
            }

            overlayContent(scenario)
        }
    }
}
