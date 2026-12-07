package com.example.waygofrontend.data.model

data class AdminLoginRequest(
    val email: String,
    val password: String
)

data class AdminLoginResult(
    val token: String,
    val userId: String? = null,
    val displayName: String? = null
)

data class TopDestination(
    val id: String = "",
    val name: String = "",
    val saves: Int = 0
)

data class AdminStats(
    val destinations: Int = 0,
    val hotels: Int = 0,
    val services: Int = 0,
    val users: Int = 0,
    val bookings: Int = 0,
    val revenue: Long = 0,
    val bookingsByStatus: Map<String, Int> = emptyMap(),
    val topDestinations: List<TopDestination> = emptyList()
)
