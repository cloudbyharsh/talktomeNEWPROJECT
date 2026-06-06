package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

// ─── Room entity (places cache only) ────────────────────────────────────────

@Entity(tableName = "places")
data class PlaceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val osmId: Long,
    val name: String,
    val lat: Double,
    val lng: Double,
    val amenity: String,
    val createdAt: Long = System.currentTimeMillis()
)

// ─── Plain data classes for Firebase / Firestore ─────────────────────────────
// IDs are Strings because Firestore document IDs and Firebase Auth UIDs are Strings.

data class UserEntity(
    val id: String = "",          // Firebase Auth UID
    val username: String = "",
    val email: String = ""
)

data class PresenceEntity(
    val id: String = "",          // Firestore doc ID (== userId)
    val userId: String = "",      // Firebase Auth UID
    val placeId: String = "",     // PlaceEntity.id.toString()
    val username: String = "",
    val emoji: String = "",
    val bio: String = "",
    val isReady: Boolean = false,
    val isFindable: Boolean = false,
    val joinedAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class RequestEntity(
    val id: String = "",          // Firestore auto-ID
    val senderId: String = "",    // Firebase Auth UID
    val receiverId: String = "",  // Firebase Auth UID
    val placeId: String = "",     // PlaceEntity.id.toString()
    val status: String = "pending", // pending | accepted | declined | cancelled
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class MessageEntity(
    val id: String = "",          // Firestore auto-ID
    val requestId: String = "",
    val authorId: String = "",    // Firebase Auth UID
    val authorName: String = "",
    val body: String = "",
    val createdAt: Long = System.currentTimeMillis()
)
