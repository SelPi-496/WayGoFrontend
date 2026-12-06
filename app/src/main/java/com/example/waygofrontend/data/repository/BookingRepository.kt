package com.example.waygofrontend.data.repository

import com.example.waygofrontend.data.model.ApiResponse
import com.example.waygofrontend.data.model.Booking
import com.example.waygofrontend.data.model.Hotel
import com.example.waygofrontend.data.model.ServiceItem
import kotlinx.coroutines.flow.Flow

interface BookingRepository {

    fun getBookingsByTrip(tripId: String): Flow<List<Booking>>
    suspend fun refreshBookings(tripId: String? = null): ApiResponse<List<Booking>>
    suspend fun createBooking(booking: Booking): ApiResponse<Booking>
    suspend fun updateBooking(id: String, booking: Booking): ApiResponse<Booking>
    suspend fun deleteBooking(id: String): ApiResponse<Void>
    suspend fun getBookingsByTripRemote(tripId: String): ApiResponse<List<Booking>>

    suspend fun getHotels(destinationId: String? = null): ApiResponse<List<Hotel>>
    suspend fun getHotel(id: String): ApiResponse<Hotel>
    suspend fun getServices(
        category: String? = null,
        destinationId: String? = null,
        keyword: String? = null
    ): ApiResponse<List<ServiceItem>>
}
