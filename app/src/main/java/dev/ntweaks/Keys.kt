package dev.ntweaks

import dev.ntweaks.clock.ClockSettings

/** Names shared by the app and the hooks running in other processes. */
object Keys {
    const val TAG = "NTweaks"
    const val APP_PKG = "dev.ntweaks"
    const val PREFS_GROUP = "settings"

    const val ACTION_STATUS = "dev.ntweaks.STATUS"
    const val EXTRA_PKG = "pkg"
    const val EXTRA_FAILED = "failed"

    const val SB_CLOCK_PATTERN = "sb_clock_pattern"

    const val CLOCK_COLOR_MODE = "clock_color_mode" // default | custom | monet | gradient
    const val CLOCK_COLOR = "clock_color"           // ARGB int
    const val CLOCK_COLOR_AOD = "clock_color_aod"   // follow | white
    // Layout, one per mode (`layout(key, mode)`: "clock_scale@static"):
    const val CLOCK_SCALE = "clock_scale"           // Float 0.3..1, height as a fraction of the box
    const val CLOCK_DX = "clock_dx"                 // Float, centre offset as a fraction of the box width
    const val CLOCK_DY = "clock_dy"                 // Float, top offset as a fraction of the box height
    const val CLOCK_WIDTH = "clock_width"           // Float 0.3..1, fraction of the box width
    const val CLOCK_FONT = "clock_font"             // FontSpec.encode()
    const val CLOCK_WEIGHT = "clock_weight"         // 100..900
    const val CLOCK_WARP = "clock_warp"             // Boolean
    const val CLOCK_GAP = "clock_gap"               // dp 0..48
    const val CLOCK_ANIM = "clock_anim"             // none | slide | fade | roll | blur
    const val CLOCK_MONET_SOURCE = "clock_monet_source" // wallpaper | accent
    const val CLOCK_MONET_SEED = "clock_monet_seed"     // ARGB int, Monet "accent" seed
    const val CLOCK_GLASS_CLEAR = "clock_glass_clear"   // 0..80, how see-through the digits are (the blurred wallpaper shows)
    const val CLOCK_GLASS_BLUR = "clock_glass_blur"     // 0..100, how blurred the wallpaper seen through them is
    const val CLOCK_COLOR2 = "clock_color2"             // ARGB int, gradient end
    const val CLOCK_GRADIENT_DIR = "clock_gradient_dir" // vertical | horizontal
    const val CLOCK_LIQUID = "clock_liquid"             // 1..100, liquid glass strength in the "glass" colour mode (default 50)
    const val CLOCK_FROST = "clock_frost"               // 0..100, how frosted the liquid glass face is (default 0, clear)
    const val CLOCK_LIQUID_BEND = "clock_liquid_bend"   // 0..100, how far the liquid glass edge bends the wallpaper (default 50)
    const val CLOCK_LIQUID_CURVE = "clock_liquid_curve" // 0..100, how much of the edge rounds into the face (default 25)
    const val CLOCK_LIQUID_TINT = "clock_liquid_tint"   // ARGB int, the liquid glass tint (default white)
    const val CLOCK_LIQUID_TINT_AMOUNT = "clock_liquid_tint_amount" // 0..100, how strongly it tints (default 0)
    const val CLOCK_LIQUID_WHITE = "clock_liquid_white" // 0..100, the liquid glass face's white wash (default 0, clear)
    const val CLOCK_LIQUID_SPLIT = "clock_liquid_split" // 0..100, chromatic aberration at the edge (default 50)
    const val CLOCK_LIQUID_TILT = "clock_liquid_tilt"   // Boolean, whether the liquid glass light moves with tilt (default true)
    const val CLOCK_AOD_SCALE = "clock_aod_scale"       // 50..130, AOD clock size % (default 100)
    const val CLOCK_AOD_WEIGHT = "clock_aod_weight"     // 100..900, AOD font weight (default: same as clock_weight)
    const val CLOCK_AOD_ANIM = "clock_aod_anim"         // smooth | weight_bounce | size_bounce | both_bounce | elastic
    const val CLOCK_OFFSET_Y = "clock_offset_y"         // dp -24..64, how far below the date the clock starts (default ClockBox.STOCK_TOP_DP)
    const val CLOCK_OFFSET_X = "clock_offset_x"         // dp -100..100, sideways; negative moves it left
    const val CLOCK_WIDGET_GAP = "clock_widget_gap"     // dp 0..64, Small: the widgets sit this far under the clock (default 12)
    const val PREVIEW_SHIFT = "preview_shift_min"       // Int -1..1, editor only, never committed
    val CLOCK_KEYS = setOf(
        CLOCK_COLOR_MODE, CLOCK_COLOR, CLOCK_COLOR_AOD,
        CLOCK_FONT, CLOCK_WEIGHT, CLOCK_WARP, CLOCK_GAP, CLOCK_ANIM,
        CLOCK_MONET_SOURCE, CLOCK_MONET_SEED, CLOCK_GLASS_CLEAR, CLOCK_GLASS_BLUR, CLOCK_COLOR2, CLOCK_GRADIENT_DIR, CLOCK_LIQUID, CLOCK_FROST, PREVIEW_SHIFT,
        CLOCK_LIQUID_BEND, CLOCK_LIQUID_CURVE, CLOCK_LIQUID_TINT, CLOCK_LIQUID_TINT_AMOUNT, CLOCK_LIQUID_WHITE, CLOCK_LIQUID_SPLIT, CLOCK_LIQUID_TILT,
        CLOCK_AOD_SCALE, CLOCK_AOD_WEIGHT, CLOCK_AOD_ANIM, CLOCK_OFFSET_Y, CLOCK_OFFSET_X, CLOCK_WIDGET_GAP,
    )

