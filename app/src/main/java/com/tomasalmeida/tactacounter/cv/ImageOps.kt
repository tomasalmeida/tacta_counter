package com.tomasalmeida.tactacounter.cv

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

/** Area-average downscale to at most [maxSide] on the longest edge; never enlarges an image. */
fun limitSize(image: RgbaImage, maxSide: Int = 2400): RgbaImage {
    require(maxSide > 0)
    val factor = max(image.width, image.height).toDouble() / maxSide
    if (factor <= 1.0) return image

    val width = (image.width / factor).roundToInt().coerceAtLeast(1)
    val height = (image.height / factor).roundToInt().coerceAtLeast(1)
    val output = ByteArray(width * height * 4)
    for (y in 0 until height) {
        val y0 = floor(y * factor).toInt()
        val y1 = min(image.height, max(y0 + 1, floor((y + 1) * factor).toInt()))
        for (x in 0 until width) {
            val x0 = floor(x * factor).toInt()
            val x1 = min(image.width, max(x0 + 1, floor((x + 1) * factor).toInt()))
            var red = 0L
            var green = 0L
            var blue = 0L
            for (sourceY in y0 until y1) {
                var offset = (sourceY * image.width + x0) * 4
                for (sourceX in x0 until x1) {
                    red += image.pixels[offset].unsigned()
                    green += image.pixels[offset + 1].unsigned()
                    blue += image.pixels[offset + 2].unsigned()
                    offset += 4
                }
            }
            val count = (y1 - y0) * (x1 - x0)
            val target = (y * width + x) * 4
            output[target] = (red.toDouble() / count).roundToInt().toByte()
            output[target + 1] = (green.toDouble() / count).roundToInt().toByte()
            output[target + 2] = (blue.toDouble() / count).roundToInt().toByte()
            output[target + 3] = 0xFF.toByte()
        }
    }
    return RgbaImage(width, height, output)
}

/** White-balance against the brightest near-neutral pixels, which are card dots and outlines. */
fun whiteBalance(image: RgbaImage): RgbaImage {
    val pixelCount = image.width * image.height
    val histogram = IntArray(256)
    for (pixel in 0 until pixelCount) {
        val offset = pixel * 4
        val minimum = minOf(
            image.pixels[offset].unsigned(),
            image.pixels[offset + 1].unsigned(),
            image.pixels[offset + 2].unsigned(),
        )
        histogram[minimum]++
    }

    var threshold = 255
    var accumulated = 0
    while (threshold > 0) {
        accumulated += histogram[threshold]
        if (accumulated >= pixelCount * 0.01) break
        threshold--
    }

    var redSum = 0L
    var greenSum = 0L
    var blueSum = 0L
    var references = 0
    for (pixel in 0 until pixelCount) {
        val offset = pixel * 4
        val red = image.pixels[offset].unsigned()
        val green = image.pixels[offset + 1].unsigned()
        val blue = image.pixels[offset + 2].unsigned()
        if (minOf(red, green, blue) >= threshold && maxOf(red, green, blue) < 255) {
            redSum += red
            greenSum += green
            blueSum += blue
            references++
        }
    }
    if (references < 50) return image

    val meanRed = redSum.toDouble() / references
    val meanGreen = greenSum.toDouble() / references
    val meanBlue = blueSum.toDouble() / references
    val reference = maxOf(meanRed, meanGreen, meanBlue)
    val redGain = reference / meanRed
    val greenGain = reference / meanGreen
    val blueGain = reference / meanBlue

    val output = ByteArray(image.pixels.size)
    for (offset in image.pixels.indices step 4) {
        output[offset] = (image.pixels[offset].unsigned() * redGain).roundToInt().coerceIn(0, 255).toByte()
        output[offset + 1] = (image.pixels[offset + 1].unsigned() * greenGain).roundToInt().coerceIn(0, 255).toByte()
        output[offset + 2] = (image.pixels[offset + 2].unsigned() * blueGain).roundToInt().coerceIn(0, 255).toByte()
        output[offset + 3] = 0xFF.toByte()
    }
    return RgbaImage(image.width, image.height, output)
}

/** Calculates whiteness, hue, chroma, and value planes for every pixel. */
fun computePlanes(image: RgbaImage): Planes {
    val count = image.width * image.height
    val white = ByteArray(count)
    val hue = IntArray(count)
    val chroma = ByteArray(count)
    val value = ByteArray(count)
    for (pixel in 0 until count) {
        val offset = pixel * 4
        val red = image.pixels[offset].unsigned()
        val green = image.pixels[offset + 1].unsigned()
        val blue = image.pixels[offset + 2].unsigned()
        val minimum = minOf(red, green, blue)
        val maximum = maxOf(red, green, blue)
        white[pixel] = minimum.toByte()
        chroma[pixel] = (maximum - minimum).toByte()
        value[pixel] = maximum.toByte()
        hue[pixel] = rgbHue(red, green, blue)
    }
    return Planes(image.width, image.height, image, white, hue, chroma, value)
}

/** Mean over a clipped square neighborhood, calculated with a summed-area table. */
fun boxMean(source: ByteArray, width: Int, height: Int, radius: Int): FloatArray {
    require(width > 0 && height > 0 && radius >= 0)
    require(source.size == width * height)
    val integralWidth = width + 1
    val integral = DoubleArray(integralWidth * (height + 1))
    for (y in 0 until height) {
        var rowSum = 0.0
        for (x in 0 until width) {
            rowSum += source[y * width + x].unsigned()
            integral[(y + 1) * integralWidth + x + 1] = integral[y * integralWidth + x + 1] + rowSum
        }
    }

    val output = FloatArray(width * height)
    for (y in 0 until height) {
        val top = max(0, y - radius)
        val bottom = min(height, y + radius + 1)
        for (x in 0 until width) {
            val left = max(0, x - radius)
            val right = min(width, x + radius + 1)
            val sum = integral[bottom * integralWidth + right] -
                integral[top * integralWidth + right] -
                integral[bottom * integralWidth + left] +
                integral[top * integralWidth + left]
            output[y * width + x] = (sum / ((bottom - top) * (right - left))).toFloat()
        }
    }
    return output
}

internal fun Byte.unsigned(): Int = toInt() and 0xFF

private fun rgbHue(red: Int, green: Int, blue: Int): Int {
    val maximum = maxOf(red, green, blue)
    val minimum = minOf(red, green, blue)
    val difference = maximum - minimum
    if (difference == 0) return 0
    val raw = when (maximum) {
        red -> ((green - blue).toDouble() / difference) % 6.0
        green -> (blue - red).toDouble() / difference + 2.0
        else -> (red - green).toDouble() / difference + 4.0
    }
    var degrees = raw * 60.0
    if (degrees < 0.0) degrees += 360.0
    return degrees.roundToInt() % 360
}
