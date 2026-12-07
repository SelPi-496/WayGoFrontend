package com.example.waygofrontend.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.waygofrontend.data.model.Destination
import com.example.waygofrontend.data.model.Review
import com.example.waygofrontend.data.model.Trip
import com.example.waygofrontend.data.repository.DestinationRepository
import com.example.waygofrontend.data.repository.TripRepository
import com.example.waygofrontend.data.repository.UserRepository
import com.example.waygofrontend.ui.state.DestinationDetailUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class DestinationDetailViewModel(
    private val destinationRepository: DestinationRepository,
    private val tripRepository: TripRepository,
    private val userRepository: UserRepository
) : ViewModel() {

    private val _state = MutableStateFlow(DestinationDetailUiState())
    val state: StateFlow<DestinationDetailUiState> = _state.asStateFlow()

    fun loadDestination(destinationId: String) {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            try {
                val localDest = destinationRepository.getDestinationById(destinationId).first()
                if (localDest != null) {
                    _state.value = _state.value.copy(destination = localDest, isLoading = false)
                }

                val remoteDest = destinationRepository.getDestinationRemote(destinationId)
                if (remoteDest.success && remoteDest.data != null) {
                    _state.value = _state.value.copy(destination = remoteDest.data, isLoading = false)
                } else {
                    _state.value = _state.value.copy(isLoading = false)
                }

                val reviewsRes = destinationRepository.getReviews(destinationId)
                if (reviewsRes.success && reviewsRes.data != null) {
                    _state.value = _state.value.copy(reviews = reviewsRes.data)
                }

                val userId = userRepository.currentUserId()
                val userRes = userRepository.getUserRemote(userId)
                val user = userRes.data ?: userRepository.getUserById(userId).first()
                if (user != null) {
                    _state.value = _state.value.copy(
                        isFavorite = user.savedDestinationIds.contains(destinationId)
                    )
                }
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoading = false, error = e.message)
            }
        }
    }

    fun toggleFavorite(destinationId: String) {
        viewModelScope.launch {
            val nextFav = !_state.value.isFavorite
            _state.value = _state.value.copy(isFavorite = nextFav)
            val res = userRepository.toggleFavoriteDestination(userRepository.currentUserId(), destinationId)
            if (res.success && res.data != null) {
                _state.value = _state.value.copy(
                    isFavorite = res.data.savedDestinationIds.contains(destinationId)
                )
            }
        }
    }

    fun addReview(destinationId: String, rating: String, comment: String, onComplete: (Boolean) -> Unit) {
        viewModelScope.launch {
            val userId = userRepository.currentUserId()
            val user = userRepository.getUserById(userId).first()
            val authorName = user?.displayName?.takeIf { it.isNotBlank() } ?: "Người dùng Waygo"
            val review = Review(
                destinationId = destinationId,
                userId = userId,
                authorName = authorName,
                rating = rating,
                comment = comment,
                timeAgo = "Vừa xong"
            )
            val res = destinationRepository.saveReview(review)
            if (res.success) {
                val updatedReviews = destinationRepository.getReviews(destinationId)
                if (updatedReviews.success && updatedReviews.data != null) {
                    _state.value = _state.value.copy(reviews = updatedReviews.data)
                }
                onComplete(true)
            } else {
                onComplete(false)
            }
        }
    }

    fun addToItinerary(
        destination: Destination,
        range: String,
        days: Int,
        onCreated: (Trip?) -> Unit
    ) {
        viewModelScope.launch {
            val trip = Trip(
                id = "trip_${System.currentTimeMillis()}",
                destinationId = destination.id,
                range = range,
                days = days,
                status = "Đang lên kế hoạch",
                userId = userRepository.currentUserId()
            )
            val res = tripRepository.createTrip(trip)
            if (res.success && res.data != null) {
                _state.value = _state.value.copy(tripCreated = res.data)
                onCreated(res.data)
            } else {
                onCreated(null)
            }
        }
    }
}
