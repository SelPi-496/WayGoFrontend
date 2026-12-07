package com.example.waygofrontend.data.repository

import com.example.waygofrontend.data.model.Activity
import com.example.waygofrontend.data.model.ApiResponse
import com.example.waygofrontend.data.model.Trip
import kotlinx.coroutines.flow.Flow

interface TripRepository {

    fun getTrips(): Flow<List<Trip>>
    fun getTripsByUser(userId: String): Flow<List<Trip>>
    fun getTripById(id: String): Flow<Trip?>
    suspend fun refreshTrips(userId: String?): ApiResponse<List<Trip>>
    suspend fun getTripRemote(id: String): ApiResponse<Trip>
    suspend fun createTrip(trip: Trip): ApiResponse<Trip>
    suspend fun updateTrip(trip: Trip): ApiResponse<Trip>
    suspend fun deleteTrip(id: String): ApiResponse<Void>

    suspend fun getActivities(tripId: String? = null, destinationId: String? = null, day: Int? = null): ApiResponse<List<Activity>>
    suspend fun saveActivity(activity: Activity): ApiResponse<Activity>
    suspend fun generateAiActivities(tripId: String? = null, destinationId: String, day: Int = 1): ApiResponse<List<Activity>>
    suspend fun updateActivity(id: String, activity: Activity): ApiResponse<Activity>
    suspend fun deleteActivity(id: String): ApiResponse<Void>
}
