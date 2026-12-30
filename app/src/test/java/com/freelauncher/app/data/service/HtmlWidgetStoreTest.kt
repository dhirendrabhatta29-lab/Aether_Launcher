package com.freelauncher.app.data.service

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class HtmlWidgetStoreTest {

    @Test
    fun serializeAndParseRoundTripPreservesAllFields() {
        val original = listOf(
            HtmlWidgetItem(
                id = "hw_1",
                name = "Clock Card",
                htmlCode = "<div>Hi</div>",
                showInSelector = true,
                launchAppPackage = "com.android.deskclock",
                defaultColSpan = 50,
                defaultRowSpan = 30,
                updatedAtMs = 123456789L
            ),
            HtmlWidgetItem(
                id = "hw_2",
                name = "Hidden Note",
                htmlCode = "<p>Secret</p>",
                showInSelector = false,
                launchAppPackage = "",
                defaultColSpan = 100,
                defaultRowSpan = 40,
                updatedAtMs = 987654321L
            )
        )

        val json = HtmlWidgetStore.serializeToJson(original)
        val parsed = HtmlWidgetStore.parseFromJson(json)

        assertEquals(2, parsed.size)
        assertEquals("hw_1", parsed[0].id)
        assertEquals("Clock Card", parsed[0].name)
        assertEquals("<div>Hi</div>", parsed[0].htmlCode)
        assertTrue(parsed[0].showInSelector)
        assertEquals("com.android.deskclock", parsed[0].launchAppPackage)
        assertEquals(50, parsed[0].defaultColSpan)
        assertEquals(30, parsed[0].defaultRowSpan)

        assertEquals("hw_2", parsed[1].id)
        assertFalse(parsed[1].showInSelector)
        assertEquals("", parsed[1].launchAppPackage)
    }

    @Test
    fun buildRenderedDocumentInjectsSysVariablesAndWidgetBridge() {
        val doc = HtmlWidgetStore.buildRenderedDocument(
            htmlCode = "<div data-widget-value=\"time\"></div>",
            cssVars = mapOf(
                "--sys-primary" to "#7c3aed",
                "--sys-widget-radius" to "26px"
            ),
            widgetJson = """{"dark":true,"time":"12:30"}""",
            isDark = true
        )

        assertTrue(doc.contains("--sys-primary: #7c3aed;"))
        assertTrue(doc.contains("--sys-widget-radius: 26px;"))
        assertTrue(doc.contains("window.widget = {\"dark\":true,\"time\":\"12:30\"};"))
        assertTrue(doc.contains("background: transparent !important;"))
        assertTrue(doc.contains("<div data-widget-value=\"time\"></div>"))
    }

    @Test
    fun buildRenderedDocumentWrapsFullHtmlDocumentCleanly() {
        val fullHtml = "<!DOCTYPE html><html><head><title>Test</title></head><body><h1>Card</h1></body></html>"
        val doc = HtmlWidgetStore.buildRenderedDocument(
            htmlCode = fullHtml,
            cssVars = mapOf("--sys-primary" to "#0ea5e9"),
            widgetJson = "{}",
            isDark = false
        )

        assertTrue(doc.contains("<title>Test</title>"))
        assertTrue(doc.contains("--sys-primary: #0ea5e9;"))
        assertTrue(doc.contains("color-scheme: light;"))
        assertTrue(doc.contains("<h1>Card</h1>"))
        assertTrue(doc.contains("Google Sans Flex"))
    }

    @Test
    fun buildRenderedDocumentStripsMarkdownFencesAndInjectsCustomFont() {
        val fenced = "```html\n<div>Custom Font Card</div>\n```"
        val doc = HtmlWidgetStore.buildRenderedDocument(
            htmlCode = fenced,
            cssVars = mapOf("--sys-primary" to "#3b82f6"),
            widgetJson = "{}",
            isDark = true,
            hasCustomFont = true
        )

        assertFalse(doc.contains("```"))
        assertTrue(doc.contains("<div>Custom Font Card</div>"))
        assertTrue(doc.contains("AetherCustomFont"))
        assertTrue(doc.contains("https://localhost/fonts/custom-font"))
    }
}
