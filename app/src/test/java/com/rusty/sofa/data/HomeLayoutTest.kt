package com.rusty.sofa.data

import com.rusty.sofa.data.model.HomeCardConfig
import com.rusty.sofa.data.model.HomeCardIds
import com.rusty.sofa.data.model.HomeLayout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLayoutTest {

    private fun ids(layout: HomeLayout, column: Int) = layout.visible(column).map { it.id }

    @Test
    fun `default layout has the original two columns`() {
        val layout = HomeLayout()
        assertEquals(listOf(HomeCardIds.CLOCK, HomeCardIds.STATUS, HomeCardIds.NOW), ids(layout, 0))
        assertEquals(listOf(HomeCardIds.MODES, HomeCardIds.QUICK, HomeCardIds.NOTICES), ids(layout, 1))
    }

    @Test
    fun `hiding and showing a card`() {
        val hidden = HomeLayout().hide(HomeCardIds.STATUS)
        assertEquals(listOf(HomeCardIds.CLOCK, HomeCardIds.NOW), ids(hidden, 0))
        assertEquals(listOf(HomeCardIds.STATUS), hidden.hiddenCards.map { it.id })
        assertEquals(ids(HomeLayout(), 0), ids(hidden.show(HomeCardIds.STATUS), 0))
    }

    @Test
    fun `moving up and down skips hidden neighbours and stops at the ends`() {
        val layout = HomeLayout().hide(HomeCardIds.STATUS)
        // CLOCK, (STATUS hidden), NOW -> NOW swaps with CLOCK, not the hidden card.
        assertEquals(listOf(HomeCardIds.NOW, HomeCardIds.CLOCK), ids(layout.moveUp(HomeCardIds.NOW), 0))
        assertEquals(ids(layout, 0), ids(layout.moveUp(HomeCardIds.CLOCK), 0))
        assertEquals(ids(layout, 0), ids(layout.moveDown(HomeCardIds.NOW), 0))
    }

    @Test
    fun `moving to the other column appends it there`() {
        val moved = HomeLayout().moveToOtherColumn(HomeCardIds.NOW)
        assertEquals(listOf(HomeCardIds.CLOCK, HomeCardIds.STATUS), ids(moved, 0))
        assertEquals(listOf(HomeCardIds.MODES, HomeCardIds.QUICK, HomeCardIds.NOTICES, HomeCardIds.NOW), ids(moved, 1))
    }

    @Test
    fun `boundary drag moves height between the two cards and keeps the total`() {
        val before = HomeLayout()
        val after = before.resizeBoundary(HomeCardIds.CLOCK, HomeCardIds.STATUS, 0.1f)
        val a0 = before.card(HomeCardIds.CLOCK)!!.weight
        val b0 = before.card(HomeCardIds.STATUS)!!.weight
        val a1 = after.card(HomeCardIds.CLOCK)!!.weight
        val b1 = after.card(HomeCardIds.STATUS)!!.weight
        assertTrue(a1 > a0)
        assertTrue(b1 < b0)
        assertEquals(a0 + b0, a1 + b1, 0.001f)
        // The third card in the column is untouched.
        assertEquals(before.card(HomeCardIds.NOW), after.card(HomeCardIds.NOW))
    }

    @Test
    fun `boundary drag never shrinks a card below its minimum share`() {
        val squeezed = HomeLayout().resizeBoundary(HomeCardIds.CLOCK, HomeCardIds.STATUS, 5f)
        val column = squeezed.visible(0)
        val total = column.sumOf { it.weight.toDouble() }.toFloat()
        assertTrue(squeezed.card(HomeCardIds.STATUS)!!.weight >= HomeLayout.MIN_SHARE * total - 0.001f)
    }

    @Test
    fun `boundary drag ignores cards in different columns or hidden`() {
        val layout = HomeLayout()
        assertEquals(layout, layout.resizeBoundary(HomeCardIds.CLOCK, HomeCardIds.QUICK, 0.1f))
        assertEquals(layout.hide(HomeCardIds.STATUS), layout.hide(HomeCardIds.STATUS).resizeBoundary(HomeCardIds.CLOCK, HomeCardIds.STATUS, 0.1f))
    }

    @Test
    fun `left fraction is clamped`() {
        assertEquals(HomeLayout.MIN_LEFT_FRACTION, HomeLayout().withLeftFraction(0f).leftFraction, 0f)
        assertEquals(HomeLayout.MAX_LEFT_FRACTION, HomeLayout().withLeftFraction(1f).leftFraction, 0f)
    }

    @Test
    fun `normalizing repairs a saved layout from another version`() {
        val saved = HomeLayout(
            leftFraction = 9f,
            cards = listOf(
                HomeCardConfig(HomeCardIds.NOW, column = 7, weight = -3f),
                HomeCardConfig("removed_in_a_later_version", column = 0, weight = 50f),
                HomeCardConfig(HomeCardIds.NOW, column = 0, weight = 10f), // duplicate
            ),
        ).normalized()
        assertEquals(HomeLayout.MAX_LEFT_FRACTION, saved.leftFraction, 0f)
        assertEquals(HomeCardIds.LABELS.keys, saved.cards.map { it.id }.toSet())
        assertEquals(1, saved.cards.count { it.id == HomeCardIds.NOW })
        assertEquals(1, saved.card(HomeCardIds.NOW)!!.column)
        assertTrue(saved.card(HomeCardIds.NOW)!!.weight >= HomeLayout.MIN_WEIGHT)
    }

    @Test
    fun `a card added by a later version arrives hidden in an already arranged layout`() {
        val oldLayout = HomeLayout(
            cards = HomeLayout.DEFAULT_CARDS.filter { it.id != HomeCardIds.NOTICES },
        ).normalized()
        assertTrue(oldLayout.card(HomeCardIds.NOTICES)!!.hidden)
        // ...while the untouched default layout has it visible.
        assertTrue(!HomeLayout().normalized().card(HomeCardIds.NOTICES)!!.hidden)
    }
}
