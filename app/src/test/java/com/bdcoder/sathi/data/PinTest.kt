package com.bdcoder.sathi.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinTest {
    @Test fun rightAndWrongPin() {
        val h = Pin.hash("4821")
        assertTrue(Pin.matches(h, "4821"))
        assertFalse(Pin.matches(h, "4822"))
        assertFalse(Pin.matches("", "4821"))
        assertFalse(h.contains("4821"))
    }

    @Test fun sameDigitsGiveDifferentHashes() = assertNotEquals(Pin.hash("1111"), Pin.hash("1111"))

    @Test fun banglaDigitsWork() = assertEquals("4821", Pin.clean("৪৮২১"))
}
