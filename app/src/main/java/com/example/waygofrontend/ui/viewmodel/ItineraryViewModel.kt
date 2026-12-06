package com.example.waygofrontend.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.waygofrontend.data.model.Activity
import com.example.waygofrontend.data.model.Trip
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
    private val destinationRepository: DestinationRepository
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

            _state.value = _state.value.copy(
                trip = resolvedTrip,
                destination = destination,
                selectedDay = 1
            )
            loadActivitiesForDay(destId, 1)
        }
    }

    fun selectDay(day: Int) {
        val destId = _state.value.destination?.id ?: _state.value.trip?.destinationId ?: "danang"
        _state.value = _state.value.copy(selectedDay = day)
        viewModelScope.launch {
            loadActivitiesForDay(destId, day)
        }
    }

    private suspend fun loadActivitiesForDay(destinationId: String, day: Int) {
        _state.value = _state.value.copy(isLoading = true, error = null)
        val res = tripRepository.getActivities(destinationId, day)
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
            val destId = _state.value.destination?.id ?: _state.value.trip?.destinationId ?: "danang"
            val activity = Activity(
                id = "act_${System.currentTimeMillis()}",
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
                loadActivitiesForDay(destId, day)
                onDone(true)
            } else {
                onDone(false)
            }
        }
    }

    fun updateActivity(activity: Activity, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val res = tripRepository.updateActivity(activity.id, activity)
            if (res.success) {
                val destId = _state.value.destination?.id ?: _state.value.trip?.destinationId ?: "danang"
                loadActivitiesForDay(destId, _state.value.selectedDay)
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
                val destId = _state.value.destination?.id ?: _state.value.trip?.destinationId ?: "danang"
                loadActivitiesForDay(destId, _state.value.selectedDay)
                onDone(true)
            } else {
                onDone(false)
            }
        }
    }

    fun generateAiActivities(targetDay: Int = _state.value.selectedDay, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val destId = _state.value.destination?.id ?: _state.value.trip?.destinationId ?: "danang"
            _state.value = _state.value.copy(selectedDay = targetDay, isLoading = true, error = null)
            val res = tripRepository.generateAiActivities(destId, targetDay)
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
