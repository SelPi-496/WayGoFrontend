package com.example.waygofrontend.ui.state

import com.example.waygofrontend.data.model.Booking
import com.example.waygofrontend.data.model.Destination
import com.example.waygofrontend.data.model.User

data class ProfileUiState(
    val user: User? = null,
    val tripsCount: Int = 0,
    val savedCount: Int = 0,
    val reviewsCount: Int = 0,
    val bookingsCount: Int = 0,
    val savedDestinations: List<Destination> = emptyList(),
    val bookings: List<Booking> = emptyList(),
    val tripLabelsById: Map<String, String> = emptyMap(),
    val isLoading: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    val isLoggedIn: Boolean = false
)
