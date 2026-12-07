package com.example.waygofrontend.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.waygofrontend.data.repository.BookingRepository
import com.example.waygofrontend.data.repository.DestinationRepository
import com.example.waygofrontend.data.repository.TripRepository
import com.example.waygofrontend.data.repository.UserRepository
import com.example.waygofrontend.ui.state.ProfileUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ProfileViewModel(
    private val userRepository: UserRepository,
    private val tripRepository: TripRepository,
    private val destinationRepository: DestinationRepository,
    private val bookingRepository: BookingRepository
) : ViewModel() {

    private val _state = MutableStateFlow(ProfileUiState())
    val state: StateFlow<ProfileUiState> = _state.asStateFlow()

    fun loadProfile() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            try {
                val userId = userRepository.currentUserId()
                val localUser = userRepository.getUserById(userId).first()
                if (localUser != null) {
                    _state.value = _state.value.copy(
                        user = localUser,
                        savedCount = localUser.savedDestinationIds.size,
                        isLoggedIn = true,
                        isLoading = false
                    )
                }

                val remoteUser = userRepository.getUserRemote(userId).data ?: localUser
                val tripsRes = tripRepository.refreshTrips(userId)
                val trips = if (tripsRes.success && tripsRes.data != null) {
                    tripsRes.data
                } else {
                    tripRepository.getTripsByUser(userId).first()
                }
                val tripsCount = trips.size
                val tripIds = trips.map { it.id }.toSet()

                val reviewsRes = destinationRepository.getReviews(null, userId)
                val reviewsCount = if (reviewsRes.success && reviewsRes.data != null) {
                    reviewsRes.data.size
                } else {
                    0
                }

                val bookingsRes = bookingRepository.refreshBookings(null)
                val bookingsCount = if (bookingsRes.success && bookingsRes.data != null) {
                    bookingsRes.data.count { !it.isDeleted && it.tripId in tripIds }
                } else {
                    _state.value.bookingsCount
                }

                _state.value = _state.value.copy(
                    user = remoteUser,
                    tripsCount = tripsCount,
                    savedCount = remoteUser?.savedDestinationIds?.size ?: 0,
                    reviewsCount = reviewsCount,
                    bookingsCount = bookingsCount,
                    isLoggedIn = remoteUser != null,
                    isLoading = false,
                    error = null
                )
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoading = false, error = e.message)
            }
        }
    }

    fun login(email: String, password: String) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            val result = userRepository.login(email, password)
            if (result.success && result.data != null) {
                _state.value = _state.value.copy(
                    user = result.data,
                    isLoggedIn = true,
                    isLoading = false,
                    error = null
                )
                loadProfile()
            } else {
                _state.value = _state.value.copy(isLoading = false, error = result.message)
            }
        }
    }

    fun register(email: String, password: String, displayName: String?) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            val result = userRepository.register(email, password, displayName)
            if (result.success && result.data != null) {
                _state.value = _state.value.copy(
                    user = result.data,
                    isLoggedIn = true,
                    isLoading = false,
                    error = null
                )
                loadProfile()
            } else {
                _state.value = _state.value.copy(isLoading = false, error = result.message)
            }
        }
    }

    fun logout() {
        userRepository.logout()
        loadProfile()
    }
}
