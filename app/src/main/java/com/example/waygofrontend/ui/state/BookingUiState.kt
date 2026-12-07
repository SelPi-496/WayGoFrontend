package com.example.waygofrontend.ui.state

import com.example.waygofrontend.data.model.Booking
import com.example.waygofrontend.data.model.Destination
import com.example.waygofrontend.data.model.Hotel
import com.example.waygofrontend.data.model.ServiceItem
import com.example.waygofrontend.data.model.Trip

data class BookingUiState(
    val trips: List<Trip> = emptyList(),
    val destinationsMap: Map<String, Destination> = emptyMap(),
    val selectedTrip: Trip? = null,
    val bookings: List<Booking> = emptyList(),
    val hotels: List<Hotel> = emptyList(),
    val services: List<ServiceItem> = emptyList(),
    val bookedServiceKeys: Set<String> = emptySet(),
    val destination: Destination? = null,
    val savedHotelIds: Set<String> = emptySet(),
    val selectedHotel: Hotel? = null,
    val createdBooking: Booking? = null,
    val isLoading: Boolean = false,
    val error: String? = null
)
