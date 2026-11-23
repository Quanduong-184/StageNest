package com.cntn.concertseatmap.state

import com.cntn.concertseatmap.data.model.Category
import com.cntn.concertseatmap.data.model.Seat
import com.cntn.concertseatmap.data.model.SeatShape
import com.cntn.concertseatmap.data.model.SeatStatus
import com.cntn.concertseatmap.data.model.Tier
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SeatFilterTest {

    private fun seat(code: String, name: String, tier: Tier, row: String = "A", number: Int = 1): Seat {
        val shape = if (tier.category == Category.STANDING) SeatShape.TILE else SeatShape.DOT
        return Seat("$code-$row-$number", code, name, row, number, tier, SeatStatus.AVAILABLE, shape, 0f, 0f, 20f)
    }

    private val svipB = seat("SVIPB", "SVIP B", Tier.SVIP, row = "A", number = 7)
    private val vipA = seat("VIPA", "VIP A", Tier.VIP, row = "B", number = 3)
    private val cat1 = seat("CAT1", "CAT 1", Tier.CAT1)
    private val cat2a = seat("CAT2A", "CAT 2A", Tier.CAT2)
    private val fanzoneA = seat("FZA", "FANZONE A", Tier.FANZONE, row = "C", number = 12)
    private val ga1a = seat("GA1A", "GA 1A", Tier.GA1)

    private fun q(text: String) = SeatFilter(query = text)

    @Test
    fun emptyFilterMatchesEverythingAndIsInactive() {
        assertFalse(SeatFilter().isActive)
        assertTrue(SeatFilter().matches(svipB, SeatStatus.BOOKED))
    }

    @Test
    fun categoryFilter() {
        val vip = SeatFilter(category = Category.VIP)
        assertTrue(vip.matches(svipB, SeatStatus.AVAILABLE))
        assertTrue(vip.matches(vipA, SeatStatus.AVAILABLE))
        assertFalse(vip.matches(cat1, SeatStatus.AVAILABLE))
        assertTrue(SeatFilter(category = Category.STANDING).matches(fanzoneA, SeatStatus.AVAILABLE))
    }

    @Test
    fun sectionPrefixSearch() {
        assertTrue(q("svip").matches(svipB, SeatStatus.AVAILABLE))
        assertFalse(q("svip").matches(vipA, SeatStatus.AVAILABLE))
        assertTrue(q("VIP").matches(vipA, SeatStatus.AVAILABLE))
        assertFalse(q("VIP").matches(svipB, SeatStatus.AVAILABLE))
        assertTrue(q("cat 1").matches(cat1, SeatStatus.AVAILABLE))
        assertFalse(q("cat1").matches(cat2a, SeatStatus.AVAILABLE))
        assertTrue(q("GA").matches(ga1a, SeatStatus.AVAILABLE))
        assertTrue(q("fanzone").matches(fanzoneA, SeatStatus.AVAILABLE))
    }

    @Test
    fun exactPositionAndRowSearch() {
        assertTrue(q("svipb-a-7").matches(svipB, SeatStatus.AVAILABLE))
        assertFalse(q("SVIPB-A-70").matches(svipB, SeatStatus.AVAILABLE))
        assertTrue(q("SVIPB-A").matches(svipB, SeatStatus.AVAILABLE))
        assertFalse(q("SVIPB-B").matches(svipB, SeatStatus.AVAILABLE))
        assertTrue(q("FZA-C-12").matches(fanzoneA, SeatStatus.AVAILABLE))
    }

    @Test
    fun invalidQueryMatchesNothing() {
        assertFalse(q("ZZ").matches(svipB, SeatStatus.AVAILABLE))
        assertFalse(q("-").matches(svipB, SeatStatus.AVAILABLE))
        assertFalse(q("#1").matches(fanzoneA, SeatStatus.AVAILABLE))
    }

    @Test
    fun conditionsAreCombinedWithAnd() {
        val filter = SeatFilter(category = Category.VIP, onlyAvailable = true, query = "SVIP")
        assertTrue(filter.isActive)
        assertTrue(filter.matches(svipB, SeatStatus.AVAILABLE))
        assertFalse(filter.matches(svipB, SeatStatus.BOOKED))
        assertFalse(filter.matches(vipA, SeatStatus.AVAILABLE))
    }
}
