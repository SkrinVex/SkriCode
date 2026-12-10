package su.SkrinVex.SkriCode.flow

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import su.SkrinVex.SkriCode.ui.editor.UndoHistory

class UndoHistoryTest {
    private var now = 0L
    private fun history(limit: Int = 100) = UndoHistory<String>(limit = limit, coalesceMs = 600, clock = { now })

    @Test
    fun undoRedo_basic() {
        val h = history()
        h.onChange("a"); now += 1000   // a -> b
        h.onChange("b"); now += 1000   // b -> c
        assertEquals("b", h.undo("c"))
        assertEquals("a", h.undo("b"))
        assertNull(h.undo("a"))
        assertEquals("b", h.redo("a"))
        assertEquals("c", h.redo("b"))
        assertFalse(h.canRedo)
    }

    @Test
    fun rapidChanges_areCoalesced() {
        val h = history()
        h.onChange("") ; now += 100   // "" -> "h"
        h.onChange("h"); now += 100   // "h" -> "he"
        h.onChange("he")              // "he" -> "hey"
        assertEquals("", h.undo("hey"))
        assertFalse(h.canUndo)
    }

    @Test
    fun newChange_afterUndo_dropsRedo_andIsSeparateStep() {
        val h = history()
        h.onChange("a"); now += 1000
        assertEquals("a", h.undo("b"))
        assertTrue(h.canRedo)
        h.onChange("a") // a -> x, сразу после undo
        assertFalse(h.canRedo)
        assertEquals("a", h.undo("x"))
    }

    @Test
    fun limit_dropsOldest() {
        val h = history(limit = 2)
        listOf("1", "2", "3").forEach { h.onChange(it); now += 1000 }
        assertEquals("3", h.undo("4"))
        assertEquals("2", h.undo("3"))
        assertNull(h.undo("2"))
    }
}
