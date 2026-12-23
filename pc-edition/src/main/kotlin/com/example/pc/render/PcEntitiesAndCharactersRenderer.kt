package com.example.pc.render

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.game.CharacterAbility
import com.example.game.EntityType
import com.example.game.EscapeVehicleType
import com.example.game.GameUiState
import com.example.game.Particle3D
import com.example.game.ParticleShape
import com.example.game.RoadEntity
import com.example.pc.engine.PcGraphicsQuality
import com.example.pc.scenarios.PcScenarioSpec
import com.example.ui.components.SpriteSheet3DCache
import com.example.ui.theme.EnergyHigh
import com.example.ui.theme.MangoGold
import com.example.ui.theme.WifiCyan
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Renders road entities, real 2x2 character/chaser spritesheets, evolved 3D vehicles,
 * dynamic ground shadows, and 3D particle effects in widescreen 16:9.
 */
object PcEntitiesAndCharactersRenderer {

    fun drawWorldActors(
        scope: DrawScope,
        state: GameUiState,
        scenario: PcScenarioSpec,
        quality: PcGraphicsQuality,
        cam: Perspective3DPc,
        animClockSec: Float
    ) {
        with(scope) {
            // 1. Entities behind the runner (z < playerDepthZ), sorted far-to-near
            val sortedEntities = state.entities
                .filter { !it.collected && it.y in 0.02f..1.14f }
                .sortedBy { it.y }

            for (entity in sortedEntities) {
                if (entity.y <= cam.playerDepthZ) {
                    drawRoadEntity(entity, scenario, cam, animClockSec)
                }
            }

            // 2. Active Runner (real 2x2 spritesheet + optional mounted vehicle + shadows & auras)
            drawRunnerWithVehicle(state, scenario, cam, animClockSec)

            // 3. Entities closer than the runner (near camera foreground)
            for (entity in sortedEntities) {
                if (entity.y > cam.playerDepthZ) {
                    drawRoadEntity(entity, scenario, cam, animClockSec)
                }
            }

            // 4. Active Chaser (Caro / La Nutriologa / La Canivare) behind runner in foreground chase camera
            drawChaser(state, scenario, cam, animClockSec)

            // 5. 3D Particles scaled by graphics quality preset
            drawParticles(state.particles, quality, cam)
        }
    }

    private fun DrawScope.drawRoadEntity(
        entity: RoadEntity,
        scenario: PcScenarioSpec,
        cam: Perspective3DPc,
        animClockSec: Float
    ) {
        val bob = sin((animClockSec * 5.2f + entity.id * 0.7f).toDouble()).toFloat() * 0.028f
        val groundPt = cam.project(entity.lane.toFloat(), entity.y, 0f)
        val s = groundPt.scale

        // Ground contact shadow
        drawOval(
            color = scenario.shadowTintColor,
            topLeft = Offset(groundPt.x - 40f * s, groundPt.y - 10f * s),
            size = Size(80f * s, 20f * s)
        )

        when (entity.type) {
            EntityType.PHONE, EntityType.GOLDEN_PHONE -> {
                val isGold = entity.type == EntityType.GOLDEN_PHONE
                val pt = cam.project(entity.lane.toFloat(), entity.y, 0.14f + bob)
                val w = 36f * s
                val h = 58f * s
                val glowColor = if (isGold) MangoGold else WifiCyan
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(glowColor.copy(alpha = 0.55f), Color.Transparent),
                        center = Offset(pt.x, pt.y),
                        radius = 48f * s
                    ),
                    radius = 48f * s,
                    center = Offset(pt.x, pt.y)
                )
                drawRoundRect(
                    color = if (isGold) Color(0xFFFFB300) else Color(0xFF1E293B),
                    topLeft = Offset(pt.x - w * 0.5f, pt.y - h * 0.5f),
                    size = Size(w, h),
                    cornerRadius = CornerRadius(8f * s, 8f * s)
                )
                drawRoundRect(
                    color = if (isGold) Color(0xFFFFF59D) else Color(0xFF38BDF8),
                    topLeft = Offset(pt.x - w * 0.38f, pt.y - h * 0.38f),
                    size = Size(w * 0.76f, h * 0.72f),
                    cornerRadius = CornerRadius(4f * s, 4f * s)
                )
            }

