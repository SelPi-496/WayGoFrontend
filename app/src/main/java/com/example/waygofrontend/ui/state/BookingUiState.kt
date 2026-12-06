package com.example.waygofrontend.ui.state

import com.example.waygofrontend.data.model.Booking
import com.example.waygofrontend.data.model.Destination
import com.example.waygofrontend.data.model.Hotel

data class BookingUiState(
    val bookings: List<Booking> = emptyList(),
    val hotels: List<Hotel> = emptyList(),
    val destination: Destination? = null,
    val savedHotelIds: Set<String> = emptySet(),
    val selectedHotel: Hotel? = null,
    val createdBooking: Booking? = null,
    val isLoading: Boolean = false,
    val error: String? = null
)
