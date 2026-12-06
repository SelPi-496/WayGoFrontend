package com.example.waygofrontend.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.waygofrontend.data.model.Booking
import com.example.waygofrontend.data.model.Hotel
import com.example.waygofrontend.data.repository.BookingRepository
import com.example.waygofrontend.data.repository.DestinationRepository
import com.example.waygofrontend.data.repository.UserRepository
import com.example.waygofrontend.ui.state.BookingUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class BookingViewModel(
    private val bookingRepository: BookingRepository,
    private val destinationRepository: DestinationRepository,
    private val userRepository: UserRepository
) : ViewModel() {

    private val _state = MutableStateFlow(BookingUiState())
    val state: StateFlow<BookingUiState> = _state.asStateFlow()

    private var allHotels: List<Hotel> = emptyList()

    fun loadHotels(destinationId: String?) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            val destId = destinationId ?: "danang"
            try {
                val dest = destinationRepository.getDestinationById(destId).first()
                    ?: destinationRepository.getDestinationRemote(destId).data

                val hotelsRes = bookingRepository.getHotels(destId)
                val resolvedHotels = if (hotelsRes.success && !hotelsRes.data.isNullOrEmpty()) {
                    hotelsRes.data
                } else {
                    val allRes = bookingRepository.getHotels(null)
                    if (allRes.success && allRes.data != null) allRes.data else emptyList()
                }
                allHotels = resolvedHotels

                val userId = userRepository.currentUserId()
                val userRes = userRepository.getUserRemote(userId)
                val user = userRes.data ?: userRepository.getUserById(userId).first()
                val bookingsRes = bookingRepository.refreshBookings(null)
                val bookingsList = if (bookingsRes.success && bookingsRes.data != null) {
                    bookingsRes.data
                } else {
                    _state.value.bookings
                }

                _state.value = _state.value.copy(
                    destination = dest,
                    hotels = resolvedHotels,
                    bookings = bookingsList,
                    savedHotelIds = user?.savedHotelIds?.toSet() ?: emptySet(),
                    isLoading = false,
                    error = if (resolvedHotels.isEmpty() && !hotelsRes.success) hotelsRes.message else null
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoading = false, error = e.message)
            }
        }
    }

    fun filterHotels(
        query: String,
        filterChipText: String?,
        bestPriceLabel: String,
        centerLabel: String,
        poolLabel: String,
        starsLabel: String
    ) {
        val q = query.trim().lowercase()
        var list = if (q.isEmpty()) {
            allHotels
        } else {
            allHotels.filter {
                it.name.lowercase().contains(q) ||
                    it.area.lowercase().contains(q) ||
                    it.amenity.lowercase().contains(q)
            }
        }
        list = when (filterChipText) {
            bestPriceLabel -> list.sortedBy { it.price }
            centerLabel -> list.filter {
                val area = it.area.lowercase()
                area.contains("cách") || area.contains("phố cổ") || area.contains("hướng") || area.contains("gần")
            }
            poolLabel -> list.filter { it.amenity.lowercase().contains("hồ bơi") }
            starsLabel -> list.filter { (it.rating.toDoubleOrNull() ?: 0.0) >= 4.8 }
            else -> list
        }
        _state.value = _state.value.copy(hotels = list)
    }

    fun toggleFavoriteHotel(hotelId: String) {
        viewModelScope.launch {
            val next = _state.value.savedHotelIds.toMutableSet()
            if (next.contains(hotelId)) next.remove(hotelId) else next.add(hotelId)
            _state.value = _state.value.copy(savedHotelIds = next)

            val res = userRepository.toggleFavoriteHotel(userRepository.currentUserId(), hotelId)
            if (res.success && res.data != null) {
                _state.value = _state.value.copy(
                    savedHotelIds = res.data.savedHotelIds.toSet()
                )
            }
        }
    }

    fun confirmPayment(booking: Booking, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val updated = booking.copy(status = "Đã thanh toán")
            val res = bookingRepository.updateBooking(booking.id, updated)
            if (res.success) {
                val saved = res.data ?: updated
                _state.value = _state.value.copy(
                    bookings = _state.value.bookings.map { if (it.id == booking.id) saved else it }
                )
                onDone(true)
            } else {
                onDone(false)
            }
        }
    }

    fun cancelBooking(bookingId: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val res = bookingRepository.deleteBooking(bookingId)
            if (res.success) {
                _state.value = _state.value.copy(
                    bookings = _state.value.bookings.filterNot { it.id == bookingId }
                )
                onDone(true)
            } else {
                onDone(false)
            }
        }
    }
}
