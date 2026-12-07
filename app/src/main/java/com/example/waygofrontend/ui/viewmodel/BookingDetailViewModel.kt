package com.example.waygofrontend.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.waygofrontend.data.WaygoData
import com.example.waygofrontend.data.model.Booking
import com.example.waygofrontend.data.model.Hotel
import com.example.waygofrontend.data.repository.BookingRepository
import com.example.waygofrontend.data.repository.DestinationRepository
import com.example.waygofrontend.data.repository.TripRepository
import com.example.waygofrontend.data.repository.UserRepository
import com.example.waygofrontend.ui.state.BookingUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BookingDetailViewModel(
    private val bookingRepository: BookingRepository,
    private val destinationRepository: DestinationRepository,
    private val userRepository: UserRepository,
    private val tripRepository: TripRepository
) : ViewModel() {

    private val _state = MutableStateFlow(BookingUiState())
    val state: StateFlow<BookingUiState> = _state.asStateFlow()

    fun loadHotelDetail(hotelId: String?, destinationId: String?, tripId: String?) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            try {
                val hotel = if (!hotelId.isNullOrBlank()) {
                    bookingRepository.getHotel(hotelId).data
                        ?: bookingRepository.getHotels(destinationId).data?.firstOrNull()
                } else {
                    bookingRepository.getHotels(destinationId).data?.firstOrNull()
                }
                val destId = destinationId ?: hotel?.destinationId ?: "danang"
                val dest = destinationRepository.getDestinationById(destId).first()
                    ?: destinationRepository.getDestinationRemote(destId).data

                val userId = userRepository.currentUserId()
                val user = userRepository.getUserRemote(userId).data
                    ?: userRepository.getUserById(userId).first()

                val resolvedTrip = if (!tripId.isNullOrBlank()) {
                    tripRepository.getTripById(tripId).first()
                        ?: tripRepository.getTripRemote(tripId).data
                } else {
                    tripRepository.getTripsByUser(userId).first().firstOrNull()
                }

                _state.value = _state.value.copy(
                    selectedHotel = hotel,
                    destination = dest,
                    selectedTrip = resolvedTrip,
                    savedHotelIds = user?.savedHotelIds?.toSet() ?: emptySet(),
                    isLoading = false
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoading = false, error = e.message)
            }
        }
    }

    fun toggleFavoriteHotel(hotelId: String) {
        viewModelScope.launch {
            val next = _state.value.savedHotelIds.toMutableSet()
            if (next.contains(hotelId)) next.remove(hotelId) else next.add(hotelId)
            _state.value = _state.value.copy(savedHotelIds = next)

            val res = userRepository.toggleFavoriteHotel(userRepository.currentUserId(), hotelId)
            if (res.success && res.data != null) {
                _state.value = _state.value.copy(savedHotelIds = res.data.savedHotelIds.toSet())
            }
        }
    }

    fun createHotelBooking(
        tripId: String,
        hotel: Hotel,
        nights: Int,
        totalPrice: Long,
        bookingDetailLabel: String? = null,
        onDone: (Booking?) -> Unit
    ) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            val serviceLabel = if (!bookingDetailLabel.isNullOrBlank()) {
                "Khách sạn: ${hotel.name} ($bookingDetailLabel)"
            } else {
                "Khách sạn: ${hotel.name} ($nights đêm)"
            }
            val booking = Booking(
                id = "booking_${System.currentTimeMillis()}",
                tripId = tripId,
                service = serviceLabel,
                price = WaygoData.formatPrice(totalPrice),
                status = "Đã xác nhận"
            )
            val res = bookingRepository.createBooking(booking)
            if (res.success && res.data != null) {
                _state.value = _state.value.copy(
                    createdBooking = res.data,
                    isLoading = false
                )
                onDone(res.data)
            } else {
                _state.value = _state.value.copy(isLoading = false, error = res.message)
                onDone(null)
            }
        }
    }
}
