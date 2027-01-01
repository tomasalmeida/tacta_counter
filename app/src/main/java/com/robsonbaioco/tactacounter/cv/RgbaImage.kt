package com.robsonbaioco.tactacounter.cv

/** Packed RGBA pixels in row-major order. This type has no Android dependencies. */
data class RgbaImage(val width: Int, val height: Int, val pixels: ByteArray) {
    init {
        require(width > 0 && height > 0) { "Image dimensions must be positive" }
        require(pixels.size == width * height * 4) { "Expected width * height * 4 RGBA bytes" }
    }
}

/** Per-pixel detector channels calculated once and shared by all detection passes. */
data class Planes(
    val width: Int,
    val height: Int,
    val rgba: RgbaImage,
    val white: ByteArray,
    val hue: IntArray,
    val chroma: ByteArray,
    val value: ByteArray,
)
