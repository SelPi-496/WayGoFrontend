package com.example.waygofrontend.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.waygofrontend.data.model.Booking
import com.example.waygofrontend.data.model.User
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

class ProfileDetailViewModel(
    private val userRepository: UserRepository,
    private val bookingRepository: BookingRepository,
    private val tripRepository: TripRepository,
    private val destinationRepository: DestinationRepository
) : ViewModel() {

    private val _state = MutableStateFlow(ProfileUiState())
    val state: StateFlow<ProfileUiState> = _state.asStateFlow()

    fun loadSavedDestinations() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            val userId = userRepository.currentUserId()
            val res = userRepository.getFavoriteDestinations(userId)
            if (res.success && res.data != null) {
                _state.value = _state.value.copy(
                    savedDestinations = res.data,
                    savedCount = res.data.size,
                    isLoading = false
                )
            } else {
                _state.value = _state.value.copy(isLoading = false, error = res.message)
            }
        }
    }

    fun removeFavoriteDestination(destinationId: String) {
        viewModelScope.launch {
            val userId = userRepository.currentUserId()
            val res = userRepository.toggleFavoriteDestination(userId, destinationId)
            if (res.success) {
                loadSavedDestinations()
            }
        }
    }

    fun loadBookings() {
        viewModelScope.launch {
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
            val tripIds = trips.map { it.id }.toSet()
            val tripLabels = trips.associate { trip ->
                val destName = destMap[trip.destinationId]?.name ?: trip.destinationId
                trip.id to "$destName (${trip.range})"
            }

            val res = bookingRepository.refreshBookings(null)
            if (res.success && res.data != null) {
                val filtered = res.data.filter { !it.isDeleted && it.tripId in tripIds }
                _state.value = _state.value.copy(
                    bookings = filtered,
                    bookingsCount = filtered.size,
                    tripLabelsById = tripLabels,
                    isLoading = false
                )
            } else {
                _state.value = _state.value.copy(
                    tripLabelsById = tripLabels,
                    isLoading = false,
                    error = res.message
                )
            }
        }
    }

    fun confirmBookingPayment(booking: Booking, onDone: (Boolean) -> Unit) {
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
                val next = _state.value.bookings.filterNot { it.id == bookingId }
                _state.value = _state.value.copy(bookings = next, bookingsCount = next.size)
                onDone(true)
            } else {
                onDone(false)
            }
        }
    }

    fun loadAccountSettings() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            val userId = userRepository.currentUserId()
            val localUser = userRepository.getUserById(userId).first()
            if (localUser != null) {
                _state.value = _state.value.copy(user = localUser, isLoading = false, isLoggedIn = true)
            }
            val remote = userRepository.getUserRemote(userId)
            if (remote.success && remote.data != null) {
                _state.value = _state.value.copy(user = remote.data, isLoading = false, isLoggedIn = true)
            } else {
                _state.value = _state.value.copy(isLoading = false)
            }
        }
    }

    fun saveAccountSettings(
        displayName: String,
        email: String,
        phone: String,
        onDone: (Boolean, String?) -> Unit
    ) {
        viewModelScope.launch {
            val userId = userRepository.currentUserId()
            val current = _state.value.user ?: userRepository.getUserById(userId).first()
            val updated = (current ?: User(id = userId, firebaseUid = userId, email = email)).copy(
                displayName = displayName,
                email = email,
                phone = phone
            )
            val res = userRepository.updateUser(userId, updated)
            if (res.success && res.data != null) {
                _state.value = _state.value.copy(user = res.data, message = "Đã lưu thay đổi lên hệ thống")
                onDone(true, "Đã lưu thay đổi lên hệ thống")
            } else {
                onDone(false, res.message ?: "Không thể lưu thay đổi")
            }
        }
    }

    fun resetDemoData(onDone: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            val res = userRepository.resetSampleData()
            if (res.success) {
                loadAccountSettings()
                onDone(true, "Đã khôi phục toàn bộ 92 bản ghi mẫu trên Firestore & Room")
            } else {
                onDone(false, res.message ?: "Không thể reset dữ liệu mẫu")
            }
        }
    }

    fun chatWithAi(message: String, onReply: (String) -> Unit) {
        viewModelScope.launch {
            val res = userRepository.chatWithAi(message)
            val reply = res.data?.takeIf { it.isNotBlank() }
                ?: res.message?.takeIf { it.isNotBlank() }
                ?: "Không thể kết nối WayGo Gemini AI, vui lòng thử lại sau."
            onReply(reply)
        }
    }

    fun logout() {
        userRepository.logout()
        _state.value = _state.value.copy(user = null, isLoggedIn = false)
    }

    fun login(email: String, password: String, onDone: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            val res = userRepository.login(email, password)
            if (res.success && res.data != null) {
                _state.value = _state.value.copy(user = res.data, isLoggedIn = true, error = null)
                onDone(true, res.message)
            } else {
                onDone(false, res.message)
            }
        }
    }

    fun register(email: String, password: String, displayName: String?, onDone: (Boolean, String?) -> Unit) {
        viewModelScope.launch {
            val res = userRepository.register(email, password, displayName)
            if (res.success && res.data != null) {
                _state.value = _state.value.copy(user = res.data, isLoggedIn = true, error = null)
                onDone(true, res.message)
            } else {
                onDone(false, res.message)
            }
        }
    }
}
