package com.example.mdeps_application.iam.domain

data class User(
    val id: String,
    val email: String,
    val name: String,
    val role: String,
    val avatarUrl: String?,
    val department: String = "",
    val bio: String = "",
    val certifications: List<String> = emptyList(),
    val location: String = "",
    val dateOfBirth: String? = null,
    val profileId: Int? = null,
)
