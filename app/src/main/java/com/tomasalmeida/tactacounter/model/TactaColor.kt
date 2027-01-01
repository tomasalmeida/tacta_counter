package com.tomasalmeida.tactacounter.model

import androidx.annotation.StringRes
import com.tomasalmeida.tactacounter.R

/** Canonical Tacta player colors, in the source app's tie-break and picker order. */
enum class TactaColor(
    @StringRes val nameRes: Int,
    val hue: Int,
    val spread: Int,
    /** Packed opaque ARGB value used only when drawing this color. */
    val rgb: Int,
) {
    ORANGE(R.string.color_orange, 8, 15, 0xFFEC5432.toInt()),
    YELLOW(R.string.color_yellow, 38, 12, 0xFFF5AA28.toInt()),
    GREEN(R.string.color_green, 85, 20, 0xFF6EBE46.toInt()),
    BLUE(R.string.color_blue, 210, 20, 0xFF5096E6.toInt()),
    PURPLE(R.string.color_purple, 265, 35, 0xFF825AD2.toInt()),
    PINK(R.string.color_pink, 338, 15, 0xFFEB50A0.toInt()),
}
