package com.example.pc.input

import com.example.game.GamePhase
import com.example.game.PcGameController
import java.awt.event.KeyEvent

/**
 * Logical desktop input actions for Carrera WiFi - Edicion PC.
 * Uses standard Java AWT KeyEvent VK_* key codes so keyboard bindings
 * work cleanly across Compose Desktop key events and headless unit tests.
 */
enum class PcGameAction(
    val id: String,
    val displayLabel: String,
    val shortHintLabel: String,
    val defaultKeyCode: Int,
    val remappable: Boolean = true
) {
    MOVE_LEFT(
        id = "move_left",
        displayLabel = "Mover a la izquierda",
        shortHintLabel = "Izquierda",
        defaultKeyCode = KeyEvent.VK_LEFT
    ),
    MOVE_RIGHT(
        id = "move_right",
        displayLabel = "Mover a la derecha",
        shortHintLabel = "Derecha",
        defaultKeyCode = KeyEvent.VK_RIGHT
    ),
    JUMP(
        id = "jump",
        displayLabel = "Saltar",
        shortHintLabel = "Saltar",
        defaultKeyCode = KeyEvent.VK_SPACE
    ),
    SLIDE(
        id = "slide",
        displayLabel = "Deslizarse",
        shortHintLabel = "Deslizar",
        defaultKeyCode = KeyEvent.VK_DOWN
    ),
    ACTIVATE_ABILITY_OR_VEHICLE(
        id = "activate_ability_or_vehicle",
        displayLabel = "Activar habilidad o vehículo",
        shortHintLabel = "Habilidad / Vehículo",
        defaultKeyCode = KeyEvent.VK_E
    ),
    ACTIVATE_ABILITY_DIRECT(
        id = "activate_ability_direct",
        displayLabel = "Habilidad especial directa",
        shortHintLabel = "Habilidad",
        defaultKeyCode = KeyEvent.VK_Q
    ),
    PAUSE(
        id = "pause",
        displayLabel = "Pausar / Reanudar",
        shortHintLabel = "Pausa",
        defaultKeyCode = KeyEvent.VK_ESCAPE
    ),
    CONFIRM(
        id = "confirm",
        displayLabel = "Confirmar / Continuar",
        shortHintLabel = "Confirmar",
        defaultKeyCode = KeyEvent.VK_ENTER
    ),
    TOGGLE_FULLSCREEN(
        id = "toggle_fullscreen",
        displayLabel = "Alternar pantalla completa",
        shortHintLabel = "Pantalla completa",
        defaultKeyCode = KeyEvent.VK_F11
    );

    companion object {
        fun fromId(id: String?): PcGameAction? =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) }
    }
}

data class KeyRemapResult(
    val updatedBindings: Map<PcGameAction, Int>,
    val swappedWithAction: PcGameAction? = null,
    val rejectedReason: String? = null
) {
    val isSuccess: Boolean get() = rejectedReason == null
}

/**
 * Keyboard binding manager with default scheme, safe remapping (automatic conflict swap),
 * default restoration, and localized Spanish key labels for visual HUD hints.
 */
object PcControlBindings {
    private val disallowedKeyCodes = setOf(
        KeyEvent.VK_UNDEFINED,
        KeyEvent.VK_WINDOWS,
        KeyEvent.VK_PRINTSCREEN,
        KeyEvent.VK_CAPS_LOCK,
        KeyEvent.VK_NUM_LOCK,
        KeyEvent.VK_SCROLL_LOCK
    )

    fun defaultBindings(): Map<PcGameAction, Int> =
        PcGameAction.entries.associateWith { it.defaultKeyCode }

    fun sanitizeBindings(raw: Map<PcGameAction, Int>): Map<PcGameAction, Int> {
        val result = defaultBindings().toMutableMap()
        val usedKeys = mutableSetOf<Int>()
        for (action in PcGameAction.entries) {
            val candidate = raw[action] ?: action.defaultKeyCode
            if (candidate !in disallowedKeyCodes && usedKeys.add(candidate)) {
                result[action] = candidate
            } else {
                // Keep default or first unused fallback
                val fallback = action.defaultKeyCode
                if (usedKeys.add(fallback)) {
                    result[action] = fallback
                }
            }
        }
        return result.toMap()
    }

    /**
     * Rebinds [action] to [newKeyCode]. If another action already uses [newKeyCode],
     * swaps the two bindings cleanly so no action ever becomes unbound.
     */
    fun remap(
        currentBindings: Map<PcGameAction, Int>,
        action: PcGameAction,
        newKeyCode: Int
    ): KeyRemapResult {
        if (!action.remappable) {
            return KeyRemapResult(currentBindings, rejectedReason = "Esta acción no puede reasignarse.")
        }
        if (newKeyCode <= 0 || newKeyCode in disallowedKeyCodes) {
            return KeyRemapResult(currentBindings, rejectedReason = "Tecla no compatible para controles de juego.")
        }
        val mutable = defaultBindings().toMutableMap().apply { putAll(currentBindings) }
        val previousKeyForAction = mutable[action] ?: action.defaultKeyCode
        val conflictingAction = mutable.entries.firstOrNull { (act, code) ->
            act != action && code == newKeyCode
        }?.key

        mutable[action] = newKeyCode
        if (conflictingAction != null) {
            mutable[conflictingAction] = previousKeyForAction
        }
        return KeyRemapResult(
            updatedBindings = mutable.toMap(),
            swappedWithAction = conflictingAction
        )
    }

    fun resolveAction(bindings: Map<PcGameAction, Int>, keyCode: Int): PcGameAction? {
        return bindings.entries.firstOrNull { it.value == keyCode }?.key
    }

