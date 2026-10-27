package dev.ntweaks.editor

import android.app.WallpaperColors
import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.loadingindicator.LoadingIndicator
import dev.ntweaks.App
import dev.ntweaks.Keys
import dev.ntweaks.R
import dev.ntweaks.Root
import dev.ntweaks.ui.M3
import io.github.libxposed.service.XposedService

/**
 * Lock screen editor: the user's wallpaper, date, the real clock and the subject cut-out, full screen. Tapping the
 * clock, date, widgets, a shortcut or anywhere else opens the [EditorSheet] on that tab. Everything is edited in a
 * [DraftPrefs] (plus Depth on/off); Done applies it, Cancel/back drops it. A new wallpaper is the exception: Nothing's
 * crop screen sets it right away.
 */
class LockEditorActivity : AppCompatActivity() {
    private lateinit var preview: PreviewView
    private var remote: SharedPreferences? = null
    private var appliedFace: String? = null
    private var face: String? = null
    private var dark = true
    private var cutout: Bitmap? = null
    private lateinit var sheet: EditorSheet
    private var depthWas = false

    /** SystemUI's lock screen shortcuts and its package context (for their icons). */
    var affordances: List<Affordance> = emptyList()
        private set
    var sysui: Context? = null
        private set
    private var selections: Map<String, String> = emptyMap()

    /** Depth effect: whether there is a subject cut-out at all, and the edited on/off. */
    val hasCutout get() = cutout != null
    var depthOn = false
        private set

    private val pickPhoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri ?: return@registerForActivityResult
        runCatching {
            cropWallpaper.launch(WallpaperManager.getInstance(this).getCropAndSetWallpaperIntent(uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
        }.onFailure { toast(getString(R.string.no_wallpaper_editor)) }
    }

    private val cropWallpaper = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { loadWallpaper() }

    private val pickFont = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@registerForActivityResult
        Thread {
            val spec = runCatching { FontImport.import(this, uri) }.getOrNull()
            runOnUiThread {
                if (spec == null) return@runOnUiThread toast(getString(R.string.font_invalid))
                draft.edit().putString(Keys.CLOCK_FONT, spec.encode()).apply()
                preview.refresh()
                sheet.open("font")
            }
        }.start()
    }

    private val onService: (XposedService?) -> Unit = { s ->
        if (s != null) runOnUiThread { if (remote == null && !isDestroyed) start(s.getRemotePreferences(Keys.PREFS_GROUP)) }
    }

    private val ticker = object : BroadcastReceiver() {
        override fun onReceive(c: Context, i: Intent) { preview.clock?.let(ClockHost::tick) }
    }

