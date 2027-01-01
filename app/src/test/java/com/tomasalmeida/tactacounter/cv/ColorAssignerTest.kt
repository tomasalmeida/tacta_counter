package com.tomasalmeida.tactacounter.cv

import com.tomasalmeida.tactacounter.model.TactaColor
import org.junit.Assert.assertEquals
import org.junit.Test

class ColorAssignerTest {
    @Test fun canonicalPaletteNamesRemainInSourceOrder() {
        assertEquals(listOf(TactaColor.ORANGE, TactaColor.YELLOW, TactaColor.GREEN, TactaColor.BLUE, TactaColor.PURPLE, TactaColor.PINK), TactaColor.entries)
    }

    @Test fun allSixColorsAreNamed() {
        val points = TactaColor.entries.flatMap { color -> points(color.hue, 4) }

        assertEquals(TactaColor.entries.flatMap { color -> List(4) { color } }, assignColors(points))
    }

    // Pins the 1.5 minimum peak mass: the web app's 4 would turn the two pink points yellow.
    @Test fun twoPointsAreEnoughToFormAColor() {
        val colors = assignColors(points(38, 5) + points(85, 5) + points(338, 2))

        assertEquals(List(5) { TactaColor.YELLOW } + List(5) { TactaColor.GREEN } + List(2) { TactaColor.PINK }, colors)
    }

    @Test fun aSingleStrayPointJoinsTheNearestColor() {
        val colors = assignColors(points(38, 5) + points(85, 5) + points(338, 1))

        assertEquals(List(5) { TactaColor.YELLOW } + List(5) { TactaColor.GREEN } + TactaColor.YELLOW, colors)
    }

    @Test fun aLoneBluePointIsBlue() {
        assertEquals(listOf(TactaColor.BLUE), assignColors(points(210, 1)))
    }

    @Test fun oneBlueAndOneGreenPointKeepTheirColors() {
        assertEquals(listOf(TactaColor.BLUE, TactaColor.GREEN), assignColors(points(205, 1) + points(90, 1)))
    }

    @Test fun purpleAndPinkSharingOneHuePeakAreSplit() {
        val colors = assignColors(points(312, 10) + points(320, 10))

        assertEquals(List(10) { TactaColor.PURPLE } + List(10) { TactaColor.PINK }, colors)
    }

    @Test fun theLastGroupIsStillSplitAfterAnEarlierSplit() {
        val colors = assignColors(points(18, 10) + points(26, 10) + points(312, 10) + points(320, 10))

        val expected = listOf(TactaColor.ORANGE, TactaColor.YELLOW, TactaColor.PURPLE, TactaColor.PINK)
        assertEquals(expected.flatMap { color -> List(10) { color } }, colors)
    }

    private fun points(hue: Int, count: Int) = List(count) {
        val blob = BrightBlob(0f, 0f, 10, 2f, 1f, 1f, 200)
        Candidate(blob, RingStats(1.0, 1.0, intArrayOf(0, 0, 0), hue.toDouble(), 150.0, 200.0, 100.0))
    }
}
