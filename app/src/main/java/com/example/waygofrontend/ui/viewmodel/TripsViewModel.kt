package com.example.waygofrontend.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.waygofrontend.data.repository.DestinationRepository
import com.example.waygofrontend.data.repository.TripRepository
import com.example.waygofrontend.data.repository.UserRepository
import com.example.waygofrontend.ui.state.TripsUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class TripsViewModel(
    private val tripRepository: TripRepository,
    private val destinationRepository: DestinationRepository,
    private val userRepository: UserRepository
) : ViewModel() {

    private val _state = MutableStateFlow(TripsUiState())
    val state: StateFlow<TripsUiState> = _state.asStateFlow()

    fun loadTrips() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            try {
                val userId = userRepository.currentUserId()
                val localDests = destinationRepository.getDestinations().first()
                val localTrips = tripRepository.getTripsByUser(userId).first().ifEmpty {
                    tripRepository.getTrips().first()
                }
                if (localTrips.isNotEmpty() || localDests.isNotEmpty()) {
                    _state.value = _state.value.copy(
                        trips = localTrips,
                        destinationsMap = localDests.associateBy { it.id },
                        isLoading = false
                    )
                }

                val destRes = destinationRepository.refreshDestinations()
                val destMap = (if (destRes.success && destRes.data != null) destRes.data else localDests)
                    .associateBy { it.id }

                val userTripsRes = tripRepository.refreshTrips(userId)
                val trips = if (userTripsRes.success && !userTripsRes.data.isNullOrEmpty()) {
                    userTripsRes.data
                } else {
                    val allRes = tripRepository.refreshTrips(null)
                    if (allRes.success && !allRes.data.isNullOrEmpty()) allRes.data else localTrips
                }

                _state.value = _state.value.copy(
                    trips = trips,
                    destinationsMap = destMap,
                    isLoading = false,
                    error = if (trips.isEmpty() && !userTripsRes.success) userTripsRes.message else null
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoading = false, error = e.message)
            }
        }
    }

    fun deleteTrip(tripId: String, onDone: (Boolean) -> Unit = {}) {
        viewModelScope.launch {
            val res = tripRepository.deleteTrip(tripId)
            if (res.success) {
                _state.value = _state.value.copy(
                    trips = _state.value.trips.filterNot { it.id == tripId }
                )
                onDone(true)
            } else {
                onDone(false)
            }
        }
    }
}
