package dev.ntweaks

/** Names shared by the app and the hooks running in other processes. */
object Keys {
    const val TAG = "NTweaks"
    const val APP_PKG = "dev.ntweaks"
    const val PREFS_GROUP = "settings"

    const val ACTION_STATUS = "dev.ntweaks.STATUS"
    const val EXTRA_PKG = "pkg"
    const val EXTRA_FAILED = "failed"

    const val SB_CLOCK_PATTERN = "sb_clock_pattern"

    const val CLOCK_COLOR_MODE = "clock_color_mode" // default | custom | monet | gradient | glass
    const val CLOCK_COLOR = "clock_color"           // ARGB int
    const val CLOCK_ALPHA = "clock_alpha"           // 0..100
    const val CLOCK_COLOR_AOD = "clock_color_aod"   // follow | white
    const val CLOCK_SCALE = "clock_scale"           // Float 0.5..3, x Nothing's size
    const val CLOCK_DX = "clock_dx"                 // Float -0.5..0.5, fraction of screen width
    const val CLOCK_DY = "clock_dy"                 // Float -0.5..0.5, fraction of screen height
    const val CLOCK_WIDTH = "clock_width"           // Float 0.3..1, fraction of screen width (NTweaks' faces)
    const val CLOCK_FONT = "clock_font"             // FontSpec.encode()
    const val CLOCK_WEIGHT = "clock_weight"         // 100..900
    const val CLOCK_WARP = "clock_warp"             // Boolean
    const val CLOCK_GAP = "clock_gap"               // dp 0..48
    const val CLOCK_ANIM = "clock_anim"             // none | slide | fade | roll | blur
    const val HIDE_WIDGETS = "hide_widgets"         // auto | on | off
    const val CLOCK_MONET_SOURCE = "clock_monet_source" // wallpaper | accent
    const val CLOCK_MONET_SEED = "clock_monet_seed"     // ARGB int, Monet "accent" seed
    const val CLOCK_COLOR2 = "clock_color2"             // ARGB int, gradient end
    const val CLOCK_GRADIENT_DIR = "clock_gradient_dir" // vertical | horizontal
    const val PREVIEW_SHIFT = "preview_shift_min"       // Int -1..1, editor only, never committed
    const val GLASS_VERSION = "glass_version"           // Long, bumped when glass_frame.png is rewritten
    val CLOCK_KEYS = setOf(
        CLOCK_COLOR_MODE, CLOCK_COLOR, CLOCK_ALPHA, CLOCK_COLOR_AOD,
        CLOCK_SCALE, CLOCK_DX, CLOCK_DY, CLOCK_WIDTH, CLOCK_FONT, CLOCK_WEIGHT, CLOCK_WARP, CLOCK_GAP, CLOCK_ANIM, HIDE_WIDGETS,
        CLOCK_MONET_SOURCE, CLOCK_MONET_SEED, CLOCK_COLOR2, CLOCK_GRADIENT_DIR, PREVIEW_SHIFT, GLASS_VERSION,
    )

    /** Size and position are stored per face: `clock_scale@NSEGMENTS`. The bare keys are Depth's from before. */
    fun perFace(key: String, face: String?) = if (face == null) key else "$key@$face"

    /** A clock setting, including a per-face one. */
    fun isClock(key: String?) = key != null && key.substringBefore('@') in CLOCK_KEYS

    const val SHORTCUT_START = "shortcut_start" // affordance id | none; absent = unchanged
    const val SHORTCUT_END = "shortcut_end"

    const val DATE_SHOW = "date_show"             // Boolean
    const val DATE_PATTERN = "date_pattern"       // SimpleDateFormat pattern, "" = stock
    const val DATE_CAPS = "date_caps"             // Boolean
    const val DATE_FONT = "date_font"             // stock | clock
    const val DATE_SIZE = "date_size"             // % 80..160
    const val DATE_COLOR_MODE = "date_color_mode" // stock | clock | custom
    const val DATE_COLOR = "date_color"           // ARGB int
    val DATE_KEYS = setOf(DATE_SHOW, DATE_PATTERN, DATE_CAPS, DATE_FONT, DATE_SIZE, DATE_COLOR_MODE, DATE_COLOR)

    const val F_SB_CLOCK = "sb_clock"
    const val F_DEBUG_BOGUS = "debug_bogus"
    const val F_CLOCK_WALLPAPER = "clock_wallpaper"
    const val F_CLOCK_LIST = "clock_list"
    const val F_CLOCK_CREATE = "clock_create"
    const val F_CLOCK_DRAW = "clock_draw"
    const val F_CLOCK_DEPTH = "clock_depth"
    const val F_EDITOR = "editor"
    const val F_WIDGET_AREA = "widget_area"
    const val F_CLOCK_LAYOUT = "clock_layout"
    const val F_SHORTCUTS = "shortcuts"
    const val F_DATE = "date"
}
