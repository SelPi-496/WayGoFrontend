package com.example.waygofrontend.data.repository

import com.example.waygofrontend.data.model.ApiResponse
import com.example.waygofrontend.data.model.Destination
import com.example.waygofrontend.data.model.Review
import kotlinx.coroutines.flow.Flow

interface DestinationRepository {

    fun getDestinations(): Flow<List<Destination>>
    fun getDestinationById(id: String): Flow<Destination?>
    suspend fun refreshDestinations(): ApiResponse<List<Destination>>
    suspend fun getDestinationRemote(id: String): ApiResponse<Destination>
    suspend fun searchDestinationsRemote(keyword: String?): ApiResponse<List<Destination>>
    suspend fun recommendDestinations(
        budget: Int?,
        companion: String?,
        moods: String?,
        note: String?
    ): ApiResponse<List<Destination>>

    suspend fun getReviews(destinationId: String?, userId: String? = null): ApiResponse<List<Review>>
    suspend fun saveReview(review: Review): ApiResponse<Review>
}
