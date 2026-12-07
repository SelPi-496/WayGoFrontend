package com.example.waygofrontend.data.repository

import com.example.waygofrontend.data.model.ApiResponse
import com.example.waygofrontend.data.model.Destination
import com.example.waygofrontend.data.model.User
import kotlinx.coroutines.flow.Flow

interface UserRepository {

    fun isLoggedIn(): Boolean
    fun currentUserId(): String
    fun logout()
    fun getUserById(id: String): Flow<User?>
    fun getUserByEmail(email: String): Flow<User?>
    suspend fun login(email: String, password: String): ApiResponse<User>
    suspend fun register(email: String, password: String, displayName: String?): ApiResponse<User>
    suspend fun sendPasswordReset(email: String): ApiResponse<String>
    suspend fun getUserRemote(id: String): ApiResponse<User>
    suspend fun saveUser(user: User): ApiResponse<User>
    suspend fun updateUser(id: String, user: User): ApiResponse<User>
    suspend fun toggleFavoriteDestination(userId: String, destinationId: String): ApiResponse<User>
    suspend fun toggleFavoriteHotel(userId: String, hotelId: String): ApiResponse<User>
    suspend fun getFavoriteDestinations(userId: String): ApiResponse<List<Destination>>
    suspend fun chatWithAi(message: String): ApiResponse<String>
    suspend fun resetSampleData(): ApiResponse<Map<String, Int>>
}
