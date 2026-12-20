package ru.hameleonlab.reminders.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class OverlapLayoutTest {

    @Test
    fun nonOverlappingItemsUseSingleColumn() {
        val items = listOf(9 * 60 to 10 * 60, 11 * 60 to 12 * 60)
        val layout = layoutOverlaps(items, { it.first }, { it.second })
        assertEquals(listOf(0, 0), layout.map { it.column })
        assertEquals(listOf(1, 1), layout.map { it.columns })
    }

    @Test
    fun overlappingItemsArePlacedSideBySide() {
        val items = listOf(9 * 60 to 11 * 60, 10 * 60 to 12 * 60)
        val layout = layoutOverlaps(items, { it.first }, { it.second })
        assertEquals(2, layout.map { it.columns }.distinct().single())
        assertEquals(2, layout.map { it.column }.distinct().size)
    }

    @Test
    fun touchingItemsDoNotOverlap() {
        val items = listOf(9 * 60 to 10 * 60, 10 * 60 to 11 * 60)
        val layout = layoutOverlaps(items, { it.first }, { it.second })
        assertEquals(listOf(1, 1), layout.map { it.columns })
    }

    @Test
    fun chainOfOverlapsReusesFreeColumn() {
        val items = listOf(9 * 60 to 11 * 60, 10 * 60 to 12 * 60, 11 * 60 to 13 * 60)
        val layout = layoutOverlaps(items, { it.first }, { it.second })
        assertEquals(listOf(2, 2, 2), layout.map { it.columns })
        assertEquals(listOf(0, 1, 0), layout.map { it.column })
    }

    @Test
    fun threeSimultaneousItemsUseThreeColumns() {
        val items = listOf(9 * 60 to 12 * 60, 9 * 60 to 11 * 60, 10 * 60 to 12 * 60)
        val layout = layoutOverlaps(items, { it.first }, { it.second })
        assertEquals(3, layout.map { it.columns }.distinct().single())
        assertEquals(setOf(0, 1, 2), layout.map { it.column }.toSet())
    }
}
