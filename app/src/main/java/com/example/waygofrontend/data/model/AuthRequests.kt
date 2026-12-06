package com.example.waygofrontend.data.model

data class LoginRequest(
    val email: String,
    val password: String = ""
)

data class RegisterRequest(
    val email: String,
    val password: String = "",
    val displayName: String? = null
)
