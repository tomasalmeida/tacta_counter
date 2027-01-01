package com.tomasalmeida.tactacounter.model

/** One white point visible in the board photo, with coordinates in working-image pixels. */
data class PointMark(
    val id: Long,
    val x: Float,
    val y: Float,
    val color: TactaColor,
)

/** A color's current score and competition rank. Ties share a rank. */
data class ScoreEntry(
    val color: TactaColor,
    val score: Int,
    val rank: Int,
)

/** Immutable point list and bounded snapshots used to undo corrections. */
data class ScoreState(
    val points: List<PointMark> = emptyList(),
    val history: List<List<PointMark>> = emptyList(),
    private val nextId: Long = (points.maxOfOrNull { it.id } ?: 0L) + 1,
) {
    fun add(x: Float, y: Float, color: TactaColor): ScoreState =
        record(points + PointMark(nextId, x, y, color)).copy(nextId = nextId + 1)

    fun recolor(id: Long, color: TactaColor): ScoreState {
        val point = points.firstOrNull { it.id == id } ?: return this
        if (point.color == color) return this
        return record(points.map { if (it.id == id) it.copy(color = color) else it })
    }

    fun remove(id: Long): ScoreState {
        if (points.none { it.id == id }) return this
        return record(points.filterNot { it.id == id })
    }

    fun undo(): ScoreState {
        val previous = history.lastOrNull() ?: return this
        return copy(points = previous, history = history.dropLast(1))
    }

    private fun record(nextPoints: List<PointMark>): ScoreState {
        val nextHistory = (history + listOf(points)).takeLast(MAX_UNDO_SNAPSHOTS)
        return copy(points = nextPoints, history = nextHistory)
    }

    private companion object {
        const val MAX_UNDO_SNAPSHOTS = 200
    }
}

/** Scores present colors, sorts by score then palette order, and assigns shared competition ranks. */
fun rankScores(points: List<PointMark>): List<ScoreEntry> {
    val counts = points.groupingBy(PointMark::color).eachCount()
    val sorted = TactaColor.entries
        .mapNotNull { color -> counts[color]?.let { color to it } }
        .sortedWith(compareByDescending<Pair<TactaColor, Int>> { it.second }.thenBy { it.first.ordinal })

    return sorted.mapIndexed { index, (color, score) ->
        val rank = if (index > 0 && sorted[index - 1].second == score) {
            sorted.indexOfFirst { it.second == score } + 1
        } else {
            index + 1
        }
        ScoreEntry(color, score, rank)
    }
}
