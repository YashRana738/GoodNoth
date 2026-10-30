package dev.ntweaks.hook

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.content.res.ColorStateList
import android.graphics.Typeface
import android.os.BatteryManager
import android.util.TypedValue
import android.view.ViewGroup
import android.widget.TextView
import dev.ntweaks.Keys
import dev.ntweaks.clock.FontSpec
import dev.ntweaks.hook.clock.FontLoader
import io.github.libxposed.api.XposedModule
import java.lang.ref.WeakReference
import java.text.NumberFormat
import java.util.Collections
import java.util.Locale
import java.util.WeakHashMap
import kotlin.math.abs

/**
 * The bottom text under the lock screen and AOD (Nothing kept AOSP's KeyguardIndicationController): a custom idle
 * line, a detailed charging line, and its colour and opacity. Errors and unlock hints keep showing as stock.
 */
object BottomTextHook {
    private const val CTRL = "com.android.systemui.statusbar.KeyguardIndicationController"
    private const val VIEW = "com.android.systemui.statusbar.phone.KeyguardIndicationTextView"

    private data class Base(val size: Float, val typeface: Typeface?, val caps: Boolean)
    private val base = WeakHashMap<TextView, Base>() // the view's own appearance, as Nothing last set it
    private val ours = WeakHashMap<TextView, Base>() // what style() last made of it

    // Per view: the colour SystemUI last asked for, and what we turned it into, so a read-back of ours isn't taken as stock.
    private val stock = WeakHashMap<TextView, ColorStateList>()
    private val shown = WeakHashMap<TextView, Int>()
    // setSingleLine(true) calls setLines(1), which wipes the view's min height (Nothing centres one line in 126 px).
    private class Wrap(val singleLine: Boolean, val maxLines: Int, val minHeight: Int, val minLines: Int)
    private val lines = WeakHashMap<TextView, Wrap>() // views wrapped for a two-row line, with how they were
    private val views: MutableSet<TextView> = Collections.newSetFromMap(WeakHashMap())
    private var ctrl = WeakReference<Any>(null)
    private var listener: SharedPreferences.OnSharedPreferenceChangeListener? = null // prefs hold listeners weakly

