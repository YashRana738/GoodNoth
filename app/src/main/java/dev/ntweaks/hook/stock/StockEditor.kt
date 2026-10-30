package dev.ntweaks.hook.stock

import android.content.Context
import android.provider.Settings
import dev.ntweaks.clock.ClockSettings
import dev.ntweaks.clock.DraftPrefs
import dev.ntweaks.clock.FlatJson
import io.github.libxposed.api.XposedModule
import java.lang.ref.WeakReference

/**
 * The custom clock inside Nothing's lock screen editor. Edits are staged in [draft] (the preview's clock hooks
 * read it) and in [expand]; Nothing's Done (`J7.i.C0`) writes them to Secure, its discard (`J7.i.z0`) drops them.
 * The face itself is Nothing's: the user picks the custom clock in Clock Style like any other.
 */
object StockEditor {
    private const val VIEW_MODEL = "J7.i" // LockScreenViewModel

    val draft = DraftPrefs(emptyMap<String, Any>())

    /** Staged Expand clock area: 0 off, 1 static, 2 dynamic. */
    var expand = 0
        private set

    /** Told whenever [expand] changes, here or elsewhere (discard, Nothing's Expand widget area). */
    val expandListeners = mutableListOf<(Int) -> Unit>()

    private var vm: WeakReference<Any>? = null
    private var context: Context? = null
    private var expand0 = 0
    private var source: Map<String, Any> = emptyMap()
    private var ownWidgetCall = false

    fun install(m: XposedModule, cl: ClassLoader) {
        val c = cl.loadClass(VIEW_MODEL)
        val widgetExpand = c.getDeclaredMethod("D", Boolean::class.java)

        c.declaredConstructors.forEach { ctor ->
            m.hook(ctor).intercept { chain ->
                chain.proceed().also {
                    vm = WeakReference(chain.thisObject)
                    context = chain.args.firstNotNullOfOrNull { it as? Context }?.applicationContext
                    seed()
                }
            }
        }
        // Done: Nothing saves its own parts (the face among them) in the same call.
        m.hook(c.getDeclaredMethod("C0")).intercept { chain -> BoxGestures.settle(); save(); chain.proceed() }
        m.hook(c.getDeclaredMethod("z0")).intercept { chain -> chain.proceed().also { BoxGestures.settle(); seed() } }
        // Unsaved changes: Done becomes available and leaving asks to discard.
        m.hook(c.getDeclaredMethod("o0")).intercept { chain ->
            chain.proceed() as Boolean || expand != expand0 || draft.saved() != source
        }
        m.hook(widgetExpand).intercept { chain ->
            if (chain.getArg(0) == true && expand != 0 && !ownWidgetCall) setExpand(0)
            chain.proceed()
        }

        widgetOff = {
            vm?.get()?.let { ownWidgetCall = true; try { widgetExpand.invoke(it, false) } finally { ownWidgetCall = false } }
        }
    }

    private var widgetOff: () -> Unit = {}

    /** Expand clock area and Nothing's Expand widget area exclude each other. */
    fun setExpand(v: Int) {
        if (v == expand) return
        expand = v
        if (v != 0) widgetOff()
        expandListeners.forEach { it(v) }
    }

    /** Seeds from [ctx] if not yet seeded (e.g. on the Customise home/lock carousel before LockScreenViewModel is built). */
    fun seedFrom(ctx: Context) {
        if (context == null) {
            context = ctx.applicationContext
            seed()
        }
    }

    /** A new editing session from what's saved: on opening the editor and on discard. */
    private fun seed() {
        val r = context?.contentResolver ?: return
        expand0 = Settings.Secure.getInt(r, ClockSettings.EXPAND, 0)
        source = FlatJson.decode(Settings.Secure.getString(r, ClockSettings.CLOCK))
        draft.reset(source)
        if (expand != expand0) { expand = expand0; expandListeners.forEach { it(expand0) } }
    }

    private fun save() {
        val r = context?.contentResolver ?: return
        Settings.Secure.putString(r, ClockSettings.CLOCK, FlatJson.encode(draft.saved()))
        Settings.Secure.putInt(r, ClockSettings.EXPAND, expand)
        expand0 = expand
        source = draft.saved()
    }
}
