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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.example.game.GameUiState
import com.example.pc.engine.PcGraphicsQuality
import com.example.pc.scenarios.PcScenarioSpec
import com.example.pc.scenarios.ScenarioAmbientEffect
import com.example.pc.scenarios.ScenarioArchitectureStyle
import com.example.ui.components.SpriteSheet3DCache
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Multi-layer 16:9 panoramic environment, dynamic lighting, roadside architecture,
 * and atmospheric weather renderer for Carrera WiFi - Edicion PC.
 */
object PcSceneEnvironmentRenderer {

    fun drawEnvironment(
        scope: DrawScope,
        state: GameUiState,
        scenario: PcScenarioSpec,
        quality: PcGraphicsQuality,
        cam: Perspective3DPc,
        animClockSec: Float
    ) {
        with(scope) {
            drawSkyAndCelestial(state, scenario, quality, cam, animClockSec)
            drawBackdropArtwork(scenario, cam)
            drawAmbientSkyElements(scenario, quality, cam, animClockSec)
            drawGroundAndBoulevard(state, scenario, quality, cam, animClockSec)
            drawRoadsideArchitecture(state, scenario, quality, cam, animClockSec)
        }
    }

    fun drawForegroundAtmosphere(
        scope: DrawScope,
        state: GameUiState,
        scenario: PcScenarioSpec,
        quality: PcGraphicsQuality,
        cam: Perspective3DPc,
        animClockSec: Float,
        transitionAlpha: Float
    ) {
        with(scope) {
            drawWeatherAndSunbeams(state, scenario, quality, cam, animClockSec)
            if (quality.enableSpeedLines) {
                drawSpeedLines(state, cam, animClockSec)
            }
            // Lightning sky flash
            if (state.lightningFlash > 0.02f) {
                drawRect(
                    color = Color.White.copy(alpha = (state.lightningFlash * 0.45f).coerceIn(0f, 0.55f)),
                    size = size
                )
            }
            // Smooth scenario transition crossfade veil
            if (transitionAlpha > 0.01f) {
                drawRect(
                    color = scenario.skyTop.copy(alpha = (transitionAlpha * 0.55f).coerceIn(0f, 0.65f)),
                    size = size
                )
            }
        }
    }

