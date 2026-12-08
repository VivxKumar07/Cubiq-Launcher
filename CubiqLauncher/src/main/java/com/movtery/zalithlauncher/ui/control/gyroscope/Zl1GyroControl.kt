package com.movtery.zalithlauncher.ui.control.gyroscope

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.OrientationEventListener
import android.view.Surface
import android.view.WindowManager
import com.movtery.zalithlauncher.setting.AllSettings
import net.kdt.pojavlaunch.GrabListener
import org.lwjgl.glfw.CallbackBridge
import java.util.Arrays
import kotlin.math.abs

class Zl1GyroControl(context: Context) : SensorEventListener, GrabListener {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val sensorManager = context.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private val sensor = sensorManager.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR)
        ?: sensorManager.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)
        ?: sensorManager.getDefaultSensor(Sensor.TYPE_GYROSCOPE)
    private var lastGyroTimestamp: Long = 0L
    private val correctionListener = OrientationCorrectionListener(context)
    private val angleBuffer = Array(
        if (AllSettings.gyroscopeSmoothing.getValue()) 2 else 1
    ) { FloatArray(3) }
    private val previousRotation = FloatArray(16)
    private val currentRotation = FloatArray(16)
    private val angleDifference = FloatArray(3)

    private var surfaceRotation = -10
    private var shouldHandleEvents = false
    private var warmup = 0
    private var xFactor = 1f
    private var yFactor = 1f
    private var baseXFactor = 1f
    private var baseYFactor = 1f
    private var swapXY = false
    private var xTotal = 0f
    private var yTotal = 0f
    private var xAverage = 0f
    private var yAverage = 0f
    private var historyIndex = -1
    private var storedX = 0f
    private var storedY = 0f
    var onDeltaListener: ((deltaX: Float, deltaY: Float) -> Unit)? = null
    private var forceAlwaysHandle: Boolean = false
    @Volatile
    private var uiAllowsGyro: Boolean = true

    fun setActiveFromUi(active: Boolean) {
        uiAllowsGyro = active
        if (active && !shouldHandleEvents) {
            warmup = ROTATION_VECTOR_WARMUP_PERIOD
        }
        shouldHandleEvents = forceAlwaysHandle || active
    }

    init {
        updateOrientation()
    }

    @JvmOverloads
    fun enable(alwaysHandle: Boolean = false) {
        val gyroSensor = sensor ?: return
        forceAlwaysHandle = alwaysHandle
        warmup = ROTATION_VECTOR_WARMUP_PERIOD
        val requestedUs = 1_000 * AllSettings.gyroscopeSampleRate.getValue().coerceIn(5, 50)
        val delay = if (requestedUs in 14_000..22_000) SensorManager.SENSOR_DELAY_GAME else requestedUs
        sensorManager.registerListener(
            this,
            gyroSensor,
            delay
        )
        correctionListener.enable()
        shouldHandleEvents = alwaysHandle || uiAllowsGyro || try { CallbackBridge.isGrabbing() } catch (_: Throwable) { false }
        try { CallbackBridge.addGrabListener(this) } catch (_: Throwable) {}
    }

    fun disable() {
        if (sensor == null) return
        sensorManager.unregisterListener(this)
        correctionListener.disable()
        storedX = 0f
        storedY = 0f
        lastGyroTimestamp = 0L
        resetDamper()
        CallbackBridge.removeGrabListener(this)
    }

    override fun onSensorChanged(event: SensorEvent) {
        val isGrabbingNow = try { CallbackBridge.isGrabbing() } catch (_: Throwable) { false }
        if (!shouldHandleEvents && !forceAlwaysHandle && !(uiAllowsGyro && isGrabbingNow)) return
        if (!uiAllowsGyro && !forceAlwaysHandle) return

        if (event.sensor.type == Sensor.TYPE_GYROSCOPE) {
            if (lastGyroTimestamp == 0L) {
                lastGyroTimestamp = event.timestamp
                return
            }
            val dt = (event.timestamp - lastGyroTimestamp) * 1.0e-9f
            lastGyroTimestamp = event.timestamp
            if (dt > 0.1f) return
            angleDifference[0] = event.values[0] * dt
            angleDifference[1] = event.values[1] * dt
            angleDifference[2] = event.values[2] * dt
        } else {
            System.arraycopy(currentRotation, 0, previousRotation, 0, currentRotation.size)
            SensorManager.getRotationMatrixFromVector(currentRotation, event.values)

            if (warmup > 0) {
                warmup--
                return
            }

            SensorManager.getAngleChange(angleDifference, currentRotation, previousRotation)
        }
        damperValue(angleDifference)
        applyInversion()
        val sensitivity = AllSettings.gyroscopeSensitivity.getValue()
        storedX += xAverage * 10 * sensitivity
        storedY += yAverage * 10 * sensitivity

        val absX = abs(storedX)
        val absY = abs(storedY)
        var updatePosition = false
        var deltaX = 0f
        var deltaY = 0f
        if (absX + absY > MULTI_AXIS_LOW_PASS_THRESHOLD) {
            deltaX = -(if (swapXY) storedY else storedX) * xFactor
            deltaY = (if (swapXY) storedX else storedY) * yFactor
            storedX = 0f
            storedY = 0f
            updatePosition = true
        } else {
            val emitX = if (swapXY) absY else absX
            val emitY = if (swapXY) absX else absY
            if (emitX > SINGLE_AXIS_LOW_PASS_THRESHOLD) {
                deltaX = -(if (swapXY) storedY else storedX) * xFactor
                if (swapXY) storedY = 0f else storedX = 0f
                updatePosition = true
            }
            if (emitY > SINGLE_AXIS_LOW_PASS_THRESHOLD) {
                deltaY = (if (swapXY) storedX else storedY) * yFactor
                if (swapXY) storedX = 0f else storedY = 0f
                updatePosition = true
            }
        }

        if (updatePosition) {
            val listener = onDeltaListener
            if (listener != null) {
                listener.invoke(deltaX, deltaY)
            } else {
                try {
                    if (forceAlwaysHandle || uiAllowsGyro || CallbackBridge.isGrabbing()) {
                        // In-game aim: smooth relative camera rotation
                        CallbackBridge.sendCursorDelta(deltaX, deltaY)
                    }
                } catch (ignored: Throwable) {}
            }
        }
    }

    @Suppress("DEPRECATION")
    fun updateOrientation() {
        surfaceRotation = windowManager.defaultDisplay.rotation
        when (surfaceRotation) {
            Surface.ROTATION_0 -> {
                swapXY = true
                baseXFactor = 1f
                baseYFactor = 1f
            }
            Surface.ROTATION_90 -> {
                swapXY = false
                baseXFactor = -1f
                baseYFactor = 1f
            }
            Surface.ROTATION_180 -> {
                swapXY = true
                baseXFactor = -1f
                baseYFactor = -1f
            }
            Surface.ROTATION_270 -> {
                swapXY = false
                baseXFactor = 1f
                baseYFactor = -1f
            }
        }
        applyInversion()
    }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit

    override fun onGrabState(isGrabbing: Boolean) {
        warmup = ROTATION_VECTOR_WARMUP_PERIOD
        shouldHandleEvents = forceAlwaysHandle || uiAllowsGyro || isGrabbing
    }

    private fun damperValue(newAngleDifference: FloatArray) {
        historyIndex++
        if (historyIndex >= angleBuffer.size) historyIndex = 0

        xTotal -= (angleBuffer[historyIndex][1] + angleBuffer[historyIndex][0] * 0.75f)
        yTotal -= angleBuffer[historyIndex][2]
        System.arraycopy(newAngleDifference, 0, angleBuffer[historyIndex], 0, 3)
        xTotal += (angleBuffer[historyIndex][1] + angleBuffer[historyIndex][0] * 0.75f)
        yTotal += angleBuffer[historyIndex][2]
        xAverage = xTotal / angleBuffer.size
        yAverage = yTotal / angleBuffer.size
    }

    private fun resetDamper() {
        historyIndex = -1
        xTotal = 0f
        yTotal = 0f
        xAverage = 0f
        yAverage = 0f
        angleBuffer.forEach { Arrays.fill(it, 0f) }
    }

    private fun applyInversion() {
        xFactor = baseXFactor * if (AllSettings.gyroscopeInvertX.getValue()) -1 else 1
        yFactor = baseYFactor * if (AllSettings.gyroscopeInvertY.getValue()) -1 else 1
    }

    private inner class OrientationCorrectionListener(context: Context) :
        OrientationEventListener(context, SensorManager.SENSOR_DELAY_NORMAL) {
        override fun onOrientationChanged(orientation: Int) {
            if (!shouldHandleEvents || orientation == ORIENTATION_UNKNOWN) return

            when (surfaceRotation) {
                Surface.ROTATION_90, Surface.ROTATION_270 -> {
                    swapXY = false
                    if (orientation in 226..314) {
                        baseXFactor = -1f
                        baseYFactor = 1f
                    } else if (orientation in 46..134) {
                        baseXFactor = 1f
                        baseYFactor = -1f
                    }
                }
                Surface.ROTATION_0, Surface.ROTATION_180 -> {
                    swapXY = true
                    if (orientation >= 316 || orientation < 45) {
                        baseXFactor = 1f
                        baseYFactor = 1f
                    } else if (orientation in 136..224) {
                        baseXFactor = -1f
                        baseYFactor = -1f
                    }
                }
            }
            applyInversion()
        }
    }

    companion object {
        private const val SINGLE_AXIS_LOW_PASS_THRESHOLD = 0.08f
        private const val MULTI_AXIS_LOW_PASS_THRESHOLD = 0.12f
        private const val ROTATION_VECTOR_WARMUP_PERIOD = 2

        fun isAnyGyroSupported(context: Context): Boolean {
            val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager ?: return false
            return sm.getDefaultSensor(Sensor.TYPE_GAME_ROTATION_VECTOR) != null ||
                sm.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) != null ||
                sm.getDefaultSensor(Sensor.TYPE_GYROSCOPE) != null
        }
    }
}
