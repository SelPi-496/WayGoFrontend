package com.example.waygofrontend.data.model

data class Activity(
    val id: String = "",
    val tripId: String = "",
    val destinationId: String = "",
    val day: Int = 1,
    val time: String,
    val title: String,
    val place: String,
    val cost: String,
    val syncedAt: Long = 0,
    val dotColor: Int = 0
)
