package com.tomasalmeida.tactacounter.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ScoreStateTest {
    @Test
    fun rankingUsesSharedPositionsAndPaletteOrderForTies() {
        val points = listOf(
            PointMark(1, 0f, 0f, TactaColor.YELLOW),
            PointMark(2, 1f, 0f, TactaColor.ORANGE),
            PointMark(3, 2f, 0f, TactaColor.GREEN),
            PointMark(4, 3f, 0f, TactaColor.ORANGE),
            PointMark(5, 4f, 0f, TactaColor.YELLOW),
        )

        val scores = rankScores(points)

        assertEquals(
            listOf(
                ScoreEntry(TactaColor.ORANGE, 2, 1),
                ScoreEntry(TactaColor.YELLOW, 2, 1),
                ScoreEntry(TactaColor.GREEN, 1, 3),
            ),
            scores,
        )
    }

    @Test
    fun editingRecomputesScoresAfterLastColorPointRemoved() {
        val state = ScoreState()
            .add(10f, 20f, TactaColor.ORANGE)
            .add(30f, 40f, TactaColor.BLUE)

        val edited = state.remove(state.points.last().id)

        assertEquals(listOf(ScoreEntry(TactaColor.ORANGE, 1, 1)), rankScores(edited.points))
    }

    @Test
    fun addRecolorRemoveAndUndoRestorePreviousPoints() {
        val empty = ScoreState()
        val added = empty.add(10f, 20f, TactaColor.ORANGE)
        val id = added.points.single().id
        val recolored = added.recolor(id, TactaColor.PURPLE)
        val removed = recolored.remove(id)

        assertTrue(removed.points.isEmpty())
        assertEquals(recolored.points, removed.undo().points)
        assertEquals(added.points, removed.undo().undo().points)
        assertEquals(empty.points, removed.undo().undo().undo().points)
    }

    @Test
    fun pointAddedToDetectedPointsGetsItsOwnId() {
        val detected = ScoreState(listOf(PointMark(1, 0f, 0f, TactaColor.ORANGE)))

        val added = detected.add(10f, 10f, TactaColor.BLUE)

        assertEquals(listOf(1L, 2L), added.points.map { it.id })
    }

    @Test
    fun undoHistoryIsLimitedTo200Snapshots() {
        val state = (1..201).fold(ScoreState()) { current, index ->
            current.add(index.toFloat(), 0f, TactaColor.ORANGE)
        }

        assertEquals(200, state.history.size)
        val afterUndoingAllSavedSnapshots = (1..200).fold(state) { current, _ -> current.undo() }
        assertEquals(1, afterUndoingAllSavedSnapshots.points.size)
    }
}
