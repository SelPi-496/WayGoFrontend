package com.example.waygofrontend.data.remote.api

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
import retrofit2.Call
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface WaygoApi {

    // Destinations
    @GET("destinations")
    fun getDestinations(@Query("keyword") keyword: String? = null): Call<ApiResponse<List<Destination>>>

    @GET("destinations/recommend")
    fun recommendDestinations(
        @Query("budget") budget: Int? = null,
        @Query("companion") companion: String? = null,
        @Query("moods") moods: String? = null,
        @Query("note") note: String? = null
    ): Call<ApiResponse<List<Destination>>>

    @GET("destinations/{id}")
    fun getDestination(@Path("id") id: String): Call<ApiResponse<Destination>>

    @POST("destinations")
    fun createDestination(@Body destination: Destination): Call<ApiResponse<Destination>>

    @PUT("destinations/{id}")
    fun updateDestination(@Path("id") id: String, @Body destination: Destination): Call<ApiResponse<Destination>>

    @DELETE("destinations/{id}")
    fun deleteDestination(@Path("id") id: String): Call<ApiResponse<Void>>

    // Trips
    @GET("trips")
    fun getTrips(@Query("userId") userId: String? = null): Call<ApiResponse<List<Trip>>>

    @GET("trips/{id}")
    fun getTrip(@Path("id") id: String): Call<ApiResponse<Trip>>

    @POST("trips")
    fun createTrip(@Body trip: Trip): Call<ApiResponse<Trip>>

    @PUT("trips/{id}")
    fun updateTrip(@Path("id") id: String, @Body trip: Trip): Call<ApiResponse<Trip>>

    @DELETE("trips/{id}")
    fun deleteTrip(@Path("id") id: String): Call<ApiResponse<Void>>

    // Bookings
    @GET("bookings")
    fun getBookings(@Query("tripId") tripId: String? = null): Call<ApiResponse<List<Booking>>>

    @GET("bookings/{id}")
    fun getBooking(@Path("id") id: String): Call<ApiResponse<Booking>>

    @POST("bookings")
    fun createBooking(@Body booking: Booking): Call<ApiResponse<Booking>>

    @PUT("bookings/{id}")
    fun updateBooking(@Path("id") id: String, @Body booking: Booking): Call<ApiResponse<Booking>>

    @DELETE("bookings/{id}")
    fun deleteBooking(@Path("id") id: String): Call<ApiResponse<Void>>

    // Users & Favorites
    @GET("users")
    fun getUsers(): Call<ApiResponse<List<User>>>

    @GET("users/{id}")
    fun getUser(@Path("id") id: String): Call<ApiResponse<User>>

    @POST("users")
    fun saveUser(@Body user: User): Call<ApiResponse<User>>

    @PUT("users/{id}")
    fun updateUser(@Path("id") id: String, @Body user: User): Call<ApiResponse<User>>

    @POST("users/login")
    fun loginUser(@Body request: LoginRequest): Call<ApiResponse<AuthResponse>>

    @POST("users/register")
    fun registerUser(@Body request: RegisterRequest): Call<ApiResponse<AuthResponse>>

    @POST("users/{id}/favorites/destinations/{destinationId}")
    fun toggleFavoriteDestination(
        @Path("id") id: String,
        @Path("destinationId") destinationId: String
    ): Call<ApiResponse<User>>

    @POST("users/{id}/favorites/hotels/{hotelId}")
    fun toggleFavoriteHotel(
        @Path("id") id: String,
        @Path("hotelId") hotelId: String
    ): Call<ApiResponse<User>>

    @GET("users/{id}/favorites/destinations")
    fun getFavoriteDestinations(@Path("id") id: String): Call<ApiResponse<List<Destination>>>

    @DELETE("users/{id}")
    fun deleteUser(@Path("id") id: String): Call<ApiResponse<Void>>

    @POST("users/chat")
    fun chatWithAi(@Body body: Map<String, String>): Call<ApiResponse<String>>

    // Hotels
    @GET("hotels")
    fun getHotels(@Query("destinationId") destinationId: String? = null): Call<ApiResponse<List<Hotel>>>

    @GET("hotels/{id}")
    fun getHotel(@Path("id") id: String): Call<ApiResponse<Hotel>>

    @POST("hotels")
    fun saveHotel(@Body hotel: Hotel): Call<ApiResponse<Hotel>>

    @PUT("hotels/{id}")
    fun updateHotel(@Path("id") id: String, @Body hotel: Hotel): Call<ApiResponse<Hotel>>

    @DELETE("hotels/{id}")
    fun deleteHotel(@Path("id") id: String): Call<ApiResponse<Void>>

    // Activities
    @GET("activities")
    fun getActivities(
        @Query("tripId") tripId: String? = null,
        @Query("destinationId") destinationId: String? = null,
        @Query("day") day: Int? = null
    ): Call<ApiResponse<List<Activity>>>

    @GET("activities/{id}")
    fun getActivity(@Path("id") id: String): Call<ApiResponse<Activity>>

    @POST("activities")
    fun saveActivity(@Body activity: Activity): Call<ApiResponse<Activity>>

    @POST("activities/generate-ai")
    fun generateAiActivities(
        @Query("tripId") tripId: String? = null,
        @Query("destinationId") destinationId: String,
        @Query("day") day: Int = 1
    ): Call<ApiResponse<List<Activity>>>

    @PUT("activities/{id}")
    fun updateActivity(@Path("id") id: String, @Body activity: Activity): Call<ApiResponse<Activity>>

    @DELETE("activities/{id}")
    fun deleteActivity(@Path("id") id: String): Call<ApiResponse<Void>>

    // Services
    @GET("services")
    fun getServices(
        @Query("category") category: String? = null,
        @Query("destinationId") destinationId: String? = null,
        @Query("keyword") keyword: String? = null
    ): Call<ApiResponse<List<ServiceItem>>>

    @GET("services/{id}")
    fun getService(@Path("id") id: String): Call<ApiResponse<ServiceItem>>

    @POST("services")
    fun saveService(@Body service: ServiceItem): Call<ApiResponse<ServiceItem>>

    @PUT("services/{id}")
    fun updateService(@Path("id") id: String, @Body service: ServiceItem): Call<ApiResponse<ServiceItem>>

    @DELETE("services/{id}")
    fun deleteService(@Path("id") id: String): Call<ApiResponse<Void>>

    // Reviews
    @GET("reviews")
    fun getReviews(
        @Query("destinationId") destinationId: String? = null,
        @Query("userId") userId: String? = null
    ): Call<ApiResponse<List<Review>>>

    @POST("reviews")
    fun saveReview(@Body review: Review): Call<ApiResponse<Review>>

    @DELETE("reviews/{id}")
    fun deleteReview(@Path("id") id: String): Call<ApiResponse<Void>>

    // Admin (cần token admin, được RetrofitClient tự gắn vào header)
    @POST("admin/login")
    fun adminLogin(@Body request: AdminLoginRequest): Call<ApiResponse<AdminLoginResult>>

    @GET("admin/stats")
    fun adminStats(): Call<ApiResponse<AdminStats>>

    @GET("admin/bookings")
    fun adminBookings(): Call<ApiResponse<List<Booking>>>

    @PUT("admin/bookings/{id}/status")
    fun adminUpdateBookingStatus(
        @Path("id") id: String,
        @Body body: Map<String, String>
    ): Call<ApiResponse<Booking>>

    @GET("admin/users")
    fun adminUsers(): Call<ApiResponse<List<User>>>

    @PUT("admin/users/{id}/role")
    fun adminSetRole(@Path("id") id: String, @Body body: Map<String, String>): Call<ApiResponse<User>>

    @DELETE("admin/users/{id}")
    fun adminDeleteUser(@Path("id") id: String): Call<ApiResponse<Void>>

    // Seed Data
    @POST("seed")
    fun seedData(@Query("force") force: Boolean = false): Call<ApiResponse<Map<String, Int>>>
}
