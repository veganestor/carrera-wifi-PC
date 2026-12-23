package com.example.pc.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.GameUiState
import com.example.pc.engine.PcDesktopSettings
import com.example.pc.engine.PcFpsLimit
import com.example.pc.engine.PcGraphicsQuality
import com.example.pc.engine.PcResolutionPreset
import com.example.pc.engine.PcWindowMode
import com.example.pc.input.JoystickStatus
import com.example.pc.input.PcControlBindings
import com.example.pc.input.PcGameAction
import com.example.ui.theme.EnergyHigh
import com.example.ui.theme.MangoGold
import com.example.ui.theme.OnDarkMuted
import com.example.ui.theme.SunsetCoral
import com.example.ui.theme.WifiCyan

/**
 * Complete PC Settings screen covering Video (resolution, fullscreen, FPS 30/60/120, quality),
 * Audio (master volume, music, SFX, voices), Keyboard remapping, Joystick & deadzone,
 * and confirmed Restore Defaults — all persisted to disk across restarts.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PcSettingsScreen(
    state: GameUiState,
    settings: PcDesktopSettings,
    joystickStatus: JoystickStatus,
    remappingAction: PcGameAction?,
    remapNotice: String?,
    showResetConfirmation: Boolean,
    onSelectResolution: (PcResolutionPreset) -> Unit,
    onToggleFullscreen: () -> Unit,
    onSelectFpsLimit: (PcFpsLimit) -> Unit,
    onSelectQuality: (PcGraphicsQuality) -> Unit,
    onToggleFpsCounter: () -> Unit,
    onToggleControlHints: () -> Unit,
    onChangeMasterVolume: (Float) -> Unit,
    onToggleMusic: () -> Unit,
    onToggleSound: () -> Unit,
    onToggleVoices: () -> Unit,
    onToggleJoystick: () -> Unit,
    onChangeDeadzone: (Float) -> Unit,
    onStartRemap: (PcGameAction) -> Unit,
    onRequestResetDefaults: () -> Unit,
    onConfirmResetDefaults: () -> Unit,
    onCancelResetDefaults: () -> Unit,
    onBack: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(Color(0xE8080E20), Color(0xF2101A32))))
            .padding(24.dp)
    ) {
        Column(modifier = Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            PcScreenHeader(
                title = "CONFIGURACIÓN DE CARRERA WIFI PC",
                subtitle = "Todos los ajustes se guardan automáticamente y se conservan al reiniciar",
                coins = state.coins,
                accent = WifiCyan,
                onBack = onBack
            ) {
                PcArcadeButton("Restaurar Predeterminados", emoji = "↩️", accent = SunsetCoral, onClick = onRequestResetDefaults)
            }

            Row(modifier = Modifier.fillMaxWidth().weight(1f), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                // LEFT COLUMN: Video & Audio
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SettingsCard("🖥️ Video y Rendimiento 16:9", WifiCyan) {
                        Text("Resolución de ventana", fontFamily = PcGameFonts.Nunito, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = OnDarkMuted)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            PcResolutionPreset.entries.forEach { preset ->
                                PcArcadeButton(
                                    label = preset.displayLabel,
                                    accent = WifiCyan,
                                    selected = settings.resolution == preset,
                                    onClick = { onSelectResolution(preset) }
                                )
                            }
                            PcArcadeButton(
                                label = if (settings.windowMode == PcWindowMode.FULLSCREEN) "✓ Pantalla Completa" else "Modo Ventana (F11)",
                                accent = MangoGold,
                                selected = settings.windowMode == PcWindowMode.FULLSCREEN,
                                onClick = onToggleFullscreen
                            )
                        }

                        Text("Límite de FPS (independiente de la velocidad del juego)", fontFamily = PcGameFonts.Nunito, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = OnDarkMuted)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PcFpsLimit.entries.forEach { fps ->
                                PcArcadeButton(
                                    label = "${fps.fps} FPS",
                                    accent = EnergyHigh,
                                    selected = settings.fpsLimit == fps,
                                    onClick = { onSelectFpsLimit(fps) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Text("Calidad gráfica (partículas, luces, reflejos)", fontFamily = PcGameFonts.Nunito, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = OnDarkMuted)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PcGraphicsQuality.entries.forEach { q ->
                                PcArcadeButton(
                                    label = q.displayLabel,
                                    accent = Color(0xFFB388FF),
                                    selected = settings.graphicsQuality == q,
                                    onClick = { onSelectQuality(q) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PcArcadeButton(
                                label = if (settings.showControlHints) "Ayudas teclado: SÍ" else "Ayudas teclado: NO",
                                accent = WifiCyan,
                                selected = settings.showControlHints,
                                onClick = onToggleControlHints,
                                modifier = Modifier.weight(1f)
                            )
                            PcArcadeButton(
                                label = if (settings.showFpsCounter) "Contador FPS: SÍ" else "Contador FPS: NO",
                                accent = EnergyHigh,
                                selected = settings.showFpsCounter,
                                onClick = onToggleFpsCounter,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    SettingsCard("🔊 Audio, Música, Efectos y Voces", MangoGold) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Volumen general", fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = Color.White)
                            Text("${(settings.masterVolume * 100).toInt()}%", fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = MangoGold)
                        }
                        Slider(
                            value = settings.masterVolume,
                            onValueChange = onChangeMasterVolume,
                            valueRange = 0f..1f,
                            colors = SliderDefaults.colors(thumbColor = MangoGold, activeTrackColor = MangoGold)
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            PcArcadeButton(
                                label = if (state.musicEnabled) "🎵 Música: ON" else "🔇 Música: OFF",
                                accent = MangoGold,
                                selected = state.musicEnabled,
                                onClick = onToggleMusic,
                                modifier = Modifier.weight(1f)
                            )
                            PcArcadeButton(
                                label = if (state.soundEnabled) "🔊 Efectos: ON" else "🔇 Efectos: OFF",
                                accent = WifiCyan,
                                selected = state.soundEnabled,
                                onClick = onToggleSound,
                                modifier = Modifier.weight(1f)
                            )
                            PcArcadeButton(
                                label = if (state.voicesEnabled) "🗣️ Voces: ON" else "🔇 Voces: OFF",
                                accent = EnergyHigh,
                                selected = state.voicesEnabled,
                                onClick = onToggleVoices,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                // RIGHT COLUMN: Keyboard Remapping & Joystick
                Column(
                    modifier = Modifier.weight(1f).fillMaxHeight().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    SettingsCard("🎮 Mando / Joystick (Opcional)", EnergyHigh) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (joystickStatus.connected) "Conectado: ${joystickStatus.deviceName}" else "Sin mando conectado (teclado y mouse activos)",
                                    fontFamily = PcGameFonts.Fredoka,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    color = if (joystickStatus.connected) EnergyHigh else Color.White
                                )
                                Text(joystickStatus.lastEventMessage, fontFamily = PcGameFonts.Nunito, fontSize = 11.sp, color = OnDarkMuted)
                            }
                            PcArcadeButton(
                                label = if (settings.joystickEnabled) "Habilitado ✓" else "Desactivado",
                                accent = EnergyHigh,
                                selected = settings.joystickEnabled,
                                onClick = onToggleJoystick
                            )
                        }
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Zona muerta del stick", fontFamily = PcGameFonts.Nunito, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = OnDarkMuted)
                            Text("${(settings.joystickDeadzone * 100).toInt()}%", fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = WifiCyan)
                        }
                        Slider(
                            value = settings.joystickDeadzone,
                            onValueChange = onChangeDeadzone,
                            valueRange = 0.12f..0.65f,
                            colors = SliderDefaults.colors(thumbColor = WifiCyan, activeTrackColor = WifiCyan)
                        )
                    }

                    SettingsCard("⌨️ Controles de Teclado", WifiCyan) {
                        if (remappingAction != null) {
                            Text(
                                text = "⌨️ Pulsa cualquier tecla para asignar a «${remappingAction.displayLabel}»...",
                                fontFamily = PcGameFonts.Fredoka,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = MangoGold
                            )
                        } else if (!remapNotice.isNullOrBlank()) {
                            Text(remapNotice, fontFamily = PcGameFonts.Nunito, fontWeight = FontWeight.Bold, fontSize = 12.sp, color = EnergyHigh)
                        }
                        PcGameAction.entries.forEach { action ->
                            val code = settings.keyBindings[action] ?: action.defaultKeyCode
                            val listening = remappingAction == action
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(action.displayLabel, fontFamily = PcGameFonts.Nunito, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, color = Color.White)
                                PcArcadeButton(
                                    label = if (listening) "Pulsa tecla..." else PcControlBindings.formatKeyLabel(code),
                                    accent = if (listening) MangoGold else WifiCyan,
                                    selected = listening,
                                    onClick = { onStartRemap(action) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Confirm Restore Defaults Modal
        if (showResetConfirmation) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color(0xBE050814)),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    modifier = Modifier.widthIn(max = 440.dp).padding(20.dp),
                    color = Color(0xF5121B36),
                    shape = RoundedCornerShape(20.dp),
                    border = BorderStroke(2.dp, SunsetCoral)
                ) {
                    Column(modifier = Modifier.padding(22.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("RESTAURAR CONFIGURACIÓN", fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp, color = SunsetCoral)
                        Text(
                            text = "Se restablecerán resolución, FPS, calidad gráfica, volumen general, joystick y todas las teclas a sus valores predeterminados. Tu progreso de partidas y monedas NO se borrará.",
                            fontFamily = PcGameFonts.Nunito,
                            fontSize = 13.sp,
                            color = OnDarkMuted
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            PcArcadeButton("Cancelar", accent = Color(0xFF94A3B8), onClick = onCancelResetDefaults)
                            Spacer(Modifier.width(10.dp))
                            PcArcadeButton("✓ Restaurar Todo", accent = SunsetCoral, selected = true, onClick = onConfirmResetDefaults)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsCard(title: String, accent: Color, content: @Composable () -> Unit) {
    Surface(
        color = Color(0xDC0F1830),
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(1.3.dp, accent.copy(alpha = 0.42f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(title, fontFamily = PcGameFonts.Fredoka, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = accent)
            content()
        }
    }
}
