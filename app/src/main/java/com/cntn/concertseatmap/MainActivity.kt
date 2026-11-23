package com.cntn.concertseatmap

import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.GridLayout
import androidx.activity.OnBackPressedCallback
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
import com.cntn.concertseatmap.data.model.Category
import com.cntn.concertseatmap.data.model.Seat
import com.cntn.concertseatmap.data.model.SeatShape
import com.cntn.concertseatmap.data.model.Tier
import com.cntn.concertseatmap.databinding.ActivityMainBinding
import com.cntn.concertseatmap.databinding.DialogLegendBinding
import com.cntn.concertseatmap.databinding.ItemLegendEntryBinding
import com.cntn.concertseatmap.databinding.ItemPriceLineBinding
import com.cntn.concertseatmap.state.SeatBookingEngine
import com.cntn.concertseatmap.state.SeatDisplayState
import com.cntn.concertseatmap.state.SeatFilter
import com.cntn.concertseatmap.ui.ConcertUiState
import com.cntn.concertseatmap.ui.ConcertViewModel
import com.cntn.concertseatmap.ui.Labels
import com.cntn.concertseatmap.ui.UiMessage
import com.cntn.concertseatmap.ui.legend.LegendSwatchView
import com.cntn.concertseatmap.ui.map.SeatGlyphPainter
import com.cntn.concertseatmap.ui.map.SeatMapView
import com.cntn.concertseatmap.ui.sheet.SelectedSeatAdapter
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.divider.MaterialDividerItemDecoration
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch

