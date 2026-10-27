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
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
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
import dev.ntweaks.clock.FaceList
import dev.ntweaks.ui.Ios
import dev.ntweaks.ui.M3
import io.github.libxposed.service.XposedService

/**
 * iOS-style lock screen editor: the user's wallpaper, date, the real clock and the subject cut-out, full screen.
 * Swipe changes face, tapping the clock offers Font · Colour · Style. Everything is edited in a [DraftPrefs];
 * Done writes it, Cancel/back drops it.
 */
class LockEditorActivity : AppCompatActivity() {
    private lateinit var preview: PreviewView
    private var remote: SharedPreferences? = null
    private var appliedFace: String? = null
    private var face: String? = null
    private var dark = true
    private var cutout: Bitmap? = null
    private val main = Handler(Looper.getMainLooper())
    private lateinit var capsule: LinearLayout
    private lateinit var faceName: TextView

    private val pickFont = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri ?: return@registerForActivityResult
        Thread {
            val spec = runCatching { FontImport.import(this, uri) }.getOrNull()
            runOnUiThread {
                if (spec == null) return@runOnUiThread toast(getString(R.string.font_invalid))
                draft.edit().putString(Keys.CLOCK_FONT, spec.encode()).apply()
                preview.refresh()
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
        top.addView(Ios.pill(this, getString(R.string.cancel), false) { finish() },
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.START))
        top.addView(Ios.pill(this, getString(R.string.done), true) { done() },
            FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.END))
        faceName = (Ios.pill(this, "", false) {} as TextView).apply { alpha = 0f; isClickable = false }
        top.addView(faceName, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER))
        capsule = capsule()
        findViewById<FrameLayout>(R.id.root).addView(capsule, FrameLayout.LayoutParams(FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT))
        preview.onSwipe = { dir -> swipe(dir) }
        preview.onClockTap = ::showCapsule
        preview.onBackgroundTap = ::hideCapsule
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
        main.removeCallbacksAndMessages(null)
        ClockHost.setSubject(null, Rect())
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
                show(current ?: FALLBACK_FACE)
            }
        }.start()
    }

    /** Puts face [id] in the preview; Done applies it. Returns false when SystemUI can't build it. */
    fun show(id: String): Boolean {
        face = id
        hideCapsule()
        val v = ClockHost.create(id)
        v?.let { ClockHost.setDark(it, dark) }
        preview.setClock(v, id)
        preview.refresh()
        if (v == null) toast(getString(R.string.editor_face_failed, id))
        return v != null
    }

    /** The next face in [dir] that loads, its name shown for a second. */
    private fun swipe(dir: Int) {
        var id = face
        repeat(FaceList.NAMES.size) {
            id = FaceList.next(id, dir)
            if (show(id!!)) {
                faceName.text = FaceList.NAMES[id]
                faceName.animate().cancel()
                faceName.alpha = 1f
                faceName.animate().alpha(0f).setStartDelay(1000).setDuration(250).start()
                return
            }
        }
    }

    // ---- capsule ----------------------------------------------------------------------------------------------

    private val hideRunnable = Runnable { hideCapsule() }

    /** Font · Colour · Style, floating under the clock. */
    private fun capsule() = LinearLayout(this).apply {
        background = Ios.frost(context)
        setPadding(M3.dp(context, 6), M3.dp(context, 4), M3.dp(context, 6), M3.dp(context, 4))
        visibility = View.GONE
        listOf(R.string.font to ::openFont, R.string.colour to ::openColour, R.string.style to ::openStyle).forEach { (label, open) ->
            addView(Ios.text(context, getString(label), 15f, bold = true).apply {
                setPadding(M3.dp(context, 14), M3.dp(context, 8), M3.dp(context, 14), M3.dp(context, 8))
                setOnClickListener { hideCapsule(); open() }
            })
        }
    }

    private fun showCapsule() {
        val r = preview.clockBounds() ?: return
        capsule.getChildAt(0).visibility = if (face == FaceList.DEPTH) View.VISIBLE else View.GONE // only Depth draws with the chosen font
        capsule.visibility = View.VISIBLE
        capsule.measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED)
        capsule.x = r.centerX() - capsule.measuredWidth / 2f
        capsule.y = r.bottom + M3.dp(this, 36)
        capsule.alpha = 0f
        capsule.animate().alpha(1f).setStartDelay(0).setDuration(150).start()
        main.removeCallbacks(hideRunnable)
        main.postDelayed(hideRunnable, 4000)
    }

    private fun hideCapsule() {
        main.removeCallbacks(hideRunnable)
        capsule.visibility = View.GONE
    }

    // Filled in by the sheets (Task 11).
    private fun openFont() = Unit
    private fun openColour() = Unit
    private fun openStyle() = Unit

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
