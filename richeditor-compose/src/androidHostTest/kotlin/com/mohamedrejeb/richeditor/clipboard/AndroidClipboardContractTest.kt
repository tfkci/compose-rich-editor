package com.mohamedrejeb.richeditor.clipboard

import android.content.ClipboardManager
import androidx.compose.ui.platform.AndroidClipboard
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import com.mohamedrejeb.richeditor.model.RichTextState
import kotlin.test.Test
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Compose foundation's text-selection toolbar calls `Clipboard.nativeClipboard`, which throws unless the
 * clipboard is an [AndroidClipboard]. The editor's clipboard wrapper must therefore stay one.
 */
class AndroidClipboardContractTest {

    private class FakeAndroidClipboard(private val manager: ClipboardManager) : AndroidClipboard {
        override val clipboardManager: ClipboardManager get() = manager
        override suspend fun getClipEntry(): ClipEntry? = null
        override suspend fun setClipEntry(clipEntry: ClipEntry?) = Unit
    }

    @Test
    fun editorClipboardStaysAnAndroidClipboardAndExposesTheNativeManager() {
        // The manager is never used, only passed through.
        val manager = unsafeManager()
        val wrapped = createRichTextClipboardManager(RichTextState(), FakeAndroidClipboard(manager))

        assertTrue(wrapped is AndroidClipboard, "wrapper must stay an AndroidClipboard")
        assertSame(manager, (wrapped as AndroidClipboard).clipboardManager)
        assertSame(manager, (wrapped as Clipboard).nativeClipboard)
    }

    private fun unsafeManager(): ClipboardManager {
        // android.jar stubs: the constructor is a no-op/throws "Stub!" depending on config, so allocate without it.
        val unsafeClass = Class.forName("sun.misc.Unsafe")
        val field = unsafeClass.getDeclaredField("theUnsafe").apply { isAccessible = true }
        val unsafe = field.get(null)
        return unsafeClass.getMethod("allocateInstance", Class::class.java)
            .invoke(unsafe, ClipboardManager::class.java) as ClipboardManager
    }
}