/**
 * Wires views to [ConcertViewModel]. It holds no seat state itself:
 *  user action -> ViewModel intent -> new ConcertUiState -> render() updates canvas, filter bar and sheet.
 */
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private lateinit var sheetBehavior: BottomSheetBehavior<View>
    private val viewModel: ConcertViewModel by viewModels()

    /** Pure view state (not business state): is the search field open? */
    private var searchOpen = false

    private val selectedAdapter = SelectedSeatAdapter(
        onItemClick = { seat -> locateSeat(seat) },
        onRemoveClick = { seat -> viewModel.removeSelected(seat.id) },
    )

    private val closeSectionOnBack = object : OnBackPressedCallback(false) {
        override fun handleOnBackPressed() = viewModel.closeSection()
    }

    private val chipCategories by lazy {
        mapOf(
            binding.chipAll.id to null,
            binding.chipStanding.id to Category.STANDING,
            binding.chipVip.id to Category.VIP,
            binding.chipStandard.id to Category.STANDARD,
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
        searchOpen = savedInstanceState?.getBoolean(KEY_SEARCH_OPEN) ?: false
        applyWindowInsets()

        setupHeader()
        setupMap()
        setupFilterBar()
        setupLegendStrip()
        setupBottomSheet()
        observeViewModel()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_SEARCH_OPEN, searchOpen)
    }

    // ============================================================== setup

    private fun applyWindowInsets() {
        ViewCompat.setOnApplyWindowInsetsListener(binding.root) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout())
            view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
            WindowInsetsCompat.CONSUMED
        }
    }

    private fun setupHeader() {
        val venue = viewModel.venue
        binding.eventTitle.text = venue.eventTitle
        binding.eventMeta.text = getString(R.string.event_meta, venue.venueName, venue.showTime)
        binding.searchButton.setOnClickListener {
            val hasQuery = binding.searchInput.text?.isNotEmpty() == true
            searchOpen = !binding.searchLayout.isVisible || hasQuery
            binding.searchLayout.isVisible = searchOpen
            if (searchOpen) {
                binding.searchInput.requestFocus()
                getSystemService(InputMethodManager::class.java)?.showSoftInput(binding.searchInput, 0)
            } else {
                hideKeyboard(binding.searchInput)
            }
        }
    }

    private fun setupMap() = with(binding) {
        seatMapView.setVenue(viewModel.venue)
        seatMapView.bottomInset = resources.getDimension(R.dimen.sheet_peek_height)
        // Leaves room for the floating section header (48dp + 2 x 12dp margins).
        seatMapView.topInset = resources.getDimension(R.dimen.map_top_inset)
        seatMapView.listener = object : SeatMapView.Listener {
            override fun onSectionTapped(sectionCode: String) = viewModel.onSectionTapped(sectionCode)
            override fun onSeatTapped(seatId: String) = viewModel.onSeatTapped(seatId)
            override fun onEmptyAreaTapped() = viewModel.onEmptyAreaTapped()
        }
        zoomInButton.setOnClickListener { seatMapView.zoomIn() }
        zoomOutButton.setOnClickListener { seatMapView.zoomOut() }
        // Reset View only moves the camera; filters and selection are kept on purpose.
        resetViewButton.setOnClickListener { seatMapView.resetView() }
        sectionBackButton.setOnClickListener { viewModel.closeSection() }
        // System back closes the open section before leaving the app.
        onBackPressedDispatcher.addCallback(this@MainActivity, closeSectionOnBack)
    }

    private fun setupFilterBar() = with(binding) {
        categoryChipGroup.setOnCheckedStateChangeListener { _, checkedIds ->
            viewModel.setCategoryFilter(checkedIds.firstOrNull()?.let { chipCategories[it] })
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
        clearFilterButton.setOnClickListener { clearFilters() }
        emptyClearButton.setOnClickListener { clearFilters() }
    }

    private fun clearFilters() {
        viewModel.clearFilters()
        searchOpen = false
        hideKeyboard(binding.searchInput)
    }

    // ---- Legend: compact strip (always visible) + full dialog --------------------------------

    private data class LegendEntry(val label: String, val bind: (LegendSwatchView) -> Unit)

    private fun shapeOf(tier: Tier) = if (tier.category == Category.STANDING) SeatShape.TILE else SeatShape.DOT

    private fun stateEntries() = listOf(
        LegendEntry(getString(R.string.legend_selected)) { it.bindSeat(Tier.SVIP, SeatDisplayState.SELECTED) },
        LegendEntry(getString(R.string.legend_booked)) { it.bindSeat(Tier.SVIP, SeatDisplayState.BOOKED) },
        LegendEntry(getString(R.string.legend_locked)) { it.bindSeat(Tier.SVIP, SeatDisplayState.LOCKED) },
    )

    private fun tierEntries(compact: Boolean) = Tier.entries.map { tier ->
        val price = if (compact) Labels.compactMoney(tier.price) else Labels.money(tier.price)
        LegendEntry(getString(R.string.legend_tier_price, tier.displayName, price)) {
            it.bindSeat(tier, SeatDisplayState.AVAILABLE, shapeOf(tier))
        }
    }

    private fun setupLegendStrip() {
        val entries = stateEntries() + tierEntries(compact = true)
        entries.forEach { addLegendItem(binding.legendStrip, it) }
        binding.legendButton.setOnClickListener { showFullLegend() }
    }

    private fun addLegendItem(parent: ViewGroup, entry: LegendEntry, cell: Boolean = false) {
        val item = ItemLegendEntryBinding.inflate(LayoutInflater.from(this), parent, false)
        entry.bind(item.swatch)
        item.label.text = entry.label
        if (cell) {
            item.label.setTextColor(getColor(R.color.cs_text))
            item.root.layoutParams = GridLayout.LayoutParams(
                GridLayout.spec(GridLayout.UNDEFINED), GridLayout.spec(GridLayout.UNDEFINED, 1f),
            ).apply {
                width = 0
                setMargins(0, 6.dp, 0, 6.dp)
            }
        }
        parent.addView(item.root)
    }

    private fun showFullLegend() {
        val dialog = DialogLegendBinding.inflate(layoutInflater)
        val states = stateEntries() + listOf(
            LegendEntry(getString(R.string.legend_focused)) { it.bindSeat(Tier.SVIP, SeatDisplayState.AVAILABLE, focused = true) },
            LegendEntry(getString(R.string.legend_dimmed)) { it.bindSeat(Tier.SVIP, SeatDisplayState.AVAILABLE, dimmed = true) },
            LegendEntry(getString(R.string.legend_seat_dot)) { it.bindSeat(Tier.CAT1, SeatDisplayState.AVAILABLE, SeatShape.DOT) },
            LegendEntry(getString(R.string.legend_standing_tile)) { it.bindSeat(Tier.GA2, SeatDisplayState.AVAILABLE, SeatShape.TILE) },
        )
        val structure = listOf(
            LegendEntry(getString(R.string.legend_stage)) { it.bindStructure(LegendSwatchView.Kind.STAGE) },
            LegendEntry(getString(R.string.legend_gate)) { it.bindStructure(LegendSwatchView.Kind.GATE) },
            LegendEntry(getString(R.string.legend_concourse)) { it.bindStructure(LegendSwatchView.Kind.CONCOURSE) },
            LegendEntry(getString(R.string.legend_sold_out)) { it.bindStructure(LegendSwatchView.Kind.SOLD_OUT) },
            LegendEntry(getString(R.string.legend_closed)) { it.bindStructure(LegendSwatchView.Kind.CLOSED) },
        )
        states.forEach { addLegendItem(dialog.legendStates, it, cell = true) }
        tierEntries(compact = false).forEach { addLegendItem(dialog.legendTiers, it, cell = true) }
        structure.forEach { addLegendItem(dialog.legendStructure, it, cell = true) }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.legend_title)
            .setView(dialog.root)
            .setPositiveButton(R.string.legend_close, null)
            .show()
    }

    // ---- Bottom sheet -----------------------------------------------------------------------

    private fun setupBottomSheet() = with(binding) {
        sheetBehavior = BottomSheetBehavior.from(bottomSheet)
        // The expanded sheet must never cover the whole map.
        val landscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        if (landscape) {
            // Short screen: narrow, centred sheet so both sides of the map stay visible.
            // Set before the first layout pass (it does not depend on the view size).
            sheetBehavior.maxWidth = (SHEET_MAX_WIDTH_LANDSCAPE_DP * resources.displayMetrics.density).toInt()
        }
        coordinator.doOnLayout { parent ->
            sheetBehavior.maxHeight = if (landscape) {
                (parent.height * 0.62f).toInt()
            } else {
                // Portrait: at most 62% of the screen and at least 35% of the map area left uncovered.
                val keepMapVisible = mapContainer.top + mapContainer.height * 0.35f
                minOf(parent.height * 0.62f, parent.height - keepMapVisible).toInt()
            }
            bottomSheet.requestLayout()
        }

        sheetHeader.setOnClickListener {
            sheetBehavior.state = if (sheetBehavior.state == BottomSheetBehavior.STATE_EXPANDED) {
                BottomSheetBehavior.STATE_COLLAPSED
            } else {
                BottomSheetBehavior.STATE_EXPANDED
            }
        }
        checkoutButton.setOnClickListener { viewModel.confirmBooking() }
        clearSelectionButton.setOnClickListener { viewModel.clearSelection() }
        toggleSeatButton.setOnClickListener { viewModel.toggleFocusedSeat() }
        locateButton.setOnClickListener { viewModel.uiState.value.focused?.let { locateSeat(it.seat) } }

        selectedList.layoutManager = LinearLayoutManager(this@MainActivity)
        selectedList.adapter = selectedAdapter
        selectedList.itemAnimator = null // instant, flicker-free updates
        selectedList.addItemDecoration(
            MaterialDividerItemDecoration(this@MainActivity, MaterialDividerItemDecoration.VERTICAL).apply {
                dividerColor = getColor(R.color.cs_outline)
                dividerInsetStart = 68.dp
                isLastItemDecorated = false
            },
        )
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

    private fun render(state: ConcertUiState) {
        binding.seatMapView.render(state.render)
        renderLevel(state)
        renderFilter(state)
        renderSheetHeader(state)
        renderDetails(state)
        renderSelection(state)
    }

    /** Overview hint vs. section header ("← SVIP B · còn 102/185 chỗ"). */
    private fun renderLevel(state: ConcertUiState) = with(binding) {
        val open = state.openSection
        closeSectionOnBack.isEnabled = open != null
        overviewHint.isVisible = open == null
        sectionHeader.isVisible = open != null
        if (open == null) return@with
        val section = open.section
        sectionTitle.text = section.name
        sectionSubtitle.text = getString(
            R.string.section_subtitle,
            Labels.money(section.tier.price),
            getString(Labels.kind(section.seats.first().shape)),
            open.stats.available,
            open.stats.total,
        )
        sectionColor.backgroundTintList = ColorStateList.valueOf(getColor(SeatGlyphPainter.tierColorRes(section.tier)))
    }

    private fun renderFilter(state: ConcertUiState) = with(binding) {
        val filter = state.filter
        val chipId = chipCategories.entries.first { it.value == filter.category }.key
        if (categoryChipGroup.checkedChipId != chipId) categoryChipGroup.check(chipId)
        if (chipOnlyAvailable.isChecked != filter.onlyAvailable) chipOnlyAvailable.isChecked = filter.onlyAvailable
        if (searchInput.text?.toString().orEmpty() != filter.query) searchInput.setText(filter.query)
        searchLayout.isVisible = searchOpen || filter.query.isNotEmpty()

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
            filterStatusText.setTextColor(getColor(if (noResult) R.color.cs_error else R.color.cs_text_muted))
        }
    }

    private fun describe(filter: SeatFilter): String = buildList {
        filter.category?.let { add(getString(R.string.filter_part_category, getString(Labels.category(it)))) }
        if (filter.onlyAvailable) add(getString(R.string.filter_part_available))
        if (filter.normalizedQuery.isNotEmpty()) add(getString(R.string.filter_part_query, filter.normalizedQuery))
    }.joinToString(" · ")

    private fun renderSheetHeader(state: ConcertUiState) = with(binding) {
        val focused = state.focused
        val count = state.selectedItems.size
        sheetContext.text = when {
            focused != null -> getString(
                R.string.sheet_focused,
                Labels.seatTitle(this@MainActivity, focused.seat),
                getString(Labels.status(focused.displayState)),
            )
            state.openSection != null -> with(state.openSection) {
                getString(R.string.sheet_section, section.name, stats.available, stats.total)
            }
            count > 0 -> getString(R.string.sheet_selection, count, state.selectedItems.joinToString(", ") { it.seat.id })
            else -> getString(R.string.sheet_hint)
        }
        sheetTotal.text = if (count > 0) {
            Labels.money(state.totalPrice)
        } else if (state.openSection != null) {
            getString(R.string.price_per_ticket, Labels.money(state.openSection.section.tier.price))
        } else {
            getString(R.string.price_from, Labels.money(Tier.entries.minOf { it.price }))
        }
        checkoutButton.isEnabled = count > 0
        checkoutButton.text = if (count > 0) getString(R.string.checkout_count, count) else getString(R.string.checkout)
    }

    private fun renderDetails(state: ConcertUiState) = with(binding) {
        val focused = state.focused
        detailsEmpty.isVisible = focused == null
        detailsContainer.isVisible = focused != null
        if (focused == null) return@with

        val seat = focused.seat
        detailSwatch.bindSeat(seat.tier, focused.displayState, seat.shape)
        detailTitle.text = Labels.seatTitle(this@MainActivity, seat)
        detailSubtitle.text = getString(
            R.string.details_subtitle,
            seat.tier.displayName,
            getString(Labels.category(seat.category)),
            getString(Labels.kind(seat.shape)),
        )
        detailPrice.text = Labels.money(seat.price)
        detailCode.text = seat.id
        styleStatusPill(focused.displayState)
        detailOutsideFilter.isVisible = !focused.matchesFilter

        val selectable = focused.displayState == SeatDisplayState.AVAILABLE || focused.displayState == SeatDisplayState.SELECTED
        toggleSeatButton.isVisible = selectable
        toggleSeatButton.setText(
            if (focused.displayState == SeatDisplayState.SELECTED) R.string.action_deselect else R.string.action_select,
        )
    }

    private fun styleStatusPill(displayState: SeatDisplayState) {
        val (fg, bg) = when (displayState) {
            SeatDisplayState.AVAILABLE -> getColor(R.color.cs_success).let { it to SeatGlyphPainter.withAlpha(it, 0.16f) }
            SeatDisplayState.SELECTED -> getColor(R.color.cs_on_brand_container) to getColor(R.color.cs_brand_container)
            SeatDisplayState.BOOKED -> getColor(R.color.cs_text_muted) to getColor(R.color.cs_surface_highest)
            SeatDisplayState.LOCKED -> getColor(R.color.cs_warning).let { it to SeatGlyphPainter.withAlpha(it, 0.16f) }
        }
        binding.detailStatus.text = getString(Labels.status(displayState))
        binding.detailStatus.setTextColor(fg)
        binding.detailStatus.backgroundTintList = ColorStateList.valueOf(bg)
    }

    private fun renderSelection(state: ConcertUiState) = with(binding) {
        val items = state.selectedItems
        selectedCount.text = getString(R.string.selected_count, items.size, SeatBookingEngine.MAX_SELECTION)
        selectedEmpty.text = getString(R.string.selected_empty, SeatBookingEngine.MAX_SELECTION)
        selectedEmpty.isVisible = items.isEmpty()
        clearSelectionButton.isEnabled = items.isNotEmpty()
        selectedAdapter.submitList(items)

        summarySection.isVisible = items.isNotEmpty()
        summaryLines.removeAllViews()
        for (line in state.priceLines) {
            val row = ItemPriceLineBinding.inflate(layoutInflater, summaryLines, false)
            val shape = shapeOf(line.tier)
            row.swatch.bindSeat(line.tier, SeatDisplayState.AVAILABLE, shape)
            row.lineLabel.text = getString(R.string.summary_line, line.tier.displayName, line.count)
            row.lineAmount.text = Labels.money(line.subtotal)
            summaryLines.addView(row.root)
        }
        summaryTotal.text = Labels.money(state.totalPrice)
    }

    // ============================================================== actions

    /** Bottom sheet -> canvas: focus the position, collapse the sheet and fly the camera to it. */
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

    private val Int.dp: Int get() = (this * resources.displayMetrics.density).toInt()

    private companion object {
        const val SHEET_MAX_WIDTH_LANDSCAPE_DP = 560
        const val KEY_SEARCH_OPEN = "search_open"
    }
}
