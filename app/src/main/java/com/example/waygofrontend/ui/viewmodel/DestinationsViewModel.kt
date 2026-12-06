package com.example.waygofrontend.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.waygofrontend.data.model.Destination
import com.example.waygofrontend.data.repository.DestinationRepository
import com.example.waygofrontend.ui.state.DestinationsUiState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class DestinationsViewModel(
    private val destinationRepository: DestinationRepository
) : ViewModel() {

    private val _state = MutableStateFlow(DestinationsUiState())
    val state: StateFlow<DestinationsUiState> = _state.asStateFlow()

    private var allDestinations: List<Destination> = emptyList()

    fun loadDestinations() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, error = null)
            try {
                val localList = destinationRepository.getDestinations().first()
                if (localList.isNotEmpty()) {
                    allDestinations = localList
                    _state.value = _state.value.copy(destinations = localList, isLoading = false)
                }

                val remoteRes = destinationRepository.refreshDestinations()
                if (remoteRes.success && remoteRes.data != null) {
                    allDestinations = remoteRes.data
                    _state.value = _state.value.copy(destinations = allDestinations, isLoading = false)
                } else if (allDestinations.isEmpty()) {
                    _state.value = _state.value.copy(isLoading = false, error = remoteRes.message)
                } else {
                    _state.value = _state.value.copy(isLoading = false)
                }
            } catch (e: Exception) {
                _state.value = _state.value.copy(isLoading = false, error = e.message)
            }
        }
    }

    fun filterByTag(
        filterText: String,
        allText: String,
        beachText: String,
        cultureText: String,
        natureText: String
    ) {
        val filtered = when (filterText) {
            beachText -> allDestinations.filter { d ->
                val text = "${d.name} ${d.place} ${d.reason} ${d.topLabel}".lowercase()
                text.contains("biển") || text.contains("đảo") || text.contains("vịnh")
            }
            cultureText -> allDestinations.filter { d ->
                val text = "${d.name} ${d.place} ${d.reason} ${d.topLabel}".lowercase()
                text.contains("văn hóa") || text.contains("phố cổ") || text.contains("cung đình") || text.contains("lịch sử")
            }
            natureText -> allDestinations.filter { d ->
                val text = "${d.name} ${d.place} ${d.reason} ${d.topLabel}".lowercase()
                text.contains("thiên nhiên") || text.contains("kỳ quan") || text.contains("hoa") || text.contains("sương")
            }
            else -> allDestinations
        }
        _state.value = _state.value.copy(destinations = filtered)
    }
}
