package dev.ntweaks.hook.clock

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.view.View
import dev.ntweaks.clock.Edge
import dev.ntweaks.clock.FeedGate
import dev.ntweaks.clock.GateState
import dev.ntweaks.clock.TiltMath
import java.util.Collections
import java.util.WeakHashMap

/**
 * Moves the liquid glass light with the phone's tilt (`TYPE_GRAVITY`), only while the glass clock is awake and shown on
 * the lock screen ([FeedGate.tilt]). A still phone redraws nothing ([TiltMath.stepped]).
 */
class TiltLight {
    var angle: Float = TiltMath.EDITOR
        private set
    private var drawnAngle: Float = TiltMath.EDITOR
    private var anchored = false
    private var baseX = 0f
    private var baseY = 0f
    private var baseZ = 0f
    private val DEAD = 0.15f // m/s², gravity change ignored as tremor
    private val openViews: MutableSet<Any> = Collections.newSetFromMap(WeakHashMap())
    private val edge = Edge().apply { changed(false) }
    private var sensors: SensorManager? = null
    private var screenOffRegistered = false

    private val listener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            if (onGravity(event.values[0], event.values[1], event.values[2])) {
                openViews.toList().forEach { (it as? View)?.postInvalidateOnAnimation() }
            }
        }

        override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}
    }

    /**
     * Updates [angle] from gravity [gx], [gy], [gz] relative to the posture when the gate opened, so a small wrist
     * pitch or roll from any holding angle sweeps the light across the clock; true on a ≥ 2° step.
     */
    fun onGravity(gx: Float, gy: Float, gz: Float = 0f): Boolean {
        if (!anchored) {
            baseX = gx; baseY = gy; baseZ = gz
            anchored = true
            return false
        }
        // A dead zone swallows hand tremor (~0.1 m/s²), which otherwise swings the light and redraws the glass nonstop.
        fun still(d: Float) = kotlin.math.sign(d) * (kotlin.math.abs(d) - DEAD).coerceAtLeast(0f)
        val dx = still(gx - baseX) * 4f
        val dy = still((gy - gz) - (baseY - baseZ)) * 3f + 2f
        angle = TiltMath.lowPass(angle, TiltMath.angle(dx, dy), 0.35f)
        if (!TiltMath.stepped(drawnAngle, angle)) return false
        drawnAngle = angle
        return true
    }

    /** Updates [key]'s gate and returns true when the sensor should register, false when it should unregister, or null. */
    fun gate(key: Any, state: GateState): Boolean? {
        if (FeedGate.tilt(state)) openViews += key else openViews -= key
        openViews.removeAll { it is View && (!it.isAttachedToWindow || !it.isShown || it.windowVisibility != View.VISIBLE) }
        val open = openViews.isNotEmpty()
        return if (edge.changed(open)) {
            if (!open) reset()
            open
        } else null
    }

    fun update(v: View, state: GateState) {
        watchScreenOff(v.context.applicationContext)
        when (gate(v, state)) {
            true -> {
                reset()
                val sm = sensors ?: v.context.getSystemService(SensorManager::class.java)?.also { sensors = it } ?: return
                val gravity = sm.getDefaultSensor(Sensor.TYPE_GRAVITY) ?: return
                sm.registerListener(listener, gravity, SensorManager.SENSOR_DELAY_UI)
            }
            false -> sensors?.unregisterListener(listener)
            null -> Unit
        }
    }

    /** Closes the gate for every view at once (screen off). */
    fun stop() {
        openViews.clear()
        reset()
        if (edge.changed(false)) sensors?.unregisterListener(listener)
    }

    private fun reset() {
        anchored = false
        angle = TiltMath.EDITOR
        drawnAngle = TiltMath.EDITOR
    }

    private fun watchScreenOff(app: Context) {
        if (screenOffRegistered) return
        screenOffRegistered = true
        app.registerReceiver(
            object : BroadcastReceiver() {
                override fun onReceive(context: Context?, intent: Intent?) = stop()
            },
            IntentFilter(Intent.ACTION_SCREEN_OFF),
        )
    }
}
