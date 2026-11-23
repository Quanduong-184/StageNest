package com.cntn.concertseatmap.ui

import android.content.Context
import androidx.annotation.StringRes
import com.cntn.concertseatmap.R
import com.cntn.concertseatmap.data.model.Category
import com.cntn.concertseatmap.data.model.Seat
import com.cntn.concertseatmap.data.model.SeatShape
import com.cntn.concertseatmap.state.SeatDisplayState
import java.text.NumberFormat
import java.util.Locale

/** Maps model enums to user-facing strings and formats money (keeps the data layer Android-free). */
object Labels {

    @StringRes
    fun category(category: Category): Int = when (category) {
        Category.STANDING -> R.string.category_standing
        Category.VIP -> R.string.category_vip
        Category.STANDARD -> R.string.category_standard
    }

    @StringRes
    fun status(state: SeatDisplayState): Int = when (state) {
        SeatDisplayState.AVAILABLE -> R.string.status_available
        SeatDisplayState.SELECTED -> R.string.status_selected
        SeatDisplayState.BOOKED -> R.string.status_booked
        SeatDisplayState.LOCKED -> R.string.status_locked
    }

    @StringRes
    fun kind(shape: SeatShape): Int = when (shape) {
        SeatShape.DOT -> R.string.kind_seat
        SeatShape.TILE -> R.string.kind_standing
    }

    /** "SVIP B · Hàng C · Ghế 7" or "FANZONE A · Hàng B · Vị trí 12". */
    fun seatTitle(context: Context, seat: Seat): String = when (seat.shape) {
        SeatShape.DOT -> context.getString(R.string.details_title, seat.sectionName, seat.rowLabel, seat.number)
        SeatShape.TILE -> context.getString(R.string.details_title_standing, seat.sectionName, seat.rowLabel, seat.number)
    }

    private val moneyFormat: NumberFormat = NumberFormat.getIntegerInstance(Locale.forLanguageTag("vi-VN"))

    /** 2500000 -> "2.500.000 đ" */
    fun money(amount: Long): String = moneyFormat.format(amount) + " đ"

    /** 2500000 -> "2,5tr", 900000 -> "900K" (legend / chips). */
    fun compactMoney(amount: Long): String = when {
        amount >= 1_000_000 -> {
            val millions = amount / 100_000 / 10.0
            (if (millions % 1.0 == 0.0) millions.toInt().toString() else millions.toString().replace('.', ',')) + "tr"
        }
        else -> "${amount / 1000}K"
    }
}
