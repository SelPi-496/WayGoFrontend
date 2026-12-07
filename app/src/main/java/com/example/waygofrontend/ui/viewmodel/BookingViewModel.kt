package com.example.waygofrontend.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.waygofrontend.data.model.Booking
import com.example.waygofrontend.data.model.Hotel
import com.example.waygofrontend.data.model.ServiceItem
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

class BookingViewModel(
    private val bookingRepository: BookingRepository,
    private val destinationRepository: DestinationRepository,
    private val userRepository: UserRepository,
    private val tripRepository: TripRepository
) : ViewModel() {

    private val _state = MutableStateFlow(BookingUiState())
    val state: StateFlow<BookingUiState> = _state.asStateFlow()

    private var allHotels: List<Hotel> = emptyList()
    private var allServices: List<ServiceItem> = emptyList()

    fun loadForTrip(preferredTripId: String?, preferredDestinationId: String?) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            try {
                val userId = userRepository.currentUserId()

                val destLocal = destinationRepository.getDestinations().first()
                val destRemote = destinationRepository.refreshDestinations().data
                val destMap = (destRemote ?: destLocal).associateBy { it.id }

                val tripsRes = tripRepository.refreshTrips(userId)
                val trips = if (tripsRes.success && tripsRes.data != null) {
                    tripsRes.data
                } else {
                    tripRepository.getTripsByUser(userId).first()
                }

                val activeTrip = when {
                    !preferredTripId.isNullOrBlank() -> trips.firstOrNull { it.id == preferredTripId }
                    !preferredDestinationId.isNullOrBlank() -> trips.firstOrNull { it.destinationId == preferredDestinationId }
                    else -> null
                } ?: trips.firstOrNull()

                val destId = activeTrip?.destinationId ?: preferredDestinationId ?: "danang"
                val dest = destMap[destId]
                    ?: destinationRepository.getDestinationById(destId).first()
                    ?: destinationRepository.getDestinationRemote(destId).data

                val hotelsRes = bookingRepository.getHotels(destId)
                val resolvedHotels = hotelsRes.data.orEmpty()
                allHotels = resolvedHotels

                val servicesRes = bookingRepository.getServices(destinationId = destId)
                val resolvedServices = servicesRes.data.orEmpty()
                    .filterNot { it.category.equals("Khách sạn", ignoreCase = true) }
                allServices = resolvedServices

                val bookingsList = if (activeTrip != null) {
                    val remoteBookings = bookingRepository.getBookingsByTripRemote(activeTrip.id)
                    if (remoteBookings.success && remoteBookings.data != null) {
                        remoteBookings.data
                    } else {
                        bookingRepository.getBookingsByTrip(activeTrip.id).first()
                    }
                } else {
                    emptyList()
                }

                val user = userRepository.getUserRemote(userId).data
                    ?: userRepository.getUserById(userId).first()

                val bookedKeys = computeBookedKeys(resolvedServices, bookingsList)

                _state.value = _state.value.copy(
                    trips = trips,
                    destinationsMap = destMap,
                    selectedTrip = activeTrip,
                    destination = dest,
                    hotels = resolvedHotels,
                    services = resolvedServices,
                    bookings = bookingsList,
                    bookedServiceKeys = bookedKeys,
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
        val serviceList = if (q.isEmpty()) {
            allServices
        } else {
            allServices.filter {
                it.title.lowercase().contains(q) ||
                    it.category.lowercase().contains(q) ||
                    it.note.lowercase().contains(q)
            }
        }
        _state.value = _state.value.copy(hotels = list, services = serviceList)
    }

    fun bookServiceForTrip(item: ServiceItem, onDone: (Boolean) -> Unit) {
        val trip = _state.value.selectedTrip ?: return onDone(false)
        viewModelScope.launch {
            val booking = Booking(
                id = "booking_${System.currentTimeMillis()}",
                tripId = trip.id,
                service = "${item.category.ifBlank { "Dịch vụ" }}: ${item.title}",
                price = item.price,
                status = "Đã xác nhận"
            )
            val res = bookingRepository.createBooking(booking)
            if (res.success) {
                val created = res.data ?: booking
                val updatedBookings = _state.value.bookings + created
                _state.value = _state.value.copy(
                    bookings = updatedBookings,
                    bookedServiceKeys = computeBookedKeys(allServices, updatedBookings)
                )
                onDone(true)
            } else {
                onDone(false)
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
                val remaining = _state.value.bookings.filterNot { it.id == bookingId }
                _state.value = _state.value.copy(
                    bookings = remaining,
                    bookedServiceKeys = computeBookedKeys(allServices, remaining)
                )
                onDone(true)
            } else {
                onDone(false)
            }
        }
    }

    private fun computeBookedKeys(services: List<ServiceItem>, bookings: List<Booking>): Set<String> {
        return services.filter { srv ->
            bookings.any { b -> b.service.contains(srv.title, ignoreCase = true) }
        }.map { it.id.ifBlank { it.title } }.toSet()
    }
}
