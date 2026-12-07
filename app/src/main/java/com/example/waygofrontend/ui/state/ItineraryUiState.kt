package com.example.waygofrontend.ui.state

import com.example.waygofrontend.data.model.Activity
import com.example.waygofrontend.data.model.Booking
import com.example.waygofrontend.data.model.Destination
import com.example.waygofrontend.data.model.Trip

data class ItineraryUiState(
    val trip: Trip? = null,
    val destination: Destination? = null,
    val selectedDay: Int = 1,
    val activities: List<Activity> = emptyList(),
    val bookings: List<Booking> = emptyList(),
    val isLoading: Boolean = false,
    val error: String? = null
)
