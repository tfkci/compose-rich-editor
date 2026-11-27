package com.mohamedrejeb.richeditor.model

import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import com.mohamedrejeb.richeditor.annotation.ExperimentalRichTextApi
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * A collapsed-caret toggle only stages a style for the next typed character. No-op
 * updates (same text, same selection) delivered by the host/IME before the first
 * keystroke must not discard it.
 */
@OptIn(ExperimentalRichTextApi::class)
class StagedStyleSurvivesNoOpUpdateTest {

    private val bold = SpanStyle(fontWeight = FontWeight.Bold)

    private fun RichTextState.type(text: String) {
        for (ch in text) {
            val current = annotatedString.text
            val sel = selection.min
            onTextFieldValueChange(
                TextFieldValue(current.substring(0, sel) + ch + current.substring(sel), TextRange(sel + 1))
            )
        }
    }

    private fun stagedBold(): RichTextState =
        RichTextState().apply {
            setHtml("hello ")
            selection = TextRange(6)
            toggleSpanStyle(bold)
            assertEquals(FontWeight.Bold, currentSpanStyle.fontWeight)
        }

    private fun RichTextState.assertTypedIsBold() {
        assertEquals(FontWeight.Bold, currentSpanStyle.fontWeight, "currentSpanStyle after no-op update")
        type("ab")
        assertEquals("hello ab", annotatedString.text)
        assertTrue(toHtml().contains("<b>ab</b>") || toHtml().contains("<strong>ab</strong>"), toHtml())
    }

    @Test
    fun selectionReassignedToSamePositionKeepsStagedBold() {
        val s = stagedBold()
        s.selection = TextRange(6)
        s.assertTypedIsBold()
    }

    @Test
    fun compositionOnlyChangeKeepsStagedBold() {
        val s = stagedBold()
        s.onTextFieldValueChange(
            TextFieldValue("hello ", TextRange(6), composition = TextRange(0, 5))
        )
        s.assertTypedIsBold()
    }

    @Test
    fun identicalTextFieldValueRedeliveryKeepsStagedBold() {
        val s = stagedBold()
        s.onTextFieldValueChange(TextFieldValue("hello ", TextRange(6)))
        s.assertTypedIsBold()
    }

    @Test
    fun stagedBoldRemovalSurvivesNoOpUpdate() {
        val s = RichTextState()
        s.setHtml("<b>hello</b>")
        s.selection = TextRange(5)
        assertEquals(FontWeight.Bold, s.currentSpanStyle.fontWeight)
        s.toggleSpanStyle(bold)
        assertFalse(s.currentSpanStyle.fontWeight == FontWeight.Bold)
        s.selection = TextRange(5)
        s.onTextFieldValueChange(TextFieldValue("hello", TextRange(5), composition = TextRange(0, 5)))
        s.onTextFieldValueChange(TextFieldValue("hello", TextRange(5)))
        assertFalse(s.currentSpanStyle.fontWeight == FontWeight.Bold, "currentSpanStyle after no-op")
        s.type("ab")
        assertEquals("helloab", s.annotatedString.text)
        assertEquals("<p><b>hello</b>ab</p>", s.toHtml())
    }

    @Test
    fun stagedCodeSpanSurvivesNoOpUpdate() {
        val s = RichTextState()
        s.setHtml("hello ")
        s.selection = TextRange(6)
        s.toggleCodeSpan()
        s.selection = TextRange(6)
        s.onTextFieldValueChange(TextFieldValue("hello ", TextRange(6), composition = TextRange(0, 5)))
        s.type("ab")
        assertTrue(s.toHtml().contains("<code"), s.toHtml())
        assertTrue(s.toHtml().contains("ab</code>"), s.toHtml())
    }

    @Test
    fun realCaretMoveClearsStagedBold() {
        val s = stagedBold()
        s.selection = TextRange(2)
        assertFalse(s.currentSpanStyle.fontWeight == FontWeight.Bold)
        s.type("X")
        assertFalse(s.toHtml().contains("<b>"), s.toHtml())
    }
}