    private lateinit var loading: LoadingIndicator

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_lock_editor)
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightStatusBars = false
        val top = findViewById<FrameLayout>(R.id.top_bar)
        val bottom = findViewById<FrameLayout>(R.id.bottom_row)
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.root)) { _, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            top.setPadding(top.paddingLeft, bars.top + M3.dp(this, 8), top.paddingRight, top.paddingBottom)
            bottom.setPadding(bottom.paddingLeft, bottom.paddingTop, bottom.paddingRight, bars.bottom + M3.dp(this, 16))
            insets
        }
        preview = PreviewView(this)
        loading = LoadingIndicator(this)
        findViewById<FrameLayout>(R.id.preview_slot).apply {
            addView(preview)
            addView(loading, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        }
        findViewById<View>(R.id.cancel).setOnClickListener { finish() }
        findViewById<View>(R.id.done).setOnClickListener { done() }
        sheet = EditorSheet(this, draft, { appliedFace }, { face }, { dark }, preview::refresh) { pickFont.launch(FONT_TYPES) }
        preview.onClockTap = { sheet.open("clock") }
        preview.onDateTap = { sheet.open("date") }
        preview.onWidgetsTap = { sheet.open("widgets") }
        preview.onShortcutTap = { slot -> sheet.open("shortcuts", slot) }
        preview.onBackgroundTap = { sheet.open("wallpaper") }
        App.addServiceListener(onService)
    }

    override fun onStart() {
        super.onStart()
        val f = IntentFilter().apply { addAction(Intent.ACTION_TIME_TICK); addAction(Intent.ACTION_TIME_CHANGED); addAction(Intent.ACTION_TIMEZONE_CHANGED) }
        registerReceiver(ticker, f, RECEIVER_NOT_EXPORTED)
        preview.clock?.let(ClockHost::tick)
    }

    override fun onResume() {
        super.onResume()
        if (remote != null) loadWidgets() // back from Nothing's widget editor
    }

    override fun onStop() {
        unregisterReceiver(ticker)
        super.onStop()
    }

    override fun onDestroy() {
        App.removeServiceListener(onService)
        ClockHost.setSubject(null, Rect())
        ClockHost.setGlassFrame(null)
        super.onDestroy()
    }

    private fun start(prefs: SharedPreferences) {
        remote = prefs
        draft.reset(prefs.all)
        preview.draft = draft
        if (!ClockHost.load(this, draft, preview.screen)) return toast(getString(R.string.editor_load_failed))
        Thread {
            val current = currentFace()
            val isDark = regionDark()
            val all = runCatching { Shortcuts.affordances() }.getOrDefault(emptyList())
            val selected = runCatching { Shortcuts.selections() }.getOrDefault(emptyMap())
            forgetAppliedShortcuts(prefs, selected)
            val ctx = runCatching { createPackageContext("com.android.systemui", 0) }.getOrNull()
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                appliedFace = current
                dark = isDark
                preview.dark = isDark
                affordances = all
                selections = selected
                sysui = ctx
                draft.reset(prefs.all) // after forgetAppliedShortcuts
                showShortcuts()
                show(current ?: FALLBACK_FACE)
            }
        }.start()
        loadWallpaper(first = true)
        loadWidgets()
    }

    /**
     * A shortcut choice SystemUI already shows is dropped from the prefs, so a later change in Nothing's own editor
     * isn't undone when SystemUI restarts and re-applies GoodNoth's choice.
     */
    private fun forgetAppliedShortcuts(prefs: SharedPreferences, selected: Map<String, String>) {
        val e = prefs.edit()
        SLOTS.forEach { (slot, key) ->
            val pref = prefs.getString(key, null) ?: return@forEach
            if (pref == selected[slot] || (pref == "none" && selected[slot] == null)) e.remove(key)
        }
        e.apply()
    }

    /** The lock wallpaper, cut-out and Depth state, again after Nothing's crop screen set a new wallpaper. */
    private fun loadWallpaper(first: Boolean = false) = Thread {
        val src = WallpaperSource.copy(this)
        runOnUiThread {
            if (isDestroyed) return@runOnUiThread
            loading.visibility = View.GONE
            src.error?.let(::toast)
            cutout = src.cutout
            if (first) { depthWas = src.depth; depthOn = src.depth }
            preview.setWallpaper(src.wallpaper)
            showDepth()
            ClockHost.setGlassFrame(preview.wallpaperFrame()) // Glass in the preview shows this wallpaper
        }
    }.start()

    private fun loadWidgets() = Thread {
        val infos = Root.run("settings get secure systemui_widget_infos").out.trim()
        runOnUiThread { if (!isDestroyed) preview.widgetInfos = infos }
    }.start()

    private fun showDepth() {
        val shown = cutout?.takeIf { depthOn }
        ClockHost.setSubject(shown, preview.setSubject(shown, true))
    }

    fun setDepth(on: Boolean) {
        depthOn = on && hasCutout
        showDepth()
        preview.refresh()
    }

    fun pickWallpaper() = pickPhoto.launch(androidx.activity.result.PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))

    fun editWidgets() {
        runCatching {
            startActivity(Intent().setClassName("com.nothing.wallpaper", "com.nothing.wallpaper.picker.lockscreen.ui.LockScreenPreviewActivity"))
        }.onFailure { toast(getString(R.string.no_widget_editor)) }
    }

    /** The shortcut [slot] shows once Done is pressed: the draft's choice, else SystemUI's; null = none. */
    fun shortcut(slot: String): String? = when (val pref = draft.getString(SLOTS.getValue(slot), null)) {
        null -> selections[slot]
        "none" -> null
        else -> pref
    }

    fun setShortcut(slot: String, id: String?) {
        draft.edit().putString(SLOTS.getValue(slot), id ?: "none").apply()
        showShortcuts()
    }

    private fun showShortcuts() {
        preview.shortcutIcons = SLOTS.keys.associateWith { slot ->
            shortcut(slot)?.let { id -> affordances.find { it.id == id } }?.let { a -> sysui?.let { Shortcuts.icon(it, a.icon) } }
        }
    }

    /** Puts face [id] in the preview; Done applies it. The Face tab calls this. */
    fun show(id: String) {
        face = id
        val v = ClockHost.create(id)
        v?.let { ClockHost.setDark(it, dark) }
        preview.setClock(v, id)
        preview.refresh()
        sheet.onFace(id)
        if (v == null) toast(getString(R.string.editor_face_failed, id))
    }

    /** Applies, in order: settings (shortcuts go with them), the glass frame, the face, Depth. Failures are toasted. */
    private fun done() {
        val r = remote ?: return finish()
        draft.commitTo(r)
        val glass = draft.getString(Keys.CLOCK_COLOR_MODE, null) == "glass"
        val frame = if (glass) preview.wallpaperFrame() else null
        val f = face?.takeIf { it != appliedFace }
        val depth = depthOn.takeIf { it != depthWas }
        val service = App.service
        Thread {
            val failed = mutableListOf<String>()
            if (frame != null) runCatching { GlassFrame.write(service!!, frame); r.edit().putLong(Keys.GLASS_VERSION, System.currentTimeMillis()).apply() }
                .onFailure { failed += getString(R.string.glass) }
            if (f != null && applyFace(f).code != 0) failed += getString(R.string.face)
            if (depth != null && Root.run("settings put secure depth_effect_state ${if (depth) 1 else 0}").code != 0) failed += getString(R.string.depth_effect)
            if (failed.isNotEmpty()) runOnUiThread {
                Toast.makeText(applicationContext, getString(R.string.not_applied, failed.joinToString()), Toast.LENGTH_LONG).show()
            }
        }.start()
        finish()
    }

    /** Dark unless the lock wallpaper asks for dark text, as SystemUI decides it for the clock region. */
    private fun regionDark(): Boolean = runCatching {
        val wm = WallpaperManager.getInstance(this)
        val c = wm.getWallpaperColors(WallpaperManager.FLAG_LOCK) ?: wm.getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
        c == null || c.colorHints and WallpaperColors.HINT_SUPPORTS_DARK_TEXT == 0
    }.getOrDefault(true)

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_LONG).show()

    companion object {
        private const val FALLBACK_FACE = "NSEGMENTS"
        // Font files often come as octet-stream from file managers; FontImport rejects anything that isn't a font.
        private val FONT_TYPES = arrayOf("font/*", "application/font-sfnt", "application/x-font-ttf", "application/x-font-otf", "application/octet-stream")
        private const val SETTING = "lock_screen_custom_clock_face"
        private val SLOTS = linkedMapOf("bottom_start" to Keys.SHORTCUT_START, "bottom_end" to Keys.SHORTCUT_END)

        /** One per process: SystemUI's class loader is cached, so the clock hooks keep the first prefs they get. */
        private val draft = DraftPrefs(emptyMap<String, Any>())

        /** Blocking (root shell). */
        fun currentFace(): String? = Root.run("settings get secure $SETTING").out
            .let { Regex("\"clockId\":\"([^\"]+)\"").find(it)?.groupValues?.get(1) }

        /** Blocking (root shell). */
        fun applyFace(id: String): Root.Result {
            val json = """{"clockId":"$id","metadata":{"appliedTimestamp":${System.currentTimeMillis()}},"axes":[]}"""
            return Root.run("settings put secure $SETTING '$json'")
        }
    }
}
