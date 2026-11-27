@file:OptIn(com.mohamedrejeb.richeditor.annotation.ExperimentalRichTextApi::class)

package com.mohamedrejeb.richeditor.clipboard

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.mohamedrejeb.richeditor.model.RichTextState
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Mirrors Compose foundation's TextFieldSelectionManager.cut order (verified in
 * foundation-android 1.12.0): cutWithResult() calls onValueChange with the selection already
 * removed and collapsed, THEN `clipboard.setClipEntry(selectedText.toClipEntry())` runs.
 */
class ClipboardWritePlanTest {

    private fun state(html: String) = RichTextState().apply { setHtml(html) }

    /** Performs the foundation's cut and returns the plain text of the ClipEntry it would build. */
    private fun RichTextState.cut(range: TextRange): String {
        selection = range
        val old = textFieldValue.text
        onTextFieldValueChange(
            TextFieldValue(old.removeRange(range.min, range.max), TextRange(range.min))
        )
        return old.substring(range.min, range.max)
    }

    private fun assertBoldWord(plan: Pair<String, String?>?, word: String) {
        assertNotNull(plan)
        assertEquals(word, plan.first)
        val html = plan.second ?: error("html missing")
        assertTrue(html.contains("<b>$word</b>") || html.contains("<strong>$word</strong>"), html)
    }

    @Test
    fun cutWordAtTheEndKeepsTextAndHtml() {
        val s = state("hello <b>world</b>")
        val clip = s.cut(TextRange(6, 11))
        assertEquals("hello ", s.textFieldValue.text)
        assertBoldWord(s.planClipboardWrite(clip), "world")
    }

    @Test
    fun cutWordInTheMiddleKeepsTextAndHtml() {
        val s = state("hello <b>world</b> again")
        val clip = s.cut(TextRange(6, 11))
        assertBoldWord(s.planClipboardWrite(clip), "world")
    }

    @Test
    fun cutEntireContentKeepsTextAndHtml() {
        val s = state("<b>world</b>")
        val clip = s.cut(TextRange(0, 5))
        assertEquals("", s.textFieldValue.text)
        assertBoldWord(s.planClipboardWrite(clip), "world")
    }

    @Test
    fun cutWithRichClipboardDisabledWritesPlainTextOnly() {
        val s = state("hello <b>world</b>")
        s.config.richClipboardEnabled = false
        val clip = s.cut(TextRange(6, 11))
        val plan = s.planClipboardWrite(clip)
        assertNotNull(plan)
        assertEquals("world", plan.first)
        assertNull(plan.second)
    }

    @Test
    fun cutWithUnreadableIncomingTextStillUsesTheCutSelection() {
        val s = state("hello <b>world</b>")
        s.cut(TextRange(6, 11))
        assertBoldWord(s.planClipboardWrite(null), "world")
    }

    @Test
    fun copyKeepsSelectionAndFormatting() {
        val s = state("hello <b>world</b>")
        s.selection = TextRange(6, 11)
        assertBoldWord(s.planClipboardWrite("world"), "world")
        assertEquals("hello world", s.textFieldValue.text)
    }

    @Test
    fun copyAfterSelectionCollapsedStillUsesLastSelection() {
        val s = state("hello <b>world</b>")
        s.selection = TextRange(6, 11)
        s.selection = TextRange(11)
        assertBoldWord(s.planClipboardWrite("world"), "world")
    }

    @Test
    fun copyWithRichClipboardDisabledIsPlainTextOnly() {
        val s = state("hello <b>world</b>")
        s.config.richClipboardEnabled = false
        s.selection = TextRange(6, 11)
        val plan = s.planClipboardWrite("world")
        assertNotNull(plan)
        assertEquals("world", plan.first)
        assertNull(plan.second)
    }

    @Test
    fun staleRangeNotMatchingIncomingTextPassesThrough() {
        val s = state("hello world")
        s.selection = TextRange(6, 11)
        s.selection = TextRange(0)
        s.onTextFieldValueChange(TextFieldValue("hi", TextRange(2))) // stale range now past the end
        assertNull(s.planClipboardWrite("world"))
    }

    @Test
    fun nothingSelectedPassesThrough() {
        val s = state("hello")
        assertNull(s.planClipboardWrite("x"))
    }

    @Test
    fun cutRecordIsNotReusedAfterLaterEdits() {
        val s = state("hello <b>world</b>")
        val clip = s.cut(TextRange(6, 11))
        s.onTextFieldValueChange(TextFieldValue("hello x", TextRange(7)))
        // Not the cut text anymore and no valid selection: must not resurrect the cut.
        assertNull(s.planClipboardWrite(clip))
    }

    @Test
    fun collapsedFallbackRangeShowingDifferentTextPassesThrough() {
        // In-bounds stale range (e.g. a cut whose capture was lost): never write the wrong text.
        val s = state("hello world again")
        s.selection = TextRange(6, 11)
        s.selection = TextRange(0)
        assertNull(s.planClipboardWrite("something else"))
    }
}
