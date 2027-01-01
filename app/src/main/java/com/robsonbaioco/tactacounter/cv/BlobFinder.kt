package com.robsonbaioco.tactacounter.cv

import kotlin.math.max
import kotlin.math.sqrt

/** Connected bright candidate with position and shape metrics. */
data class BrightBlob(
    val x: Float,
    val y: Float,
    val area: Int,
    val radius: Float,
    val elongation: Float,
    val fill: Float,
    val peak: Int,
)

/** Parameters for one adaptive-threshold candidate pass. */
data class BlobParams(val win: Int, val delta: Float, val minWhite: Float, val maxArea: Int)

/** Finds bright blobs by adaptive local thresholding and 8-connected component labeling. */
fun findBrightBlobs(planes: Planes, params: BlobParams): List<BrightBlob> {
    require(params.win >= 0 && params.maxArea > 0)
    val width = planes.width
    val height = planes.height
    val count = width * height
    val means = boxMean(planes.white, width, height, params.win)
    val mask = ByteArray(count)
    for (index in 0 until count) {
        val white = planes.white[index].unsigned()
        if (white >= params.minWhite && white > means[index] + params.delta) mask[index] = 1
    }

    val blobs = mutableListOf<BrightBlob>()
    val stack = IntArray(count)
    for (start in 0 until count) {
        if (mask[start].toInt() != 1) continue
        var stackSize = 0
        stack[stackSize++] = start
        mask[start] = 2
        var area = 0
        var sumX = 0.0
        var sumY = 0.0
        var sumXX = 0.0
        var sumYY = 0.0
        var sumXY = 0.0
        var peak = 0
        var minX = width
        var maxX = 0
        var minY = height
        var maxY = 0
        var tooBig = false

        while (stackSize > 0) {
            val index = stack[--stackSize]
            val x = index % width
            val y = index / width
            area++
            if (area > params.maxArea) tooBig = true
            sumX += x
            sumY += y
            sumXX += x.toDouble() * x
            sumYY += y.toDouble() * y
            sumXY += x.toDouble() * y
            peak = max(peak, planes.white[index].unsigned())
            minX = minOf(minX, x)
            maxX = maxOf(maxX, x)
            minY = minOf(minY, y)
            maxY = maxOf(maxY, y)

            for (dy in -1..1) {
                val nextY = y + dy
                if (nextY !in 0 until height) continue
                for (dx in -1..1) {
                    val nextX = x + dx
                    if (nextX !in 0 until width) continue
                    val next = nextY * width + nextX
                    if (mask[next].toInt() == 1) {
                        mask[next] = 2
                        stack[stackSize++] = next
                    }
                }
            }
        }
        if (tooBig) continue

        val centerX = sumX / area
        val centerY = sumY / area
        val varianceXX = sumXX / area - centerX * centerX + 1.0 / 12.0
        val varianceYY = sumYY / area - centerY * centerY + 1.0 / 12.0
        val covarianceXY = sumXY / area - centerX * centerY
        val trace = varianceXX + varianceYY
        val determinant = varianceXX * varianceYY - covarianceXY * covarianceXY
        val discriminant = sqrt(max(0.0, trace * trace / 4.0 - determinant))
        val eigenvalue1 = trace / 2.0 + discriminant
        val eigenvalue2 = max(1e-6, trace / 2.0 - discriminant)
        blobs += BrightBlob(
            x = (centerX + 0.5).toFloat(),
            y = (centerY + 0.5).toFloat(),
            area = area,
            radius = sqrt(area / Math.PI).toFloat(),
            elongation = sqrt(eigenvalue1 / eigenvalue2).toFloat(),
            fill = (area.toDouble() / ((maxX - minX + 1) * (maxY - minY + 1))).toFloat(),
            peak = peak,
        )
    }
    return blobs
}
