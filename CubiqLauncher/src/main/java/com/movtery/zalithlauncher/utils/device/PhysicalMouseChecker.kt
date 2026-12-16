/*
 * Zalith Launcher 2
 * Copyright (C) 2025 MovTery <movtery228@qq.com> and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.
 * See the GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/gpl-3.0.txt>.
 */

package com.movtery.zalithlauncher.utils.device

import android.app.Activity
import android.content.Context
import android.hardware.input.InputManager
import android.view.InputDevice
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.movtery.zalithlauncher.utils.logging.Logger

private const val TAG = "PhysicalMouseChecker"

object PhysicalMouseChecker {
    /**
     * 当前是否有实体鼠标连接
     */
    var physicalMouseConnected = false
        private set

    var physicalMouseState by mutableStateOf(false)
        private set

    var externalKeyboardConnected by mutableStateOf(false)
        private set

    var externalGamepadConnected by mutableStateOf(false)
        private set

    val hasAnyExternalInput: Boolean
        get() = physicalMouseState || externalKeyboardConnected || externalGamepadConnected

    private fun refreshAllDevices() {
        val ids = InputDevice.getDeviceIds()
        var hasMouse = false
        var hasKeyboard = false
        var hasGamepad = false
        for (id in ids) {
            val device = InputDevice.getDevice(id) ?: continue
            if (device.isVirtual) continue
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.Q && !device.isExternal) continue
            val src = device.sources
            if ((src and InputDevice.SOURCE_MOUSE) == InputDevice.SOURCE_MOUSE) {
                hasMouse = true
            }
            if ((src and InputDevice.SOURCE_KEYBOARD) == InputDevice.SOURCE_KEYBOARD &&
                device.keyboardType == InputDevice.KEYBOARD_TYPE_ALPHABETIC
            ) {
                hasKeyboard = true
            }
            if ((src and InputDevice.SOURCE_GAMEPAD) == InputDevice.SOURCE_GAMEPAD ||
                (src and InputDevice.SOURCE_JOYSTICK) == InputDevice.SOURCE_JOYSTICK
            ) {
                hasGamepad = true
            }
        }
        physicalMouseConnected = hasMouse
        physicalMouseState = hasMouse
        externalKeyboardConnected = hasKeyboard
        externalGamepadConnected = hasGamepad
    }

    fun initChecker(activity: Activity) {
        refreshAllDevices()
        Logger.info(
            TAG,
            "Init complete: mouse=$physicalMouseConnected, keyboard=$externalKeyboardConnected, gamepad=$externalGamepadConnected"
        )

        val listener = object : InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(deviceId: Int) {
                refreshAllDevices()
            }

            override fun onInputDeviceRemoved(deviceId: Int) {
                refreshAllDevices()
            }

            override fun onInputDeviceChanged(deviceId: Int) {
                refreshAllDevices()
            }
        }

        val inputManager = activity.getSystemService(Context.INPUT_SERVICE) as InputManager
        inputManager.registerInputDeviceListener(listener, null)
    }
}