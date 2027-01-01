package com.robsonbaioco.tactacounter.cv

import com.robsonbaioco.tactacounter.model.TactaColor
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class DetectedPoint(val x: Float, val y: Float, val radius: Float, val hue: Int)
data class DetectionResult(val width: Int, val height: Int, val typicalRadius: Float, val points: List<DetectedPoint>, val colors: List<TactaColor>)

/** Finds white point centers surrounded by a continuous, saturated player-color ring. */
fun detectPoints(source: RgbaImage): DetectionResult {
    val image = whiteBalance(limitSize(source, 2400))
    val planes = computePlanes(image)
    val scale = max(image.width, image.height) / 1600f
    val params = BlobParams((10 * scale).roundToInt(), 25f, 100f, (600 * scale * scale).roundToInt().coerceAtLeast(8))
    val loose = findBrightBlobs(planes, params).filter { it.area >= 3 && it.elongation <= 1.8f && it.fill >= .5f }
    if (loose.isEmpty()) return DetectionResult(image.width, image.height, 2 * scale, emptyList(), emptyList())
    val roughPeak = loose.map { it.peak }.sorted()[(loose.size * .9).toInt().coerceAtMost(loose.lastIndex)].toFloat()
    val typical = loose.filter { it.peak >= .6f * roughPeak }
    val rawRadius = (if (typical.isNotEmpty()) typical else loose).map { it.radius }.sorted()[(if (typical.isNotEmpty()) typical.size else loose.size) / 2]
    val radius = rawRadius.coerceAtLeast(1f)
    val strict = findBrightBlobs(planes, params.copy(delta = 50f, minWhite = .8f * roughPeak))
    val candidates = (loose + strict).filter { it.area >= 2 && it.radius <= radius * 2.5f }
        .distinctBy { "${it.x.roundToInt()}:${it.y.roundToInt()}" }
        .filter { it.radius in (radius * .55f)..(radius * 1.7f) && it.peak >= .5f * roughPeak }
    val accepted = candidates.mapNotNull { blob ->
        val stats = ringStats(planes, blob.x, blob.y, radius)
        if (stats.first < .4 || stats.second < 25) null else DetectedPoint(blob.x, blob.y, blob.radius, stats.third)
    }
    val kept = mutableListOf<DetectedPoint>()
    for (point in accepted.sortedByDescending { it.radius }) {
        if (kept.none { (it.x - point.x) * (it.x - point.x) + (it.y - point.y) * (it.y - point.y) < (2 * radius) * (2 * radius) }) kept += point
    }
    return DetectionResult(image.width, image.height, radius, kept, assignColors(kept))
}

private fun ringStats(p: Planes, x: Float, y: Float, r: Float): Triple<Double, Double, Int> {
    var n = 0; var colored = 0; var chroma = 0.0
    val hues = IntArray(360)
    val from = r + max(1f, .35f * r); val to = r + max(2f, .9f * r)
    val steps = (2 * PI * to).roundToInt().coerceAtLeast(32)
    val radialSteps = max(2, (to - from).roundToInt() + 1)
    for (radial in 0 until radialSteps) {
        val rho = from + (to - from) * radial / max(1, radialSteps - 1)
        for (a in 0 until steps) {
            val angle = 2 * PI * a / steps
            val px = (x + rho * cos(angle)).roundToInt().coerceIn(0, p.width - 1)
            val py = (y + rho * sin(angle)).roundToInt().coerceIn(0, p.height - 1)
            val i = py * p.width + px
            n++
            val c = p.chroma[i].unsigned()
            if (c >= 14 && p.value[i].unsigned() < 250) { colored++; chroma += c; hues[p.hue[i]]++ }
        }
    }
    val hue = hues.indices.maxByOrNull { hues[it] } ?: 0
    return Triple(colored.toDouble() / n.coerceAtLeast(1), chroma / colored.coerceAtLeast(1), hue)
}
