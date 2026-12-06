package com.example.waygofrontend.data.model

data class ServiceItem(
    val id: String = "",
    val category: String = "",
    val destinationId: String = "",
    val title: String,
    val note: String,
    val price: String,
    val rating: String = "4.9",
    val imageUrl: String? = null,
    val syncedAt: Long = 0
)
