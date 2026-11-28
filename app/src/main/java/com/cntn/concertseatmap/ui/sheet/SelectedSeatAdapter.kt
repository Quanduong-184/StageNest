package com.cntn.concertseatmap.ui.sheet

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.cntn.concertseatmap.R
import com.cntn.concertseatmap.data.model.Seat
import com.cntn.concertseatmap.databinding.ItemSelectedSeatBinding
import com.cntn.concertseatmap.state.SeatDisplayState
import com.cntn.concertseatmap.ui.Labels
import com.cntn.concertseatmap.ui.SelectedSeatItem

/** Rows of the "selected tickets" list. Tap = locate on the map, ✕ = deselect. */
class SelectedSeatAdapter(
    private val onItemClick: (Seat) -> Unit,
    private val onRemoveClick: (Seat) -> Unit,
) : ListAdapter<SelectedSeatItem, SelectedSeatAdapter.ViewHolder>(DIFF) {

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder =
        ViewHolder(ItemSelectedSeatBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) = holder.bind(getItem(position))

    inner class ViewHolder(private val binding: ItemSelectedSeatBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(item: SelectedSeatItem) {
            val seat = item.seat
            val context = binding.root.context
            binding.swatch.bindSeat(seat.tier, SeatDisplayState.AVAILABLE, seat.shape, dimmed = !item.matchesFilter)
            binding.seatTitle.text = Labels.seatTitle(context, seat)
            binding.seatInfo.text = context.getString(R.string.item_subtitle, seat.id, Labels.money(seat.price))
            binding.outsideFilterTag.isVisible = !item.matchesFilter
            binding.root.setOnClickListener { onItemClick(seat) }
            binding.removeButton.contentDescription = context.getString(R.string.cd_remove, seat.id)
            binding.removeButton.setOnClickListener { onRemoveClick(seat) }
        }
    }

    private companion object {
        val DIFF = object : DiffUtil.ItemCallback<SelectedSeatItem>() {
            override fun areItemsTheSame(oldItem: SelectedSeatItem, newItem: SelectedSeatItem) = oldItem.seat.id == newItem.seat.id
            override fun areContentsTheSame(oldItem: SelectedSeatItem, newItem: SelectedSeatItem) = oldItem == newItem
        }
    }
}
