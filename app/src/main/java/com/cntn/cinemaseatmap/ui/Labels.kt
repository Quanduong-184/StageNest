package com.cntn.cinemaseatmap.ui

import androidx.annotation.StringRes
import com.cntn.cinemaseatmap.R
import com.cntn.cinemaseatmap.data.model.SeatBlock
import com.cntn.cinemaseatmap.data.model.SeatType
import com.cntn.cinemaseatmap.state.SeatDisplayState
import java.text.NumberFormat
import java.util.Locale

/** Maps model enums to user-facing strings (keeps the data layer free of Android resources). */
object Labels {

    @StringRes
    fun type(type: SeatType): Int = when (type) {
        SeatType.STANDARD -> R.string.type_standard
        SeatType.VIP -> R.string.type_vip
        SeatType.COUPLE -> R.string.type_couple
    }

    @StringRes
    fun status(state: SeatDisplayState): Int = when (state) {
        SeatDisplayState.AVAILABLE -> R.string.status_available
        SeatDisplayState.SELECTED -> R.string.status_selected
        SeatDisplayState.BOOKED -> R.string.status_booked
        SeatDisplayState.LOCKED -> R.string.status_locked
    }

    @StringRes
    fun block(block: SeatBlock): Int = when (block) {
        SeatBlock.LEFT -> R.string.block_left
        SeatBlock.CENTER -> R.string.block_center
        SeatBlock.RIGHT -> R.string.block_right
    }

    private val moneyFormat: NumberFormat = NumberFormat.getIntegerInstance(Locale.forLanguageTag("vi-VN"))

    fun money(amount: Long): String = moneyFormat.format(amount) + " đ"
}
