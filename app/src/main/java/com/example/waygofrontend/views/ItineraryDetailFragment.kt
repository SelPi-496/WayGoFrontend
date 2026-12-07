package com.example.waygofrontend.views

import android.app.AlertDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.PopupMenu
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.waygofrontend.MainActivity
import com.example.waygofrontend.R
import com.example.waygofrontend.data.WaygoData
import com.example.waygofrontend.data.model.Activity
import com.example.waygofrontend.data.model.Booking
import com.example.waygofrontend.databinding.FragmentItineraryDetailBinding
import com.example.waygofrontend.databinding.ItemActivityBinding
import com.example.waygofrontend.databinding.ItemSavedPlaceBinding
import com.example.waygofrontend.di.AppContainer
import com.example.waygofrontend.di.ViewModelFactory
import com.example.waygofrontend.ui.DateTimePickerHelper
import com.example.waygofrontend.ui.loadWaygoPhoto
import com.example.waygofrontend.ui.viewmodel.ItineraryViewModel
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import kotlinx.coroutines.launch

class ItineraryDetailFragment : Fragment() {

    private var _binding: FragmentItineraryDetailBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ItineraryViewModel by viewModels {
        ViewModelFactory {
            val repo = AppContainer.getRepository()
            ItineraryViewModel(repo, repo, repo)
        }
    }

    private var builtDayCount = 0

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentItineraryDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val mainActivity = requireActivity() as MainActivity
        val destId = arguments?.getString(ARG_DESTINATION) ?: mainActivity.selectedDestinationId()
        val tripId = arguments?.getString(ARG_TRIP_ID) ?: mainActivity.selectedTripId()

        binding.btnBack.setOnClickListener { findNavController().navigateUp() }
        binding.tvRange.setOnClickListener { pickTripDates() }
        binding.fabAddActivity.setOnClickListener { openAddActivity() }
        binding.fabAddActivity.setOnLongClickListener {
            triggerAiActivities(viewModel.state.value.selectedDay)
            true
        }
        binding.btnEmptyAdd.text = "✨ Nhờ Gemini AI tạo lịch trình ngày này"
        binding.btnEmptyAdd.setOnClickListener {
            triggerAiActivities(viewModel.state.value.selectedDay)
        }
        binding.btnBookForTrip.setOnClickListener {
            val trip = viewModel.state.value.trip
            val resolvedDestId = viewModel.state.value.destination?.id ?: trip?.destinationId ?: destId ?: "danang"
            val resolvedTripId = trip?.id ?: tripId ?: "trip_01"
            mainActivity.openBookingForTrip(resolvedDestId, resolvedTripId)
        }

