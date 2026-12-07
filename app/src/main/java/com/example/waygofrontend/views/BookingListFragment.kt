package com.example.waygofrontend.views

import android.app.AlertDialog
import android.graphics.Paint
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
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
import com.example.waygofrontend.data.model.Booking
import com.example.waygofrontend.data.model.Hotel
import com.example.waygofrontend.data.model.ServiceItem
import com.example.waygofrontend.data.model.Trip
import com.example.waygofrontend.databinding.FragmentBookingListBinding
import com.example.waygofrontend.databinding.ItemHotelBinding
import com.example.waygofrontend.databinding.ItemSavedPlaceBinding
import com.example.waygofrontend.databinding.ItemServiceBinding
import com.example.waygofrontend.di.AppContainer
import com.example.waygofrontend.di.ViewModelFactory
import com.example.waygofrontend.ui.loadWaygoPhoto
import com.example.waygofrontend.ui.state.BookingUiState
import com.example.waygofrontend.ui.viewmodel.BookingViewModel
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class BookingListFragment : Fragment() {

    private var _binding: FragmentBookingListBinding? = null
    private val binding get() = _binding!!

    private val viewModel: BookingViewModel by viewModels {
        ViewModelFactory {
            val repo = AppContainer.getRepository()
            BookingViewModel(repo, repo, repo, repo)
        }
    }

    private enum class CatalogMode { HOTELS, SERVICES }

    private var catalogMode = CatalogMode.HOTELS
    private var currentQuery: String = ""
    private var currentFilterText: String? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentBookingListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.cardTripPicker.setOnClickListener { showTripPicker() }
        binding.tvMap.setOnClickListener {
            findNavController().navigate(R.id.action_booking_to_map)
        }

        binding.tabBookingHotels.setOnClickListener {
            catalogMode = CatalogMode.HOTELS
            renderCurrentState()
        }
        binding.tabBookingServices.setOnClickListener {
            catalogMode = CatalogMode.SERVICES
            renderCurrentState()
        }

        binding.etHotelSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                currentQuery = s?.toString()?.trim().orEmpty()
                applyFilters()
            }
        })

        binding.chipGroupFilters.setOnCheckedStateChangeListener { group, _ ->
            val chip = group.findViewById<Chip>(group.checkedChipId)
            currentFilterText = chip?.text?.toString()
            applyFilters()
        }

        observeViewModel()
        reloadFromSelectedTrip()
    }

    override fun onResume() {
        super.onResume()
        reloadFromSelectedTrip()
    }

    private fun reloadFromSelectedTrip() {
        val main = requireActivity() as? MainActivity
        val preferredDest = arguments?.getString(ExploreFragment.ARG_DESTINATION) ?: main?.selectedDestinationId()
        val preferredTrip = main?.selectedTripId()
        viewModel.loadForTrip(preferredTrip, preferredDest)
    }

    private fun applyFilters() {
        viewModel.filterHotels(
            query = currentQuery,
            filterChipText = currentFilterText,
            bestPriceLabel = getString(R.string.filter_best_price),
            centerLabel = getString(R.string.filter_center),
            poolLabel = getString(R.string.filter_pool),
            starsLabel = getString(R.string.filter_stars)
        )
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.state.collect { state ->
                state.selectedTrip?.let { trip ->
                    (requireActivity() as? MainActivity)?.setSelectedTrip(trip.destinationId, trip.id)
                }
                renderState(state)
            }
        }
    }

    private fun renderCurrentState() {
        renderState(viewModel.state.value)
    }

    private fun renderState(state: BookingUiState) {
        val trip = state.selectedTrip
        val destId = trip?.destinationId ?: state.destination?.id ?: "danang"
        val destName = state.destination?.name ?: state.destinationsMap[destId]?.name ?: destId
        val nights = WaygoData.nightsForTrip(trip?.days)

        binding.tvEyebrow.text = getString(R.string.booking_eyebrow, destName)
        if (trip != null) {
            binding.tvActiveTripTitle.text = "$destName · ${trip.range}"
            binding.tvActiveTripMeta.text = "${trip.days} ngày ($nights đêm) · ${trip.status}"
            binding.tvChangeTrip.visibility = if (state.trips.size > 1) View.VISIBLE else View.GONE
        } else {
            binding.tvActiveTripTitle.text = destName
            binding.tvActiveTripMeta.text = "Chưa có kế hoạch nào — chạm để tạo"
            binding.tvChangeTrip.text = "Tạo mới"
            binding.tvChangeTrip.visibility = View.VISIBLE
        }

        renderTripBookings(state.bookings, destName)
        renderModeTabs(destName)
        if (catalogMode == CatalogMode.HOTELS) {
            binding.etHotelSearch.hint = getString(R.string.search_hotel_hint, destName)
            binding.hotelFilterScroll.visibility = View.VISIBLE
            binding.tvMap.visibility = View.VISIBLE
            binding.hotelList.visibility = View.VISIBLE
            binding.serviceList.visibility = View.GONE
            renderHotels(state.hotels, state.savedHotelIds, destId, trip?.id)
        } else {
            binding.etHotelSearch.hint = "Tìm tour, vé máy bay, ẩm thực tại $destName..."
            binding.hotelFilterScroll.visibility = View.GONE
            binding.tvMap.visibility = View.GONE
            binding.hotelList.visibility = View.GONE
            binding.serviceList.visibility = View.VISIBLE
            renderServices(state.services, state.bookedServiceKeys, destName, trip)
        }
    }

    private fun renderModeTabs(destName: String) {
        val ctx = requireContext()
        binding.tabBookingServices.text = "Dịch vụ $destName"
        if (catalogMode == CatalogMode.HOTELS) {
            binding.tabBookingHotels.setBackgroundResource(R.drawable.bg_rounded_12)
            binding.tabBookingHotels.setTextColor(ContextCompat.getColor(ctx, R.color.waygo_blue))
            binding.tabBookingServices.background = null
            binding.tabBookingServices.setTextColor(ContextCompat.getColor(ctx, R.color.waygo_text_secondary))
        } else {
            binding.tabBookingServices.setBackgroundResource(R.drawable.bg_rounded_12)
            binding.tabBookingServices.setTextColor(ContextCompat.getColor(ctx, R.color.waygo_blue))
            binding.tabBookingHotels.background = null
            binding.tabBookingHotels.setTextColor(ContextCompat.getColor(ctx, R.color.waygo_text_secondary))
        }
    }

    private fun showTripPicker() {
        val state = viewModel.state.value
        val trips = state.trips
        if (trips.isEmpty()) {
            findNavController().navigate(R.id.tripPlannerFragment)
            return
        }
        val labels = trips.map { trip ->
            val destName = state.destinationsMap[trip.destinationId]?.name ?: trip.destinationId
            "$destName · ${trip.range} (${trip.days} ngày)"
        }.toTypedArray()
        val currentIdx = trips.indexOfFirst { it.id == state.selectedTrip?.id }.coerceAtLeast(0)
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Chọn kế hoạch để đặt chỗ")
            .setSingleChoiceItems(labels, currentIdx) { dialog, which ->
                val chosen = trips[which]
                (requireActivity() as? MainActivity)?.setSelectedTrip(chosen.destinationId, chosen.id)
                viewModel.loadForTrip(chosen.id, chosen.destinationId)
                dialog.dismiss()
            }
            .setNeutralButton("+ Tạo kế hoạch mới") { _, _ ->
                findNavController().navigate(R.id.tripPlannerFragment)
            }
            .setNegativeButton("Đóng", null)
            .show()
    }

    private fun renderTripBookings(bookings: List<Booking>, destName: String) {
        if (bookings.isEmpty()) {
            binding.myBookingsSection.visibility = View.GONE
            return
        }
        binding.myBookingsSection.visibility = View.VISIBLE
        val total = bookings.sumOf { WaygoData.parsePrice(it.price) }
        binding.tvTripBookingsHeader.text =
            "Đã đặt cho chuyến $destName (${bookings.size}) · Tổng ${WaygoData.formatPrice(total)}"
        val container = binding.myBookingsList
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

    private fun renderHotels(
        items: List<Hotel>,
        savedHotelIds: Set<String>,
        destId: String,
        tripId: String?
    ) {
        binding.tvMatchCount.text = getString(R.string.best_match_count, items.size)
        binding.tvMatchNote.text = getString(R.string.best_match_note)
        binding.tvEmptyBookingCatalog.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
        binding.tvEmptyBookingCatalog.text = "Không tìm thấy khách sạn phù hợp tại điểm đến này."

        val container = binding.hotelList
        container.removeAllViews()
        items.forEachIndexed { index, hotel ->
            val item = ItemHotelBinding.inflate(layoutInflater, container, false)
            item.photo.loadWaygoPhoto(hotel.imageUrl, WaygoData.hotelImageRes(hotel.id, index))
            item.tvBadge.text = hotel.badge
            item.tvName.text = hotel.name
            item.tvArea.text = hotel.area
            item.tvRating.text = "\u2605 " + hotel.rating
            item.tvAmenity.text = hotel.amenity
            item.tvReviews.text = getString(R.string.reviews_count, hotel.reviews)
            item.tvPrice.text = WaygoData.formatPrice(hotel.price)
            item.tvOldPrice.text = WaygoData.formatPrice(hotel.oldPrice)
            item.tvOldPrice.paintFlags = item.tvOldPrice.paintFlags or Paint.STRIKE_THRU_TEXT_FLAG

            val favorite = savedHotelIds.contains(hotel.id)
            item.btnFavorite.setImageResource(
                if (favorite) R.drawable.ic_heart_filled else R.drawable.ic_heart
            )
            item.btnFavorite.imageTintList = ContextCompat.getColorStateList(
                requireContext(),
                if (favorite) R.color.waygo_coral else R.color.waygo_text_secondary
            )
            item.btnFavorite.setOnClickListener {
                viewModel.toggleFavoriteHotel(hotel.id)
            }

            item.root.setOnClickListener {
                val args = Bundle().apply {
                    putString(BookingDetailFragment.ARG_HOTEL_ID, hotel.id)
                    putString(ExploreFragment.ARG_DESTINATION, hotel.destinationId.ifBlank { destId })
                    tripId?.let { putString(BookingDetailFragment.ARG_TRIP_ID, it) }
                }
                findNavController().navigate(R.id.action_booking_to_detail, args)
            }
            container.addView(item.root)
        }
    }

    private fun renderServices(
        items: List<ServiceItem>,
        bookedKeys: Set<String>,
        destName: String,
        trip: Trip?
    ) {
        binding.tvMatchCount.text = "${items.size} dịch vụ tại $destName"
        binding.tvMatchNote.text = "Vé máy bay, tour, ẩm thực & trải nghiệm cho chuyến đi"
        binding.tvEmptyBookingCatalog.visibility = if (items.isEmpty()) View.VISIBLE else View.GONE
        binding.tvEmptyBookingCatalog.text = "Chưa có dịch vụ phù hợp tại $destName."

        val container = binding.serviceList
        container.removeAllViews()
        items.forEachIndexed { index, service ->
            val item = ItemServiceBinding.inflate(layoutInflater, container, false)
            item.photo.loadWaygoPhoto(service.imageUrl, WaygoData.serviceImageRes(service.category, index))
            item.tvTitle.text = "${service.category}: ${service.title}"
            item.tvNote.text = service.note
            item.tvPrice.text = service.price
            item.tvRating.text = "\u2605 ${service.rating.ifBlank { "4.9" }}"

            val key = service.id.ifBlank { service.title }
            val chosen = bookedKeys.contains(key)
            item.btnChoose.setText(if (chosen) R.string.service_chosen else R.string.service_view)
            item.btnChoose.backgroundTintList = ContextCompat.getColorStateList(
                requireContext(),
                if (chosen) R.color.waygo_success else R.color.waygo_coral
            )
            item.btnChoose.setOnClickListener {
                if (chosen) return@setOnClickListener
                if (trip == null) {
                    Toast.makeText(requireContext(), "Vui lòng tạo kế hoạch trước khi đặt", Toast.LENGTH_SHORT).show()
                    findNavController().navigate(R.id.tripPlannerFragment)
                    return@setOnClickListener
                }
                viewModel.bookServiceForTrip(service) { ok ->
                    Toast.makeText(
                        requireContext(),
                        if (ok) "Đã đặt ${service.title} vào chuyến $destName" else "Không thể đặt dịch vụ",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            container.addView(item.root)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