    fun formatKeyLabel(keyCode: Int): String = when (keyCode) {
        KeyEvent.VK_LEFT -> "←"
        KeyEvent.VK_RIGHT -> "→"
        KeyEvent.VK_UP -> "↑"
        KeyEvent.VK_DOWN -> "↓"
        KeyEvent.VK_SPACE -> "Espacio"
        KeyEvent.VK_ESCAPE -> "ESC"
        KeyEvent.VK_ENTER -> "Enter"
        KeyEvent.VK_SHIFT -> "Shift"
        KeyEvent.VK_CONTROL -> "Ctrl"
        KeyEvent.VK_ALT -> "Alt"
        KeyEvent.VK_TAB -> "Tab"
        KeyEvent.VK_BACK_SPACE -> "Borrar"
        KeyEvent.VK_F11 -> "F11"
        else -> KeyEvent.getKeyText(keyCode).uppercase()
    }
}

/**
 * Dispatches logical PC actions (from keyboard or joystick) cleanly into PcGameController
 * without altering core gameplay rules or physics.
 */
object PcInputDispatcher {
    /**
     * Dispatches [action] to [controller]. Returns true if handled.
     */
    fun dispatch(
        action: PcGameAction,
        controller: PcGameController,
        onToggleFullscreen: (() -> Unit)? = null
    ): Boolean {
        val state = controller.uiState.value
        return when (action) {
            PcGameAction.TOGGLE_FULLSCREEN -> {
                onToggleFullscreen?.invoke()
                onToggleFullscreen != null
            }
            PcGameAction.MOVE_LEFT -> {
                if (state.phase == GamePhase.RUNNING) {
                    controller.moveLeft()
                    true
                } else {
                    false
                }
            }
            PcGameAction.MOVE_RIGHT -> {
                if (state.phase == GamePhase.RUNNING) {
                    controller.moveRight()
                    true
                } else {
                    false
                }
            }
            PcGameAction.JUMP -> {
                if (state.phase == GamePhase.RUNNING) {
                    controller.triggerJump()
                    true
                } else {
                    false
                }
            }
            PcGameAction.SLIDE -> {
                if (state.phase == GamePhase.RUNNING) {
                    controller.triggerSlide()
                    true
                } else {
                    false
                }
            }
            PcGameAction.ACTIVATE_ABILITY_OR_VEHICLE -> {
                if (state.phase != GamePhase.RUNNING) return false
                // Smart desktop trigger for E:
                // 1) If riding a vehicle and can dismount -> dismount cleanly,
                // 2) Else if vehicle is ready -> mount vehicle,
                // 3) Else if character ability is ready -> trigger character ability.
                when {
                    state.isSelectedVehicleActive && state.activeVehicleState.canManualDismount -> {
                        controller.activateOrDismountVehicle()
                        true
                    }
                    state.isSelectedVehicleReady -> {
                        controller.activateOrDismountVehicle()
                        true
                    }
                    state.isSelectedAbilityReady -> {
                        controller.activateCharacterAbility()
                        true
                    }
                    else -> false
                }
            }
            PcGameAction.ACTIVATE_ABILITY_DIRECT -> {
                if (state.phase == GamePhase.RUNNING && state.isSelectedAbilityReady) {
                    controller.activateCharacterAbility()
                    true
                } else {
                    false
                }
            }
            PcGameAction.PAUSE -> {
                when (state.phase) {
                    GamePhase.RUNNING -> {
                        controller.pauseGame()
                        true
                    }
                    GamePhase.PAUSED -> {
                        controller.resumeGame()
                        true
                    }
                    else -> false
                }
            }
            PcGameAction.CONFIRM -> {
                when (state.phase) {
                    GamePhase.LOBBY, GamePhase.GAME_OVER -> {
                        controller.startGame()
                        true
                    }
                    GamePhase.STAGE_VICTORY -> {
                        controller.startNextCampaignStage()
                        true
                    }
                    GamePhase.PAUSED -> {
                        controller.resumeGame()
                        true
                    }
                    GamePhase.PAUSED_FOR_QUESTION -> {
                        val challenge = state.activeQuickChallenge
                        if (challenge != null && challenge.isLocked) {
                            controller.continueAfterQuestionFeedback()
                            true
                        } else {
                            false
                        }
                    }
                    GamePhase.GROUNDED_CHORE -> {
                        if (state.choreCompleted) controller.resumeAfterChore() else controller.tapHouseChore()
                        true
                    }
                    GamePhase.HOME_RECHARGE -> {
                        controller.tapHomeBoost()
                        true
                    }
                    else -> false
                }
            }
        }
    }

    /**
     * Quick number-key helper (1 / 2 / 3) to answer paused Question Challenges with keyboard.
     */
    fun dispatchQuestionOptionKey(keyCode: Int, controller: PcGameController): Boolean {
        val state = controller.uiState.value
        if (state.phase != GamePhase.PAUSED_FOR_QUESTION) return false
        val challenge = state.activeQuickChallenge ?: return false
        if (challenge.isLocked) return false
        val optionIndex = when (keyCode) {
            KeyEvent.VK_1, KeyEvent.VK_NUMPAD1 -> 0
            KeyEvent.VK_2, KeyEvent.VK_NUMPAD2 -> 1
            KeyEvent.VK_3, KeyEvent.VK_NUMPAD3 -> 2
            KeyEvent.VK_4, KeyEvent.VK_NUMPAD4 -> 3
            else -> return false
        }
        if (optionIndex in challenge.options.indices) {
            controller.answerQuickChallenge(optionIndex)
            return true
        }
        return false
    }
}
