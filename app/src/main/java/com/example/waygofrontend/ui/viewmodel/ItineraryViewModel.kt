package com.example.waygofrontend.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.waygofrontend.data.model.Activity
import com.example.waygofrontend.data.model.Booking
import com.example.waygofrontend.data.model.Trip
import com.example.waygofrontend.data.repository.BookingRepository
import com.example.waygofrontend.data.repository.DestinationRepository
import com.example.waygofrontend.data.repository.TripRepository
import com.example.waygofrontend.ui.state.ItineraryUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ItineraryViewModel(
    private val tripRepository: TripRepository,
    private val destinationRepository: DestinationRepository,
    private val bookingRepository: BookingRepository
) : ViewModel() {

    private val _state = MutableStateFlow(ItineraryUiState())
    val state: StateFlow<ItineraryUiState> = _state.asStateFlow()

    fun loadItinerary(tripId: String?, destinationId: String?) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            val resolvedTrip = when {
                !tripId.isNullOrBlank() -> {
                    tripRepository.getTripById(tripId).first()
                        ?: tripRepository.getTripRemote(tripId).data
                }
                !destinationId.isNullOrBlank() -> {
                    tripRepository.getTrips().first().firstOrNull { it.destinationId == destinationId }
                }
                else -> tripRepository.getTrips().first().firstOrNull()
            } ?: Trip(
                id = tripId ?: "trip_01",
                destinationId = destinationId ?: "danang",
                range = "13–15 tháng 8",
                days = 3,
                status = "Đang lên kế hoạch"
            )

            val destId = destinationId ?: resolvedTrip.destinationId
            val destination = destinationRepository.getDestinationById(destId).first()
                ?: destinationRepository.getDestinationRemote(destId).data

            val bookings = loadTripBookings(resolvedTrip.id)

            _state.value = _state.value.copy(
                trip = resolvedTrip,
                destination = destination,
                selectedDay = 1,
                bookings = bookings
            )
            loadActivitiesForDay(resolvedTrip.id, destId, 1)
        }
    }

    fun refreshBookings() {
        val tripId = _state.value.trip?.id ?: return
        viewModelScope.launch {
            val bookings = loadTripBookings(tripId)
            _state.value = _state.value.copy(bookings = bookings)
        }
    }

    private suspend fun loadTripBookings(tripId: String): List<Booking> {
        val remote = bookingRepository.getBookingsByTripRemote(tripId)
        return if (remote.success && remote.data != null) {
            remote.data
        } else {
            bookingRepository.getBookingsByTrip(tripId).first()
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

    fun updateTripDates(range: String, days: Int, onDone: (Boolean) -> Unit) {
        val current = _state.value.trip ?: return onDone(false)
        viewModelScope.launch {
            val updated = current.copy(range = range, days = days)
            val res = tripRepository.updateTrip(updated)
            if (res.success) {
                val saved = res.data ?: updated
                val nextDay = _state.value.selectedDay.coerceIn(1, saved.days.coerceAtLeast(1))
                _state.value = _state.value.copy(trip = saved, selectedDay = nextDay)
                val destId = _state.value.destination?.id ?: saved.destinationId
                loadActivitiesForDay(saved.id, destId, nextDay)
                onDone(true)
            } else {
                onDone(false)
            }
        }
    }

    fun selectDay(day: Int) {
        val tripId = _state.value.trip?.id ?: ""
        val destId = _state.value.destination?.id ?: _state.value.trip?.destinationId ?: "danang"
        _state.value = _state.value.copy(selectedDay = day)
        viewModelScope.launch {
            loadActivitiesForDay(tripId, destId, day)
        }
    }

    private suspend fun loadActivitiesForDay(tripId: String, destinationId: String, day: Int) {
        _state.value = _state.value.copy(isLoading = true, error = null)
        val res = tripRepository.getActivities(tripId = tripId, destinationId = destinationId, day = day)
        if (res.success && res.data != null) {
            _state.value = _state.value.copy(
                activities = res.data.sortedBy { it.time },
                isLoading = false,
                error = null
            )
        } else {
            _state.value = _state.value.copy(
                activities = emptyList(),
                isLoading = false,
                error = res.message
            )
        }
    }

    fun addActivity(
        day: Int,
        time: String,
        title: String,
        place: String,
        cost: String,
        onDone: (Boolean) -> Unit
    ) {
        viewModelScope.launch {
            val tripId = _state.value.trip?.id ?: ""
            val destId = _state.value.destination?.id ?: _state.value.trip?.destinationId ?: "danang"
            val activity = Activity(
                id = "act_${System.currentTimeMillis()}",
                tripId = tripId,
                destinationId = destId,
                day = day,
                time = time.ifBlank { "21:00" },
                title = title,
                place = place,
                cost = cost.ifBlank { "Miễn phí" }
            )
            val res = tripRepository.saveActivity(activity)
            if (res.success) {
                _state.value = _state.value.copy(selectedDay = day)
                loadActivitiesForDay(tripId, destId, day)
                onDone(true)
            } else {
                onDone(false)
            }
        }
    }

    fun updateActivity(activity: Activity, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val tripId = _state.value.trip?.id ?: ""
            val scoped = if (activity.tripId.isBlank()) activity.copy(tripId = tripId) else activity
            val res = tripRepository.updateActivity(scoped.id, scoped)
            if (res.success) {
                val destId = _state.value.destination?.id ?: _state.value.trip?.destinationId ?: "danang"
                loadActivitiesForDay(scoped.tripId, destId, _state.value.selectedDay)
                onDone(true)
            } else {
                onDone(false)
            }
        }
    }

    fun deleteActivity(activityId: String, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val res = tripRepository.deleteActivity(activityId)
            if (res.success) {
                val tripId = _state.value.trip?.id ?: ""
                val destId = _state.value.destination?.id ?: _state.value.trip?.destinationId ?: "danang"
                loadActivitiesForDay(tripId, destId, _state.value.selectedDay)
                onDone(true)
            } else {
                onDone(false)
            }
        }
    }

    fun generateAiActivities(targetDay: Int = _state.value.selectedDay, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val tripId = _state.value.trip?.id
            val destId = _state.value.destination?.id ?: _state.value.trip?.destinationId ?: "danang"
            _state.value = _state.value.copy(selectedDay = targetDay, isLoading = true, error = null)
            val res = tripRepository.generateAiActivities(tripId = tripId, destinationId = destId, day = targetDay)
            if (res.success && res.data != null) {
                _state.value = _state.value.copy(
                    activities = res.data.sortedBy { it.time },
                    isLoading = false,
                    error = null
                )
                onDone(true)
            } else {
                _state.value = _state.value.copy(isLoading = false, error = res.message)
                onDone(false)
            }
        }
    }
}
