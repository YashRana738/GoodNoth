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

    const val CLOCK_COLOR_MODE = "clock_color_mode" // default | custom | monet
    const val CLOCK_COLOR = "clock_color"           // ARGB int
    const val CLOCK_ALPHA = "clock_alpha"           // 0..100
    const val CLOCK_COLOR_AOD = "clock_color_aod"   // follow | white
    const val CLOCK_SCALE = "clock_scale"           // Float 0.5..3, x Nothing's size
    const val CLOCK_DX = "clock_dx"                 // Float -0.5..0.5, fraction of screen width
    const val CLOCK_DY = "clock_dy"                 // Float -0.5..0.5, fraction of screen height
    const val CLOCK_FONT = "clock_font"             // FontSpec.encode()
    const val CLOCK_WEIGHT = "clock_weight"         // 100..900
    const val CLOCK_WARP = "clock_warp"             // Boolean
    const val CLOCK_GAP = "clock_gap"               // dp 0..48
    const val CLOCK_ANIM = "clock_anim"             // none | slide | fade | roll
    const val HIDE_WIDGETS = "hide_widgets"         // auto | on | off
    val CLOCK_KEYS = setOf(
        CLOCK_COLOR_MODE, CLOCK_COLOR, CLOCK_ALPHA, CLOCK_COLOR_AOD,
        CLOCK_SCALE, CLOCK_DX, CLOCK_DY, CLOCK_FONT, CLOCK_WEIGHT, CLOCK_WARP, CLOCK_GAP, CLOCK_ANIM, HIDE_WIDGETS,
    )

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
}
