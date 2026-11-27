@file:OptIn(com.mohamedrejeb.richeditor.annotation.ExperimentalRichTextApi::class)

package com.mohamedrejeb.richeditor.clipboard

import com.mohamedrejeb.richeditor.model.RichTextState

/**
 * Decides what to put on the clipboard for a copy or cut.
 *
 * Compose's cut removes the selected text (collapsing the selection) before it calls
 * `Clipboard.setClipEntry`, so the selection can no longer be read back from the state. A cut
 * is therefore recognized from the content [RichTextState] captured when the range was removed.
 * A copy uses the current selection, or the last non-collapsed one once it has collapsed, but
 * the latter only while that range still shows exactly the text being written; when nothing consistent is available the incoming entry
 * is passed through untouched rather than replaced by an empty or wrong clip.
 *
 * Returns the plain text and, when the rich clipboard is enabled, the HTML to write, or null to
 * pass the incoming entry through untouched.
 *
 * @param incomingText the plain text of the `ClipEntry` the foundation handed to `setClipEntry`,
 * or null if the platform manager cannot read it.
 */
internal fun RichTextState.planClipboardWrite(incomingText: String?): Pair<String, String?>? {
    takeRemovedSelectionClip(incomingText)?.let { cut ->
        return cut.plainText to cut.html
    }

    val range = copySelection
    if (range == null || range.collapsed) return null

    val displayed = textFieldValue.text
    if (range.max > displayed.length) return null
    // The collapsed-selection fallback is the stale-range case: only trust it while it still
    // shows exactly the text being written. A live selection is the copy itself.
    if (selection.collapsed && incomingText != null && !sameText(displayed.substring(range.min, range.max), incomingText))
        return null

    return toText(range) to (if (config.richClipboardEnabled) toHtml(range) else null)
}

private fun sameText(a: String, b: String): Boolean =
    a == b || a.replace("\r\n", "\n") == b.replace("\r\n", "\n")
