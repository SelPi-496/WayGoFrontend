package com.example.waygofrontend.data.remote

import com.example.waygofrontend.data.model.Activity
import com.example.waygofrontend.data.model.AdminLoginRequest
import com.example.waygofrontend.data.model.AdminLoginResult
import com.example.waygofrontend.data.model.AdminStats
import com.example.waygofrontend.data.model.ApiResponse
import com.example.waygofrontend.data.model.AuthResponse
import com.example.waygofrontend.data.model.Booking
import com.example.waygofrontend.data.model.Destination
import com.example.waygofrontend.data.model.Hotel
import com.example.waygofrontend.data.model.LoginRequest
import com.example.waygofrontend.data.model.RegisterRequest
import com.example.waygofrontend.data.model.Review
import com.example.waygofrontend.data.model.ServiceItem
import com.example.waygofrontend.data.model.Trip
import com.example.waygofrontend.data.model.User
import com.example.waygofrontend.data.remote.api.WaygoApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

class RemoteDataSource(private val api: WaygoApi) {

    // Destinations
    suspend fun getDestinations(keyword: String? = null): ApiResponse<List<Destination>> =
        call { api.getDestinations(keyword) }

    suspend fun recommendDestinations(
        budget: Int? = null,
        companion: String? = null,
        moods: String? = null,
        note: String? = null
    ): ApiResponse<List<Destination>> = call { api.recommendDestinations(budget, companion, moods, note) }

    suspend fun getDestination(id: String): ApiResponse<Destination> = call { api.getDestination(id) }
    suspend fun createDestination(destination: Destination): ApiResponse<Destination> =
        call { api.createDestination(destination) }

    suspend fun updateDestination(id: String, destination: Destination): ApiResponse<Destination> =
        call { api.updateDestination(id, destination) }

    suspend fun deleteDestination(id: String): ApiResponse<Void> = call { api.deleteDestination(id) }

    // Trips
    suspend fun getTrips(userId: String? = null): ApiResponse<List<Trip>> = call { api.getTrips(userId) }
    suspend fun getTrip(id: String): ApiResponse<Trip> = call { api.getTrip(id) }
    suspend fun createTrip(trip: Trip): ApiResponse<Trip> = call { api.createTrip(trip) }
    suspend fun updateTrip(id: String, trip: Trip): ApiResponse<Trip> = call { api.updateTrip(id, trip) }
    suspend fun deleteTrip(id: String): ApiResponse<Void> = call { api.deleteTrip(id) }

    // Bookings
    suspend fun getBookings(tripId: String? = null): ApiResponse<List<Booking>> = call { api.getBookings(tripId) }
    suspend fun getBooking(id: String): ApiResponse<Booking> = call { api.getBooking(id) }
    suspend fun createBooking(booking: Booking): ApiResponse<Booking> = call { api.createBooking(booking) }
    suspend fun updateBooking(id: String, booking: Booking): ApiResponse<Booking> =
        call { api.updateBooking(id, booking) }

    suspend fun deleteBooking(id: String): ApiResponse<Void> = call { api.deleteBooking(id) }

    // Users & Favorites
    suspend fun getUsers(): ApiResponse<List<User>> = call { api.getUsers() }
    suspend fun getUser(id: String): ApiResponse<User> = call { api.getUser(id) }
    suspend fun saveUser(user: User): ApiResponse<User> = call { api.saveUser(user) }
    suspend fun updateUser(id: String, user: User): ApiResponse<User> = call { api.updateUser(id, user) }
    suspend fun loginUser(request: LoginRequest): ApiResponse<AuthResponse> = call { api.loginUser(request) }
    suspend fun registerUser(request: RegisterRequest): ApiResponse<AuthResponse> = call { api.registerUser(request) }
    suspend fun toggleFavoriteDestination(userId: String, destinationId: String): ApiResponse<User> =
        call { api.toggleFavoriteDestination(userId, destinationId) }

    suspend fun toggleFavoriteHotel(userId: String, hotelId: String): ApiResponse<User> =
        call { api.toggleFavoriteHotel(userId, hotelId) }

    suspend fun getFavoriteDestinations(userId: String): ApiResponse<List<Destination>> =
        call { api.getFavoriteDestinations(userId) }

    suspend fun deleteUser(id: String): ApiResponse<Void> = call { api.deleteUser(id) }
    suspend fun chatWithAi(message: String): ApiResponse<String> = call { api.chatWithAi(mapOf("message" to message)) }

