package com.example.waygofrontend.data.model

data class Review(
    val id: String = "",
    val destinationId: String = "",
    val userId: String = "",
    val authorName: String = "",
    val rating: String = "5.0",
    val comment: String = "",
    val timeAgo: String = "Vừa xong",
    val createdAt: Long = System.currentTimeMillis()
)
