package com.zenflow.app.core.util

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlanningInputTest {
    @Test fun optionalDeadline() {
        assertTrue(validDeadline(""))
        assertTrue(validDeadline("2028-02-29"))
        assertFalse(validDeadline("2027-02-29"))
        assertFalse(validDeadline("2027-1-05"))
    }

    @Test fun sameDayBlocks() {
        assertTrue(validTimeBlock("00:00", "00:01"))
        assertFalse(validTimeBlock("12:00", "12:00"))
        assertFalse(validTimeBlock("23:00", "01:00"))
        assertFalse(validTimeBlock("24:00", "25:00"))
    }
}