        parentFragmentManager.setFragmentResultListener(
            AddActivityFragment.REQUEST_KEY,
            viewLifecycleOwner
        ) { _, bundle ->
            val currentDay = viewModel.state.value.selectedDay
            val targetDay = bundle.getInt(AddActivityFragment.KEY_DAY, currentDay)
            if (bundle.getBoolean(AddActivityFragment.KEY_GENERATE_AI, false)) {
                triggerAiActivities(targetDay)
                return@setFragmentResultListener
            }
            val time = bundle.getString(AddActivityFragment.KEY_TIME) ?: "21:00"
            val title = bundle.getString(AddActivityFragment.KEY_TITLE) ?: ""
            val place = bundle.getString(AddActivityFragment.KEY_PLACE) ?: ""
            val cost = bundle.getString(AddActivityFragment.KEY_COST) ?: "Miễn phí"
            viewModel.addActivity(targetDay, time, title, place, cost) { ok ->
                Toast.makeText(
                    requireContext(),
                    if (ok) getString(R.string.activity_added_demo) else "Không thể lưu hoạt động",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        observeViewModel()
        viewModel.loadItinerary(tripId, destId)
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshBookings()
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.state.collect { state ->
                val trip = state.trip
                val dest = state.destination
                if (trip != null) {
                    binding.tvRange.text = "${trip.range.uppercase()} · ĐỔI NGÀY"
                    val destName = dest?.name ?: trip.destinationId
                    binding.tvTitle.text = getString(R.string.itinerary_title, destName)
                    if (builtDayCount != trip.days) {
                        buildDayChips(trip.days, state.selectedDay)
                    } else {
                        updateSelectedChip(state.selectedDay)
                    }
                }
                renderTripBookings(state.bookings)
                renderDay(state.selectedDay, state.activities)
            }
        }
    }

    private fun renderTripBookings(bookings: List<Booking>) {
        val total = bookings.sumOf { WaygoData.parsePrice(it.price) }
        binding.tvTripBookingsTotal.text = "Tổng: ${WaygoData.formatPrice(total)}"
        if (bookings.isEmpty()) {
            binding.tvTripBookingsEmpty.visibility = View.VISIBLE
            binding.tripBookingsList.visibility = View.GONE
            binding.tripBookingsList.removeAllViews()
            return
        }
        binding.tvTripBookingsEmpty.visibility = View.GONE
        binding.tripBookingsList.visibility = View.VISIBLE
        val container = binding.tripBookingsList
        container.removeAllViews()
        bookings.forEachIndexed { index, booking ->
            val card = ItemSavedPlaceBinding.inflate(layoutInflater, container, false)
            card.photo.loadWaygoPhoto(WaygoData.bookingImageUrl(booking.service), WaygoData.serviceImageRes(booking.service, index))
            card.tvName.text = booking.service
            card.tvPlace.text = "${booking.price} · Chạm để Thanh toán / Hủy"
            card.tvBadge.text = booking.status
            val isPaid = booking.status.contains("thanh toán", ignoreCase = true) ||
                booking.status.contains("hoàn thành", ignoreCase = true)
            card.tvBadge.setTextColor(
                ContextCompat.getColor(
                    requireContext(),
                    if (isPaid) R.color.waygo_success else R.color.waygo_coral
                )
            )
            card.root.setOnClickListener { showBookingActionDialog(booking) }
            container.addView(card.root)
        }
    }

    private fun showBookingActionDialog(booking: Booking) {
        val builder = AlertDialog.Builder(requireContext())
            .setTitle(booking.service)
            .setMessage("Giá: ${booking.price}\nTrạng thái hiện tại: ${booking.status}\nMã đặt chỗ: ${booking.id}")
            .setNegativeButton("Hủy đặt chỗ") { _, _ ->
                viewModel.cancelBooking(booking.id) { ok ->
                    Toast.makeText(
                        requireContext(),
                        if (ok) "Đã hủy đơn đặt chỗ" else "Không thể hủy đơn",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            .setNeutralButton("Đóng", null)
        if (!booking.status.equals("Đã thanh toán", ignoreCase = true)) {
            builder.setPositiveButton("Xác nhận thanh toán") { _, _ ->
                viewModel.confirmPayment(booking) { ok ->
                    Toast.makeText(
                        requireContext(),
                        if (ok) "Đã cập nhật trạng thái: Đã thanh toán" else "Không thể cập nhật thanh toán",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
        builder.show()
    }

    private fun buildDayChips(totalDays: Int, selectedDay: Int) {
        builtDayCount = totalDays
        val group: ChipGroup = binding.dayChips
        group.removeAllViews()
        for (day in 1..totalDays) {
            val chip = Chip(requireContext()).apply {
                text = getString(R.string.day_n, day)
                isCheckable = true
                isChecked = day == selectedDay
                chipMinHeight = resources.getDimension(R.dimen.touch_target) * 0.8f
                setTextColor(
                    ContextCompat.getColorStateList(requireContext(), R.color.chip_text_color)
                )
                chipBackgroundColor =
                    ContextCompat.getColorStateList(requireContext(), R.color.chip_background_color)
                setChipStrokeColorResource(R.color.waygo_outline)
                chipStrokeWidth = resources.getDimension(R.dimen.card_stroke)
                chipCornerRadius = resources.getDimension(R.dimen.radius_sm)
                setOnClickListener { viewModel.selectDay(day) }
            }
            group.addView(chip)
        }
    }

    private fun updateSelectedChip(selectedDay: Int) {
        for (index in 0 until binding.dayChips.childCount) {
            val chip = binding.dayChips.getChildAt(index) as? Chip ?: continue
            chip.isChecked = index + 1 == selectedDay
        }
    }

    private fun renderDay(selectedDay: Int, activities: List<Activity>) {
        binding.tvDayTitle.text = getString(R.string.day_n, selectedDay)
        binding.tvDayCount.text = getString(R.string.activities_count, activities.size)
        binding.emptyState.visibility = if (activities.isEmpty()) View.VISIBLE else View.GONE

        val container = binding.timelineContainer
        container.removeAllViews()
        activities.forEachIndexed { index, activity ->
            val item = ItemActivityBinding.inflate(layoutInflater, container, false)
            item.tvTime.text = activity.time
            item.tvTitle.text = activity.title
            item.tvPlace.text = activity.place
            item.tvCost.text = activity.cost
            val dotColor = if (activity.dotColor != 0) {
                activity.dotColor
            } else {
                WaygoData.activityDotColor(index)
            }
            ViewCompat.setBackgroundTintList(
                item.dot,
                ContextCompat.getColorStateList(requireContext(), dotColor)
            )
            item.btnMore.setOnClickListener { anchor ->
                showActivityMenu(anchor, activity)
            }
            container.addView(item.root)
        }
    }

    private fun showActivityMenu(anchor: View, activity: Activity) {
        val popup = PopupMenu(requireContext(), anchor)
        popup.menu.add(0, 1, 0, "Chỉnh sửa hoạt động")
        popup.menu.add(0, 2, 1, "Xóa hoạt động")
        popup.setOnMenuItemClickListener { menuItem ->
            when (menuItem.itemId) {
                1 -> {
                    showEditActivityDialog(activity)
                    true
                }
                2 -> {
                    viewModel.deleteActivity(activity.id) { ok ->
                        Toast.makeText(
                            requireContext(),
                            if (ok) "Đã xóa hoạt động" else "Không thể xóa hoạt động",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                    true
                }
                else -> false
            }
        }
        popup.show()
    }

    private fun showEditActivityDialog(activity: Activity) {
        val container = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 12)
        }
        val etTitle = EditText(requireContext()).apply {
            hint = "Tên hoạt động"
            setText(activity.title)
        }
        val etTime = EditText(requireContext()).apply {
            hint = "Chạm để chọn giờ (HH:mm)"
            isFocusable = false
            isClickable = true
            setText(activity.time)
            setOnClickListener {
                DateTimePickerHelper.showTimePicker(requireContext(), text?.toString()) { picked ->
                    setText(picked)
                }
            }
        }
        val etPlace = EditText(requireContext()).apply {
            hint = "Địa điểm"
            setText(activity.place)
        }
        val etCost = EditText(requireContext()).apply {
            hint = "Chi phí"
            setText(activity.cost)
        }
        container.addView(etTitle)
        container.addView(etTime)
        container.addView(etPlace)
        container.addView(etCost)

        AlertDialog.Builder(requireContext())
            .setTitle("Chỉnh sửa hoạt động")
            .setView(container)
            .setPositiveButton("Lưu") { _, _ ->
                val newTitle = etTitle.text?.toString()?.trim().orEmpty()
                if (newTitle.isNotEmpty()) {
                    val updated = activity.copy(
                        title = newTitle,
                        time = etTime.text?.toString()?.trim().orEmpty().ifBlank { activity.time },
                        place = etPlace.text?.toString()?.trim().orEmpty(),
                        cost = etCost.text?.toString()?.trim().orEmpty().ifBlank { "Miễn phí" }
                    )
                    viewModel.updateActivity(updated) { ok ->
                        Toast.makeText(
                            requireContext(),
                            if (ok) "Đã cập nhật hoạt động" else "Không thể cập nhật hoạt động",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun triggerAiActivities(targetDay: Int) {
        binding.btnEmptyAdd.isEnabled = false
        binding.btnEmptyAdd.text = "Gemini AI đang tạo lịch trình..."
        viewModel.generateAiActivities(targetDay) { ok ->
            _binding?.btnEmptyAdd?.isEnabled = true
            _binding?.btnEmptyAdd?.text = "✨ Nhờ Gemini AI tạo lịch trình ngày này"
            Toast.makeText(
                requireContext(),
                if (ok) "Gemini AI đã tạo lịch trình Ngày $targetDay" else "Không thể tạo lịch trình tự động",
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    private fun pickTripDates() {
        val trip = viewModel.state.value.trip ?: return
        DateTimePickerHelper.showDateRangePicker(
            fragmentManager = parentFragmentManager,
            title = "Đổi ngày chuyến đi",
            allowPastDates = true,
            tag = "itinerary_edit_dates"
        ) { _, _, range, days ->
            viewModel.updateTripDates(range, days) { ok ->
                Toast.makeText(
                    requireContext(),
                    if (ok) "Đã cập nhật ngày: $range ($days ngày)" else "Không thể cập nhật ngày chuyến đi",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    private fun openAddActivity() {
        val args = Bundle().apply { putInt(AddActivityFragment.ARG_DAY, viewModel.state.value.selectedDay) }
        findNavController().navigate(R.id.action_itinerary_to_addActivity, args)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val ARG_DESTINATION = "destination_id"
        const val ARG_TRIP_ID = "trip_id"
    }
}
