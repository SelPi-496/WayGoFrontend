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
import com.example.waygofrontend.databinding.FragmentBookingDetailBinding
import com.example.waygofrontend.di.AppContainer
import com.example.waygofrontend.di.ViewModelFactory
import com.example.waygofrontend.ui.viewmodel.BookingDetailViewModel
import kotlinx.coroutines.launch

class BookingDetailFragment : Fragment() {

    private var _binding: FragmentBookingDetailBinding? = null
    private val binding get() = _binding!!

    private val viewModel: BookingDetailViewModel by viewModels {
        ViewModelFactory {
            val repo = AppContainer.getRepository()
            BookingDetailViewModel(repo, repo, repo)
        }
    }

    private var currentHotel: Hotel? = null
    private var currentDestination: Destination? = null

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

        binding.btnBack.setOnClickListener { findNavController().navigateUp() }
        binding.btnFavorite.setOnClickListener {
            currentHotel?.let { hotel ->
                viewModel.toggleFavoriteHotel(hotel.id)
            }
        }

        binding.btnBookNow.setOnClickListener {
            val hotel = currentHotel ?: return@setOnClickListener
            val destName = currentDestination?.name ?: hotel.destinationId
            val total = hotel.price * 3
            val tripId = (requireActivity() as? MainActivity)?.selectedTripId() ?: "trip_01"

            binding.btnBookNow.isEnabled = false
            viewModel.createHotelBooking(tripId, hotel, total) { created ->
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
        viewModel.loadHotelDetail(hotelId, destId)
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.state.collect { state ->
                state.destination?.let { currentDestination = it }
                state.selectedHotel?.let { hotel ->
                    currentHotel = hotel
                    val total = hotel.price * 3
                    binding.photo.setBackgroundResource(WaygoData.hotelImageRes(hotel.id))
                    binding.tvDestination.text = currentDestination?.name ?: hotel.destinationId
                    binding.tvHotelName.text = hotel.name
                    binding.tvRating.text = "\u2605 ${hotel.rating}  ·  ${getString(R.string.reviews_count, hotel.reviews)}"
                    binding.tvTotal.text = WaygoData.formatPrice(total)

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

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val ARG_HOTEL_ID = "hotel_id"
    }
}
