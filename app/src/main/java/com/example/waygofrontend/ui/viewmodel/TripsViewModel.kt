package com.example.waygofrontend.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.waygofrontend.data.repository.DestinationRepository
import com.example.waygofrontend.data.repository.TripRepository
import com.example.waygofrontend.data.repository.UserRepository
import com.example.waygofrontend.ui.state.TripsUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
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

    private var loadJob: Job? = null

    fun loadTrips() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            try {
                val userId = userRepository.currentUserId()
                val (destRes, userTripsRes) = coroutineScope {
                    val destDeferred = async { destinationRepository.refreshDestinations() }
                    val tripsDeferred = async { tripRepository.refreshTrips(userId) }
                    destDeferred.await() to tripsDeferred.await()
                }

                val dests = if (destRes.success && destRes.data != null) {
                    destRes.data
                } else {
                    destinationRepository.getDestinations().first()
                }
                val destMap = dests.associateBy { it.id }

                val trips = if (userTripsRes.success && userTripsRes.data != null) {
                    userTripsRes.data
                } else {
                    tripRepository.getTripsByUser(userId).first()
                }

                _state.value = _state.value.copy(
                    trips = trips,
                    destinationsMap = destMap,
                    isLoading = false,
                    error = if (trips.isEmpty() && !userTripsRes.success) userTripsRes.message else null
                )
            } catch (e: CancellationException) {
                throw e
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