    fun install(m: XposedModule, cl: ClassLoader, prefs: SharedPreferences) {
        val c = cl.loadClass(CTRL)
        fun field(name: String) = c.getDeclaredField(name).apply { isAccessible = true }
        val plugged = field("mPowerPluggedIn")
        val defender = field("mBatteryDefender")
        val incompatible = field("mIncompatibleCharger")
        val level = field("mBatteryLevel")
        val remaining = field("mChargingTimeRemaining")
        val context = field("mContext")
        fun mode() = prefs.getString(Keys.BOTTOM_MODE, "stock")

        // The charging line on both the lock screen and AOD; defender and incompatible-charger lines stay stock.
        m.hook(c.getDeclaredMethod("computePowerIndication")).intercept { chain ->
            val line = chain.proceed()
            val o = chain.thisObject
            ctrl = WeakReference(o)
            if (mode() != "charging" || !plugged.getBoolean(o) || defender.getBoolean(o) || incompatible.getBoolean(o)) return@intercept line
            runCatching {
                val ctx = context.get(o) as Context
                val bm = ctx.getSystemService(BatteryManager::class.java)
                val b = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
                ChargeLine.format(
                    NumberFormat.getPercentInstance().format(level.getInt(o) / 100.0),
                    bm.getIntProperty(BatteryManager.BATTERY_PROPERTY_CURRENT_NOW),
                    b?.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0) ?: 0,
                    b?.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, Int.MIN_VALUE) ?: Int.MIN_VALUE,
                    remaining.getLong(o),
                )
            }.getOrDefault(line)
        }

        // KeyguardUpdateMonitor.start() seeds a placeholder (status unknown, unplugged) that can land after the sticky
        // battery broadcast, so after a SystemUI restart on the charger the lock screen thinks it's unplugged until the
        // battery next changes. Swap the placeholder for the real status.
        val kum = cl.loadClass("com.android.keyguard.KeyguardUpdateMonitor")
        val bs = cl.loadClass("com.android.settingslib.fuelgauge.BatteryStatus")
        val bsStatus = bs.getDeclaredField("status").apply { isAccessible = true }
        val create = bs.getDeclaredMethod("create", Context::class.java, Boolean::class.javaPrimitiveType)
        val kumContext = kum.getDeclaredField("mContext").apply { isAccessible = true }
        val kumIncompatible = kum.getDeclaredField("mIncompatibleCharger").apply { isAccessible = true }
        m.hook(kum.getDeclaredMethod("handleBatteryUpdate", bs)).intercept { chain ->
            if (bsStatus.getInt(chain.getArg(0)) != BatteryManager.BATTERY_STATUS_UNKNOWN) return@intercept chain.proceed()
            val o = chain.thisObject
            val real = runCatching { create.invoke(null, kumContext.get(o), kumIncompatible.getBoolean(o)) }.getOrNull()
            if (real != null) chain.proceed(arrayOf(real)) else chain.proceed()
        }

        // The owner-info slot, which only shows on the lock screen when nothing more important does.
        val ownerInfo = c.declaredMethods.first { it.name.startsWith("lambda\$updateLockScreenOwnerInfo\$") && it.parameterTypes.contentEquals(arrayOf(String::class.java)) }
        m.hook(ownerInfo).intercept { chain ->
            ctrl = WeakReference(chain.thisObject)
            val text = prefs.getString(Keys.BOTTOM_TEXT, "").orEmpty().trim()
            if (mode() == "custom" && text.isNotEmpty()) chain.proceed(arrayOf(text)) else chain.proceed()
        }

        val v = cl.loadClass(VIEW)
        m.hook(v.getDeclaredMethod("setTextColor", ColorStateList::class.java)).intercept { chain ->
            val view = chain.thisObject as TextView
            views += view
            val asked = chain.getArg(0) as? ColorStateList ?: return@intercept chain.proceed()
            if (shown[view] != asked.defaultColor) stock[view] = asked
            val out = tint(stock[view] ?: asked, prefs)
            shown[view] = out.defaultColor
            chain.proceed(arrayOf(out))
        }

        // Nothing re-applies its text appearance on every message; record it, then lay ours over it.
        var loader: FontLoader? = null
        m.hook(v.getDeclaredMethod("setNextIndication")).intercept { chain ->
            val r = chain.proceed()
            val view = chain.thisObject as TextView
            val fonts = loader ?: FontLoader(m, view.context).also { loader = it }
            val now = Base(view.textSize, view.typeface, view.isAllCaps)
            if (now != ours[view]) base[view] = now // still ours means Nothing didn't reset it this time
            style(view, prefs, fonts)
            r
        }

        // Every message lands here. A two-row charging line needs the single-line view to wrap; other messages get the
        // view back as it was.
        val switch = v.getDeclaredMethod("switchIndication", CharSequence::class.java, cl.loadClass("com.android.systemui.keyguard.KeyguardIndication"), Boolean::class.javaPrimitiveType, Runnable::class.java)
        m.hook(switch).intercept { chain ->
            val view = chain.thisObject as TextView
            val rows = (chain.getArg(0) as? CharSequence)?.contains('\n') == true
            val orig = lines[view]
            if (rows && orig == null) {
                lines[view] = Wrap(view.isSingleLine, view.maxLines, view.minHeight, view.minLines)
                view.isSingleLine = false
                view.maxLines = 2
            } else if (!rows && orig != null) {
                lines.remove(view)
                view.isSingleLine = orig.singleLine
                view.maxLines = orig.maxLines
                if (orig.minHeight >= 0) view.minHeight = orig.minHeight else view.minLines = orig.minLines
            }
            chain.proceed()
        }

        val ownerUpdate = c.getDeclaredMethod("updateLockScreenOwnerInfo").apply { isAccessible = true }
        val batteryUpdate = c.getDeclaredMethod("updateLockScreenBatteryMsg", Boolean::class.javaPrimitiveType).apply { isAccessible = true }
        val entryUpdate = c.getDeclaredMethod("updateDeviceEntryIndication", Boolean::class.javaPrimitiveType).apply { isAccessible = true }
        val main = android.os.Handler(android.os.Looper.getMainLooper())
        // Remote prefs call back on a binder thread; the views and their maps belong to the main one.
        listener = SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key !in Keys.BOTTOM_KEYS) return@OnSharedPreferenceChangeListener
            main.post {
                val fonts = views.firstOrNull()?.let { loader ?: FontLoader(m, it.context).also { f -> loader = f } }
                views.toList().forEach { tv -> runCatching { stock[tv]?.let(tv::setTextColor); fonts?.let { style(tv, prefs, it) } } }
                val o = ctrl.get() ?: return@post
                runCatching { ownerUpdate.invoke(o); batteryUpdate.invoke(o, false); entryUpdate.invoke(o, false) }
            }
        }.also(prefs::registerOnSharedPreferenceChangeListener)
    }

    /** The chosen font, weight, size and caps over the view's own appearance ([base]); nothing set leaves it stock. */
    private fun style(view: TextView, prefs: SharedPreferences, fonts: FontLoader) {
        val b = base[view] ?: return
        val weight = if (prefs.contains(Keys.BOTTOM_WEIGHT)) prefs.getInt(Keys.BOTTOM_WEIGHT, 400).coerceIn(100, 900) else null
        val font = prefs.getString(Keys.BOTTOM_FONT, null)
        view.typeface = when {
            font != null -> fonts.typeface(FontSpec.parse(font), weight ?: 400)
            weight != null -> Typeface.create(b.typeface, weight, false)
            else -> b.typeface
        }
        view.setTextSize(TypedValue.COMPLEX_UNIT_PX, b.size * prefs.getInt(Keys.BOTTOM_SIZE, 100).coerceIn(70, 160) / 100f)
        view.isAllCaps = b.caps || prefs.getBoolean(Keys.BOTTOM_CAPS, false)
        // A wide font or big size would wrap a row of a two-row line and push the rest past maxLines: shrink to fit the
        // widest the view may get (its own width follows the last message, so it's no measure).
        if (view in lines) {
            val lp = view.layoutParams as? ViewGroup.MarginLayoutParams
            val pg = view.parent as ViewGroup // pads its sides on the lock screen to clear the shortcuts
            val max = pg.width - pg.paddingLeft - pg.paddingRight - (lp?.leftMargin ?: 0) - (lp?.rightMargin ?: 0)
            val room = max - view.compoundPaddingLeft - view.compoundPaddingRight
            val text = view.text.toString().let { if (view.isAllCaps) it.uppercase() else it }
            val widest = text.split('\n').maxOf { view.paint.measureText(it) }
            if (room > 0 && widest > room) view.setTextSize(TypedValue.COMPLEX_UNIT_PX, view.textSize * room / widest)
        }
        ours[view] =Base(view.textSize, view.typeface, view.isAllCaps)
    }

    /** SystemUI's [base] in the chosen colour (or its own) at the chosen opacity; always from stock, so it never compounds. */
    private fun tint(base: ColorStateList, prefs: SharedPreferences): ColorStateList {
        val pct = prefs.getInt(Keys.BOTTOM_OPACITY, 100).coerceIn(10, 100)
        if (!prefs.contains(Keys.BOTTOM_COLOR) && pct == 100) return base
        val rgb = if (prefs.contains(Keys.BOTTOM_COLOR)) prefs.getInt(Keys.BOTTOM_COLOR, -1) else base.defaultColor
        val a = (base.defaultColor ushr 24) * pct / 100
        return ColorStateList.valueOf((rgb and 0xFFFFFF) or (a shl 24))
    }
}

