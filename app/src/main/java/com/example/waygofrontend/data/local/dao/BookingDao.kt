package com.example.waygofrontend.data.local.dao

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import com.example.waygofrontend.data.model.Booking
import kotlinx.coroutines.flow.Flow

@Dao
interface BookingDao {

    @Query("SELECT * FROM bookings ORDER BY createdAt DESC")
    fun getAll(): Flow<List<Booking>>

    @Query("SELECT * FROM bookings WHERE tripId = :tripId ORDER BY createdAt DESC")
    fun getByTrip(tripId: String): Flow<List<Booking>>

    @Query("SELECT * FROM bookings WHERE id = :id")
    fun getById(id: String): Flow<Booking?>

    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun insert(booking: Booking)

    @Insert(onConflict = androidx.room.OnConflictStrategy.REPLACE)
    suspend fun insertAll(bookings: List<Booking>)

    @Delete
    suspend fun delete(booking: Booking)

    @Query("DELETE FROM bookings WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM bookings WHERE tripId = :tripId")
    suspend fun deleteByTrip(tripId: String)

    @Query("DELETE FROM bookings")
    suspend fun deleteAll()

    @Transaction
    suspend fun replaceForTrip(tripId: String, bookings: List<Booking>) {
        deleteByTrip(tripId)
        if (bookings.isNotEmpty()) {
            insertAll(bookings)
        }
    }

    @Transaction
    suspend fun replaceAll(bookings: List<Booking>) {
        deleteAll()
        if (bookings.isNotEmpty()) {
            insertAll(bookings)
        }
    }
}
