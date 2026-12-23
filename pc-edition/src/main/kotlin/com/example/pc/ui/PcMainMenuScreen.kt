package com.example.pc.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.GameDifficulty
import com.example.game.GameUiState
import com.example.pc.input.JoystickStatus
import com.example.pc.render.Perspective3DPc
import com.example.pc.scenarios.PcScenarioSpec
import com.example.ui.components.SpriteSheet3DCache
import com.example.ui.theme.EnergyHigh
import com.example.ui.theme.MangoGold
import com.example.ui.theme.OnDarkMuted
import com.example.ui.theme.SunsetCoral
import com.example.ui.theme.WifiCyan
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Panoramic 16:9 Main Menu for Carrera WiFi - Edicion PC.
 * Features animated live-scene backdrop with ambient particles, Carrera WiFi 5G logo,
 * active runner/chaser animated showcase, clear visual hierarchy for all 11 menu actions,
 * and full keyboard, mouse, and joystick navigation feedback.
 */
@Composable
fun PcMainMenuScreen(
    state: GameUiState,
    scenario: PcScenarioSpec,
    navState: PcUiNavigationState,
    joystickStatus: JoystickStatus,
    animClockSec: Float,
    onSelectEntry: (MainMenuEntry) -> Unit,
    onFocusEntry: (MainMenuEntry) -> Unit,
    onSelectDifficulty: (GameDifficulty) -> Unit
) {
    val infinite = rememberInfiniteTransition()
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Reverse)
    )

    Box(modifier = Modifier.fillMaxSize()) {
        // Soft atmospheric cinematic vignette so the panoramic live 3D world breathes behind UI
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colorStops = arrayOf(
                            0.0f to Color(0xDC070D1D),
                            0.48f to Color(0x9E0B152C),
                            1.0f to Color(0xC8081022)
                        )
                    )
                )
        )

        // Subtle animated foreground menu ambient particles
        Canvas(modifier = Modifier.fillMaxSize()) {
            for (i in 0 until 24) {
                val px = ((i * 193f + animClockSec * (24f + (i % 4) * 9f)) % size.width)
                val py = ((i * 97f) % size.height) + sin((animClockSec * 1.8f + i).toDouble()).toFloat() * 14f
                val col = when (i % 3) {
                    0 -> WifiCyan
                    1 -> MangoGold
                    else -> SunsetCoral
                }
                drawCircle(
                    color = col.copy(alpha = 0.22f + 0.14f * pulse),
                    radius = 2.4f + (i % 3) * 1.4f,
                    center = Offset(px, py)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 30.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // TOP HEADER: Carrera WiFi Logo + Player Wallet / Record / Controller Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                CarreraWiFiLogoHeader(pulse = pulse)

                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    PcStatPill("MONEDAS", "🪙 ${state.coins}", MangoGold)
                    PcStatPill("RÉCORD", "🏆 ${state.bestScore}", WifiCyan)
                    PcStatPill(
                        label = if (joystickStatus.connected) "🎮 MANDO" else "⌨️ CONTROLES",
                        value = if (joystickStatus.connected) joystickStatus.deviceName else "Teclado + Mouse",
                        accent = if (joystickStatus.connected) EnergyHigh else Color(0xFF93C5FD)
                    )
                }
            }

            // MIDDLE HERO STAGE: Left Primary Play/Campaigns Column + Right Live Showcase & Selection Cards
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(22.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // LEFT HERO COLUMN: Active setup summary + Difficulty + Hero Play & Campaigns buttons
                Surface(
                    modifier = Modifier.weight(0.46f).fillMaxHeight(),
                    color = Color(0xCC0D162C),
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.5.dp, WifiCyan.copy(alpha = 0.42f))
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(22.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "LISTO PARA LA PERSECUCIÓN",
                                fontFamily = PcGameFonts.Fredoka,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = WifiCyan
                            )
                            Text(
                                text = "${state.selectedRunner.displayName} escapa de ${state.activeChaser.displayName}",
                                fontFamily = PcGameFonts.Fredoka,
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 23.sp,
                                color = Color.White
                            )
                            Text(
                                text = "Escenario: ${scenario.badgeEmoji} ${scenario.name}  •  Vehículo: ${state.selectedVehicle?.emoji ?: ""} ${state.selectedVehicle?.shortLabel ?: ""}",
                                fontFamily = PcGameFonts.Nunito,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = OnDarkMuted
                            )

                            // Quick Difficulty Selector right before Play
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(top = 4.dp)
                            ) {
                                Text("Dificultad:", fontFamily = PcGameFonts.Nunito, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = Color.White)
                                GameDifficulty.entries.forEach { diff ->
                                    val active = state.selectedDifficulty == diff
                                    Surface(
                                        color = if (active) diff.accentColor.copy(alpha = 0.28f) else Color(0xFF16203A),
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(
                                            width = if (active) 1.8.dp else 1.dp,
                                            color = if (active) diff.accentColor else Color(0x33FFFFFF)
                                        ),
                                        modifier = Modifier.clickable { onSelectDifficulty(diff) }
                                    ) {
                                        Text(
                                            text = "${diff.emoji} ${diff.displayName}",
                                            fontFamily = PcGameFonts.Fredoka,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp,
                                            color = if (active) Color.White else OnDarkMuted,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Primary Hero CTAs: 1. Jugar, 2. Campañas
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            PcArcadeButton(
                                label = "JUGAR AHORA",
                                subtitle = "Entrar directo en ${scenario.name} (${state.selectedDifficulty.displayName})",
                                emoji = "▶",
                                isPrimaryHero = true,
                                selected = navState.focusedMainMenuEntry == MainMenuEntry.PLAY,
                                onClick = {
                                    onFocusEntry(MainMenuEntry.PLAY)
                                    onSelectEntry(MainMenuEntry.PLAY)
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                            PcArcadeButton(
                                label = MainMenuEntry.CAMPAIGNS.label,
                                subtitle = "3 campañas independientes · 12 etapas · 3 Jefes Finales",
                                emoji = MainMenuEntry.CAMPAIGNS.emoji,
                                accent = MangoGold,
                                selected = navState.focusedMainMenuEntry == MainMenuEntry.CAMPAIGNS,
                                onClick = {
                                    onFocusEntry(MainMenuEntry.CAMPAIGNS)
                                    onSelectEntry(MainMenuEntry.CAMPAIGNS)
                                },
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }

                // RIGHT SHOWCASE COLUMN: Live animated runner vs chaser spotlight + 3 visual showcase cards
                Column(
                    modifier = Modifier.weight(0.54f).fillMaxHeight(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Animated Character & Chaser Duo Banner
                    Surface(
                        modifier = Modifier.fillMaxWidth().weight(0.54f),
                        color = Color(0xCC0F1A34),
                        shape = RoundedCornerShape(22.dp),
                        border = BorderStroke(1.4.dp, scenario.accentGlowColor.copy(alpha = 0.45f))
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            PcArtworkImage(
                                drawableRes = scenario.backdropDrawableRes,
                                contentDescription = scenario.name,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(Color(0xD80A1124), Color(0x700A1124), Color(0xD80A1124))
                                        )
                                    )
                            )
                            Row(
                                modifier = Modifier.fillMaxSize().padding(18.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                // Runner spotlight
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    PcArtworkImage(
                                        drawableRes = state.selectedRunner.imageRes,
                                        contentDescription = state.selectedRunner.displayName,
                                        modifier = Modifier
                                            .size(84.dp)
                                            .clip(CircleShape)
                                            .border(2.5.dp, state.selectedRunner.accentColor, CircleShape)
                                    )
                                    Column {
                                        Text("CORREDOR", fontFamily = PcGameFonts.Nunito, fontSize = 10.sp, color = state.selectedRunner.accentColor, fontWeight = FontWeight.ExtraBold)
                                        Text(state.selectedRunner.displayName, fontFamily = PcGameFonts.Fredoka, fontSize = 20.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                        Text(state.selectedRunner.perkLabel, fontFamily = PcGameFonts.Nunito, fontSize = 11.sp, color = OnDarkMuted)
                                    }
                                }

                                // Live animated 2x2 runner sprite running center stage
                                LiveSpriteMiniPreview(
                                    spriteRes = state.selectedRunner.rearSpriteSheetRes,
                                    animClockSec = animClockSec,
                                    isChaser = false,
                                    modifier = Modifier.size(96.dp)
                                )

                                // Chaser spotlight
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Column(horizontalAlignment = Alignment.End) {
                                        Text("PERSEGUIDOR", fontFamily = PcGameFonts.Nunito, fontSize = 10.sp, color = state.activeChaser.accentColor, fontWeight = FontWeight.ExtraBold)
                                        Text(state.activeChaser.shortName, fontFamily = PcGameFonts.Fredoka, fontSize = 20.sp, color = Color.White, fontWeight = FontWeight.Bold)
                                        Text(state.activeChaser.badgeText, fontFamily = PcGameFonts.Nunito, fontSize = 11.sp, color = OnDarkMuted)
                                    }
                                    PcArtworkImage(
                                        drawableRes = state.activeChaser.portraitRes,
                                        contentDescription = state.activeChaser.displayName,
                                        modifier = Modifier
                                            .size(84.dp)
                                            .clip(CircleShape)
                                            .border(2.5.dp, state.activeChaser.accentColor, CircleShape)
                                    )
                                }
                            }
                        }
                    }

                    // 3 Feature Cards: 3. Personajes, 4. Perseguidores, 5. Escenarios
                    Row(
                        modifier = Modifier.fillMaxWidth().weight(0.46f),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MainMenuFeatureCard(
                            entry = MainMenuEntry.RUNNERS,
                            accent = state.selectedRunner.accentColor,
                            badge = state.selectedRunner.displayName,
                            selected = navState.focusedMainMenuEntry == MainMenuEntry.RUNNERS,
                            onClick = {
                                onFocusEntry(MainMenuEntry.RUNNERS)
                                onSelectEntry(MainMenuEntry.RUNNERS)
                            },
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                        MainMenuFeatureCard(
                            entry = MainMenuEntry.CHASERS,
                            accent = state.activeChaser.accentColor,
                            badge = state.activeChaser.shortName,
                            selected = navState.focusedMainMenuEntry == MainMenuEntry.CHASERS,
                            onClick = {
                                onFocusEntry(MainMenuEntry.CHASERS)
                                onSelectEntry(MainMenuEntry.CHASERS)
                            },
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                        MainMenuFeatureCard(
                            entry = MainMenuEntry.SCENARIOS,
                            accent = scenario.accentGlowColor,
                            badge = "${scenario.badgeEmoji} ${scenario.name}",
                            selected = navState.focusedMainMenuEntry == MainMenuEntry.SCENARIOS,
                            onClick = {
                                onFocusEntry(MainMenuEntry.SCENARIOS)
                                onSelectEntry(MainMenuEntry.SCENARIOS)
                            },
                            modifier = Modifier.weight(1f).fillMaxHeight()
                        )
                    }
                }
            }

            // BOTTOM UTILITY DOCK: 6. Tienda, 7. Inventario, 8. Misiones y Logros, 9. Estadísticas, 10. Configuración, 11. Salir
            Surface(
                color = Color(0xE00A1124),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.2.dp, Color(0x388AB4F8)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val dockItems = listOf(
                        MainMenuEntry.SHOP to MangoGold,
                        MainMenuEntry.INVENTORY to Color(0xFF38BDF8),
                        MainMenuEntry.MISSIONS to EnergyHigh,
                        MainMenuEntry.STATISTICS to Color(0xFFB388FF),
                        MainMenuEntry.SETTINGS to Color(0xFF94A3B8),
                        MainMenuEntry.EXIT to SunsetCoral
                    )
                    dockItems.forEach { (entry, color) ->
                        val claimable = if (entry == MainMenuEntry.MISSIONS && state.totalClaimableRewardsCount > 0) {
                            " (${state.totalClaimableRewardsCount}¡)"
                        } else {
                            ""
                        }
                        PcArcadeButton(
                            label = "${entry.label}$claimable",
                            emoji = entry.emoji,
                            accent = color,
                            selected = navState.focusedMainMenuEntry == entry,
                            onClick = {
                                onFocusEntry(entry)
                                onSelectEntry(entry)
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CarreraWiFiLogoHeader(pulse: Float) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        // Animated WiFi 5G emblem
        Canvas(modifier = Modifier.size(54.dp)) {
            val cx = size.width * 0.5f
            val cy = size.height * 0.78f
            drawCircle(
                brush = Brush.radialGradient(listOf(WifiCyan.copy(alpha = 0.45f), Color.Transparent), Offset(cx, size.height * 0.5f), size.width * 0.58f),
                radius = size.width * 0.58f,
                center = Offset(cx, size.height * 0.5f)
            )
            for (i in 1..3) {
                val r = 11f * i + pulse * 2.5f
                drawArc(
                    color = if (i == 3) MangoGold else WifiCyan,
                    startAngle = 225f,
                    sweepAngle = 90f,
                    useCenter = false,
                    topLeft = Offset(cx - r, cy - r),
                    size = Size(r * 2f, r * 2f),
                    style = Stroke(width = 4.2f, cap = StrokeCap.Round)
                )
            }
            drawCircle(color = EnergyHigh, radius = 5.5f, center = Offset(cx, cy))
        }
        Column {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "CARRERA WIFI",
                    fontFamily = PcGameFonts.Fredoka,
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 34.sp,
                    color = Color.White
                )
                Surface(
                    color = MangoGold,
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "EDICIÓN PC",
                        fontFamily = PcGameFonts.Fredoka,
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 12.sp,
                        color = Color(0xFF1F1400),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            Text(
                text = "Usa ← → ↑ ↓ / Mouse / Mando para navegar · Enter confirma · F11 Pantalla Completa",
                fontFamily = PcGameFonts.Nunito,
                fontSize = 12.sp,
                color = OnDarkMuted
            )
        }
    }
}

@Composable
private fun MainMenuFeatureCard(
    entry: MainMenuEntry,
    accent: Color,
    badge: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        color = if (selected) accent.copy(alpha = 0.24f) else Color(0xD8111B34),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(if (selected) 2.4.dp else 1.2.dp, if (selected) accent else accent.copy(alpha = 0.42f))
    ) {
        Column(
            modifier = Modifier.fillMaxSize().padding(14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(entry.emoji, fontSize = 24.sp)
                Surface(color = accent.copy(alpha = 0.22f), shape = RoundedCornerShape(8.dp)) {
                    Text(
                        text = badge,
                        fontFamily = PcGameFonts.Nunito,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        maxLines = 1
                    )
                }
            }
            Column {
                Text(entry.label, fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = Color.White)
                Text(entry.subtitle, fontFamily = PcGameFonts.Nunito, fontSize = 11.sp, color = OnDarkMuted, maxLines = 2)
            }
        }
    }
}

/**
 * Animated 2x2 real character spritesheet preview used on Main Menu, Runner Selection,
 * Chaser Selection, and Shop/Inventory screens.
 */
@Composable
fun LiveSpriteMiniPreview(
    spriteRes: Int,
    animClockSec: Float,
    isChaser: Boolean,
    modifier: Modifier = Modifier
) {
    val sheet = remember(spriteRes) { SpriteSheet3DCache.getOrLoad(spriteRes) }
    Canvas(modifier = modifier) {
        if (sheet == null) return@Canvas
        val cell = if (isChaser) {
            Perspective3DPc.selectChaserSpriteFrame(
                runAnimPhase = animClockSec * 6f,
                isFrustrated = false,
                isSurging = ((animClockSec.toInt() % 5) == 4)
            )
        } else {
            Perspective3DPc.selectRunnerSpriteFrame(
                runAnimPhase = animClockSec * 7f,
                isJumping = ((animClockSec.toInt() % 6) == 5),
                isSliding = false,
                isCelebrating = false
            )
        }
        val cellW = sheet.width / 2
        val cellH = sheet.height / 2
        val side = minOf(size.width, size.height)
        val bob = sin((animClockSec * 7f).toDouble()).toFloat() * 4f
        drawImage(
            image = sheet,
            srcOffset = IntOffset(cell.col * cellW, cell.row * cellH),
            srcSize = IntSize(cellW, cellH),
            dstOffset = IntOffset(((size.width - side) * 0.5f).roundToInt(), ((size.height - side) * 0.5f - bob).roundToInt()),
            dstSize = IntSize(side.roundToInt().coerceAtLeast(1), side.roundToInt().coerceAtLeast(1))
        )
    }
}
