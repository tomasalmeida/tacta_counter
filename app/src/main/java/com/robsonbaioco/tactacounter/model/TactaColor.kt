package com.robsonbaioco.tactacounter.model

/** Canonical Tacta player colors, in the source app's tie-break and picker order. */
enum class TactaColor(
    val label: String,
    val hue: Int,
    val spread: Int,
    /** Packed opaque ARGB value used only when drawing this color. */
    val rgb: Int,
) {
    ORANGE("Laranja", 8, 15, 0xFFEC5432.toInt()),
    YELLOW("Amarelo", 38, 12, 0xFFF5AA28.toInt()),
    GREEN("Verde", 85, 20, 0xFF6EBE46.toInt()),
    BLUE("Azul", 210, 20, 0xFF5096E6.toInt()),
    PURPLE("Roxo", 265, 35, 0xFF825AD2.toInt()),
    PINK("Rosa", 338, 15, 0xFFEB50A0.toInt()),
}
