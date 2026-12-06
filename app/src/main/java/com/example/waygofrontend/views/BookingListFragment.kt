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
import com.example.waygofrontend.databinding.FragmentBookingListBinding
import com.example.waygofrontend.databinding.ItemHotelBinding
import com.example.waygofrontend.databinding.ItemSavedPlaceBinding
import com.example.waygofrontend.di.AppContainer
import com.example.waygofrontend.di.ViewModelFactory
import com.example.waygofrontend.ui.viewmodel.BookingViewModel
import com.google.android.material.chip.Chip
import kotlinx.coroutines.launch

class BookingListFragment : Fragment() {

    private var _binding: FragmentBookingListBinding? = null
    private val binding get() = _binding!!

    private val viewModel: BookingViewModel by viewModels {
        ViewModelFactory {
            val repo = AppContainer.getRepository()
            BookingViewModel(repo, repo, repo)
        }
    }

    private var currentDestinationId: String = "danang"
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

        val selectedId = (requireActivity() as MainActivity).selectedDestinationId()
        currentDestinationId = arguments?.getString(ExploreFragment.ARG_DESTINATION) ?: selectedId ?: "danang"

        binding.tvMap.setOnClickListener {
            findNavController().navigate(R.id.action_booking_to_map)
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
        viewModel.loadHotels(currentDestinationId)
    }

    override fun onResume() {
        super.onResume()
        viewModel.loadHotels(currentDestinationId)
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
                val destName = state.destination?.name ?: currentDestinationId
                binding.tvEyebrow.text = getString(R.string.booking_eyebrow, destName)
                binding.etHotelSearch.hint = getString(R.string.search_hotel_hint, destName)
                renderBookings(state.bookings)
                render(state.hotels, state.savedHotelIds, state.destination?.id ?: currentDestinationId)
            }
        }
    }

    private fun renderBookings(bookings: List<Booking>) {
        if (bookings.isEmpty()) {
            binding.myBookingsSection.visibility = View.GONE
            return
        }
        binding.myBookingsSection.visibility = View.VISIBLE
        val container = binding.myBookingsList
        container.removeAllViews()
        bookings.forEachIndexed { index, booking ->
            val card = ItemSavedPlaceBinding.inflate(layoutInflater, container, false)
            card.photo.setBackgroundResource(WaygoData.serviceImageRes(booking.service, index))
            card.tvName.text = booking.service
            card.tvPlace.text = "${booking.price} · Mã: ${booking.id.uppercase()}"
            card.tvBadge.text = booking.status
            val isPaid = booking.status.contains("thanh toán", ignoreCase = true)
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

    private fun render(items: List<Hotel>, savedHotelIds: Set<String>, destId: String) {
        binding.tvMatchCount.text = getString(R.string.best_match_count, items.size)
        val container = binding.hotelList
        container.removeAllViews()
        items.forEachIndexed { index, hotel ->
            val item = ItemHotelBinding.inflate(layoutInflater, container, false)
            item.photo.setBackgroundResource(WaygoData.hotelImageRes(hotel.id, index))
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
                }
                findNavController().navigate(R.id.action_booking_to_detail, args)
            }
            container.addView(item.root)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
