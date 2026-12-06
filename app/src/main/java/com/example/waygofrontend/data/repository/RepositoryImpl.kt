package com.example.waygofrontend.data.repository

import com.example.waygofrontend.data.firebase.FirebaseAuthHelper
import com.example.waygofrontend.data.local.LocalDataSource
import com.example.waygofrontend.data.model.Activity
import com.example.waygofrontend.data.model.ApiResponse
import com.example.waygofrontend.data.model.Booking
import com.example.waygofrontend.data.model.Destination
import com.example.waygofrontend.data.model.Hotel
import com.example.waygofrontend.data.model.LoginRequest
import com.example.waygofrontend.data.model.RegisterRequest
import com.example.waygofrontend.data.model.Review
import com.example.waygofrontend.data.model.ServiceItem
import com.example.waygofrontend.data.model.Trip
import com.example.waygofrontend.data.model.User
import com.example.waygofrontend.data.remote.RemoteDataSource
import com.google.android.gms.tasks.Tasks
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext

class RepositoryImpl(
    private val localDataSource: LocalDataSource,
    private val remoteDataSource: RemoteDataSource,
    private val firebaseAuthHelper: FirebaseAuthHelper
) : DestinationRepository,
    TripRepository,
    UserRepository,
    BookingRepository {

    @Volatile
    private var activeUserId: String = firebaseAuthHelper.currentUser?.uid ?: DEFAULT_USER_ID

    // --- Destinations ---
    override fun getDestinations(): Flow<List<Destination>> = localDataSource.getDestinations()

    override fun getDestinationById(id: String): Flow<Destination?> = localDataSource.getDestinationById(id)

    override suspend fun refreshDestinations(): ApiResponse<List<Destination>> {
        val result = remoteDataSource.getDestinations()
        if (result.success && result.data != null) {
            localDataSource.insertDestinations(result.data)
            localDataSource.markSynced("destinations", "all")
        }
        return result
    }

    override suspend fun getDestinationRemote(id: String): ApiResponse<Destination> {
        val result = remoteDataSource.getDestination(id)
        if (result.success && result.data != null) {
            localDataSource.insertDestination(result.data)
        }
        return result
    }

    override suspend fun searchDestinationsRemote(keyword: String?): ApiResponse<List<Destination>> =
        remoteDataSource.getDestinations(keyword)

    override suspend fun recommendDestinations(
        budget: Int?,
        companion: String?,
        moods: String?,
        note: String?
    ): ApiResponse<List<Destination>> =
        remoteDataSource.recommendDestinations(budget, companion, moods, note)

    override suspend fun getReviews(destinationId: String?, userId: String?): ApiResponse<List<Review>> =
        remoteDataSource.getReviews(destinationId, userId)

    override suspend fun saveReview(review: Review): ApiResponse<Review> =
        remoteDataSource.saveReview(review)

    // --- Trips ---
    override fun getTrips(): Flow<List<Trip>> = localDataSource.getTrips()

    override fun getTripsByUser(userId: String): Flow<List<Trip>> = localDataSource.getTripsByUser(userId)

    override fun getTripById(id: String): Flow<Trip?> = localDataSource.getTripById(id)

    override suspend fun refreshTrips(userId: String?): ApiResponse<List<Trip>> {
        val result = remoteDataSource.getTrips(userId)
        if (result.success && result.data != null) {
            localDataSource.insertTrips(result.data)
            localDataSource.markSynced("trips", userId ?: "all")
        }
        return result
    }

    override suspend fun getTripRemote(id: String): ApiResponse<Trip> {
        val result = remoteDataSource.getTrip(id)
        if (result.success && result.data != null) {
            localDataSource.insertTrip(result.data)
        }
        return result
    }

    override suspend fun createTrip(trip: Trip): ApiResponse<Trip> {
        val result = remoteDataSource.createTrip(trip)
        if (result.success && result.data != null) {
            localDataSource.insertTrip(result.data)
            localDataSource.markSynced("trips", result.data.id)
        } else {
            localDataSource.markPending("trips", trip.id)
        }
        return result
    }

    override suspend fun updateTrip(trip: Trip): ApiResponse<Trip> {
        val result = remoteDataSource.updateTrip(trip.id, trip)
        if (result.success) {
            localDataSource.updateTrip(result.data ?: trip)
            localDataSource.markSynced("trips", trip.id)
        } else {
            localDataSource.markPending("trips", trip.id)
        }
        return result
    }

    override suspend fun deleteTrip(id: String): ApiResponse<Void> {
        val result = remoteDataSource.deleteTrip(id)
        if (result.success) {
            localDataSource.deleteTripById(id)
        }
        return result
    }

    override suspend fun getActivities(destinationId: String?, day: Int?): ApiResponse<List<Activity>> =
        remoteDataSource.getActivities(destinationId, day)

    override suspend fun saveActivity(activity: Activity): ApiResponse<Activity> =
        remoteDataSource.saveActivity(activity)

    override suspend fun generateAiActivities(destinationId: String, day: Int): ApiResponse<List<Activity>> =
        remoteDataSource.generateAiActivities(destinationId, day)

    override suspend fun updateActivity(id: String, activity: Activity): ApiResponse<Activity> =
        remoteDataSource.updateActivity(id, activity)

    override suspend fun deleteActivity(id: String): ApiResponse<Void> =
        remoteDataSource.deleteActivity(id)

    // --- Users ---
    override fun currentUserId(): String = activeUserId

    override fun logout() {
        firebaseAuthHelper.signOut()
        activeUserId = DEFAULT_USER_ID
    }

    override fun getUserById(id: String): Flow<User?> = localDataSource.getUserById(id)

    override fun getUserByEmail(email: String): Flow<User?> = localDataSource.getUserByEmail(email)

    override suspend fun login(email: String, password: String): ApiResponse<User> = withContext(Dispatchers.IO) {
        try {
            val authResult = Tasks.await(firebaseAuthHelper.signIn(email, password))
            val user = firebaseAuthHelper.toUserModel(authResult.user)
            if (user != null) {
                val synced = remoteDataSource.saveUser(user)
                val finalUser = if (synced.success && synced.data != null) synced.data else user
                localDataSource.insertUser(finalUser)
                activeUserId = finalUser.id
                return@withContext ApiResponse(finalUser, "Đăng nhập thành công", true)
            }
        } catch (_: Exception) {
            // Fallback to backend Firestore account if Firebase Auth does not have this seeded account
        }

        val remoteResult = remoteDataSource.loginUser(LoginRequest(email, password))
        if (remoteResult.success && remoteResult.data != null) {
            localDataSource.insertUser(remoteResult.data)
            activeUserId = remoteResult.data.id
            remoteResult
        } else {
            ApiResponse(null, remoteResult.message ?: "Đăng nhập thất bại", false)
        }
    }

    override suspend fun register(email: String, password: String, displayName: String?): ApiResponse<User> =
        withContext(Dispatchers.IO) {
            try {
                val authResult = Tasks.await(firebaseAuthHelper.signUp(email, password, displayName))
                val rawUser = firebaseAuthHelper.toUserModel(authResult.user)
                if (rawUser != null) {
                    val user = rawUser.copy(displayName = displayName ?: rawUser.displayName)
                    val synced = remoteDataSource.saveUser(user)
                    val finalUser = if (synced.success && synced.data != null) synced.data else user
                    localDataSource.insertUser(finalUser)
                    activeUserId = finalUser.id
                    return@withContext ApiResponse(finalUser, "Đăng ký thành công", true)
                }
            } catch (_: Exception) {
                // Fallback to backend Firestore registration
            }

            val remoteResult = remoteDataSource.registerUser(RegisterRequest(email, password, displayName))
            if (remoteResult.success && remoteResult.data != null) {
                localDataSource.insertUser(remoteResult.data)
                activeUserId = remoteResult.data.id
                remoteResult
            } else {
                ApiResponse(null, remoteResult.message ?: "Đăng ký thất bại", false)
            }
        }

    override suspend fun getUserRemote(id: String): ApiResponse<User> {
        val result = remoteDataSource.getUser(id)
        if (result.success && result.data != null) {
            localDataSource.insertUser(result.data)
            localDataSource.markSynced("users", result.data.id)
        }
        return result
    }

    override suspend fun saveUser(user: User): ApiResponse<User> {
        val result = remoteDataSource.saveUser(user)
        if (result.success && result.data != null) {
            localDataSource.insertUser(result.data)
            localDataSource.markSynced("users", result.data.id)
        }
        return result
    }

    override suspend fun updateUser(id: String, user: User): ApiResponse<User> {
        val result = remoteDataSource.updateUser(id, user)
        if (result.success && result.data != null) {
            localDataSource.insertUser(result.data)
            localDataSource.markSynced("users", result.data.id)
        } else {
            localDataSource.markPending("users", id)
        }
        return result
    }

    override suspend fun toggleFavoriteDestination(userId: String, destinationId: String): ApiResponse<User> {
        val result = remoteDataSource.toggleFavoriteDestination(userId, destinationId)
        if (result.success && result.data != null) {
            localDataSource.insertUser(result.data)
        }
        return result
    }

    override suspend fun toggleFavoriteHotel(userId: String, hotelId: String): ApiResponse<User> {
        val result = remoteDataSource.toggleFavoriteHotel(userId, hotelId)
        if (result.success && result.data != null) {
            localDataSource.insertUser(result.data)
        }
        return result
    }

    override suspend fun getFavoriteDestinations(userId: String): ApiResponse<List<Destination>> =
        remoteDataSource.getFavoriteDestinations(userId)

    override suspend fun chatWithAi(message: String): ApiResponse<String> =
        remoteDataSource.chatWithAi(message)

    override suspend fun resetSampleData(): ApiResponse<Map<String, Int>> {
        val result = remoteDataSource.seedData(true)
        if (result.success) {
            refreshDestinations()
            refreshTrips(currentUserId())
            refreshBookings(null)
            getUserRemote(currentUserId())
        }
        return result
    }

    // --- Bookings, Hotels & Services ---
    override fun getBookingsByTrip(tripId: String): Flow<List<Booking>> = localDataSource.getBookingsByTrip(tripId)

    override suspend fun refreshBookings(tripId: String?): ApiResponse<List<Booking>> {
        val result = remoteDataSource.getBookings(tripId)
        if (result.success && result.data != null) {
            localDataSource.insertBookings(result.data)
            localDataSource.markSynced("bookings", tripId ?: "all")
        }
        return result
    }

    override suspend fun createBooking(booking: Booking): ApiResponse<Booking> {
        val result = remoteDataSource.createBooking(booking)
        if (result.success && result.data != null) {
            localDataSource.insertBooking(result.data)
            localDataSource.markSynced("bookings", result.data.id)
        } else {
            localDataSource.markPending("bookings", booking.id)
        }
        return result
    }

    override suspend fun updateBooking(id: String, booking: Booking): ApiResponse<Booking> {
        val result = remoteDataSource.updateBooking(id, booking)
        if (result.success && result.data != null) {
            localDataSource.insertBooking(result.data)
            localDataSource.markSynced("bookings", id)
        }
        return result
    }

    override suspend fun deleteBooking(id: String): ApiResponse<Void> {
        val result = remoteDataSource.deleteBooking(id)
        if (result.success) {
            localDataSource.deleteBookingById(id)
        }
        return result
    }

    override suspend fun getBookingsByTripRemote(tripId: String): ApiResponse<List<Booking>> =
        remoteDataSource.getBookings(tripId)

    override suspend fun getHotels(destinationId: String?): ApiResponse<List<Hotel>> =
        remoteDataSource.getHotels(destinationId)

    override suspend fun getHotel(id: String): ApiResponse<Hotel> =
        remoteDataSource.getHotel(id)

    override suspend fun getServices(
        category: String?,
        destinationId: String?,
        keyword: String?
    ): ApiResponse<List<ServiceItem>> =
        remoteDataSource.getServices(category, destinationId, keyword)

    companion object {
        const val DEFAULT_USER_ID = "user_01"
    }
}
