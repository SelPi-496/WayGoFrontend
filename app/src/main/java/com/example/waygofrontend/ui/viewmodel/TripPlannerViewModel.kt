package com.example.waygofrontend.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.waygofrontend.data.model.Trip
import com.example.waygofrontend.data.repository.DestinationRepository
import com.example.waygofrontend.data.repository.TripRepository
import com.example.waygofrontend.data.repository.UserRepository
import com.example.waygofrontend.ui.state.TripPlannerUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class TripPlannerViewModel(
    private val destinationRepository: DestinationRepository,
    private val tripRepository: TripRepository,
    private val userRepository: UserRepository
) : ViewModel() {

    private val _state = MutableStateFlow(TripPlannerUiState())
    val state: StateFlow<TripPlannerUiState> = _state.asStateFlow()

    fun recommendDestinations(budget: Int, companion: String, moods: String, note: String) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            val res = destinationRepository.recommendDestinations(budget, companion, moods, note)
            val list = if (res.success && !res.data.isNullOrEmpty()) {
                res.data.take(3)
            } else {
                destinationRepository.getDestinations().first().take(3)
            }
            _state.value = _state.value.copy(
                recommendations = list,
                isLoading = false,
                error = if (list.isEmpty()) res.message else null
            )
        }
    }

    fun createTrip(trip: Trip, onResult: (Trip?) -> Unit) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            val tripWithUser = if (trip.userId.isNullOrBlank()) {
                trip.copy(userId = userRepository.currentUserId())
            } else {
                trip
            }
            val result = tripRepository.createTrip(tripWithUser)
            if (result.success && result.data != null) {
                _state.value = _state.value.copy(
                    selectedTrip = result.data,
                    isLoading = false,
                    error = null
                )
                onResult(result.data)
            } else {
                _state.value = _state.value.copy(isLoading = false, error = result.message)
                onResult(null)
            }
        }
    }
}
