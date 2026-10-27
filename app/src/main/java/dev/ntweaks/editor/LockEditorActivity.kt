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
 * clock or the date opens the [EditorSheet] (Face · Font · Colour · Style · Date). Everything is edited in a [DraftPrefs];
 * Done writes it, Cancel/back drops it.
 */
class LockEditorActivity : AppCompatActivity() {
    private lateinit var preview: PreviewView
    private var remote: SharedPreferences? = null
    private var appliedFace: String? = null
    private var face: String? = null
    private var dark = true
    private var cutout: Bitmap? = null
    private lateinit var sheet: EditorSheet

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
        preview.onClockTap = { sheet.open("colour") }
        preview.onDateTap = { sheet.open("date") }
        App.addServiceListener(onService)
    }

    override fun onStart() {
        super.onStart()
        val f = IntentFilter().apply { addAction(Intent.ACTION_TIME_TICK); addAction(Intent.ACTION_TIME_CHANGED); addAction(Intent.ACTION_TIMEZONE_CHANGED) }
        registerReceiver(ticker, f, RECEIVER_NOT_EXPORTED)
        preview.clock?.let(ClockHost::tick)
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
            val src = WallpaperSource.copy(this)
            val current = currentFace()
            val isDark = regionDark()
            runOnUiThread {
                if (isDestroyed) return@runOnUiThread
                loading.visibility = View.GONE
                src.error?.let(::toast)
                appliedFace = current
                dark = isDark
                preview.dark = isDark
                cutout = src.cutout?.takeIf { src.depth } // the file outlives a switched-off depth effect
                preview.setWallpaper(src.wallpaper)
                ClockHost.setSubject(cutout, preview.setSubject(cutout, true))
                ClockHost.setGlassFrame(preview.wallpaperFrame()) // Glass in the preview shows this wallpaper
                show(current ?: FALLBACK_FACE)
            }
        }.start()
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

    private fun done() {
        val r = remote ?: return finish()
        draft.commitTo(r)
        val f = face
        if (f != null && f != appliedFace) Thread {
            val res = applyFace(f)
            if (res.code != 0) runOnUiThread { Toast.makeText(applicationContext, "su failed (${res.code}): ${res.out}", Toast.LENGTH_LONG).show() }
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
