package com.robsonbaioco.tactacounter.cv

import com.robsonbaioco.tactacounter.model.TactaColor
import org.junit.Assert.assertEquals
import org.junit.Test

class ColorAssignerTest {
    @Test fun purpleAndPinkRemainSeparatePaletteCandidates() {
        val points = List(12) { DetectedPoint(it.toFloat(), 0f, 2f, 295) } +
            List(12) { DetectedPoint(it.toFloat(), 1f, 2f, 338) }
        assertEquals(listOf(TactaColor.PURPLE, TactaColor.PINK), assignColors(points))
    }
}