            EntityType.WIFI_ZONE -> {
                val r = 64f * s
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(WifiCyan.copy(alpha = 0.62f), EnergyHigh.copy(alpha = 0.20f), Color.Transparent),
                        center = Offset(groundPt.x, groundPt.y),
                        radius = r
                    ),
                    topLeft = Offset(groundPt.x - r, groundPt.y - r * 0.36f),
                    size = Size(r * 2f, r * 0.72f)
                )
                for (arcIdx in 1..3) {
                    val ar = (16f + arcIdx * 12f) * s
                    drawArc(
                        color = WifiCyan.copy(alpha = 0.90f),
                        startAngle = 225f,
                        sweepAngle = 90f,
                        useCenter = false,
                        topLeft = Offset(groundPt.x - ar, groundPt.y - 26f * s - ar),
                        size = Size(ar * 2f, ar * 2f),
                        style = Stroke(width = (3.8f * s).coerceAtLeast(1.4f), cap = StrokeCap.Round)
                    )
                }
            }

            EntityType.DEAD_ZONE -> {
                val r = 62f * s
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(Color(0xBBFF1744), Color(0x55880E4F), Color.Transparent),
                        center = Offset(groundPt.x, groundPt.y),
                        radius = r
                    ),
                    topLeft = Offset(groundPt.x - r, groundPt.y - r * 0.36f),
                    size = Size(r * 2f, r * 0.72f)
                )
                drawLine(
                    color = Color(0xFFFF8A80),
                    start = Offset(groundPt.x - 18f * s, groundPt.y - 34f * s),
                    end = Offset(groundPt.x + 18f * s, groundPt.y - 6f * s),
                    strokeWidth = (4.5f * s).coerceAtLeast(1.8f)
                )
                drawLine(
                    color = Color(0xFFFF8A80),
                    start = Offset(groundPt.x + 18f * s, groundPt.y - 34f * s),
                    end = Offset(groundPt.x - 18f * s, groundPt.y - 6f * s),
                    strokeWidth = (4.5f * s).coerceAtLeast(1.8f)
                )
            }

            EntityType.CHORE_OBSTACLE -> {
                if (entity.isHighObstacle) {
                    // Overhead barrier gantry (player slides underneath)
                    val pillarH = 122f * s
                    val halfSpan = 56f * s
                    val barH = 38f * s
                    // Left & right support poles
                    drawRect(
                        color = Color(0xFF334155),
                        topLeft = Offset(groundPt.x - halfSpan, groundPt.y - pillarH),
                        size = Size(10f * s, pillarH)
                    )
                    drawRect(
                        color = Color(0xFF334155),
                        topLeft = Offset(groundPt.x + halfSpan - 10f * s, groundPt.y - pillarH),
                        size = Size(10f * s, pillarH)
                    )
                    // Overhead hazard beam with scenario-harmonized color
                    drawRoundRect(
                        color = scenario.obstacleAccentColor,
                        topLeft = Offset(groundPt.x - halfSpan - 4f * s, groundPt.y - pillarH),
                        size = Size((halfSpan * 2f) + 8f * s, barH),
                        cornerRadius = CornerRadius(6f * s, 6f * s)
                    )
                    // Diagonal warning stripes
                    drawLine(
                        color = scenario.obstacleHazardColor,
                        start = Offset(groundPt.x - halfSpan * 0.7f, groundPt.y - pillarH + barH * 0.5f),
                        end = Offset(groundPt.x + halfSpan * 0.7f, groundPt.y - pillarH + barH * 0.5f),
                        strokeWidth = (6f * s).coerceAtLeast(2f)
                    )
                } else {
                    // Low street barrier (player jumps over or switches lane)
                    val w = 96f * s
                    val h = 48f * s
                    drawRoundRect(
                        color = scenario.obstacleAccentColor,
                        topLeft = Offset(groundPt.x - w * 0.5f, groundPt.y - h),
                        size = Size(w, h),
                        cornerRadius = CornerRadius(8f * s, 8f * s)
                    )
                    drawRoundRect(
                        color = scenario.obstacleHazardColor,
                        topLeft = Offset(groundPt.x - w * 0.44f, groundPt.y - h * 0.78f),
                        size = Size(w * 0.88f, h * 0.28f),
                        cornerRadius = CornerRadius(4f * s, 4f * s)
                    )
                    drawRoundRect(
                        color = Color.White.copy(alpha = 0.22f),
                        topLeft = Offset(groundPt.x - w * 0.44f, groundPt.y - h * 0.92f),
                        size = Size(w * 0.88f, h * 0.10f),
                        cornerRadius = CornerRadius(3f * s, 3f * s)
                    )
                }
            }

            EntityType.HYDRATION_PICKUP,
            EntityType.SPEED_BOOST,
            EntityType.SHIELD_ITEM,
            EntityType.ALLY_BOOST,
            EntityType.HOME_PORTAL -> {
                val pt = cam.project(entity.lane.toFloat(), entity.y, 0.16f + bob)
                val badgeColor = when (entity.type) {
                    EntityType.HYDRATION_PICKUP -> Color(0xFF29B6F6)
                    EntityType.SPEED_BOOST -> MangoGold
                    EntityType.SHIELD_ITEM -> WifiCyan
                    EntityType.ALLY_BOOST -> Color(0xFF69F0AE)
                    EntityType.HOME_PORTAL -> Color(0xFFFF8A65)
                    else -> WifiCyan
                }
                val radius = if (entity.type == EntityType.HOME_PORTAL) 44f * s else 28f * s
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(badgeColor.copy(alpha = 0.75f), badgeColor.copy(alpha = 0.15f), Color.Transparent),
                        center = Offset(pt.x, pt.y),
                        radius = radius * 1.9f
                    ),
                    radius = radius * 1.9f,
                    center = Offset(pt.x, pt.y)
                )
                drawCircle(color = badgeColor, radius = radius, center = Offset(pt.x, pt.y))
                drawCircle(
                    color = Color.White.copy(alpha = 0.9f),
                    radius = radius * 0.65f,
                    center = Offset(pt.x, pt.y),
                    style = Stroke(width = (3f * s).coerceAtLeast(1.2f))
                )
            }
        }
    }

    private fun DrawScope.drawRunnerWithVehicle(
        state: GameUiState,
        scenario: PcScenarioSpec,
        cam: Perspective3DPc,
        animClockSec: Float
    ) {
        val z = cam.playerDepthZ
        val groundPt = cam.project(state.playerVisualLane, z, 0f)
        val airPt = cam.project(state.playerVisualLane, z, state.playerJumpHeight)
        val s = groundPt.scale

        // Dynamic ground shadow shrinking smoothly as the runner jumps higher
        val jumpShadowFactor = (1f - state.playerJumpHeight * 1.15f).coerceIn(0.42f, 1f)
        val shadowW = (if (state.isVehicleRidingOrTransitioning) 128f else 92f) * s * jumpShadowFactor
        val shadowH = 26f * s * jumpShadowFactor
        drawOval(
            color = scenario.shadowTintColor.copy(alpha = (0.68f * jumpShadowFactor).coerceIn(0.22f, 0.75f)),
            topLeft = Offset(groundPt.x - shadowW * 0.5f, groundPt.y - shadowH * 0.45f),
            size = Size(shadowW, shadowH)
        )

        // Active vehicle chassis rendered beneath the runner
        val activeVehicle = state.activeVehicleState.vehicle
        val vehicleLiftPx = if (activeVehicle != null && state.isVehicleRidingOrTransitioning) {
            drawVehicleChassis(
                vehicle = activeVehicle,
                primary = state.vehicleUpgradeFor(activeVehicle).resolvedPrimaryColor,
                accent = state.vehicleUpgradeFor(activeVehicle).resolvedAccentColor,
                center = Offset(airPt.x, airPt.y),
                scale = s * state.activeVehicleState.transitionProgress.coerceIn(0.35f, 1f),
                tilt = state.playerLaneTilt,
                armorRemaining = state.activeVehicleState.armorHitsRemaining,
                animClockSec = animClockSec
            )
            26f * s * state.activeVehicleState.transitionProgress
        } else {
            0f
        }

        // Authentic 2x2 3D rear spritesheet for Giuly, Ludma, or Nestor
        val isJumping = state.playerJumpHeight > 0.04f
        val isSliding = state.playerSlideSec > 0.04f
        val isCelebrating = state.playerCelebrateSec > 0.04f
        val cell = Perspective3DPc.selectRunnerSpriteFrame(
            runAnimPhase = state.runAnimPhase,
            isJumping = isJumping,
            isSliding = isSliding,
            isCelebrating = isCelebrating
        )
        val spriteRes = Perspective3DPc.runnerSpriteRes(state.selectedRunner)
        val sheet = SpriteSheet3DCache.getOrLoad(spriteRes)

        val baseSize = size.height * 0.255f * s
        val squashX = when {
            isSliding -> 1.12f
            isJumping -> 0.94f
            else -> 1f + sin((state.runAnimPhase * 2f).toDouble()).toFloat() * 0.03f
        }
        val squashY = when {
            isSliding -> 0.72f
            isJumping -> 1.07f
            else -> 1f - sin((state.runAnimPhase * 2f).toDouble()).toFloat() * 0.03f
        }
        val drawW = baseSize * squashX
        val drawH = baseSize * squashY
        val strideBob = if (!isJumping && !isSliding && !state.isVehicleRidingOrTransitioning) {
            abs(sin(state.runAnimPhase.toDouble())).toFloat() * 10f * s
        } else {
            0f
        }

        val runnerAlpha = when {
            state.activeAbility == CharacterAbility.STEALTH_MODE && state.activeAbilityRemainingSec > 0f -> 0.56f
            state.invulnerableSec > 0f && ((animClockSec * 14f).toInt() % 2 == 0) -> 0.58f
            else -> 1f
        }

        val pivot = Offset(airPt.x, airPt.y - vehicleLiftPx - strideBob)
        withTransform({
            rotate(degrees = state.playerLaneTilt * 9.5f, pivot = pivot)
        }) {
            if (sheet != null) {
                val cellW = sheet.width / 2
                val cellH = sheet.height / 2
                drawImage(
                    image = sheet,
                    srcOffset = IntOffset(cell.col * cellW, cell.row * cellH),
                    srcSize = IntSize(cellW, cellH),
                    dstOffset = IntOffset(
                        (pivot.x - drawW * 0.5f).roundToInt(),
                        (pivot.y - drawH * 0.94f).roundToInt()
                    ),
                    dstSize = IntSize(drawW.roundToInt().coerceAtLeast(1), drawH.roundToInt().coerceAtLeast(1)),
                    alpha = runnerAlpha
                )
            } else {
                drawCircle(
                    color = state.selectedRunner.accentColor.copy(alpha = runnerAlpha),
                    radius = drawW * 0.36f,
                    center = Offset(pivot.x, pivot.y - drawH * 0.45f)
                )
            }
        }

        // Active shield bubble / ability aura
        if (state.shieldSec > 0f) {
            val pulse = 1f + sin((animClockSec * 7f).toDouble()).toFloat() * 0.05f
            val r = drawH * 0.62f * pulse
            val center = Offset(pivot.x, pivot.y - drawH * 0.46f)
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.Transparent, WifiCyan.copy(alpha = 0.24f), WifiCyan.copy(alpha = 0.58f)),
                    center = center,
                    radius = r
                ),
                radius = r,
                center = center
            )
            drawCircle(
                color = WifiCyan.copy(alpha = 0.85f),
                radius = r,
                center = center,
                style = Stroke(width = 3.2f)
            )
        }

        if (state.isSelectedAbilityActive) {
            val abilityColor = state.activeAbility?.accentColor ?: MangoGold
            val ringR = drawW * (0.52f + 0.10f * sin((animClockSec * 8f).toDouble()).toFloat())
            drawOval(
                color = abilityColor.copy(alpha = 0.72f),
                topLeft = Offset(groundPt.x - ringR, groundPt.y - ringR * 0.28f),
                size = Size(ringR * 2f, ringR * 0.56f),
                style = Stroke(width = 3.5f)
            )
        }
    }

    private fun DrawScope.drawVehicleChassis(
        vehicle: EscapeVehicleType,
        primary: Color,
        accent: Color,
        center: Offset,
        scale: Float,
        tilt: Float,
        armorRemaining: Int,
        animClockSec: Float
    ) {
        withTransform({
            rotate(degrees = tilt * 7f, pivot = center)
        }) {
            when (vehicle) {
                EscapeVehicleType.ELECTRIC_SCOOTER -> {
                    // Sleek deck + glowing cyan underglow + dual wheels
                    drawOval(
                        color = accent.copy(alpha = 0.42f),
                        topLeft = Offset(center.x - 58f * scale, center.y - 12f * scale),
                        size = Size(116f * scale, 26f * scale)
                    )
                    drawRoundRect(
                        color = primary,
                        topLeft = Offset(center.x - 30f * scale, center.y - 24f * scale),
                        size = Size(60f * scale, 20f * scale),
                        cornerRadius = CornerRadius(10f * scale, 10f * scale)
                    )
                    drawCircle(Color(0xFF1E293B), 13f * scale, Offset(center.x, center.y - 2f * scale))
                    drawCircle(accent, 6f * scale, Offset(center.x, center.y - 2f * scale))
                }

                EscapeVehicleType.BICYCLE -> {
                    // Urban bike rear wheel + frame + spinning hub glow
                    drawCircle(Color(0xFF1E293B), 22f * scale, Offset(center.x, center.y - 14f * scale), style = Stroke(width = 6f * scale))
                    drawCircle(accent.copy(alpha = 0.85f), 11f * scale, Offset(center.x, center.y - 14f * scale))
                    drawLine(primary, Offset(center.x - 24f * scale, center.y - 34f * scale), Offset(center.x + 24f * scale, center.y - 34f * scale), strokeWidth = 6f * scale, cap = StrokeCap.Round)
                    drawLine(primary, Offset(center.x, center.y - 14f * scale), Offset(center.x, center.y - 44f * scale), strokeWidth = 5f * scale)
                }

                EscapeVehicleType.COMPACT_CAR -> {
                    // Wide compact hatchback rear silhouette with tail lights & armor bar
                    val carW = 136f * scale
                    val carH = 66f * scale
                    drawRoundRect(
                        color = primary,
                        topLeft = Offset(center.x - carW * 0.5f, center.y - carH),
                        size = Size(carW, carH * 0.86f),
                        cornerRadius = CornerRadius(18f * scale, 18f * scale)
                    )
                    drawRoundRect(
                        color = accent.copy(alpha = 0.88f),
                        topLeft = Offset(center.x - carW * 0.36f, center.y - carH * 0.90f),
                        size = Size(carW * 0.72f, carH * 0.32f),
                        cornerRadius = CornerRadius(10f * scale, 10f * scale)
                    )
                    // Wheels
                    drawRoundRect(Color(0xFF111827), Offset(center.x - carW * 0.45f, center.y - 22f * scale), Size(22f * scale, 24f * scale), CornerRadius(5f * scale, 5f * scale))
                    drawRoundRect(Color(0xFF111827), Offset(center.x + carW * 0.45f - 22f * scale, center.y - 22f * scale), Size(22f * scale, 24f * scale), CornerRadius(5f * scale, 5f * scale))
                    // Glowing LED brake lights
                    val tailPulse = 0.78f + 0.22f * sin((animClockSec * 9f).toDouble()).toFloat()
                    drawCircle(Color(0xFFFF1744).copy(alpha = tailPulse), 8f * scale, Offset(center.x - carW * 0.36f, center.y - carH * 0.36f))
                    drawCircle(Color(0xFFFF1744).copy(alpha = tailPulse), 8f * scale, Offset(center.x + carW * 0.36f, center.y - carH * 0.36f))
                }
            }

            // Armor shield pips if vehicle has impact protection charges
            if (armorRemaining > 0) {
                for (i in 0 until armorRemaining) {
                    val px = center.x + (i - (armorRemaining - 1) * 0.5f) * 20f * scale
                    drawCircle(Color(0xFF00E5FF), 5.5f * scale, Offset(px, center.y + 12f * scale))
                }
            }
        }
    }

    private fun DrawScope.drawChaser(
        state: GameUiState,
        scenario: PcScenarioSpec,
        cam: Perspective3DPc,
        animClockSec: Float
    ) {
        // caroDistance: 0f (right behind runner!) .. 100f (farther behind camera)
        if (state.caroDistance > 88f && state.chaserEntranceProgress >= 1f) return

        val proximity = (1f - (state.caroDistance / 90f)).coerceIn(0f, 1f)
        // Position chaser behind runner in chase perspective (z 0.84f..1.05f)
        val chaserZ = (0.85f + (1f - proximity) * 0.20f).coerceIn(0.84f, 1.06f)
        val chaserPt = cam.project(state.caroVisualLane, chaserZ, 0f)
        val s = chaserPt.scale

        // Ground shadow + urgent proximity red/accent ring when close
        drawOval(
            color = scenario.shadowTintColor,
            topLeft = Offset(chaserPt.x - 52f * s, chaserPt.y - 14f * s),
            size = Size(104f * s, 28f * s)
        )
        if (proximity > 0.45f) {
            val alertPulse = 0.35f + 0.45f * abs(sin((animClockSec * 8f).toDouble())).toFloat()
            drawOval(
                color = state.activeChaser.accentColor.copy(alpha = alertPulse * proximity),
                topLeft = Offset(chaserPt.x - 68f * s, chaserPt.y - 20f * s),
                size = Size(136f * s, 40f * s),
                style = Stroke(width = 4f)
            )
        }

        val cell = Perspective3DPc.selectChaserSpriteFrame(
            runAnimPhase = state.runAnimPhase * 1.15f,
            isFrustrated = state.chaserFrustratedSec > 0.05f,
            isSurging = state.chaserSurgeSec > 0.05f || proximity > 0.70f
        )
        val sheet = SpriteSheet3DCache.getOrLoad(Perspective3DPc.chaserSpriteRes(state.activeChaser))
        val drawSize = size.height * 0.24f * s * (0.82f + proximity * 0.25f)
        val strideBob = abs(sin((state.runAnimPhase * 1.15f).toDouble())).toFloat() * 9f * s

        if (sheet != null) {
            val cellW = sheet.width / 2
            val cellH = sheet.height / 2
            drawImage(
                image = sheet,
                srcOffset = IntOffset(cell.col * cellW, cell.row * cellH),
                srcSize = IntSize(cellW, cellH),
                dstOffset = IntOffset(
                    (chaserPt.x - drawSize * 0.5f).roundToInt(),
                    (chaserPt.y - drawSize * 0.92f - strideBob).roundToInt()
                ),
                dstSize = IntSize(drawSize.roundToInt().coerceAtLeast(1), drawSize.roundToInt().coerceAtLeast(1)),
                alpha = (0.35f + proximity * 0.65f).coerceIn(0.35f, 1f)
            )
        } else {
            drawCircle(
                color = state.activeChaser.accentColor,
                radius = drawSize * 0.32f,
                center = Offset(chaserPt.x, chaserPt.y - drawSize * 0.45f)
            )
        }
    }

    private fun DrawScope.drawParticles(
        particles: List<Particle3D>,
        quality: PcGraphicsQuality,
        cam: Perspective3DPc
    ) {
        if (particles.isEmpty()) return
        val maxToDraw = (particles.size * quality.particleMultiplier).roundToInt().coerceAtLeast(1)
        val stride = (particles.size / maxToDraw).coerceAtLeast(1)

        var idx = 0
        while (idx < particles.size) {
            val p = particles[idx]
            idx += stride
            if (p.life <= 0.02f) continue
            val pt = cam.project(p.lane, p.z, p.altitude)
            val s = pt.scale
            val alpha = p.life.coerceIn(0f, 1f)
            val radius = (p.sizeDp * 0.72f * s).coerceAtLeast(2f)

            when (p.shape) {
                ParticleShape.CIRCLE_GLOW -> {
                    drawCircle(
                        color = p.color.copy(alpha = alpha * 0.85f),
                        radius = radius,
                        center = Offset(pt.x, pt.y)
                    )
                    drawCircle(
                        color = p.secondaryColor.copy(alpha = alpha * 0.65f),
                        radius = radius * 0.45f,
                        center = Offset(pt.x, pt.y)
                    )
                }

                ParticleShape.SPARK_STREAK -> {
                    val len = radius * 2.4f
                    drawLine(
                        color = p.color.copy(alpha = alpha),
                        start = Offset(pt.x, pt.y),
                        end = Offset(pt.x - p.vLane * 14f * s, pt.y + len),
                        strokeWidth = (radius * 0.42f).coerceAtLeast(1.8f),
                        cap = StrokeCap.Round
                    )
                }

                ParticleShape.SHOCKWAVE_RING -> {
                    val expand = 1f + (1f - alpha) * 1.45f
                    val rx = radius * expand * 1.5f
                    val ry = rx * 0.36f
                    drawOval(
                        color = p.color.copy(alpha = alpha * 0.82f),
                        topLeft = Offset(pt.x - rx, pt.y - ry),
                        size = Size(rx * 2f, ry * 2f),
                        style = Stroke(width = (3.4f * s).coerceAtLeast(1.4f))
                    )
                }

                ParticleShape.SHIELD_SHARD -> {
                    val rad = p.rotation * (Math.PI / 180.0)
                    val dx = cos(rad).toFloat() * radius
                    val dy = sin(rad).toFloat() * radius
                    val shardPath = Path().apply {
                        moveTo(pt.x + dx, pt.y + dy)
                        lineTo(pt.x - dy * 0.55f, pt.y + dx * 0.55f)
                        lineTo(pt.x - dx, pt.y - dy)
                        lineTo(pt.x + dy * 0.55f, pt.y - dx * 0.55f)
                        close()
                    }
                    drawPath(shardPath, color = p.color.copy(alpha = alpha * 0.9f))
                }

                ParticleShape.WIFI_ARC -> {
                    drawArc(
                        color = p.color.copy(alpha = alpha * 0.9f),
                        startAngle = 220f,
                        sweepAngle = 100f,
                        useCenter = false,
                        topLeft = Offset(pt.x - radius, pt.y - radius),
                        size = Size(radius * 2f, radius * 2f),
                        style = Stroke(width = (2.8f * s).coerceAtLeast(1.4f), cap = StrokeCap.Round)
                    )
                }
            }
        }
    }
}
