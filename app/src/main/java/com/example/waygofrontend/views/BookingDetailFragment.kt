package com.example.waygofrontend.views

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.waygofrontend.MainActivity
import com.example.waygofrontend.R
import com.example.waygofrontend.data.WaygoData
import com.example.waygofrontend.data.model.Destination
import com.example.waygofrontend.data.model.Hotel
import com.example.waygofrontend.data.model.Trip
import com.example.waygofrontend.databinding.FragmentBookingDetailBinding
import com.example.waygofrontend.di.AppContainer
import com.example.waygofrontend.di.ViewModelFactory
import com.example.waygofrontend.ui.DateTimePickerHelper
import com.example.waygofrontend.ui.loadWaygoPhoto
import com.example.waygofrontend.ui.viewmodel.BookingDetailViewModel
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class BookingDetailFragment : Fragment() {

    private var _binding: FragmentBookingDetailBinding? = null
    private val binding get() = _binding!!

    private val viewModel: BookingDetailViewModel by viewModels {
        ViewModelFactory {
            val repo = AppContainer.getRepository()
            BookingDetailViewModel(repo, repo, repo, repo)
        }
    }

    private var currentHotel: Hotel? = null
    private var currentDestination: Destination? = null
    private var currentTrip: Trip? = null
    private var customStartMillis: Long? = null
    private var customEndMillis: Long? = null
    private var checkInTime: String = "14:00"
    private var checkOutTime: String = "12:00"

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentBookingDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val destId = arguments?.getString(ExploreFragment.ARG_DESTINATION)
        val hotelId = arguments?.getString(ARG_HOTEL_ID)
        val tripId = arguments?.getString(ARG_TRIP_ID) ?: (requireActivity() as? MainActivity)?.selectedTripId()

        binding.btnBack.setOnClickListener { findNavController().navigateUp() }
        binding.btnFavorite.setOnClickListener {
            currentHotel?.let { hotel ->
                viewModel.toggleFavoriteHotel(hotel.id)
            }
        }

        binding.boxCheckIn.setOnClickListener { showDateTimeOptions(isCheckIn = true) }
        binding.boxCheckOut.setOnClickListener { showDateTimeOptions(isCheckIn = false) }

        binding.btnBookNow.setOnClickListener {
            val hotel = currentHotel ?: return@setOnClickListener
            val destName = currentDestination?.name ?: hotel.destinationId
            val nights = resolvedNights()
            val total = hotel.price * nights
            val resolvedTripId = currentTrip?.id ?: tripId ?: "trip_01"
            val detailLabel = when {
                customStartMillis != null && customEndMillis != null ->
                    "${DateTimePickerHelper.formatShortRange(customStartMillis!!, customEndMillis!!)} · $nights đêm · Nhận $checkInTime"
                currentTrip != null ->
                    "${currentTrip!!.range} · $nights đêm · Nhận $checkInTime"
                else ->
                    "$nights đêm · Nhận $checkInTime"
            }

            binding.btnBookNow.isEnabled = false
            viewModel.createHotelBooking(resolvedTripId, hotel, nights, total, detailLabel) { created ->
                _binding?.btnBookNow?.isEnabled = true
                if (created != null) {
                    binding.normalContainer.visibility = View.GONE
                    binding.confirmedContainer.visibility = View.VISIBLE
                    binding.tvSuccessMessage.text =
                        getString(R.string.booking_success_message, hotel.name, destName)
                    binding.tvBookingCode.text = created.id.uppercase()
                    binding.tvConfirmedTotal.text = WaygoData.formatPrice(total)
                    binding.root.scrollTo(0, 0)
                } else {
                    Toast.makeText(
                        requireContext(),
                        "Không thể tạo đặt phòng, vui lòng kiểm tra kết nối",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
        binding.btnDone.setOnClickListener { findNavController().navigateUp() }

        observeViewModel()
        viewModel.loadHotelDetail(hotelId, destId, tripId)
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.state.collect { state ->
                state.destination?.let { currentDestination = it }
                currentTrip = state.selectedTrip
                state.selectedHotel?.let { hotel ->
                    currentHotel = hotel
                    val trip = state.selectedTrip
                    val destName = currentDestination?.name ?: hotel.destinationId

                    binding.photo.loadWaygoPhoto(hotel.imageUrl, WaygoData.hotelImageRes(hotel.id))
                    binding.tvDestination.text = destName
                    binding.tvHotelName.text = hotel.name
                    binding.tvRating.text = "\u2605 ${hotel.rating}  ·  ${getString(R.string.reviews_count, hotel.reviews)}"

                    renderBookingDateAndTotal()

                    if (trip != null) {
                        val tripNights = WaygoData.nightsForTrip(trip.days)
                        binding.tvTripBanner.visibility = View.VISIBLE
                        binding.tvTripBanner.text =
                            "Kế hoạch: $destName · ${trip.range} ($tripNights đêm)"
                    } else {
                        binding.tvTripBanner.visibility = View.GONE
                    }

                    val favorite = state.savedHotelIds.contains(hotel.id)
                    binding.btnFavorite.setImageResource(
                        if (favorite) R.drawable.ic_heart_filled else R.drawable.ic_heart
                    )
                    binding.btnFavorite.imageTintList = ContextCompat.getColorStateList(
                        requireContext(),
                        if (favorite) R.color.waygo_coral else R.color.waygo_text_primary
                    )
                }
            }
        }
    }

    private fun resolvedNights(): Int {
        val s = customStartMillis
        val e = customEndMillis
        return if (s != null && e != null) {
            DateTimePickerHelper.computeNights(s, e)
        } else {
            WaygoData.nightsForTrip(currentTrip?.days)
        }
    }

    private fun renderBookingDateAndTotal() {
        val nights = resolvedNights()
        binding.tvTotalNightsLabel.text = "Tổng $nights đêm"
        currentHotel?.let { hotel ->
            binding.tvTotal.text = WaygoData.formatPrice(hotel.price * nights)
        }

        val s = customStartMillis
        val e = customEndMillis
        when {
            s != null && e != null -> {
                binding.tvCheckInValue.text = "${DateTimePickerHelper.formatShortDate(s)} · $checkInTime"
                binding.tvCheckOutValue.text = "${DateTimePickerHelper.formatShortDate(e)} · $checkOutTime"
            }
            currentTrip != null -> {
                val (rawStart, rawEnd) = WaygoData.checkInOutFromRange(currentTrip!!.range)
                val baseStart = rawStart.substringBefore("·").trim()
                val baseEnd = rawEnd.substringBefore("·").trim()
                binding.tvCheckInValue.text = "$baseStart · $checkInTime"
                binding.tvCheckOutValue.text = "$baseEnd · $checkOutTime"
            }
            else -> {
                val (defStart, defEnd) = DateTimePickerHelper.defaultTripDates()
                binding.tvCheckInValue.text = "${DateTimePickerHelper.formatShortDate(defStart)} · $checkInTime"
                binding.tvCheckOutValue.text = "${DateTimePickerHelper.formatShortDate(defEnd)} · $checkOutTime"
            }
        }
    }

    private fun showDateTimeOptions(isCheckIn: Boolean) {
        val timeOption = if (isCheckIn) {
            "Đổi giờ nhận phòng ($checkInTime)"
        } else {
            "Đổi giờ trả phòng ($checkOutTime)"
        }
        val items = arrayOf("Chọn ngày nhận – trả phòng", timeOption)
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Tùy chỉnh nhận / trả phòng")
            .setItems(items) { _, which ->
                if (which == 0) {
                    DateTimePickerHelper.showDateRangePicker(
                        fragmentManager = parentFragmentManager,
                        title = "Chọn ngày nhận & trả phòng",
                        initialStartMillis = customStartMillis,
                        initialEndMillis = customEndMillis,
                        allowPastDates = false,
                        tag = "hotel_date_range"
                    ) { start, end, _, _ ->
                        customStartMillis = start
                        customEndMillis = end
                        renderBookingDateAndTotal()
                    }
                } else {
                    val current = if (isCheckIn) checkInTime else checkOutTime
                    val defHour = if (isCheckIn) 14 else 12
                    DateTimePickerHelper.showTimePicker(
                        requireContext(),
                        current,
                        defaultHour = defHour,
                        defaultMinute = 0
                    ) { picked ->
                        if (isCheckIn) {
                            checkInTime = picked
                        } else {
                            checkOutTime = picked
                        }
                        renderBookingDateAndTotal()
                    }
                }
            }
            .setNegativeButton("Đóng", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val ARG_HOTEL_ID = "hotel_id"
        const val ARG_TRIP_ID = "trip_id"
    }
}
