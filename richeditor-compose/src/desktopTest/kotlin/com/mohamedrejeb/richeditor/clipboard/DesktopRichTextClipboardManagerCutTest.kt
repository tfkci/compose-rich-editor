package com.mohamedrejeb.richeditor.clipboard

import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.NativeClipboard
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.mohamedrejeb.richeditor.model.RichTextState
import java.awt.datatransfer.DataFlavor
import java.awt.datatransfer.StringSelection
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame
import kotlin.test.assertTrue

private class CutFakeClipboard : Clipboard {
    val awt = java.awt.datatransfer.Clipboard("test")
    var delegatedEntry: ClipEntry? = null
    var delegateCalls = 0
    override val nativeClipboard: NativeClipboard get() = awt
    override suspend fun getClipEntry(): ClipEntry? = null
    override suspend fun setClipEntry(clipEntry: ClipEntry?) {
        delegatedEntry = clipEntry
        delegateCalls++
    }
}

/** Foundation order for Cut: text removed + selection collapsed, THEN setClipEntry. */
@OptIn(androidx.compose.ui.ExperimentalComposeUiApi::class)
class DesktopRichTextClipboardManagerCutTest {

    private fun RichTextState.cut(range: TextRange): String {
        selection = range
        val old = annotatedString.text
        onTextFieldValueChange(TextFieldValue(old.removeRange(range.min, range.max), TextRange(range.min)))
        return old.substring(range.min, range.max)
    }

    private fun assertCutWritten(html: String, plain: String, clipboard: CutFakeClipboard) {
        val contents = clipboard.awt.getContents(null)
        assertTrue(contents != null && contents.isDataFlavorSupported(DataFlavor.fragmentHtmlFlavor))
        val written = contents.getTransferData(DataFlavor.fragmentHtmlFlavor) as String
        assertTrue(written.contains("<b>$plain</b>") || written.contains("<strong>$plain</strong>"), written)
        assertEquals(plain, contents.getTransferData(DataFlavor.stringFlavor) as String)
        assertEquals(0, clipboard.delegateCalls)
    }

    @Test
    fun `cut word at the end writes its text and html`() = runBlocking {
        val state = RichTextState().apply { setHtml("hello <b>world</b>") }
        val clipboard = CutFakeClipboard()
        val manager = createRichTextClipboardManager(state, clipboard)
        val text = state.cut(TextRange(6, 11))
        manager.setClipEntry(ClipEntry(StringSelection(text)))
        assertCutWritten("", "world", clipboard)
    }

    @Test
    fun `cut word in the middle writes its text and html`() = runBlocking {
        val state = RichTextState().apply { setHtml("hello <b>world</b> again") }
        val clipboard = CutFakeClipboard()
        val manager = createRichTextClipboardManager(state, clipboard)
        val text = state.cut(TextRange(6, 11))
        manager.setClipEntry(ClipEntry(StringSelection(text)))
        assertCutWritten("", "world", clipboard)
    }

    @Test
    fun `cut of the entire content writes its text and html`() = runBlocking {
        val state = RichTextState().apply { setHtml("<b>world</b>") }
        val clipboard = CutFakeClipboard()
        val manager = createRichTextClipboardManager(state, clipboard)
        val text = state.cut(TextRange(0, 5))
        manager.setClipEntry(ClipEntry(StringSelection(text)))
        assertCutWritten("", "world", clipboard)
    }

    @Test
    fun `cut with rich clipboard disabled writes plain text only`() = runBlocking {
        val state = RichTextState().apply { setHtml("hello <b>world</b>") }
        state.config.richClipboardEnabled = false
        val clipboard = CutFakeClipboard()
        val manager = createRichTextClipboardManager(state, clipboard)
        val text = state.cut(TextRange(6, 11))
        manager.setClipEntry(ClipEntry(StringSelection(text)))
        val contents = clipboard.awt.getContents(null)
        assertTrue(contents != null && !contents.isDataFlavorSupported(DataFlavor.fragmentHtmlFlavor))
        assertEquals("world", contents.getTransferData(DataFlavor.stringFlavor) as String)
    }

    @Test
    fun `unrecoverable clip delegates the incoming entry instead of clearing the clipboard`() = runBlocking {
        val state = RichTextState().apply { setText("hello") }
        val clipboard = CutFakeClipboard()
        val manager = createRichTextClipboardManager(state, clipboard)
        val entry = ClipEntry(StringSelection("x"))
        manager.setClipEntry(entry)
        assertEquals(1, clipboard.delegateCalls)
        assertSame(entry, clipboard.delegatedEntry)
    }
}
