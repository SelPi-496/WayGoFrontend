package com.example.waygofrontend.data.repository

import com.example.waygofrontend.data.firebase.FirebaseAuthHelper
import com.example.waygofrontend.data.local.LocalDataSource
import com.example.waygofrontend.data.local.SessionManager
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
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.concurrent.ExecutionException

class RepositoryImpl(
    private val localDataSource: LocalDataSource,
    private val remoteDataSource: RemoteDataSource,
    private val firebaseAuthHelper: FirebaseAuthHelper,
    private val sessionManager: SessionManager
) : DestinationRepository,
    TripRepository,
    UserRepository,
    BookingRepository {

    // --- Destinations ---
    override fun getDestinations(): Flow<List<Destination>> = localDataSource.getDestinations()

    override fun getDestinationById(id: String): Flow<Destination?> = localDataSource.getDestinationById(id)

    override suspend fun refreshDestinations(): ApiResponse<List<Destination>> {
        val result = remoteDataSource.getDestinations()
        if (result.success && result.data != null) {
            localDataSource.replaceDestinations(result.data)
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
            if (userId != null) {
                localDataSource.replaceTripsForUser(userId, result.data)
            } else {
                localDataSource.replaceAllTrips(result.data)
            }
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
            localDataSource.deleteBookingsByTrip(id)
        }
        return result
    }

    override suspend fun getActivities(tripId: String?, destinationId: String?, day: Int?): ApiResponse<List<Activity>> =
        remoteDataSource.getActivities(tripId, destinationId, day)

    override suspend fun saveActivity(activity: Activity): ApiResponse<Activity> =
        remoteDataSource.saveActivity(activity)

    override suspend fun generateAiActivities(tripId: String?, destinationId: String, day: Int): ApiResponse<List<Activity>> =
        remoteDataSource.generateAiActivities(tripId, destinationId, day)

    override suspend fun updateActivity(id: String, activity: Activity): ApiResponse<Activity> =
        remoteDataSource.updateActivity(id, activity)

    override suspend fun deleteActivity(id: String): ApiResponse<Void> =
        remoteDataSource.deleteActivity(id)

    // --- Users ---
    override fun isLoggedIn(): Boolean =
        sessionManager.isLoggedIn() || firebaseAuthHelper.currentUser != null

    override fun currentUserId(): String =
        sessionManager.activeUserId() ?: firebaseAuthHelper.currentUser?.uid ?: DEFAULT_USER_ID

    override fun logout() {
        firebaseAuthHelper.signOut()
        sessionManager.clearSession()
    }

    private suspend fun persistSession(user: User, adminToken: String?) {
        if (sessionManager.activeUserId() != user.id) {
            localDataSource.deleteAllTrips()
            localDataSource.deleteAllBookings()
        }
        localDataSource.insertUser(user)
        sessionManager.saveSession(user, adminToken)
    }

    override fun getUserById(id: String): Flow<User?> = localDataSource.getUserById(id)

    override fun getUserByEmail(email: String): Flow<User?> = localDataSource.getUserByEmail(email)

    override suspend fun login(email: String, password: String): ApiResponse<User> = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank() || password.isBlank()) {
            return@withContext ApiResponse(null, "Vui lòng nhập đầy đủ email và mật khẩu", false)
        }

        try {
            val authResult = Tasks.await(firebaseAuthHelper.signIn(cleanEmail, password))
            val user = firebaseAuthHelper.toUserModel(authResult.user)
            if (user != null) {
                val synced = remoteDataSource.saveUser(user)
                val finalUser = if (synced.success && synced.data != null) synced.data else user
                val adminToken = if (finalUser.role == "admin") {
                    remoteDataSource.adminLogin(cleanEmail, password).data?.token
                } else {
                    null
                }
                persistSession(finalUser, adminToken)
                return@withContext ApiResponse(finalUser, "Đăng nhập thành công", true)
            }
        } catch (_: Exception) {
            // Tài khoản mẫu hoặc khi Firebase Auth chưa có tài khoản -> xác thực PBKDF2 qua backend
        }

        val remoteResult = remoteDataSource.loginUser(LoginRequest(cleanEmail, password))
        val authData = remoteResult.data
        if (remoteResult.success && authData != null) {
            val user = authData.user
            persistSession(user, authData.adminToken)
            ApiResponse(user, remoteResult.message ?: "Đăng nhập thành công", true)
        } else {
            ApiResponse(null, remoteResult.message ?: "Email hoặc mật khẩu không chính xác", false)
        }
    }

    override suspend fun register(email: String, password: String, displayName: String?): ApiResponse<User> =
        withContext(Dispatchers.IO) {
            val cleanEmail = email.trim()
            val cleanName = displayName?.trim()?.takeIf { it.isNotBlank() }
            if (cleanEmail.isBlank()) {
                return@withContext ApiResponse(null, "Email không được để trống", false)
            }
            if (password.length < 6) {
                return@withContext ApiResponse(null, "Mật khẩu phải có ít nhất 6 ký tự", false)
            }

            try {
                val authResult = Tasks.await(firebaseAuthHelper.signUp(cleanEmail, password, cleanName))
                val rawUser = firebaseAuthHelper.toUserModel(authResult.user)
                if (rawUser != null) {
                    val user = rawUser.copy(displayName = cleanName ?: rawUser.displayName)
                    val synced = remoteDataSource.saveUser(user)
                    val finalUser = if (synced.success && synced.data != null) synced.data else user
                    persistSession(finalUser, null)
                    return@withContext ApiResponse(finalUser, "Đăng ký tài khoản thành công", true)
                }
            } catch (e: Exception) {
                val root = (e as? ExecutionException)?.cause ?: e
                when (root) {
                    is FirebaseAuthUserCollisionException ->
                        return@withContext ApiResponse(null, "Email này đã được đăng ký. Vui lòng đăng nhập.", false)
                    is FirebaseAuthWeakPasswordException ->
                        return@withContext ApiResponse(null, "Mật khẩu phải có ít nhất 6 ký tự.", false)
                    is FirebaseAuthInvalidCredentialsException ->
                        return@withContext ApiResponse(null, "Địa chỉ email không đúng định dạng.", false)
                }
                // Trường hợp Firebase Auth chưa khả dụng (vd máy ảo không Play Services) -> dùng backend PBKDF2
            }

            val remoteResult = remoteDataSource.registerUser(RegisterRequest(cleanEmail, password, cleanName))
            val authData = remoteResult.data
            if (remoteResult.success && authData != null) {
                val user = authData.user
                persistSession(user, null)
                ApiResponse(user, remoteResult.message ?: "Đăng ký tài khoản thành công", true)
            } else {
                ApiResponse(null, remoteResult.message ?: "Đăng ký thất bại", false)
            }
        }

    override suspend fun sendPasswordReset(email: String): ApiResponse<String> = withContext(Dispatchers.IO) {
        val cleanEmail = email.trim()
        if (cleanEmail.isBlank() || !cleanEmail.contains("@")) {
            return@withContext ApiResponse(null, "Vui lòng nhập email hợp lệ", false)
        }
        try {
            Tasks.await(firebaseAuthHelper.sendPasswordResetEmail(cleanEmail))
            ApiResponse(
                "OK",
                "Đã gửi hướng dẫn đặt lại mật khẩu tới $cleanEmail. Vui lòng kiểm tra hộp thư (kể cả Spam).",
                true
            )
        } catch (e: Exception) {
            val root = (e as? ExecutionException)?.cause ?: e
            val message = when (root) {
                is FirebaseAuthInvalidUserException ->
                    "Email chưa đăng ký trên Firebase Auth. Nếu dùng tài khoản demo mẫu, mật khẩu mặc định là WayGo@123 (User) hoặc Admin@123 (Admin)."
                else ->
                    "Không thể gửi yêu cầu đặt lại mật khẩu. Vui lòng kiểm tra kết nối mạng."
            }
            ApiResponse(null, message, false)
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
            localDataSource.deleteAllTrips()
            localDataSource.deleteAllBookings()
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
            if (tripId != null) {
                localDataSource.replaceBookingsForTrip(tripId, result.data)
            } else {
                localDataSource.replaceAllBookings(result.data)
            }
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
