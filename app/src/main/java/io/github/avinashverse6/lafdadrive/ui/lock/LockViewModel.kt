/*
 * LafdaDrive - personal offline organiser for online drama/disputes.
 * Copyright (C) 2026 Avinash
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package io.github.avinashverse6.lafdadrive.ui.lock

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import io.github.avinashverse6.lafdadrive.security.PinManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

data class LockUiState(
    val pinSet: Boolean = false,
    val settingUp: Boolean = false,
    /** First PIN while setting up; the PIN being typed while unlocking. */
    val pin: String = "",
    /** Confirmation PIN while setting up (stage 2). */
    val confirmPin: String = "",
    val confirming: Boolean = false,
    val error: String? = null,
    val busy: Boolean = false,
    val unlocked: Boolean = false
)

/**
 * PIN lock logic. PBKDF2 verification runs on Dispatchers.Default
 * because 200,000 iterations take tens of milliseconds.
 */
@HiltViewModel
class LockViewModel @Inject constructor(
    private val pinManager: PinManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(LockUiState(pinSet = pinManager.isPinSet()))
    val uiState: StateFlow<LockUiState> = _uiState.asStateFlow()

    /** Enters (or re-enters) PIN setup mode, e.g. from "Set PIN" in the menu. */
    fun startSetup() {
        _uiState.value = LockUiState(pinSet = pinManager.isPinSet(), settingUp = true)
    }

    fun onDigit(digit: Char) {
        val state = _uiState.value
        if (state.busy || state.unlocked) return
        if (state.confirming) {
            if (state.confirmPin.length < 8) {
                _uiState.value = state.copy(confirmPin = state.confirmPin + digit, error = null)
            }
        } else if (state.pin.length < 8) {
            _uiState.value = state.copy(pin = state.pin + digit, error = null)
        }
    }

    fun onBackspace() {
        val state = _uiState.value
        if (state.confirming) {
            _uiState.value = state.copy(confirmPin = state.confirmPin.dropLast(1))
        } else {
            _uiState.value = state.copy(pin = state.pin.dropLast(1))
        }
    }

    /** Unlock-mode submit: verifies the typed PIN. */
    fun onUnlockClick() {
        val state = _uiState.value
        if (state.pin.length < 4) {
            _uiState.value = state.copy(error = "PIN must be at least 4 digits")
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(busy = true, error = null)
            val ok = withContext(Dispatchers.Default) { pinManager.verifyPin(state.pin) }
            _uiState.value = if (ok) {
                _uiState.value.copy(busy = false, unlocked = true)
            } else {
                _uiState.value.copy(busy = false, pin = "", error = "Wrong PIN")
            }
        }
    }

    /** Setup-mode submit: stage 1 -> stage 2, stage 2 -> save. */
    fun onSetupClick() {
        val state = _uiState.value
        if (!state.confirming) {
            if (state.pin.length < 4) {
                _uiState.value = state.copy(error = "PIN must be 4-8 digits")
                return
            }
            _uiState.value = state.copy(confirming = true, error = null)
            return
        }
        if (state.confirmPin != state.pin) {
            _uiState.value = state.copy(
                pin = "",
                confirmPin = "",
                confirming = false,
                error = "PINs do not match, try again"
            )
            return
        }
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(busy = true, error = null)
            withContext(Dispatchers.Default) { pinManager.setPin(state.pin) }
            _uiState.value = _uiState.value.copy(busy = false, unlocked = true)
        }
    }

    /** Called after a successful BiometricPrompt authentication. */
    fun onBiometricSuccess() {
        _uiState.value = _uiState.value.copy(unlocked = true)
    }
}
