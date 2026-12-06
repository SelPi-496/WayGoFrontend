package com.example.waygofrontend.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.waygofrontend.data.model.Destination
import com.example.waygofrontend.data.repository.DestinationRepository
import com.example.waygofrontend.data.repository.UserRepository
import com.example.waygofrontend.ui.state.ExploreUiState
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class ExploreViewModel(
    private val destinationRepository: DestinationRepository,
    private val userRepository: UserRepository
) : ViewModel() {

    private val _state = MutableStateFlow(ExploreUiState())
    val state: StateFlow<ExploreUiState> = _state.asStateFlow()

    private var allDestinations: List<Destination> = emptyList()
    private var searchJob: Job? = null

    fun loadDestinations() {
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true)
            val localList = destinationRepository.getDestinations().first()
            if (localList.isNotEmpty()) {
                allDestinations = localList
                val filtered = applyLocalFilter(localList, _state.value.searchQuery)
                _state.value = _state.value.copy(destinations = filtered, isLoading = false, error = null)
            }

            val remoteRes = destinationRepository.refreshDestinations()
            if (remoteRes.success && remoteRes.data != null) {
                allDestinations = remoteRes.data
                val filtered = applyLocalFilter(allDestinations, _state.value.searchQuery)
                _state.value = _state.value.copy(
                    destinations = filtered,
                    isLoading = false,
                    error = null
                )
            } else {
                _state.value = _state.value.copy(
                    isLoading = false,
                    error = if (allDestinations.isEmpty()) remoteRes.message else null
                )
            }

            val userId = userRepository.currentUserId()
            val userRes = userRepository.getUserRemote(userId)
            val user = userRes.data ?: userRepository.getUserById(userId).first()
            if (user != null) {
                _state.value = _state.value.copy(
                    savedDestinationIds = user.savedDestinationIds.toSet(),
                    userName = user.displayName ?: _state.value.userName
                )
            }
        }
    }

    fun searchDestinations(query: String) {
        val localFiltered = applyLocalFilter(allDestinations, query)
        _state.value = _state.value.copy(
            searchQuery = query,
            destinations = localFiltered
        )

        searchJob?.cancel()
        if (query.isBlank()) {
            return
        }
        searchJob = viewModelScope.launch {
            val res = destinationRepository.searchDestinationsRemote(query)
            if (res.success && res.data != null && _state.value.searchQuery == query) {
                _state.value = _state.value.copy(destinations = res.data)
            }
        }
    }

    fun toggleFavorite(destinationId: String) {
        viewModelScope.launch {
            val currentSet = _state.value.savedDestinationIds.toMutableSet()
            if (currentSet.contains(destinationId)) {
                currentSet.remove(destinationId)
            } else {
                currentSet.add(destinationId)
            }
            _state.value = _state.value.copy(savedDestinationIds = currentSet)

            val res = userRepository.toggleFavoriteDestination(userRepository.currentUserId(), destinationId)
            if (res.success && res.data != null) {
                _state.value = _state.value.copy(
                    savedDestinationIds = res.data.savedDestinationIds.toSet()
                )
            }
        }
    }

    private fun applyLocalFilter(list: List<Destination>, query: String): List<Destination> {
        if (query.isBlank()) return list
        val q = query.trim().lowercase()
        return list.filter {
            it.name.lowercase().contains(q) || it.place.lowercase().contains(q)
        }
    }
}
