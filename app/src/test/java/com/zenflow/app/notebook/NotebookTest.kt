package com.zenflow.app.notebook

import com.zenflow.app.data.local.dao.*
import com.zenflow.app.data.repository.*
import com.zenflow.app.ui.notebook.quickItems
import kotlinx.serialization.encodeToString
import org.junit.Assert.*
import org.junit.Test

class NotebookTest {
    private val entry = MoneyEntry("a", "2026-05-20", "1.00", "USD", true, "Pay")

    @Test fun pasteLines() {
        assertEquals(listOf("Milk", "Tea"), quickItems("  Milk\r\n\n Tea  "))
    }

    @Test fun preciseNetByCurrency() {
        val totals = monthlyTotals(listOf(entry, entry.copy(id = "b", income = false, amount = "0.90"),
            entry.copy(id = "c", currency = "EUR")))
        assertEquals("0.10", totals.getValue("USD").net.toPlainString())
        assertEquals("1.00", totals.getValue("EUR").net.toPlainString())
        assertNull(moneyValue("1.234", "USD"))
        assertNull(moneyValue("-1", "USD"))
        assertNull(moneyValue("2.1", "JPY"))
    }

    @Test fun backupRoundTrip() {
        val dto = ZenFlowBackupDto(12, money = listOf(entry), lists = listOf(NamedList("Course")),
            majorTodos = listOf(MajorTodoBackupDto("q", "Read", category = "Course", status = "Started")))
        val json = BackupFormat.json
        assertEquals(dto, BackupFormat.validate(json.encodeToString(dto)))
        val bad = dto.copy(money = listOf(entry.copy(amount = "NaN")))
        assertTrue(runCatching { BackupFormat.validate(json.encodeToString(bad)) }.isFailure)
    }
}
