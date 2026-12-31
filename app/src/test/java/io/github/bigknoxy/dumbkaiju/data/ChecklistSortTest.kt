package io.github.bigknoxy.dumbkaiju.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ChecklistSortTest {

    private fun item(id: String, done: Boolean) = ChecklistItem(id = id, text = id, done = done)

    @Test
    fun sortChecklistItems_movesDoneToBottomPreservingRelativeOrder() {
        val input = listOf(
            item("a", false),
            item("b", true),
            item("c", false),
            item("d", true),
            item("e", false)
        )

        val sorted = sortChecklistItems(input)

        assertEquals(listOf("a", "c", "e", "b", "d"), sorted.map { it.id })
        assertEquals(listOf(false, false, false, true, true), sorted.map { it.done })
    }

    @Test
    fun sortChecklistItems_handlesEmptyList() {
        assertEquals(emptyList<ChecklistItem>(), sortChecklistItems(emptyList()))
    }

    @Test
    fun sortChecklistItems_handlesAllDoneList() {
        val input = listOf(item("a", true), item("b", true))

        val sorted = sortChecklistItems(input)

        assertEquals(listOf("a", "b"), sorted.map { it.id })
    }

    @Test
    fun sortChecklistItems_handlesAllIncompleteList() {
        val input = listOf(item("a", false), item("b", false))

        val sorted = sortChecklistItems(input)

        assertEquals(listOf("a", "b"), sorted.map { it.id })
        assertEquals(input, sorted)
    }
}
