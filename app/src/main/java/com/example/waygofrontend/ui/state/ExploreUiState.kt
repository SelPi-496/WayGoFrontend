package com.example.waygofrontend.ui.state

import com.example.waygofrontend.data.model.Category
import com.example.waygofrontend.data.model.Destination

enum class ExploreStyleFilter {
    ALL,
    BEACH,
    MOUNTAIN,
    HERITAGE,
    BUDGET
}

data class ExploreUiState(
    val destinations: List<Destination> = emptyList(),
    val savedDestinations: List<Destination> = emptyList(),
    val categories: List<Category> = emptyList(),
    val savedDestinationIds: Set<String> = emptySet(),
    val selectedStyleFilter: ExploreStyleFilter = ExploreStyleFilter.ALL,
    val userName: String = "Nguyễn Thành Khiêm",
    val isLoading: Boolean = false,
    val error: String? = null,
    val searchQuery: String = ""
)
