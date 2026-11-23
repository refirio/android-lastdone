package org.refirio.lastdone.ui.home

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class HomeOrderTest {
    @Test
    fun moveUsesStableIdsInBothDirections() {
        val original = listOf("first", "second", "third")
        assertEquals(listOf("second", "third", "first"), moveInOrder(original, "first", "third"))
        assertEquals(listOf("third", "first", "second"), moveInOrder(original, "third", "first"))
        assertEquals(listOf("first", "second", "third"), original)
    }

    @Test
    fun samePositionAndUnknownRowsAreIgnored() {
        assertNull(moveInOrder(listOf("first"), "first", "first"))
        assertNull(moveInOrder(listOf("first"), "first", "removed"))
        assertNull(moveInOrder(emptyList(), "first", "removed"))
    }
}
