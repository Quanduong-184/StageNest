package com.cntn.cinemaseatmap

import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnLayout
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.cntn.cinemaseatmap.data.model.Seat
import com.cntn.cinemaseatmap.data.model.SeatType
import com.cntn.cinemaseatmap.databinding.ActivityMainBinding
import com.cntn.cinemaseatmap.databinding.ItemLegendEntryBinding
import com.cntn.cinemaseatmap.state.SeatBookingEngine
import com.cntn.cinemaseatmap.state.SeatDisplayState
import com.cntn.cinemaseatmap.state.SeatFilter
import com.cntn.cinemaseatmap.ui.CinemaUiState
import com.cntn.cinemaseatmap.ui.CinemaViewModel
import com.cntn.cinemaseatmap.ui.Labels
import com.cntn.cinemaseatmap.ui.UiMessage
import com.cntn.cinemaseatmap.ui.legend.LegendSwatchView
import com.cntn.cinemaseatmap.ui.map.SeatMapView
import com.cntn.cinemaseatmap.ui.sheet.SelectedSeatAdapter
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

/**
 * Wires views to [CinemaViewModel]. It holds no seat state itself:
 *  user action -> ViewModel intent -> new CinemaUiState -> render() updates canvas, filter bar and sheet.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var sheetBehavior: BottomSheetBehavior<View>
    private val viewModel: CinemaViewModel by viewModels()

    private val selectedAdapter = SelectedSeatAdapter(
        onItemClick = { seat -> locateSeat(seat) },
        onRemoveClick = { seat -> viewModel.removeSelected(seat.id) },
    )

    private val chipTypes by lazy {
        mapOf(
            binding.chipAll.id to null,
            binding.chipStandard.id to SeatType.STANDARD,
            binding.chipVip.id to SeatType.VIP,
            binding.chipCouple.id to SeatType.COUPLE,
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applyWindowInsets()

        setupToolbar()
        setupMap()
        setupFilterBar()
        setupLegend()
        setupBottomSheet()
        observeViewModel()
    }

    // ============================================================== setup

    private fun applyWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsetsCompat.CONSUMED
        }
    }

    private fun setupToolbar() {
        val hall = viewModel.hall
        binding.toolbar.title = getString(R.string.hall_title, getString(R.string.app_name), hall.name)
        binding.toolbar.subtitle = getString(R.string.hall_subtitle, hall.movieTitle, hall.showtime)
    }

    private fun setupMap() = with(binding) {
        seatMapView.setHall(viewModel.hall)
        seatMapView.bottomInset = resources.getDimension(R.dimen.sheet_peek_height)
        seatMapView.listener = object : SeatMapView.Listener {
            override fun onSeatTapped(seatId: String) = viewModel.onSeatTapped(seatId)
            override fun onEmptyAreaTapped() = viewModel.onEmptyAreaTapped()
        }
        zoomInButton.setOnClickListener { seatMapView.zoomIn() }
        zoomOutButton.setOnClickListener { seatMapView.zoomOut() }
        // Reset View only moves the camera; filters and selection are kept on purpose.
        resetViewButton.setOnClickListener { seatMapView.resetView() }
        legendButton.setOnClickListener { viewModel.setLegendVisible(!legendCard.isVisible) }
    }

    private fun setupFilterBar() = with(binding) {
        typeChipGroup.setOnCheckedStateChangeListener { _, checkedIds ->
            val type = checkedIds.firstOrNull()?.let { chipTypes[it] }
            viewModel.setTypeFilter(type)
        }
        chipOnlyAvailable.setOnCheckedChangeListener { _, checked -> viewModel.setOnlyAvailable(checked) }
        searchInput.doAfterTextChanged { viewModel.setQuery(it?.toString().orEmpty()) }
        searchInput.setOnEditorActionListener { view, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                hideKeyboard(view)
                view.clearFocus()
                true
            } else {
                false
            }
        }
        clearFilterButton.setOnClickListener { viewModel.clearFilters() }
        emptyClearButton.setOnClickListener { viewModel.clearFilters() }
    }

    private fun setupLegend() {
        data class Entry(val labelRes: Int, val bind: (LegendSwatchView) -> Unit)

        val entries = listOf(
            Entry(R.string.legend_standard) { it.bindSeat(SeatType.STANDARD, SeatDisplayState.AVAILABLE) },
            Entry(R.string.legend_selected) { it.bindSeat(SeatType.STANDARD, SeatDisplayState.SELECTED) },
            Entry(R.string.legend_vip) { it.bindSeat(SeatType.VIP, SeatDisplayState.AVAILABLE) },
            Entry(R.string.legend_booked) { it.bindSeat(SeatType.STANDARD, SeatDisplayState.BOOKED) },
            Entry(R.string.legend_couple) { it.bindSeat(SeatType.COUPLE, SeatDisplayState.AVAILABLE) },
            Entry(R.string.legend_locked) { it.bindSeat(SeatType.STANDARD, SeatDisplayState.LOCKED) },
            Entry(R.string.legend_focused) { it.bindSeat(SeatType.STANDARD, SeatDisplayState.AVAILABLE, focused = true) },
            Entry(R.string.legend_dimmed) { it.bindSeat(SeatType.STANDARD, SeatDisplayState.AVAILABLE, dimmed = true) },
            Entry(R.string.legend_aisle) { it.bindStructure(LegendSwatchView.Kind.AISLE) },
            Entry(R.string.legend_exit) { it.bindStructure(LegendSwatchView.Kind.EXIT) },
        )
        val inflater = LayoutInflater.from(this)
        for (entry in entries) {
            val item = ItemLegendEntryBinding.inflate(inflater, binding.legendGrid, false)
            entry.bind(item.swatch)
            item.label.setText(entry.labelRes)
            binding.legendGrid.addView(item.root)
        }
    }

    private fun setupBottomSheet() = with(binding) {
        sheetBehavior = BottomSheetBehavior.from(bottomSheet)
        // The expanded sheet must never cover the whole map.
        coordinator.doOnLayout { parent ->
            val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
            if (landscape) {
                // Short screen: keep 60% height but narrow the sheet so both sides of the map stay visible.
                sheetBehavior.maxWidth = (SHEET_MAX_WIDTH_LANDSCAPE_DP * resources.displayMetrics.density).toInt()
                sheetBehavior.maxHeight = (parent.height * 0.6f).toInt()
            } else {
                // Portrait: at most 60% of the screen and at least 35% of the map area left uncovered.
                val keepMapVisible = mapContainer.top + mapContainer.height * 0.35f
                sheetBehavior.maxHeight = minOf(parent.height * 0.6f, parent.height - keepMapVisible).toInt()
            }
        }

        sheetHeader.setOnClickListener {
            sheetBehavior.state = if (sheetBehavior.state == BottomSheetBehavior.STATE_EXPANDED) {
                BottomSheetBehavior.STATE_COLLAPSED
            } else {
                BottomSheetBehavior.STATE_EXPANDED
            }
        }
        bookButton.setOnClickListener { viewModel.confirmBooking() }
        clearSelectionButton.setOnClickListener { viewModel.clearSelection() }
        toggleSeatButton.setOnClickListener { viewModel.toggleFocusedSeat() }
        locateButton.setOnClickListener {
            viewModel.uiState.value.focused?.let { locateSeat(it.seat) }
        }
        selectedList.layoutManager = LinearLayoutManager(this@MainActivity)
        selectedList.adapter = selectedAdapter
        selectedList.itemAnimator = null // instant, flicker-free updates
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch { viewModel.uiState.collect(::render) }
                launch { viewModel.messages.collect(::showMessage) }
            }
        }
    }

    // ============================================================== render

    private fun render(state: CinemaUiState) {
        binding.seatMapView.render(state.render)
        renderFilter(state)
        binding.legendCard.isVisible = state.legendVisible
        binding.legendButton.isChecked = state.legendVisible
        renderSheetHeader(state)
        renderDetails(state)
        renderSelection(state)
    }

    private fun renderFilter(state: CinemaUiState) = with(binding) {
        val filter = state.filter
        val chipId = chipTypes.entries.first { it.value == filter.type }.key
        if (typeChipGroup.checkedChipId != chipId) typeChipGroup.check(chipId)
        if (chipOnlyAvailable.isChecked != filter.onlyAvailable) chipOnlyAvailable.isChecked = filter.onlyAvailable
        if (searchInput.text?.toString().orEmpty() != filter.query) searchInput.setText(filter.query)

        filterStatusBar.isVisible = filter.isActive
        val noResult = filter.isActive && state.matchCount == 0
        emptyResultCard.isVisible = noResult
        if (filter.isActive) {
            val description = describe(filter)
            filterStatusText.text = if (noResult) {
                getString(R.string.filter_status_empty, description)
            } else {
                getString(R.string.filter_status, description, state.matchCount)
            }
            filterStatusText.setTextColor(getColor(if (noResult) R.color.cinema_error else R.color.cinema_text_muted))
        }
    }

    private fun describe(filter: SeatFilter): String = buildList {
        filter.type?.let { add(getString(R.string.filter_part_type, getString(Labels.type(it)))) }
        if (filter.onlyAvailable) add(getString(R.string.filter_part_available))
        if (filter.normalizedQuery.isNotEmpty()) add(getString(R.string.filter_part_query, filter.normalizedQuery))
    }.joinToString(" · ")

    private fun renderSheetHeader(state: CinemaUiState) = with(binding) {
        val focused = state.focused
        val count = state.selectedItems.size
        sheetTitle.text = when {
            focused != null -> getString(
                R.string.sheet_title_focused,
                focused.seat.id,
                getString(Labels.type(focused.seat.type)),
                getString(Labels.status(focused.displayState)),
            )
            count > 0 -> getString(R.string.sheet_title_selection, count)
            else -> getString(R.string.sheet_title_none)
        }
        sheetSubtitle.text = if (count > 0) {
            getString(R.string.sheet_summary, count, Labels.money(state.totalPrice))
        } else {
            getString(R.string.sheet_hint)
        }
        bookButton.isEnabled = count > 0
        bookButton.text = if (count > 0) getString(R.string.book_count, count) else getString(R.string.book)
    }

    private fun renderDetails(state: CinemaUiState) = with(binding) {
        val focused = state.focused
        detailsEmpty.isVisible = focused == null
        detailsContainer.isVisible = focused != null
        if (focused == null) return@with

        val seat = focused.seat
        detailSwatch.bindSeat(seat.type, focused.displayState)
        detailHeadline.text = getString(R.string.details_headline, seat.id)
        detailBody.text = getString(
            R.string.details_body,
            focused.zoneName,
            seat.row.toString(),
            seat.number,
            getString(Labels.block(seat.block)),
            getString(Labels.type(seat.type)),
            Labels.money(seat.price),
            getString(Labels.status(focused.displayState)),
        )
        detailOutsideFilter.isVisible = !focused.matchesFilter
        val selectable = focused.displayState == SeatDisplayState.AVAILABLE || focused.displayState == SeatDisplayState.SELECTED
        toggleSeatButton.isVisible = selectable
        toggleSeatButton.setText(
            if (focused.displayState == SeatDisplayState.SELECTED) R.string.action_deselect else R.string.action_select,
        )
    }

    private fun renderSelection(state: CinemaUiState) = with(binding) {
        val items = state.selectedItems
        selectedHeader.text = getString(R.string.selected_header, items.size, SeatBookingEngine.MAX_SELECTION)
        selectedEmpty.isVisible = items.isEmpty()
        clearSelectionButton.isEnabled = items.isNotEmpty()
        totalRow.isVisible = items.isNotEmpty()
        totalText.text = Labels.money(state.totalPrice)
        selectedAdapter.submitList(items)
    }

    // ============================================================== actions

    /** Bottom sheet -> canvas: focus the seat, collapse the sheet and fly the camera to it. */
    private fun locateSeat(seat: Seat) {
        viewModel.focusSeat(seat.id)
        sheetBehavior.state = BottomSheetBehavior.STATE_COLLAPSED
        binding.seatMapView.focusOnSeat(seat.id)
    }

    private fun showMessage(message: UiMessage) {
        Snackbar.make(binding.coordinator, getString(message.resId, *message.args), Snackbar.LENGTH_SHORT)
            .setAnchorView(binding.bottomSheet)
            .show()
    }

    private fun hideKeyboard(view: View) {
        getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(view.windowToken, 0)
    }

    private companion object {
        const val SHEET_MAX_WIDTH_LANDSCAPE_DP = 560
    }
}
