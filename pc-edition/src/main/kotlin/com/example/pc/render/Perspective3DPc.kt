package com.example.pc.render

import androidx.compose.ui.geometry.Offset
import com.example.game.ChaserType
import com.example.game.FamilyCharacter
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

/**
 * Projected screen-space point with perspective scale factor.
 */
data class ProjectedPointPc(
    val x: Float,
    val y: Float,
    val scale: Float
)

/**
 * 2x2 sprite grid cell coordinates (col 0..1, row 0..1) preserving exact parity
 * with Carrera WiFi's authentic 3D character spritesheets.
 */
data class SpriteGridCell(
    val col: Int,
    val row: Int
)

/**
 * Widescreen 16:9 chase-camera projection calibrated for desktop PC monitors (1920x1080 / 1366x768).
 * Keeps the 3-lane boulevard crisp and balanced at center screen while opening wide panoramic
 * lateral sightlines for suburban architecture, neon towers, dynamic lighting, and weather.
 */
class Perspective3DPc(
    val viewportWidth: Float,
    val viewportHeight: Float,
    val cameraLaneOffset: Float = 0f, // smooth lateral follow of playerVisualLane - 1f
    val cameraLift: Float = 0f,       // subtle vertical lift during jump
    val speedFovBoost: Float = 0f     // 0f..1f subtle speed zoom during boost/vehicles
) {
    val horizonY: Float = viewportHeight * (0.31f + cameraLift * 0.025f)
    val groundBottomY: Float = viewportHeight * 0.985f

    // Vanishing point gently shifts opposite to lane changes for immersive 3D parallax
    val vanishX: Float = viewportWidth * 0.50f - cameraLaneOffset * viewportWidth * 0.055f

    // Calibrated widescreen road half-widths (leaves spacious panoramic sides on 16:9!)
    val roadHalfWidthFar: Float = viewportWidth * (0.044f + speedFovBoost * 0.004f)
    val roadHalfWidthNear: Float = viewportWidth * (0.295f + speedFovBoost * 0.018f)

    // Standard gameplay depth anchors matching PcGameController's y coordinate system (0f horizon -> 1f near)
    val playerDepthZ: Float = 0.78f

    fun depthCurve(z: Float): Float {
        val clamped = z.coerceIn(-0.08f, 1.25f)
        return if (clamped <= 0f) {
            clamped * 0.14f
        } else {
            clamped.pow(1.68f)
        }
    }

    fun scaleAt(z: Float): Float {
        val p = depthCurve(z).coerceAtLeast(0.02f)
        return (0.14f + p * 1.18f).coerceIn(0.10f, 1.70f)
    }

    fun roadHalfWidthAt(z: Float): Float {
        val p = depthCurve(z)
        return roadHalfWidthFar + (roadHalfWidthNear - roadHalfWidthFar) * p
    }

    fun roadCenterXAt(z: Float): Float {
        val p = depthCurve(z)
        return vanishX - cameraLaneOffset * viewportWidth * 0.045f * p
    }

    /**
     * Projects a world coordinate in lane space (lane 0 = left, 1 = center, 2 = right;
     * values < 0 or > 2 extend onto sidewalks & panoramic roadside scenery).
     */
    fun project(
        lanePos: Float,
        z: Float,
        altitude: Float = 0f
    ): ProjectedPointPc {
        val p = depthCurve(z)
        val scale = scaleAt(z)
        val halfRoad = roadHalfWidthAt(z)
        val centerX = roadCenterXAt(z)
        // Lane spacing: each lane spans ~2/3 of road half-width so 3 lanes fill road cleanly
        val normalizedLaneOffset = (lanePos - 1f) * 0.66f
        val x = centerX + normalizedLaneOffset * halfRoad
        val groundY = horizonY + (groundBottomY - horizonY) * p
        val liftPx = altitude * viewportHeight * 0.42f * scale
        return ProjectedPointPc(
            x = x,
            y = groundY - liftPx,
            scale = scale
        )
    }

    fun projectRoadEdge(side: Float, z: Float, extraRoadWidths: Float = 0f): Offset {
        val p = depthCurve(z)
        val halfRoad = roadHalfWidthAt(z)
        val centerX = roadCenterXAt(z)
        val x = centerX + side * halfRoad * (1f + extraRoadWidths)
        val y = horizonY + (groundBottomY - horizonY) * p
        return Offset(x, y)
    }

    companion object {
        /**
         * Exact 2x2 rear spritesheet frame selection for playable runners (Giuly, Ludma, Nestor):
         * - (0, 0): Run stride A
         * - (1, 0): Run stride B
         * - (0, 1): Jump / Celebrate
         * - (1, 1): Slide / Dodge duck
         */
        fun selectRunnerSpriteFrame(
            runAnimPhase: Float,
            isJumping: Boolean,
            isSliding: Boolean,
            isCelebrating: Boolean
        ): SpriteGridCell = when {
            isSliding -> SpriteGridCell(col = 1, row = 1)
            isJumping || isCelebrating -> SpriteGridCell(col = 0, row = 1)
            else -> {
                val stride = sin(runAnimPhase.toDouble())
                if (stride >= 0.0) SpriteGridCell(col = 0, row = 0) else SpriteGridCell(col = 1, row = 0)
            }
        }

        /**
         * Exact 2x2 rear spritesheet frame selection for chasers (Caro, La Nutriologa, La Canivare):
         * - (0, 0): Chase stride A
         * - (1, 0): Chase stride B
         * - (0, 1): Surge / Intensified pursuit
         * - (1, 1): Frustrated reaction
         */
        fun selectChaserSpriteFrame(
            runAnimPhase: Float,
            isFrustrated: Boolean,
            isSurging: Boolean
        ): SpriteGridCell = when {
            isFrustrated -> SpriteGridCell(col = 1, row = 1)
            isSurging -> SpriteGridCell(col = 0, row = 1)
            else -> {
                val stride = sin((runAnimPhase + PI * 0.35).toDouble())
                if (stride >= 0.0) SpriteGridCell(col = 0, row = 0) else SpriteGridCell(col = 1, row = 0)
            }
        }

        fun runnerSpriteRes(character: FamilyCharacter): Int = character.rearSpriteSheetRes

        fun chaserSpriteRes(chaser: ChaserType): Int = chaser.rearSpriteSheetRes
    }
}