    // Hotels
    suspend fun getHotels(destinationId: String? = null): ApiResponse<List<Hotel>> =
        call { api.getHotels(destinationId) }

    suspend fun getHotel(id: String): ApiResponse<Hotel> = call { api.getHotel(id) }
    suspend fun saveHotel(hotel: Hotel): ApiResponse<Hotel> = call { api.saveHotel(hotel) }
    suspend fun updateHotel(id: String, hotel: Hotel): ApiResponse<Hotel> = call { api.updateHotel(id, hotel) }
    suspend fun deleteHotel(id: String): ApiResponse<Void> = call { api.deleteHotel(id) }

    // Activities
    suspend fun getActivities(tripId: String? = null, destinationId: String? = null, day: Int? = null): ApiResponse<List<Activity>> =
        call { api.getActivities(tripId, destinationId, day) }

    suspend fun getActivity(id: String): ApiResponse<Activity> = call { api.getActivity(id) }
    suspend fun saveActivity(activity: Activity): ApiResponse<Activity> = call { api.saveActivity(activity) }
    suspend fun generateAiActivities(tripId: String? = null, destinationId: String, day: Int = 1): ApiResponse<List<Activity>> =
        call { api.generateAiActivities(tripId, destinationId, day) }
    suspend fun updateActivity(id: String, activity: Activity): ApiResponse<Activity> =
        call { api.updateActivity(id, activity) }

    suspend fun deleteActivity(id: String): ApiResponse<Void> = call { api.deleteActivity(id) }

    // Services
    suspend fun getServices(
        category: String? = null,
        destinationId: String? = null,
        keyword: String? = null
    ): ApiResponse<List<ServiceItem>> = call { api.getServices(category, destinationId, keyword) }

    suspend fun getService(id: String): ApiResponse<ServiceItem> = call { api.getService(id) }
    suspend fun saveService(service: ServiceItem): ApiResponse<ServiceItem> = call { api.saveService(service) }
    suspend fun updateService(id: String, service: ServiceItem): ApiResponse<ServiceItem> =
        call { api.updateService(id, service) }

    suspend fun deleteService(id: String): ApiResponse<Void> = call { api.deleteService(id) }

    // Reviews
    suspend fun getReviews(destinationId: String? = null, userId: String? = null): ApiResponse<List<Review>> =
        call { api.getReviews(destinationId, userId) }

    suspend fun saveReview(review: Review): ApiResponse<Review> = call { api.saveReview(review) }
    suspend fun deleteReview(id: String): ApiResponse<Void> = call { api.deleteReview(id) }

    // Admin
    suspend fun adminLogin(email: String, password: String): ApiResponse<AdminLoginResult> =
        call { api.adminLogin(AdminLoginRequest(email, password)) }

    suspend fun adminStats(): ApiResponse<AdminStats> = call { api.adminStats() }
    suspend fun adminBookings(): ApiResponse<List<Booking>> = call { api.adminBookings() }
    suspend fun adminUpdateBookingStatus(id: String, status: String): ApiResponse<Booking> =
        call { api.adminUpdateBookingStatus(id, mapOf("status" to status)) }

    suspend fun adminUsers(): ApiResponse<List<User>> = call { api.adminUsers() }
    suspend fun adminSetRole(id: String, role: String): ApiResponse<User> =
        call { api.adminSetRole(id, mapOf("role" to role)) }

    suspend fun adminDeleteUser(id: String): ApiResponse<Void> = call { api.adminDeleteUser(id) }

    // Seed
    suspend fun seedData(force: Boolean = false): ApiResponse<Map<String, Int>> = call { api.seedData(force) }

    private suspend fun <T> call(block: () -> retrofit2.Call<ApiResponse<T>>): ApiResponse<T> =
        withContext(Dispatchers.IO) {
            try {
                val response = block().execute()
                if (response.isSuccessful) {
                    response.body() ?: ApiResponse(null, "Empty response", false)
                } else {
                    // Backend trả lỗi dạng {"message": "..."} (vd. 401 thiếu token admin), ưu tiên hiển thị message này
                    val serverMessage = try {
                        response.errorBody()?.string()
                            ?.let { com.google.gson.Gson().fromJson(it, ApiResponse::class.java)?.message }
                    } catch (_: Exception) {
                        null
                    }
                    ApiResponse(null, serverMessage ?: "Error ${response.code()}: ${response.message()}", false)
                }
            } catch (e: IOException) {
                ApiResponse(null, "Network error: ${e.message}", false)
            } catch (e: Exception) {
                ApiResponse(null, "Unexpected error: ${e.message}", false)
            }
        }
}
