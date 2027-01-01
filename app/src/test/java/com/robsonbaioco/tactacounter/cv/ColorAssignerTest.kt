package com.robsonbaioco.tactacounter.cv

import com.robsonbaioco.tactacounter.model.TactaColor
import org.junit.Assert.assertEquals
import org.junit.Test

class ColorAssignerTest {
    @Test fun canonicalPaletteNamesRemainInSourceOrder() {
        assertEquals(listOf(TactaColor.ORANGE, TactaColor.YELLOW, TactaColor.GREEN, TactaColor.BLUE, TactaColor.PURPLE, TactaColor.PINK), TactaColor.entries)
    }
}