/** The detailed charging line, two rows to fit between the shortcuts: "68% • 33.2 W • 45m left\n2850 mA • 9.1 V • 34.5 °C". */
object ChargeLine {
    /**
     * [current] is BatteryManager's CURRENT_NOW in µA, with either sign; [millivolts] and
     * [tenthsC] come from the battery broadcast (temperature is Int.MIN_VALUE when unknown); [remainingMs] <= 0 is unknown.
     */
    fun format(percent: String, current: Int, millivolts: Int, tenthsC: Int, remainingMs: Long, locale: Locale = Locale.getDefault()): String {
        // ponytail: µA as the API documents (this phone does; a trickle of 18,878 µA read as mA showed 77 W). An OEM
        // reporting mA would show ~0 mA here; detect it per device if one turns up.
        val ma = abs(current) / 1000
        val top = mutableListOf(percent)
        if (ma > 0 && millivolts > 0) top += String.format(locale, "%.1f W", ma * millivolts / 1_000_000.0)
        if (remainingMs > 0) {
            val min = (remainingMs + 59_999) / 60_000
            top += if (min < 60) "${min}m left" else String.format(locale, "%d:%02dH left", min / 60, min % 60)
        }
        val bottom = mutableListOf<String>()
        if (ma > 0) bottom += String.format(locale, "%d mA", ma)
        if (millivolts > 0) bottom += String.format(locale, "%.1f V", millivolts / 1000.0)
        if (tenthsC != Int.MIN_VALUE) bottom += String.format(locale, "%.1f °C", tenthsC / 10.0)
        val first = top.joinToString(" • ")
        return if (bottom.isEmpty()) first else "$first\n${bottom.joinToString(" • ")}"
    }
}
