package com.example

import com.example.data.model.ExpenseCategory
import com.example.data.model.TaskPriority
import com.example.util.Formatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MufakkiratiUnitTest {

    @Test
    fun dateValidationAcceptsValidIsoAndRejectsInvalid() {
        assertTrue(Formatters.isValidIsoDate("2026-12-21"))
        assertFalse(Formatters.isValidIsoDate("21-12-2026"))
        assertFalse(Formatters.isValidIsoDate("2026-13-01"))
        assertFalse(Formatters.isValidIsoDate("not-a-date"))
    }

    @Test
    fun millisIsoRoundTripMatchesExpectedDate() {
        val iso = "2026-05-14"
        val millis = Formatters.isoToMillis(iso)!!
        assertEquals(iso, Formatters.millisToIso(millis))
    }

    @Test
    fun formatAmountFormatsDecimalsAndThousandsCleanly() {
        assertEquals("45.5", Formatters.formatAmount(45.5))
        assertEquals("1,250", Formatters.formatAmount(1250.0))
        assertEquals("1,250.75", Formatters.formatAmount(1250.75))
    }

    @Test
    fun wireEnumParsersFallBackSafely() {
        assertEquals(TaskPriority.HIGH, TaskPriority.fromWire("HIGH"))
        assertEquals(TaskPriority.MEDIUM, TaskPriority.fromWire("UNKNOWN"))
        assertEquals(ExpenseCategory.FOOD, ExpenseCategory.fromWire("food"))
        assertEquals(ExpenseCategory.OTHER, ExpenseCategory.fromWire("invalid"))
    }
}
