package com.tomasalmeida.tactacounter.data

import org.junit.Assert.assertEquals
import org.junit.Test

class PhotoLoaderSizingTest {
    @Test fun decodeSampleKeepsLargestSideAtOrBelowWorkingLimit() {
        assertEquals(1, sampleSizeForLongestSide(2400))
        assertEquals(2, sampleSizeForLongestSide(4096))
        assertEquals(4, sampleSizeForLongestSide(7000))
    }
}
