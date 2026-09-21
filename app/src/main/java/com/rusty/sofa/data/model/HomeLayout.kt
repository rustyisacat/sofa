package com.rusty.sofa.data.model

import kotlinx.serialization.Serializable

/** The five rearrangeable cards on Home. Ids are stored as strings so a saved layout survives cards being added/removed in later versions. */
object HomeCardIds {
    const val CLOCK = "clock"
    const val STATUS = "status"
    const val NOW = "now"
    const val MODES = "modes"
    const val QUICK = "quick"
    const val NOTICES = "notices"

    val LABELS = mapOf(
        CLOCK to "Clock & weather",
        STATUS to "Status",
        NOW to "Now",
        MODES to "Modes",
        QUICK to "Quick controls",
        NOTICES to "Notifications",
    )
}

@Serializable
data class HomeCardConfig(
    val id: String,
    /** 0 = left column, 1 = right column. */
    val column: Int,
    /** Height share relative to the other *visible* cards in the same column - only ratios matter. */
    val weight: Float,
    val hidden: Boolean = false,
)

/**
 * Home's layout: two columns, each an ordered stack of cards sharing the
 * column's height by weight, split left/right by [leftFraction]. Order in
 * [cards] is top-to-bottom within each column. Every operation returns a new
 * value so the UI can keep a local "draft" while editing and only persist on
 * Done (dragging a boundary fires continuously - writing each step to
 * DataStore would be wasteful).
 *
 * The defaults reproduce the pre-customization look on the Echo Show's
 * ~787x394dp canvas: weights are roughly each card's old natural height in dp.
 */
@Serializable
data class HomeLayout(
    val leftFraction: Float = DEFAULT_LEFT_FRACTION,
    val cards: List<HomeCardConfig> = DEFAULT_CARDS,
) {
    fun card(id: String): HomeCardConfig? = cards.firstOrNull { it.id == id }

    fun visible(column: Int): List<HomeCardConfig> = cards.filter { it.column == column && !it.hidden }

    val hiddenCards: List<HomeCardConfig> get() = cards.filter { it.hidden }

    /** Drops unknown/duplicate cards, appends any default card missing from a saved layout, clamps out-of-range values. */
    fun normalized(): HomeLayout {
        val known = cards.filter { it.id in HomeCardIds.LABELS }.distinctBy { it.id }
            .map { it.copy(column = it.column.coerceIn(0, 1), weight = it.weight.coerceAtLeast(MIN_WEIGHT)) }
        // A card added by a later app version arrives *hidden* in a layout
        // that was already arranged - it shows up as a "+ Name" chip in edit
        // mode instead of silently squeezing everything you'd sized. (A
        // brand-new install/Reset gets it visible via DEFAULT_CARDS.)
        val missing = DEFAULT_CARDS.filter { d -> known.none { it.id == d.id } }.map { it.copy(hidden = true) }
        return HomeLayout(leftFraction.coerceIn(MIN_LEFT_FRACTION, MAX_LEFT_FRACTION), known + missing)
    }

    fun hide(id: String) = update(id) { it.copy(hidden = true) }

    fun show(id: String) = update(id) { it.copy(hidden = false) }

    /** Swaps with the previous *visible* card in the same column. */
    fun moveUp(id: String): HomeLayout = swapWithNeighbour(id, -1)

    fun moveDown(id: String): HomeLayout = swapWithNeighbour(id, +1)

    /** Moves to the bottom of the other column, keeping its height share. */
    fun moveToOtherColumn(id: String): HomeLayout {
        val card = card(id) ?: return this
        return copy(cards = cards.filterNot { it.id == id } + card.copy(column = 1 - card.column))
    }

    /**
     * Split-pane drag: moves the boundary between two vertically adjacent
     * visible cards by [fractionOfColumn] of the column's height, growing one
     * and shrinking the other by the same amount (neither goes below
     * [MIN_SHARE] of the column).
     */
    fun resizeBoundary(aboveId: String, belowId: String, fractionOfColumn: Float): HomeLayout {
        val above = card(aboveId) ?: return this
        val below = card(belowId) ?: return this
        if (above.column != below.column || above.hidden || below.hidden) return this
        val columnTotal = visible(above.column).sumOf { it.weight.toDouble() }.toFloat()
        val pairTotal = above.weight + below.weight
        val minWeight = MIN_SHARE * columnTotal
        if (pairTotal < 2 * minWeight) return this
        val newAbove = (above.weight + fractionOfColumn * columnTotal).coerceIn(minWeight, pairTotal - minWeight)
        return copy(
            cards = cards.map {
                when (it.id) {
                    aboveId -> it.copy(weight = newAbove)
                    belowId -> it.copy(weight = pairTotal - newAbove)
                    else -> it
                }
            },
        )
    }

    fun withLeftFraction(fraction: Float) = copy(leftFraction = fraction.coerceIn(MIN_LEFT_FRACTION, MAX_LEFT_FRACTION))

    private fun update(id: String, transform: (HomeCardConfig) -> HomeCardConfig) =
        copy(cards = cards.map { if (it.id == id) transform(it) else it })

    private fun swapWithNeighbour(id: String, direction: Int): HomeLayout {
        val card = card(id) ?: return this
        val column = visible(card.column)
        val position = column.indexOfFirst { it.id == id }
        val neighbour = column.getOrNull(position + direction) ?: return this
        val a = cards.indexOfFirst { it.id == id }
        val b = cards.indexOfFirst { it.id == neighbour.id }
        return copy(cards = cards.toMutableList().also { it[a] = neighbour; it[b] = card })
    }

    companion object {
        const val DEFAULT_LEFT_FRACTION = 0.30f
        const val MIN_LEFT_FRACTION = 0.20f
        const val MAX_LEFT_FRACTION = 0.65f
        const val MIN_SHARE = 0.12f
        const val MIN_WEIGHT = 1f

        val DEFAULT_CARDS = listOf(
            HomeCardConfig(HomeCardIds.CLOCK, column = 0, weight = 155f),
            HomeCardConfig(HomeCardIds.STATUS, column = 0, weight = 97f),
            HomeCardConfig(HomeCardIds.NOW, column = 0, weight = 105f),
            HomeCardConfig(HomeCardIds.MODES, column = 1, weight = 68f),
            HomeCardConfig(HomeCardIds.QUICK, column = 1, weight = 232f),
            HomeCardConfig(HomeCardIds.NOTICES, column = 1, weight = 100f),
        )
    }
}
