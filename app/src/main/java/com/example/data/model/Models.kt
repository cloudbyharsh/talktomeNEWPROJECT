package com.example.data.model

data class User(
    val id: Long,
    val username: String,
    val email: String,
    val passwordHash: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class Place(
    val id: Long,
    val osmId: Long,
    val name: String,
    val lat: Double,
    val lng: Double,
    val amenity: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class PlacePresence(
    val id: Long,
    val userId: Long,
    val placeId: Long,
    val emoji: String,
    val bio: String,
    val isReady: Boolean,
    val isFindable: Boolean,
    val joinedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class ConnectRequest(
    val id: Long,
    val senderId: Long,
    val receiverId: Long,
    val placeId: Long,
    val status: String, // pending | accepted | declined | cancelled
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class ConnectMessage(
    val id: Long,
    val requestId: Long,
    val authorId: Long,
    val body: String,
    val createdAt: Long = System.currentTimeMillis()
)
