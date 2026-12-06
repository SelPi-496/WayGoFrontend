package com.example.waygofrontend.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.waygofrontend.data.repository.DestinationRepository
import com.example.waygofrontend.ui.state.DestinationsUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class MapViewModel(
    private val destinationRepository: DestinationRepository
) : ViewModel() {

    private val _state = MutableStateFlow(DestinationsUiState())
    val state: StateFlow<DestinationsUiState> = _state.asStateFlow()

    fun loadDestinations() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true)
            val local = destinationRepository.getDestinations().first()
            if (local.isNotEmpty()) {
                _state.value = _state.value.copy(destinations = local, isLoading = false)
            }
            val remote = destinationRepository.refreshDestinations()
            if (remote.success && !remote.data.isNullOrEmpty()) {
                _state.value = _state.value.copy(destinations = remote.data, isLoading = false)
            } else {
                _state.value = _state.value.copy(isLoading = false)
            }
        }
    }
}
