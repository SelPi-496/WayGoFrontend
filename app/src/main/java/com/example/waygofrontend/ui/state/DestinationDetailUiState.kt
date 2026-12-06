package com.example.waygofrontend.ui.state

import com.example.waygofrontend.data.model.Destination
import com.example.waygofrontend.data.model.Review
import com.example.waygofrontend.data.model.Trip

data class DestinationDetailUiState(
    val destination: Destination? = null,
    val reviews: List<Review> = emptyList(),
    val isFavorite: Boolean = false,
    val tripCreated: Trip? = null,
    val isLoading: Boolean = false,
    val error: String? = null
)
