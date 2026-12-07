package com.example.waygofrontend.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.waygofrontend.data.WaygoData
import com.example.waygofrontend.data.model.Destination
import com.example.waygofrontend.data.repository.DestinationRepository
import com.example.waygofrontend.data.repository.UserRepository
import com.example.waygofrontend.ui.state.ExploreStyleFilter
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
                val filtered = applyFilters(localList, _state.value.searchQuery, _state.value.selectedStyleFilter)
                _state.value = _state.value.copy(
                    destinations = filtered,
                    savedDestinations = resolveSavedDestinations(_state.value.savedDestinationIds),
                    isLoading = false,
                    error = null
                )
            }

            val remoteRes = destinationRepository.refreshDestinations()
            if (remoteRes.success && remoteRes.data != null) {
                allDestinations = remoteRes.data
                val filtered = applyFilters(allDestinations, _state.value.searchQuery, _state.value.selectedStyleFilter)
                _state.value = _state.value.copy(
                    destinations = filtered,
                    savedDestinations = resolveSavedDestinations(_state.value.savedDestinationIds),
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
                val savedIds = user.savedDestinationIds.toSet()
                _state.value = _state.value.copy(
                    savedDestinationIds = savedIds,
                    savedDestinations = resolveSavedDestinations(savedIds),
                    userName = user.displayName ?: _state.value.userName
                )
            }
        }
    }

    fun searchDestinations(query: String) {
        val localFiltered = applyFilters(allDestinations, query, _state.value.selectedStyleFilter)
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
                val filteredRemote = applyFilters(res.data, "", _state.value.selectedStyleFilter)
                _state.value = _state.value.copy(destinations = filteredRemote)
            }
        }
    }

    fun selectStyleFilter(filter: ExploreStyleFilter) {
        val filtered = applyFilters(allDestinations, _state.value.searchQuery, filter)
        _state.value = _state.value.copy(
            selectedStyleFilter = filter,
            destinations = filtered
        )
    }

    fun resetFilters() {
        searchJob?.cancel()
        _state.value = _state.value.copy(
            searchQuery = "",
            selectedStyleFilter = ExploreStyleFilter.ALL,
            destinations = allDestinations
        )
    }

    fun toggleFavorite(destinationId: String) {
        viewModelScope.launch {
            val currentSet = _state.value.savedDestinationIds.toMutableSet()
            if (currentSet.contains(destinationId)) {
                currentSet.remove(destinationId)
            } else {
                currentSet.add(destinationId)
            }
            _state.value = _state.value.copy(
                savedDestinationIds = currentSet,
                savedDestinations = resolveSavedDestinations(currentSet)
            )

            val res = userRepository.toggleFavoriteDestination(userRepository.currentUserId(), destinationId)
            if (res.success && res.data != null) {
                val nextIds = res.data.savedDestinationIds.toSet()
                _state.value = _state.value.copy(
                    savedDestinationIds = nextIds,
                    savedDestinations = resolveSavedDestinations(nextIds)
                )
            }
        }
    }

    private fun resolveSavedDestinations(ids: Set<String>): List<Destination> {
        if (ids.isEmpty()) return emptyList()
        return allDestinations.filter { ids.contains(it.id) }
    }

    private fun applyFilters(
        list: List<Destination>,
        query: String,
        style: ExploreStyleFilter
    ): List<Destination> {
        val q = query.trim().lowercase()
        val queryFiltered = if (q.isEmpty()) {
            list
        } else {
            list.filter {
                it.name.lowercase().contains(q) || it.place.lowercase().contains(q)
            }
        }
        return when (style) {
            ExploreStyleFilter.ALL -> queryFiltered
            ExploreStyleFilter.BEACH -> queryFiltered.filter { d ->
                val text = "${d.name} ${d.place} ${d.reason} ${d.topLabel}".lowercase()
                text.contains("biển") || text.contains("đảo") || text.contains("vịnh")
            }
            ExploreStyleFilter.MOUNTAIN -> queryFiltered.filter { d ->
                val text = "${d.name} ${d.place} ${d.reason} ${d.topLabel}".lowercase()
                text.contains("núi") || text.contains("hoa") || text.contains("sương") ||
                    text.contains("đồi thông") || text.contains("ruộng") ||
                    text.contains("fansipan") || text.contains("tây bắc") || text.contains("cao nguyên")
            }
            ExploreStyleFilter.HERITAGE -> queryFiltered.filter { d ->
                val text = "${d.name} ${d.place} ${d.reason} ${d.topLabel}".lowercase()
                text.contains("phố cổ") || text.contains("di sản") || text.contains("cung đình") ||
                    text.contains("văn hóa") || text.contains("lịch sử") || text.contains("cố đô")
            }
            ExploreStyleFilter.BUDGET -> queryFiltered.filter { d ->
                WaygoData.parsePrice(d.price) in 1L until 1_200_000L
            }
        }
    }
}
