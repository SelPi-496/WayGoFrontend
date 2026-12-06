package com.example.waygofrontend.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.waygofrontend.data.model.Booking
import com.example.waygofrontend.data.model.ServiceItem
import com.example.waygofrontend.data.repository.BookingRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

data class ServiceUiState(
    val services: List<ServiceItem> = emptyList(),
    val bookedServiceKeys: Set<String> = emptySet(),
    val isLoading: Boolean = false,
    val error: String? = null
)

class ServiceViewModel(
    private val bookingRepository: BookingRepository
) : ViewModel() {

    private val _state = MutableStateFlow(ServiceUiState())
    val state: StateFlow<ServiceUiState> = _state.asStateFlow()

    private var loadJob: Job? = null

    fun loadServices(category: String, keyword: String? = null) {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            val res = bookingRepository.getServices(
                category = category,
                keyword = keyword?.takeIf { it.isNotBlank() }
            )
            if (res.success && res.data != null) {
                _state.value = _state.value.copy(
                    services = res.data,
                    isLoading = false,
                    error = null
                )
            } else {
                _state.value = _state.value.copy(
                    isLoading = false,
                    error = res.message
                )
            }
        }
    }

    fun bookService(tripId: String, item: ServiceItem, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val booking = Booking(
                id = "booking_${System.currentTimeMillis()}",
                tripId = tripId,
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