    private fun DrawScope.drawSkyAndCelestial(
        state: GameUiState,
        scenario: PcScenarioSpec,
        quality: PcGraphicsQuality,
        cam: Perspective3DPc,
        animClockSec: Float
    ) {
        val skyHeight = cam.horizonY + size.height * 0.06f
        drawRect(
            brush = Brush.verticalGradient(
                colorStops = arrayOf(
                    0.0f to scenario.skyTop,
                    0.56f to scenario.skyMid,
                    1.0f to scenario.skyHorizon
                ),
                startY = 0f,
                endY = skyHeight
            ),
            topLeft = Offset.Zero,
            size = Size(size.width, skyHeight)
        )

        // Stars on nocturnal / stormy scenarios
        if (scenario.streetLightsIntensity >= 0.75f) {
            val starCount = if (quality == PcGraphicsQuality.LOW) 18 else 42
            for (i in 0 until starCount) {
                val sx = ((i * 197.3f + 43f) % 1000f) / 1000f * size.width
                val sy = ((i * 89.7f + 17f) % 1000f) / 1000f * (cam.horizonY * 0.78f)
                val twinkle = 0.45f + 0.55f * sin(animClockSec * (1.8f + (i % 5) * 0.4f) + i).toFloat()
                val radius = if (i % 4 == 0) 2.2f else 1.3f
                drawCircle(
                    color = Color.White.copy(alpha = (0.28f + twinkle * 0.45f).coerceIn(0f, 0.85f)),
                    radius = radius,
                    center = Offset(sx, sy)
                )
            }
        }

        // Celestial sun / moon orb with atmospheric radial halo
        val orbCenter = Offset(
            x = size.width * 0.78f - (state.playerVisualLane - 1f) * size.width * 0.015f,
            y = cam.horizonY * 0.42f
        )
        val orbRadius = size.height * 0.055f
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    scenario.celestOrbColor.copy(alpha = 0.48f),
                    scenario.celestOrbColor.copy(alpha = 0.14f),
                    Color.Transparent
                ),
                center = orbCenter,
                radius = orbRadius * 4.2f
            ),
            radius = orbRadius * 4.2f,
            center = orbCenter
        )
        drawCircle(
            color = scenario.celestOrbColor.copy(alpha = 0.94f),
            radius = orbRadius,
            center = orbCenter
        )
    }

    private fun DrawScope.drawBackdropArtwork(
        scenario: PcScenarioSpec,
        cam: Perspective3DPc
    ) {
        val artwork = SpriteSheet3DCache.getOrLoadRawArtwork(scenario.backdropDrawableRes) ?: return
        val destHeight = (cam.horizonY * 0.72f).toInt().coerceAtLeast(1)
        val destTop = (cam.horizonY - destHeight * 0.84f).toInt()
        val destWidth = size.width.toInt().coerceAtLeast(1)
        // Subtle atmospheric parallax blend preserving original Carrera WiFi neighborhood art
        drawImage(
            image = artwork,
            srcOffset = IntOffset.Zero,
            srcSize = IntSize(artwork.width, artwork.height),
            dstOffset = IntOffset(0, destTop),
            dstSize = IntSize(destWidth, destHeight),
            alpha = if (scenario.streetLightsIntensity > 0.7f) 0.28f else 0.36f
        )
        // Horizon haze blend to fuse artwork seamlessly into the 3D boulevard
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(
                    Color.Transparent,
                    scenario.skyHorizon.copy(alpha = 0.72f)
                ),
                startY = cam.horizonY - size.height * 0.10f,
                endY = cam.horizonY + size.height * 0.03f
            ),
            topLeft = Offset(0f, cam.horizonY - size.height * 0.10f),
            size = Size(size.width, size.height * 0.13f)
        )
    }

    private fun DrawScope.drawAmbientSkyElements(
        scenario: PcScenarioSpec,
        quality: PcGraphicsQuality,
        cam: Perspective3DPc,
        animClockSec: Float
    ) {
        // Drifting layered clouds
        val cloudColor = when (scenario.architectureStyle) {
            ScenarioArchitectureStyle.NEON_WIFI_AVENUE -> Color(0x443B4E8A)
            ScenarioArchitectureStyle.STORMY_BOULEVARD -> Color(0x88243044)
            ScenarioArchitectureStyle.GOLDEN_RESIDENTIAL -> Color(0x88FFD29D)
            ScenarioArchitectureStyle.SUBURBAN_HOUSES -> Color(0xBBFFFFFF)
        }
        for (i in 0 until quality.cloudCount) {
            val speed = 14f + (i % 3) * 8f + scenario.windStrength * 18f
            val cx = ((i * 290f + animClockSec * speed) % (size.width + 320f)) - 160f
            val cy = cam.horizonY * (0.16f + (i % 4) * 0.14f)
            val w = size.width * (0.08f + (i % 3) * 0.025f)
            val h = size.height * 0.032f
            drawOval(color = cloudColor, topLeft = Offset(cx, cy), size = Size(w, h))
            drawOval(color = cloudColor, topLeft = Offset(cx + w * 0.22f, cy - h * 0.35f), size = Size(w * 0.62f, h * 0.9f))
        }

        // Scenario-specific living elements in sky/midground
        when (scenario.ambientEffect) {
            ScenarioAmbientEffect.FLOATING_LEAVES_AND_BIRDS -> {
                val birdCount = if (quality == PcGraphicsQuality.LOW) 2 else 5
                for (i in 0 until birdCount) {
                    val bx = ((i * 340f + animClockSec * (52f + i * 7f)) % (size.width + 120f)) - 60f
                    val by = cam.horizonY * (0.28f + (i % 3) * 0.12f) + sin(animClockSec * 3f + i).toFloat() * 8f
                    val flap = sin(animClockSec * 10f + i * 1.4f).toFloat() * 5f
                    drawLine(
                        color = Color(0xAA1B2A41),
                        start = Offset(bx - 9f, by - flap),
                        end = Offset(bx, by),
                        strokeWidth = 2.2f,
                        cap = StrokeCap.Round
                    )
                    drawLine(
                        color = Color(0xAA1B2A41),
                        start = Offset(bx, by),
                        end = Offset(bx + 9f, by - flap),
                        strokeWidth = 2.2f,
                        cap = StrokeCap.Round
                    )
                }
            }
            ScenarioAmbientEffect.NEON_WIFI_PULSES -> {
                val pulse = (animClockSec * 0.7f) % 1f
                val origin = Offset(cam.vanishX, cam.horizonY * 0.82f)
                for (ring in 0 until 3) {
                    val t = (pulse + ring * 0.33f) % 1f
                    val r = size.width * (0.04f + t * 0.18f)
                    drawArc(
                        color = scenario.accentGlowColor.copy(alpha = (1f - t) * 0.38f),
                        startAngle = 210f,
                        sweepAngle = 120f,
                        useCenter = false,
                        topLeft = Offset(origin.x - r, origin.y - r),
                        size = Size(r * 2f, r * 2f),
                        style = Stroke(width = 3f)
                    )
                }
            }
            ScenarioAmbientEffect.SUNBEAMS_AND_DUST_MOTES -> {
                val moteCount = if (quality == PcGraphicsQuality.LOW) 8 else 22
                for (i in 0 until moteCount) {
                    val mx = ((i * 157f + animClockSec * 24f) % size.width)
                    val my = cam.horizonY * 0.35f + ((i * 73f) % (size.height * 0.45f)) + sin(animClockSec * 2f + i).toFloat() * 10f
                    drawCircle(
                        color = Color(0x66FFE082),
                        radius = 2.5f + (i % 3),
                        center = Offset(mx, my)
                    )
                }
            }
            ScenarioAmbientEffect.STORM_RAIN_AND_PUDDLES -> Unit
        }
    }

    private fun DrawScope.drawGroundAndBoulevard(
        state: GameUiState,
        scenario: PcScenarioSpec,
        quality: PcGraphicsQuality,
        cam: Perspective3DPc,
        animClockSec: Float
    ) {
        // Panoramic grass / urban parkways
        drawRect(
            brush = Brush.verticalGradient(
                colors = listOf(scenario.grassFarColor, scenario.grassNearColor),
                startY = cam.horizonY,
                endY = size.height
            ),
            topLeft = Offset(0f, cam.horizonY),
            size = Size(size.width, size.height - cam.horizonY)
        )

        // Alternating perspective lawn bands for unmistakable speed sensation
        val bandCount = 14
        val scrollFrac = state.scrollOffset % 1f
        for (i in 0 until bandCount) {
            val z0 = ((i.toFloat() + scrollFrac) / bandCount).coerceIn(0f, 1.05f)
            val z1 = ((i.toFloat() + 0.5f + scrollFrac) / bandCount).coerceIn(0f, 1.08f)
            if (z1 <= z0) continue
            val y0 = cam.horizonY + (cam.groundBottomY - cam.horizonY) * cam.depthCurve(z0)
            val y1 = cam.horizonY + (cam.groundBottomY - cam.horizonY) * cam.depthCurve(z1)
            drawRect(
                color = Color.Black.copy(alpha = 0.06f),
                topLeft = Offset(0f, y0),
                size = Size(size.width, (y1 - y0).coerceAtLeast(1f))
            )
        }

        // Sidewalks (left and right trapezoid bands)
        drawRoadTrapezoid(cam, extraLeft = 0.34f, extraRight = 0.34f, color = scenario.sidewalkColor)

        // Curb shoulders
        drawRoadTrapezoid(cam, extraLeft = 0.08f, extraRight = 0.08f, color = scenario.roadShoulderColor)

        // Main asphalt boulevard with subtle center illumination gradient
        val topLeft = cam.projectRoadEdge(-1f, 0f)
        val topRight = cam.projectRoadEdge(1f, 0f)
        val botRight = cam.projectRoadEdge(1f, 1.06f)
        val botLeft = cam.projectRoadEdge(-1f, 1.06f)
        val roadPath = Path().apply {
            moveTo(topLeft.x, topLeft.y)
            lineTo(topRight.x, topRight.y)
            lineTo(botRight.x, botRight.y)
            lineTo(botLeft.x, botLeft.y)
            close()
        }
        drawPath(
            path = roadPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    scenario.roadBaseColor.copy(alpha = 0.92f),
                    scenario.roadBaseColor,
                    Color(
                        red = (scenario.roadBaseColor.red * 0.82f).coerceIn(0f, 1f),
                        green = (scenario.roadBaseColor.green * 0.82f).coerceIn(0f, 1f),
                        blue = (scenario.roadBaseColor.blue * 0.86f).coerceIn(0f, 1f),
                        alpha = 1f
                    )
                ),
                startY = cam.horizonY,
                endY = size.height
            )
        )

        // Wet / neon reflective specular streaks on road surface
        if (quality.enableRoadReflections && scenario.roadWetness > 0.15f) {
            val shimmer = 0.75f + 0.25f * sin(animClockSec * 4.5f).toFloat()
            val reflectionAlpha = (scenario.roadWetness * 0.24f * shimmer).coerceIn(0f, 0.34f)
            val reflLeft = cam.project(0.25f, 0.08f)
            val reflLeftBot = cam.project(0.20f, 1.04f)
            val reflRight = cam.project(1.75f, 0.08f)
            val reflRightBot = cam.project(1.80f, 1.04f)
            drawLine(
                color = scenario.accentGlowColor.copy(alpha = reflectionAlpha),
                start = Offset(reflLeft.x, reflLeft.y),
                end = Offset(reflLeftBot.x, reflLeftBot.y),
                strokeWidth = size.width * 0.022f
            )
            drawLine(
                color = scenario.obstacleAccentColor.copy(alpha = reflectionAlpha * 0.85f),
                start = Offset(reflRight.x, reflRight.y),
                end = Offset(reflRightBot.x, reflRightBot.y),
                strokeWidth = size.width * 0.022f
            )
        }

        // Animated lane divider dashes separating Lane 0 | Lane 1 | Lane 2
        val dashSegments = 12
        val dashScroll = (state.scrollOffset * 1.6f) % 1f
        val dividerLanePositions = listOf(0.5f, 1.5f)
        for (laneDiv in dividerLanePositions) {
            for (i in 0 until dashSegments) {
                val zStart = ((i + dashScroll) / dashSegments)
                val zEnd = ((i + 0.52f + dashScroll) / dashSegments).coerceAtMost(1.06f)
                if (zStart >= 1.04f || zEnd <= 0.02f) continue
                val p0 = cam.project(laneDiv, zStart.coerceAtLeast(0.02f))
                val p1 = cam.project(laneDiv, zEnd)
                val width = (2.2f + p1.scale * 5.2f)
                drawLine(
                    color = scenario.laneMarkingColor.copy(alpha = (0.35f + p1.scale * 0.48f).coerceIn(0f, 0.92f)),
                    start = Offset(p0.x, p0.y),
                    end = Offset(p1.x, p1.y),
                    strokeWidth = width,
                    cap = StrokeCap.Round
                )
            }
        }

        // Crisp neon/painted boulevard edge rails
        val edgeColor = if (state.speedBoostSec > 0f || state.isVehicleRidingOrTransitioning) {
            Color(0xFFFFD166)
        } else {
            scenario.accentGlowColor.copy(alpha = 0.55f + scenario.streetLightsIntensity * 0.4f)
        }
        drawLine(edgeColor, topLeft, botLeft, strokeWidth = 4.5f)
        drawLine(edgeColor, topRight, botRight, strokeWidth = 4.5f)
    }

    private fun DrawScope.drawRoadTrapezoid(
        cam: Perspective3DPc,
        extraLeft: Float,
        extraRight: Float,
        color: Color
    ) {
        val tl = cam.projectRoadEdge(-1f, 0f, extraLeft)
        val tr = cam.projectRoadEdge(1f, 0f, extraRight)
        val br = cam.projectRoadEdge(1f, 1.06f, extraRight)
        val bl = cam.projectRoadEdge(-1f, 1.06f, extraLeft)
        val path = Path().apply {
            moveTo(tl.x, tl.y)
            lineTo(tr.x, tr.y)
            lineTo(br.x, br.y)
            lineTo(bl.x, bl.y)
            close()
        }
        drawPath(path = path, color = color)
    }

    private fun DrawScope.drawRoadsideArchitecture(
        state: GameUiState,
        scenario: PcScenarioSpec,
        quality: PcGraphicsQuality,
        cam: Perspective3DPc,
        animClockSec: Float
    ) {
        val propSlots = quality.roadsidePropDensity
        val scrollLoop = state.scrollOffset % 1f

        // Render back-to-front (painter's algorithm) so near buildings cleanly overlap distant ones
        for (slot in 0 until propSlots) {
            val z = ((slot.toFloat() + scrollLoop) / propSlots.toFloat()).coerceIn(0.04f, 1.05f)
            val wallColor = scenario.buildingWallColors[slot % scenario.buildingWallColors.size]
            val roofColor = scenario.buildingRoofColors[slot % scenario.buildingRoofColors.size]
            val sway = sin((animClockSec * 2.8f + slot * 0.9f).toDouble()).toFloat() * scenario.windStrength * 9f

            // Draw symmetrical left & right panoramic architectural complexes
            for (side in listOf(-1f, 1f)) {
                val anchorLane = if (side < 0f) -1.55f else 3.55f
                val basePt = cam.project(anchorLane, z)
                val s = basePt.scale

                // Dynamic cast shadow along ground
                val shadowW = size.width * 0.085f * s
                val shadowH = size.height * 0.022f * s
                drawOval(
                    color = scenario.shadowTintColor,
                    topLeft = Offset(basePt.x - shadowW * 0.5f - side * shadowW * 0.25f, basePt.y - shadowH * 0.35f),
                    size = Size(shadowW, shadowH)
                )

                when (scenario.architectureStyle) {
                    ScenarioArchitectureStyle.SUBURBAN_HOUSES,
                    ScenarioArchitectureStyle.GOLDEN_RESIDENTIAL -> {
                        val houseW = size.width * 0.095f * s
                        val houseH = size.height * 0.135f * s
                        val leftX = basePt.x - houseW * 0.5f
                        val topY = basePt.y - houseH
                        // House body
                        drawRoundRect(
                            color = wallColor,
                            topLeft = Offset(leftX, topY),
                            size = Size(houseW, houseH),
                            cornerRadius = CornerRadius(4f * s, 4f * s)
                        )
                        // Pitched roof
                        val roofPath = Path().apply {
                            moveTo(leftX - houseW * 0.10f, topY + houseH * 0.04f)
                            lineTo(basePt.x, topY - houseH * 0.42f)
                            lineTo(leftX + houseW * 1.10f, topY + houseH * 0.04f)
                            close()
                        }
                        drawPath(roofPath, color = roofColor)
                        // Illuminated windows
                        val winColor = if (scenario.streetLightsIntensity > 0.35f) Color(0xFFFFE082) else Color(0xFF81D4FA)
                        val winW = houseW * 0.24f
                        val winH = houseH * 0.22f
                        drawRect(winColor, Offset(leftX + houseW * 0.16f, topY + houseH * 0.28f), Size(winW, winH))
                        drawRect(winColor, Offset(leftX + houseW * 0.60f, topY + houseH * 0.28f), Size(winW, winH))
                        // Swaying tree beside house
                        val treePt = cam.project(if (side < 0f) -0.82f else 2.82f, z)
                        val trunkH = size.height * 0.068f * s
                        drawLine(
                            color = Color(0xFF5D4037),
                            start = Offset(treePt.x, treePt.y),
                            end = Offset(treePt.x + sway * s * 0.35f, treePt.y - trunkH),
                            strokeWidth = (5f * s).coerceAtLeast(1.5f)
                        )
                        drawCircle(
                            color = scenario.grassNearColor.copy(alpha = 0.95f),
                            radius = size.height * 0.042f * s,
                            center = Offset(treePt.x + sway * s * 0.65f, treePt.y - trunkH * 1.12f)
                        )
                    }

                    ScenarioArchitectureStyle.NEON_WIFI_AVENUE -> {
                        val towerW = size.width * 0.082f * s
                        val towerH = size.height * (0.20f + (slot % 3) * 0.055f) * s
                        val leftX = basePt.x - towerW * 0.5f
                        val topY = basePt.y - towerH
                        drawRoundRect(
                            color = wallColor,
                            topLeft = Offset(leftX, topY),
                            size = Size(towerW, towerH),
                            cornerRadius = CornerRadius(6f * s, 6f * s)
                        )
                        // Neon trim & glowing rooftop strip
                        drawRect(
                            color = roofColor.copy(alpha = 0.92f),
                            topLeft = Offset(leftX, topY),
                            size = Size(towerW, (5.5f * s).coerceAtLeast(2f))
                        )
                        // Luminous window grid
                        val rows = 4
                        for (r in 0 until rows) {
                            val wy = topY + towerH * (0.16f + r * 0.19f)
                            drawRect(
                                color = roofColor.copy(alpha = if ((slot + r) % 2 == 0) 0.72f else 0.28f),
                                topLeft = Offset(leftX + towerW * 0.16f, wy),
                                size = Size(towerW * 0.68f, towerH * 0.07f)
                            )
                        }
                    }

                    ScenarioArchitectureStyle.STORMY_BOULEVARD -> {
                        val bldgW = size.width * 0.09f * s
                        val bldgH = size.height * (0.16f + (slot % 2) * 0.05f) * s
                        val leftX = basePt.x - bldgW * 0.5f
                        val topY = basePt.y - bldgH
                        drawRect(color = wallColor, topLeft = Offset(leftX, topY), size = Size(bldgW, bldgH))
                        drawRect(color = roofColor, topLeft = Offset(leftX - 3f * s, topY - 6f * s), size = Size(bldgW + 6f * s, 8f * s))
                        // Wind-bent storm tree
                        val treePt = cam.project(if (side < 0f) -0.82f else 2.82f, z)
                        val trunkH = size.height * 0.072f * s
                        drawLine(
                            color = Color(0xFF3E2723),
                            start = Offset(treePt.x, treePt.y),
                            end = Offset(treePt.x + sway * s * 0.8f, treePt.y - trunkH),
                            strokeWidth = (5f * s).coerceAtLeast(1.5f)
                        )
                        drawOval(
                            color = Color(0xFF1D4D3E),
                            topLeft = Offset(treePt.x + sway * s * 0.9f - 28f * s, treePt.y - trunkH - 22f * s),
                            size = Size(56f * s, 36f * s)
                        )
                    }
                }

                // Street lamp post + dynamic light cone on sidewalk edge
                if (slot % 2 == 0) {
                    val lampBase = cam.project(if (side < 0f) -0.58f else 2.58f, z)
                    val poleH = size.height * 0.145f * s
                    val lampTop = Offset(lampBase.x, lampBase.y - poleH)
                    val lampHead = Offset(lampBase.x - side * 14f * s, lampTop.y + 4f * s)
                    drawLine(Color(0xFF2E3545), Offset(lampBase.x, lampBase.y), lampTop, strokeWidth = (3.4f * s).coerceAtLeast(1.2f))
                    drawLine(Color(0xFF2E3545), lampTop, lampHead, strokeWidth = (2.8f * s).coerceAtLeast(1.0f))

                    if (scenario.streetLightsIntensity > 0.20f) {
                        drawCircle(
                            color = scenario.lightConeColor.copy(alpha = 0.95f),
                            radius = (5.2f * s).coerceAtLeast(2f),
                            center = lampHead
                        )
                        if (quality.enableDynamicLightCones) {
                            val conePath = Path().apply {
                                moveTo(lampHead.x, lampHead.y)
                                lineTo(lampBase.x - side * 78f * s, lampBase.y + 8f * s)
                                lineTo(lampBase.x + side * 24f * s, lampBase.y + 8f * s)
                                close()
                            }
                            drawPath(
                                path = conePath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        scenario.lightConeColor.copy(alpha = 0.36f * scenario.streetLightsIntensity),
                                        Color.Transparent
                                    ),
                                    startY = lampHead.y,
                                    endY = lampBase.y + 8f * s
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    private fun DrawScope.drawWeatherAndSunbeams(
        state: GameUiState,
        scenario: PcScenarioSpec,
        quality: PcGraphicsQuality,
        cam: Perspective3DPc,
        animClockSec: Float
    ) {
        // Golden hour sunbeams
        if (scenario.sunbeamIntensity > 0.15f && quality != PcGraphicsQuality.LOW) {
            val orbX = size.width * 0.78f
            val orbY = cam.horizonY * 0.42f
            for (i in 0 until 3) {
                val spread = 0.18f + i * 0.14f
                val beamPath = Path().apply {
                    moveTo(orbX, orbY)
                    lineTo(size.width * (0.10f + i * 0.24f), size.height)
                    lineTo(size.width * (0.10f + i * 0.24f + spread), size.height)
                    close()
                }
                drawPath(
                    path = beamPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            scenario.celestOrbColor.copy(alpha = 0.13f * scenario.sunbeamIntensity),
                            Color.Transparent
                        ),
                        startY = orbY,
                        endY = size.height
                    )
                )
            }
        }

        // Dynamic rain streaks (combines scenario rain + active controller weather rain)
        val rainLevel = maxOf(scenario.rainOverlayIntensity, state.activeWeather.rainIntensity)
        if (rainLevel > 0.08f) {
            val dropCount = (if (quality == PcGraphicsQuality.LOW) 45 else if (quality == PcGraphicsQuality.MEDIUM) 90 else 140)
            val activeDrops = (dropCount * rainLevel).toInt().coerceAtLeast(16)
            val slantX = -size.width * (0.014f + scenario.windStrength * 0.018f)
            val dropLenY = size.height * 0.048f
            for (i in 0 until activeDrops) {
                val rx = ((i * 173.7f + animClockSec * (260f + (i % 5) * 45f)) % (size.width + 100f)) - 40f
                val ry = ((i * 97.3f + animClockSec * (920f + (i % 7) * 90f)) % (size.height + 60f)) - 30f
                drawLine(
                    color = Color(0x99CFE8FF),
                    start = Offset(rx, ry),
                    end = Offset(rx + slantX, ry + dropLenY),
                    strokeWidth = if (i % 3 == 0) 2.2f else 1.4f
                )
            }
        }
    }

    private fun DrawScope.drawSpeedLines(
        state: GameUiState,
        cam: Perspective3DPc,
        animClockSec: Float
    ) {
        val boostIntensity = when {
            state.speedBoostSec > 0f -> 0.95f
            state.isVehicleRidingOrTransitioning -> 0.72f
            state.level >= 4 -> 0.35f
            else -> 0.16f
        }
        val lineCount = (18 * boostIntensity).toInt().coerceAtLeast(4)
        for (i in 0 until lineCount) {
            val angle = (i.toFloat() / lineCount) * (2f * PI.toFloat()) + (animClockSec * 0.4f)
            val cosA = cos(angle.toDouble()).toFloat()
            val sinA = sin(angle.toDouble()).toFloat()
            // Keep center clear so gameplay visibility stays razor sharp
            val pulse = ((animClockSec * 3.8f + i * 0.27f) % 1f)
            val rInner = size.width * (0.36f + pulse * 0.10f)
            val rOuter = size.width * (0.48f + pulse * 0.16f)
            val cx = cam.vanishX
            val cy = size.height * 0.52f
            val p0 = Offset(cx + cosA * rInner, cy + sinA * rInner * 0.65f)
            val p1 = Offset(cx + cosA * rOuter, cy + sinA * rOuter * 0.65f)
            if (abs(p0.x - cx) < size.width * 0.26f) continue
            drawLine(
                color = Color.White.copy(alpha = (0.14f + boostIntensity * 0.22f) * (1f - pulse)),
                start = p0,
                end = p1,
                strokeWidth = 2.4f,
                cap = StrokeCap.Round
            )
        }
    }
}
