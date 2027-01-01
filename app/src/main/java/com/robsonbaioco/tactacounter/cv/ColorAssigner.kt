package com.robsonbaioco.tactacounter.cv

import com.robsonbaioco.tactacounter.model.TactaColor

/** Assigns detected ring hues to the closest canonical Tacta palette entries. */
fun assignColors(points: List<DetectedPoint>): List<TactaColor> {
    if (points.isEmpty()) return emptyList()
    val assigned = points.map { point ->
        TactaColor.entries.minWith(compareBy<TactaColor> { circularHueDistance(point.hue, it.hue).toDouble() / it.spread }.thenBy { it.ordinal })
    }
    val counts = assigned.groupingBy { it }.eachCount()
    return TactaColor.entries.filter { counts.getOrDefault(it, 0) >= maxOf(4, (points.size * .03).toInt()) }
}

private fun circularHueDistance(a: Int, b: Int): Int = minOf(kotlin.math.abs(a - b), 360 - kotlin.math.abs(a - b))
