package com.tomasalmeida.tactacounter.data

import org.junit.Assert.assertEquals
import org.junit.Test

class PhotoLoaderSizingTest {
    @Test fun decodeSampleNeverGoesBelowTheWorkingSize() {
        assertEquals(1, sampleSizeForLongestSide(1600))
        assertEquals(1, sampleSizeForLongestSide(2400))
        assertEquals(1, sampleSizeForLongestSide(4032))
        assertEquals(1, sampleSizeForLongestSide(4799))
        assertEquals(2, sampleSizeForLongestSide(4800))
        assertEquals(2, sampleSizeForLongestSide(7000))
        assertEquals(4, sampleSizeForLongestSide(9600))
    }
}
