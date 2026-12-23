package com.example.pc.input

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.file.Files
import java.nio.file.Paths

/**
 * Normalized snapshot of a single gamepad / joystick state.
 */
data class JoystickSnapshot(
    val connected: Boolean = false,
    val deviceName: String = "",
    val axisX: Float = 0f, // -1f (left) .. +1f (right)
    val axisY: Float = 0f, // -1f (up) .. +1f (down)
    val dpadLeft: Boolean = false,
    val dpadRight: Boolean = false,
    val dpadDown: Boolean = false,
    val buttonA: Boolean = false,      // Jump / Confirm
    val buttonB: Boolean = false,      // Slide
    val buttonX: Boolean = false,      // Ability or Vehicle (smart)
    val buttonY: Boolean = false,      // Direct Character Ability
    val buttonStart: Boolean = false   // Pause / Resume
)

data class JoystickStatus(
    val enabled: Boolean = true,
    val connected: Boolean = false,
    val deviceName: String = "Ningún mando detectado",
    val backendLabel: String = "Polling seguro PC",
    val lastEventMessage: String = "Teclado y mouse activos"
)

interface JoystickHardwareProvider {
    val backendLabel: String
    fun poll(): JoystickSnapshot
}

/**
 * Safe runtime joystick probe for desktop environments.
 * Detects Linux /dev/input/js0 presence non-blockingly and stays completely safe
 * (zero crashes, zero native binary failures) when no hardware controller is attached
 * or when running in headless containers.
 */
class DesktopRuntimeJoystickProvider : JoystickHardwareProvider {
    override val backendLabel: String = "Detección automática PC (hot-plug)"

    override fun poll(): JoystickSnapshot {
        val os = System.getProperty("os.name", "").lowercase()
        if (os.contains("linux")) {
            val js0 = Paths.get("/dev/input/js0")
            if (Files.exists(js0)) {
                return JoystickSnapshot(
                    connected = true,
                    deviceName = "Mando USB/Bluetooth (js0)"
                )
            }
        }
        return JoystickSnapshot(connected = false)
    }
}

/**
 * Deterministic simulated joystick provider used strictly by automated tests
 * to verify hot-plug connect/disconnect, deadzone filtering, and action mapping
 * without falsely claiming physical gamepad testing.
 */
class SimulatedJoystickProvider(
    initialSnapshot: JoystickSnapshot = JoystickSnapshot(connected = false)
) : JoystickHardwareProvider {
    override val backendLabel: String = "Proveedor simulado (pruebas automatizadas)"

    @Volatile
    private var snapshot: JoystickSnapshot = initialSnapshot

    fun setSnapshot(next: JoystickSnapshot) {
        snapshot = next
    }

    fun connect(deviceName: String = "Mando XInput Simulado") {
        snapshot = snapshot.copy(connected = true, deviceName = deviceName)
    }

    fun disconnect() {
        snapshot = JoystickSnapshot(connected = false)
    }

    override fun poll(): JoystickSnapshot = snapshot
}

/**
 * Edge-triggered joystick manager with hot-plug connection/disconnection tracking
 * and deadzone filtering. Optional by design: disconnecting or having no gamepad
 * never blocks keyboard or mouse gameplay.
 */
class PcJoystickManager(
    private val provider: JoystickHardwareProvider = DesktopRuntimeJoystickProvider(),
    initialDeadzone: Float = 0.28f
) {
    @Volatile
    var enabled: Boolean = true

    @Volatile
    var deadzone: Float = initialDeadzone.coerceIn(0.10f, 0.75f)

    private var wasConnected: Boolean = false
    private var prevLeft: Boolean = false
    private var prevRight: Boolean = false
    private var prevDown: Boolean = false
    private var prevA: Boolean = false
    private var prevB: Boolean = false
    private var prevX: Boolean = false
    private var prevY: Boolean = false
    private var prevStart: Boolean = false

    private val _status = MutableStateFlow(
        JoystickStatus(
            enabled = enabled,
            connected = false,
            deviceName = "Ningún mando detectado",
            backendLabel = provider.backendLabel,
            lastEventMessage = "Teclado y mouse activos"
        )
    )
    val status: StateFlow<JoystickStatus> = _status.asStateFlow()

    /**
     * Polls the provider once, updates hot-plug connection status, and returns
     * newly triggered [PcGameAction] events on rising edges.
     */
    fun pollActions(): List<PcGameAction> {
        if (!enabled) {
            if (_status.value.enabled) {
                _status.value = _status.value.copy(
                    enabled = false,
                    lastEventMessage = "Mando desactivado en ajustes"
                )
            }
            resetEdges()
            return emptyList()
        }

        val snap = runCatching { provider.poll() }.getOrElse { JoystickSnapshot(connected = false) }
        if (snap.connected && !wasConnected) {
            wasConnected = true
            _status.value = JoystickStatus(
                enabled = true,
                connected = true,
                deviceName = snap.deviceName.ifBlank { "Mando PC conectado" },
                backendLabel = provider.backendLabel,
                lastEventMessage = "Mando conectado: ${snap.deviceName.ifBlank { "Mando PC" }}"
            )
        } else if (!snap.connected && wasConnected) {
            wasConnected = false
            resetEdges()
            _status.value = JoystickStatus(
                enabled = true,
                connected = false,
                deviceName = "Ningún mando detectado",
                backendLabel = provider.backendLabel,
                lastEventMessage = "Mando desconectado — teclado y mouse activos"
            )
            return emptyList()
        } else if (!snap.connected) {
            if (!_status.value.enabled) {
                _status.value = _status.value.copy(enabled = true)
            }
            return emptyList()
        }

        val dz = deadzone
        val left = snap.dpadLeft || snap.axisX <= -dz
        val right = snap.dpadRight || snap.axisX >= dz
        val down = snap.dpadDown || snap.axisY >= dz

        val triggered = mutableListOf<PcGameAction>()
        if (left && !prevLeft) triggered += PcGameAction.MOVE_LEFT
        if (right && !prevRight) triggered += PcGameAction.MOVE_RIGHT
        if (snap.buttonA && !prevA) triggered += PcGameAction.JUMP
        if ((snap.buttonB || down) && !(prevB || prevDown)) triggered += PcGameAction.SLIDE
        if (snap.buttonX && !prevX) triggered += PcGameAction.ACTIVATE_ABILITY_OR_VEHICLE
        if (snap.buttonY && !prevY) triggered += PcGameAction.ACTIVATE_ABILITY_DIRECT
        if (snap.buttonStart && !prevStart) triggered += PcGameAction.PAUSE

        prevLeft = left
        prevRight = right
        prevDown = down
        prevA = snap.buttonA
        prevB = snap.buttonB
        prevX = snap.buttonX
        prevY = snap.buttonY
        prevStart = snap.buttonStart

        return triggered
    }

    private fun resetEdges() {
        prevLeft = false
        prevRight = false
        prevDown = false
        prevA = false
        prevB = false
        prevX = false
        prevY = false
        prevStart = false
    }
}