    private val LAYOUT_KEYS = setOf(CLOCK_SCALE, CLOCK_DX, CLOCK_DY, CLOCK_WIDTH)

    fun layout(key: String, mode: ClockSettings.Mode) = "$key@${mode.key}"

    fun isClock(key: String?) = key in CLOCK_KEYS ||
        key?.split('@')?.let { it.size == 2 && it[0] in LAYOUT_KEYS && ClockSettings.Mode.entries.any { m -> m.key == it[1] } } == true

    const val DATE_SHOW = "date_show"             // Boolean
    const val DATE_PATTERN = "date_pattern"       // SimpleDateFormat pattern, "" = stock
    const val DATE_CAPS = "date_caps"             // Boolean
    const val DATE_FONT = "date_font"             // stock | clock
    const val DATE_SIZE = "date_size"             // % 80..160
    const val DATE_COLOR_MODE = "date_color_mode" // stock | clock | custom
    const val DATE_COLOR = "date_color"           // ARGB int
    val DATE_KEYS = setOf(DATE_SHOW, DATE_PATTERN, DATE_CAPS, DATE_FONT, DATE_SIZE, DATE_COLOR_MODE, DATE_COLOR)

    // Bottom text. Stored under the old help_* names so settings survive the rename.
    const val BOTTOM_MODE = "help_mode"           // stock | custom | charging
    const val BOTTOM_TEXT = "help_text"           // String, the custom idle line
    const val BOTTOM_COLOR = "help_color"         // RGB int; absent = stock
    const val BOTTOM_OPACITY = "help_opacity"     // % 10..100
    const val BOTTOM_FONT = "help_font"           // FontSpec.encode(); absent = stock
    const val BOTTOM_WEIGHT = "help_weight"       // 100..900; absent = stock
    const val BOTTOM_SIZE = "help_size"           // % 70..160
    const val BOTTOM_CAPS = "help_caps"           // Boolean
    val BOTTOM_KEYS = setOf(BOTTOM_MODE, BOTTOM_TEXT, BOTTOM_COLOR, BOTTOM_OPACITY, BOTTOM_FONT, BOTTOM_WEIGHT, BOTTOM_SIZE, BOTTOM_CAPS)

    const val F_SB_CLOCK = "sb_clock"
    const val F_BOTTOM_TEXT = "bottom_text"
    const val F_DEBUG_BOGUS = "debug_bogus"
    const val F_CLOCK_WALLPAPER = "clock_wallpaper"
    const val F_CLOCK_LIST = "clock_list"
    const val F_CLOCK_CREATE = "clock_create"
    const val F_CLOCK_DRAW = "clock_draw"
    const val F_CLOCK_DEPTH = "clock_depth"
    const val F_WIDGET_AREA = "widget_area"
    const val F_CLOCK_LAYOUT = "clock_layout"
    const val F_NOTIF_TOP = "notif_top"
    const val F_STOCK_EDITOR = "stock_editor"
    const val F_DATE = "date"
    const val F_AOD_GLIDE = "aod_glide"
}
