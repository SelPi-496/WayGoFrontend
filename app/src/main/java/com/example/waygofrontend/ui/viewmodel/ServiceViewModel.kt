package com.example.waygofrontend.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.waygofrontend.data.model.Booking
import com.example.waygofrontend.data.model.Destination
import com.example.waygofrontend.data.model.ServiceItem
import com.example.waygofrontend.data.model.Trip
import com.example.waygofrontend.data.repository.BookingRepository
import com.example.waygofrontend.data.repository.DestinationRepository
import com.example.waygofrontend.data.repository.TripRepository
import com.example.waygofrontend.data.repository.UserRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

data class ServiceUiState(
    val trips: List<Trip> = emptyList(),
    val destinationsMap: Map<String, Destination> = emptyMap(),
    val selectedTrip: Trip? = null,
    val filterByTripDestination: Boolean = true,
    val services: List<ServiceItem> = emptyList(),
    val bookedServiceKeys: Set<String> = emptySet(),
    val isLoading: Boolean = false,
    val error: String? = null
)

class ServiceViewModel(
    private val bookingRepository: BookingRepository,
    private val tripRepository: TripRepository,
    private val destinationRepository: DestinationRepository,
    private val userRepository: UserRepository
) : ViewModel() {

    private val _state = MutableStateFlow(ServiceUiState())
    val state: StateFlow<ServiceUiState> = _state.asStateFlow()

    private var loadJob: Job? = null
    private var currentCategory: String = ""
    private var currentKeyword: String = ""

    fun initAndLoad(category: String, preferredTripId: String?) {
        currentCategory = category
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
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

            val selectedTrip = preferredTripId?.let { id -> trips.firstOrNull { it.id == id } }
                ?: trips.firstOrNull()

            _state.value = _state.value.copy(
                trips = trips,
                destinationsMap = destMap,
                selectedTrip = selectedTrip
            )
            fetchServicesInternal()
        }
    }

    fun selectTrip(trip: Trip) {
        _state.value = _state.value.copy(selectedTrip = trip)
        triggerReload()
    }

    fun setFilterByTrip(byTrip: Boolean) {
        if (_state.value.filterByTripDestination != byTrip) {
            _state.value = _state.value.copy(filterByTripDestination = byTrip)
            triggerReload()
        }
    }

    fun loadServices(category: String, keyword: String? = null) {
        currentCategory = category
        currentKeyword = keyword.orEmpty()
        triggerReload()
    }

    private fun triggerReload() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            fetchServicesInternal()
        }
    }

    private suspend fun fetchServicesInternal() {
        _state.value = _state.value.copy(isLoading = true, error = null)
        val trip = _state.value.selectedTrip
        val destId = if (_state.value.filterByTripDestination && trip != null) trip.destinationId else null

        val res = bookingRepository.getServices(
            category = currentCategory,
            destinationId = destId,
            keyword = currentKeyword.takeIf { it.isNotBlank() }
        )
        val services = res.data.orEmpty()

        val tripBookings = if (trip != null) {
            bookingRepository.getBookingsByTripRemote(trip.id).data
                ?: bookingRepository.getBookingsByTrip(trip.id).first()
        } else {
            emptyList()
        }
        val bookedKeys = services.filter { srv ->
            tripBookings.any { b -> b.service.contains(srv.title, ignoreCase = true) }
        }.map { it.id.ifBlank { it.title } }.toSet()

        _state.value = _state.value.copy(
            services = services,
            bookedServiceKeys = bookedKeys,
            isLoading = false,
            error = if (!res.success && services.isEmpty()) res.message else null
        )
    }

    fun bookService(item: ServiceItem, onDone: (Boolean) -> Unit) {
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
                val key = item.id.ifBlank { item.title }
                _state.value = _state.value.copy(
                    bookedServiceKeys = _state.value.bookedServiceKeys + key
                )
                onDone(true)
            } else {
                onDone(false)
            }
        }
    }
}
