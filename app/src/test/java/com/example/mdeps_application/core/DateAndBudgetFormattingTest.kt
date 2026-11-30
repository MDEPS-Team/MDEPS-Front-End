package com.example.mdeps_application.core

import com.example.mdeps_application.ui.formatRelativeUpdatedAt
import java.io.File
import java.text.SimpleDateFormat
import java.time.Instant
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import javax.xml.parsers.DocumentBuilderFactory
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.w3c.dom.Element

class DateAndBudgetFormattingTest {
    private lateinit var originalLocale: Locale
    private lateinit var originalTimeZone: TimeZone
    private val instant = Instant.parse("2026-11-30T15:45:00Z").toEpochMilli()

    @Before
    fun setLocaleAndTimeZone() {
        originalLocale = Locale.getDefault()
        originalTimeZone = TimeZone.getDefault()
        Locale.setDefault(Locale.UK)
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
    }

    @After
    fun restoreLocaleAndTimeZone() {
        Locale.setDefault(originalLocale)
        TimeZone.setDefault(originalTimeZone)
    }

    @Test
    fun `updated time uses local time zone`() {
        TimeZone.setDefault(TimeZone.getTimeZone("America/Lima"))
        assertEquals("10:45", formatRelativeUpdatedAt(instant))
    }

    @Test
    fun `updated time supports fractional hour offsets`() {
        TimeZone.setDefault(TimeZone.getTimeZone("Asia/Kolkata"))
        assertEquals("21:15", formatRelativeUpdatedAt(instant))
    }

    @Test
    fun `updated time uses locale clock convention`() {
        Locale.setDefault(Locale.US)
        assertEquals("3:45 PM", formatRelativeUpdatedAt(instant).replace('\u202f', ' ').replace('\u00a0', ' '))
    }

    @Test
    fun `updated time handles epoch and pre epoch timestamps`() {
        assertEquals("00:00", formatRelativeUpdatedAt(0))
        assertEquals("23:59", formatRelativeUpdatedAt(-60_000))
    }

    // Governance renders date and budget values directly from string resources.
    // Exercise those actual templates without introducing production helpers or a Compose runtime.
    @Test
    fun `governance date template renders English date`() {
        val formatter = SimpleDateFormat(resource("values", "gro_date_format_pattern"), Locale.US)
        assertEquals("Nov 30, 2026", formatter.format(Date(instant)))
    }

    @Test
    fun `governance date template renders Spanish date`() {
        val formatter = SimpleDateFormat(resource("values-es", "gro_date_format_pattern"), Locale.forLanguageTag("es-ES"))
        assertEquals("30 nov 2026", formatter.format(Date(instant)))
    }

    @Test
    fun `budget cap uses currency symbol and grouped integer amount`() {
        val template = resource("values", "gro_budget_cap")
        assertEquals("$80,000 cap", String.format(Locale.US, template, 80_000))
        assertEquals("$1,280,000 cap", String.format(Locale.US, template, 1_280_000))
        assertEquals("$0 cap", String.format(Locale.US, template, 0))
    }

    @Test
    fun `Spanish budget cap uses localized grouping and label`() {
        assertEquals("$80.000 tope", String.format(Locale.forLanguageTag("es-ES"),
            resource("values-es", "gro_budget_cap"), 80_000))
    }

    @Test
    fun `budget burn preserves sign and one decimal place`() {
        val template = resource("values", "gro_budget_burn_value")
        assertEquals("-2.5% vs plan", String.format(Locale.US, template, -2.5f))
        assertEquals("6.0% vs plan", String.format(Locale.US, template, 6f))
        assertEquals("0.0% vs plan", String.format(Locale.US, template, 0f))
    }

    @Test
    fun `budget index retains two decimal places in both locales`() {
        assertEquals("1.05", String.format(Locale.US, resource("values", "gro_budget_index_value"), 1.05f))
        assertEquals("1,05", String.format(Locale.forLanguageTag("es-ES"),
            resource("values-es", "gro_budget_index_value"), 1.05f))
    }

    private fun resource(directory: String, name: String): String {
        val file = listOf(File("src/main/res/$directory/strings.xml"), File("app/src/main/res/$directory/strings.xml"))
            .first { it.isFile }
        val factory = DocumentBuilderFactory.newInstance().apply {
            setFeature("http://apache.org/xml/features/disallow-doctype-decl", true)
        }
        val strings = factory.newDocumentBuilder().parse(file).getElementsByTagName("string")
        return (0 until strings.length).asSequence().map { strings.item(it) as Element }
            .first { it.getAttribute("name") == name }.textContent
    }
}
