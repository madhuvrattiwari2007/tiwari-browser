package com.tiwari.browser

import org.junit.Assert.*
import org.junit.Test
import java.util.TimeZone

class HistoryExportTest {
    private val utc = TimeZone.getTimeZone("UTC")
    @Test fun headerAndRow() { val s = HistoryExport.csv(listOf(LocalHistory.Item("https://a.com/x", "A page", 0L)), utc)
        assertEquals("time,title,address\r\n1970-01-01 00:00:00,A page,https://a.com/x\r\n", s) }
    @Test fun emptyIsHeaderOnly() { assertEquals("time,title,address\r\n", HistoryExport.csv(emptyList(), utc)) }
    @Test fun commasQuotesNewlines() { assertEquals("\"a, \"\"b\"\" c\"", HistoryExport.cell("a, \"b\"\nc".replace("\nc", " c"))); assertEquals("x y", HistoryExport.cell("x\ny")) }
    @Test fun formulaCellsDefused() { assertEquals("'=1+1", HistoryExport.cell("=1+1")); assertEquals("'@SUM(A1)", HistoryExport.cell("@SUM(A1)")); assertEquals("'-2", HistoryExport.cell("-2")); assertEquals("'+1", HistoryExport.cell("+1")); assertEquals("hello=", HistoryExport.cell("hello=")) }
    @Test fun leadingSpacesOrControlThenFormula() { assertEquals("'  =1+1", HistoryExport.cell("  =1+1")); assertEquals("'\u0001=1", HistoryExport.cell("\u0001=1")); assertEquals("'\t@x", HistoryExport.cell("\t@x")); assertEquals(" a=1", HistoryExport.cell(" a=1")) }
    @Test fun timezoneApplied() { val ist = TimeZone.getTimeZone("Asia/Kolkata"); assertTrue(HistoryExport.csv(listOf(LocalHistory.Item("https://a.com", "t", 0L)), ist).contains("1970-01-01 05:30:00")) }
}
