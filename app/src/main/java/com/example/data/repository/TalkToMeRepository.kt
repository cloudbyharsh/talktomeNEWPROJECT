package com.example.data.repository

import android.content.Context
import android.util.Log
import com.example.data.local.*
import com.example.network.OverpassApiService
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.Query
import kotlinx.coroutines.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class TalkToMeRepository(
    private val context: Context,
    private val overpassApiService: OverpassApiService = OverpassApiService.create()
) {
    private val auth = FirebaseAuth.getInstance()
    private val firestore = FirebaseFirestore.getInstance()

    // Room — places cache only
    private val appDatabase = AppDatabase.getDatabase(context)
    private val placeDao = appDatabase.placeDao()

    private val repositoryScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // ── Current user ──────────────────────────────────────────────────────────

    val currentUserFlow: Flow<UserEntity?> = callbackFlow {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            val firebaseUser = firebaseAuth.currentUser
            if (firebaseUser == null) {
                trySend(null)
            } else {
                // Fetch username stored in Firestore at users/{uid}
                repositoryScope.launch {
                    try {
                        val doc = firestore.collection("users")
                            .document(firebaseUser.uid).get().await()
                        val username = doc.getString("username")
                            ?: firebaseUser.displayName
                            ?: "User"
                        trySend(
                            UserEntity(
                                id = firebaseUser.uid,
                                username = username,
                                email = firebaseUser.email ?: ""
                            )
                        )
                    } catch (e: Exception) {
                        // Network unavailable — fall back to displayName
                        trySend(
                            UserEntity(
                                id = firebaseUser.uid,
                                username = firebaseUser.displayName ?: "User",
                                email = firebaseUser.email ?: ""
                            )
                        )
                    }
                }
            }
        }
        auth.addAuthStateListener(listener)
        awaitClose { auth.removeAuthStateListener(listener) }
    }.flowOn(Dispatchers.IO)

    // ── Place state ───────────────────────────────────────────────────────────

    private val _currentPlace = MutableStateFlow<PlaceEntity?>(null)
    val currentPlace: StateFlow<PlaceEntity?> = _currentPlace.asStateFlow()

    private val _pingCount = MutableStateFlow(0)
    val pingCount: StateFlow<Int> = _pingCount.asStateFlow()

    private val _bellRingTrigger = MutableSharedFlow<Unit>(replay = 0)
    val bellRingTrigger: SharedFlow<Unit> = _bellRingTrigger.asSharedFlow()

    private val _incomingNotificationFlow = MutableSharedFlow<String>(replay = 0)
    val incomingNotificationFlow: SharedFlow<String> = _incomingNotificationFlow.asSharedFlow()

    private var pingListener: ListenerRegistration? = null

    // ── Auth ──────────────────────────────────────────────────────────────────

    /**
     * Register with email + password.
     * Stores {username, email} in Firestore users/{uid} for username-based lookup on login.
     * Also stores a reverse mapping in usernames/{username} → {uid, email} so we can
     * look up the email when the user logs in with username + password.
     */
    suspend fun signUp(username: String, email: String, passwordHash: String): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                // Check username not already taken
                val existing = firestore.collection("usernames").document(username).get().await()
                if (existing.exists()) return@withContext false

                val result = auth.createUserWithEmailAndPassword(email, passwordHash).await()
                val uid = result.user?.uid ?: return@withContext false

                // Store user profile
                firestore.collection("users").document(uid).set(
                    mapOf(
                        "username" to username,
                        "email" to email,
                        "createdAt" to System.currentTimeMillis()
                    )
                ).await()

                // Reverse index: username → email (needed for username-based login)
                firestore.collection("usernames").document(username).set(
                    mapOf("uid" to uid, "email" to email)
                ).await()

                // Set Firebase displayName so it's available offline
                val profileUpdate = UserProfileChangeRequest.Builder()
                    .setDisplayName(username)
                    .build()
                result.user?.updateProfile(profileUpdate)?.await()

                true
            } catch (e: Exception) {
                Log.e("TalkToMeRepo", "SignUp error", e)
                false
            }
        }
    }

    /**
     * Login with username + password.
     * Looks up the email for the username, then signs in with Firebase Auth.
     */
    suspend fun signIn(username: String, passwordHash: String): Boolean {
        return withContext(Dispatchers.IO) {
            try {
                val usernameDoc = firestore.collection("usernames")
                    .document(username).get().await()
                val email = usernameDoc.getString("email") ?: return@withContext false
                auth.signInWithEmailAndPassword(email, passwordHash).await()
                true
            } catch (e: Exception) {
                Log.e("TalkToMeRepo", "SignIn error", e)
                false
            }
        }
    }

    suspend fun signOut() {
        withContext(Dispatchers.IO) {
            val uid = auth.currentUser?.uid
            val placeId = _currentPlace.value?.id?.toString()
            if (uid != null && placeId != null) {
                try {
                    firestore.collection("presences").document(placeId)
                        .collection("users").document(uid).delete().await()
                } catch (e: Exception) {
                    Log.e("TalkToMeRepo", "Error removing presence on sign out", e)
                }
            }
            pingListener?.remove()
            auth.signOut()
            _currentPlace.value = null
        }
    }

    /** Leave the current venue without signing out of Firebase Auth. */
    suspend fun leavePlace() {
        withContext(Dispatchers.IO) {
            val uid = auth.currentUser?.uid
            val placeId = _currentPlace.value?.id?.toString()
            if (uid != null && placeId != null) {
                try {
                    firestore.collection("presences").document(placeId)
                        .collection("users").document(uid).delete().await()
                } catch (e: Exception) {
                    Log.e("TalkToMeRepo", "Error removing presence on leave", e)
                }
            }
            pingListener?.remove()
            _currentPlace.value = null
        }
    }

    // ── Places (Overpass + Room cache) ────────────────────────────────────────

    suspend fun fetchNearbyPlaces(lat: Double, lng: Double): List<PlaceEntity> {
        return withContext(Dispatchers.IO) {
            try {
                val query = """[out:json];node(around:120,$lat,$lng)[amenity];out 8;"""
                val response = overpassApiService.queryOverpass(query)
                val items = response.elements.mapNotNull { elem ->
                    val name = elem.tags?.get("name") ?: return@mapNotNull null
                    val amenity = elem.tags["amenity"] ?: "venue"
                    PlaceEntity(osmId = elem.id, name = name, lat = elem.lat, lng = elem.lon, amenity = amenity)
                }
                if (items.isNotEmpty()) savePlaces(items) else savePlaces(getMockFallbackPlaces(lat, lng))
            } catch (e: Exception) {
                Log.e("TalkToMeRepo", "Overpass error, using fallback", e)
                savePlaces(getMockFallbackPlaces(lat, lng))
            }
        }
    }

    suspend fun getPlacesNearby(lat: Double, lng: Double, radiusKm: Double): List<PlaceEntity> {
        return withContext(Dispatchers.IO) {
            try {
                val meters = (radiusKm * 1000).toInt()
                val query = """[out:json];node(around:$meters,$lat,$lng)[amenity];out 15;"""
                val response = overpassApiService.queryOverpass(query)
                val items = response.elements.mapNotNull { elem ->
                    val name = elem.tags?.get("name") ?: return@mapNotNull null
                    val amenity = elem.tags["amenity"] ?: "venue"
                    PlaceEntity(osmId = elem.id, name = name, lat = elem.lat, lng = elem.lon, amenity = amenity)
                }
                if (items.isNotEmpty()) savePlaces(items) else savePlaces(getMockFallbackPlaces(lat, lng))
            } catch (e: Exception) {
                savePlaces(getMockFallbackPlaces(lat, lng))
            }
        }
    }

    private suspend fun savePlaces(places: List<PlaceEntity>): List<PlaceEntity> {
        return places.map { place ->
            val existing = placeDao.getPlaceByOsmId(place.osmId)
            if (existing != null) existing
            else place.copy(id = placeDao.insertPlace(place))
        }
    }

    suspend fun searchPlaces(query: String): List<PlaceEntity> =
        withContext(Dispatchers.IO) { placeDao.searchPlaces("%$query%") }

    suspend fun getPlaceById(id: Long): PlaceEntity? =
        withContext(Dispatchers.IO) { placeDao.getPlaceById(id) }

    suspend fun getPlaceByOsmId(osmId: Long): PlaceEntity? =
        withContext(Dispatchers.IO) { placeDao.getPlaceByOsmId(osmId) }

    suspend fun createCustomPlace(name: String, amenity: String, lat: Double, lng: Double): PlaceEntity {
        return withContext(Dispatchers.IO) {
            val newPlace = PlaceEntity(
                osmId = Random.nextLong(10_000_000, 99_999_999),
                name = name, lat = lat, lng = lng, amenity = amenity
            )
            newPlace.copy(id = placeDao.insertPlace(newPlace))
        }
    }

    fun getMockFallbackPlaces(lat: Double, lng: Double) = listOf(
        PlaceEntity(osmId = 1001, name = "The Blue Bottle Cafe", lat = lat + 0.0003, lng = lng + 0.0001, amenity = "cafe"),
        PlaceEntity(osmId = 1002, name = "Central Public Library (Study Hall)", lat = lat + 0.0007, lng = lng - 0.0005, amenity = "library"),
        PlaceEntity(osmId = 1003, name = "Indie Craft Co-Working Lounge", lat = lat - 0.0004, lng = lng + 0.0006, amenity = "coworking"),
        PlaceEntity(osmId = 1004, name = "Millennium Skate & Green Park", lat = lat - 0.0008, lng = lng - 0.0002, amenity = "park"),
        PlaceEntity(osmId = 1005, name = "The Golden Pint Pub", lat = lat + 0.0005, lng = lng - 0.0004, amenity = "pub"),
        PlaceEntity(osmId = 1006, name = "Overcast Corner Roasters", lat = lat - 0.0002, lng = lng + 0.0003, amenity = "cafe"),
        PlaceEntity(osmId = 1007, name = "Campus Student Union Hub", lat = lat + 0.0009, lng = lng + 0.0008, amenity = "college"),
        PlaceEntity(osmId = 1008, name = "Szechuan Express Bites", lat = lat - 0.0010, lng = lng + 0.0001, amenity = "restaurant")
    )

    // ── Presence ──────────────────────────────────────────────────────────────

    suspend fun joinPlace(
        place: PlaceEntity,
        emoji: String,
        bio: String,
        isReady: Boolean,
        isFindable: Boolean
    ) {
        withContext(Dispatchers.IO) {
            val uid = auth.currentUser?.uid ?: return@withContext
            val username = auth.currentUser?.displayName ?: "User"

            // Ensure place is persisted locally
            var savedPlace = place
            if (place.id == 0L || placeDao.getPlaceById(place.id) == null) {
                val existing = placeDao.getPlaceByOsmId(place.osmId)
                savedPlace = if (existing != null) existing
                else place.copy(id = placeDao.insertPlace(place))
            }
            _currentPlace.value = savedPlace

            val placeIdStr = savedPlace.id.toString()

            // Write presence to Firestore
            firestore.collection("presences").document(placeIdStr)
                .collection("users").document(uid)
                .set(
                    mapOf(
                        "userId" to uid,
                        "placeId" to placeIdStr,
                        "username" to username,
                        "emoji" to emoji,
                        "bio" to bio,
                        "isReady" to isReady,
                        "isFindable" to isFindable,
                        "joinedAt" to System.currentTimeMillis(),
                        "updatedAt" to System.currentTimeMillis()
                    )
                ).await()

            // Subscribe to ping count for this venue
            pingListener?.remove()
            pingListener = firestore.collection("venues").document(placeIdStr)
                .addSnapshotListener { snapshot, _ ->
                    val count = (snapshot?.getLong("pingCount") ?: 0L).toInt()
                    _pingCount.value = count
                    if (count > 0) {
                        repositoryScope.launch { _bellRingTrigger.emit(Unit) }
                    }
                }
        }
    }

    // ── Real-time flows ───────────────────────────────────────────────────────

    fun getPresencesFlow(placeId: Long): Flow<List<PresenceEntity>> = callbackFlow {
        val listener = firestore.collection("presences").document(placeId.toString())
            .collection("users")
            .addSnapshotListener { snapshot, error ->
                if (error != null) { Log.e("TalkToMeRepo", "Presence listen error", error); return@addSnapshotListener }
                val list = snapshot?.documents?.mapNotNull { doc ->
                    PresenceEntity(
                        id = doc.id,
                        userId = doc.getString("userId") ?: return@mapNotNull null,
                        placeId = doc.getString("placeId") ?: "",
                        username = doc.getString("username") ?: "",
                        emoji = doc.getString("emoji") ?: "",
                        bio = doc.getString("bio") ?: "",
                        isReady = doc.getBoolean("isReady") ?: false,
                        isFindable = doc.getBoolean("isFindable") ?: false,
                        joinedAt = doc.getLong("joinedAt") ?: 0L,
                        updatedAt = doc.getLong("updatedAt") ?: 0L
                    )
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    /**
     * Merges two Firestore queries (sent + received) into one Flow so the ViewModel
     * sees all requests involving the current user at this place.
     */
    fun getRequestsFlow(placeId: Long, userId: String): Flow<List<RequestEntity>> = callbackFlow {
        val placeIdStr = placeId.toString()
        val merged = mutableMapOf<String, RequestEntity>()

        fun emit() = trySend(merged.values.sortedByDescending { it.updatedAt })

        fun DocumentSnapshot.toRequestEntity(): RequestEntity? {
            return RequestEntity(
                id = id,
                senderId = getString("senderId") ?: return null,
                receiverId = getString("receiverId") ?: return null,
                placeId = getString("placeId") ?: "",
                status = getString("status") ?: "pending",
                createdAt = getLong("createdAt") ?: 0L,
                updatedAt = getLong("updatedAt") ?: 0L
            )
        }

        val senderListener = firestore.collection("requests")
            .whereEqualTo("placeId", placeIdStr)
            .whereEqualTo("senderId", userId)
            .addSnapshotListener { snapshot, _ ->
                snapshot?.documents?.forEach { doc ->
                    doc.toRequestEntity()?.let { merged[doc.id] = it }
                }
                emit()
            }

        val receiverListener = firestore.collection("requests")
            .whereEqualTo("placeId", placeIdStr)
            .whereEqualTo("receiverId", userId)
            .addSnapshotListener { snapshot, _ ->
                snapshot?.documents?.forEach { doc ->
                    doc.toRequestEntity()?.let { merged[doc.id] = it }
                }
                emit()
            }

        awaitClose { senderListener.remove(); receiverListener.remove() }
    }

    fun getMessagesFlow(requestId: String): Flow<List<MessageEntity>> = callbackFlow {
        val listener = firestore.collection("requests").document(requestId)
            .collection("messages")
            .orderBy("createdAt", Query.Direction.ASCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) { Log.e("TalkToMeRepo", "Messages listen error", error); return@addSnapshotListener }
                val list = snapshot?.documents?.mapNotNull { doc ->
                    MessageEntity(
                        id = doc.id,
                        requestId = requestId,
                        authorId = doc.getString("authorId") ?: return@mapNotNull null,
                        authorName = doc.getString("authorName") ?: "",
                        body = doc.getString("body") ?: "",
                        createdAt = doc.getLong("createdAt") ?: 0L
                    )
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    // ── Presence toggles ──────────────────────────────────────────────────────

    suspend fun toggleReadyStatus(isReady: Boolean) {
        withContext(Dispatchers.IO) {
            val uid = auth.currentUser?.uid ?: return@withContext
            val placeId = _currentPlace.value?.id?.toString() ?: return@withContext
            firestore.collection("presences").document(placeId)
                .collection("users").document(uid)
                .update("isReady", isReady, "updatedAt", System.currentTimeMillis())
                .await()
        }
    }

    suspend fun toggleFindableStatus(isFindable: Boolean) {
        withContext(Dispatchers.IO) {
            val uid = auth.currentUser?.uid ?: return@withContext
            val placeId = _currentPlace.value?.id?.toString() ?: return@withContext
            firestore.collection("presences").document(placeId)
                .collection("users").document(uid)
                .update("isFindable", isFindable, "updatedAt", System.currentTimeMillis())
                .await()
        }
    }

    // ── Connect requests ──────────────────────────────────────────────────────

    suspend fun sendConnectionRequest(receiverId: String, introMessage: String?): String {
        return withContext(Dispatchers.IO) {
            val uid = auth.currentUser?.uid ?: return@withContext ""
            val username = auth.currentUser?.displayName ?: "User"
            val placeId = _currentPlace.value?.id?.toString() ?: return@withContext ""

            // Cancel any existing pending request from this user at this place
            val existing = firestore.collection("requests")
                .whereEqualTo("placeId", placeId)
                .whereEqualTo("senderId", uid)
                .whereEqualTo("status", "pending")
                .get().await()
            existing.documents.forEach { doc ->
                doc.reference.update("status", "cancelled", "updatedAt", System.currentTimeMillis())
            }

            val now = System.currentTimeMillis()
            val reqData = hashMapOf(
                "senderId" to uid,
                "receiverId" to receiverId,
                "placeId" to placeId,
                "status" to "pending",
                "createdAt" to now,
                "updatedAt" to now
            )
            val reqRef = firestore.collection("requests").add(reqData).await()
            val reqId = reqRef.id

            if (!introMessage.isNullOrBlank()) {
                sendMessage(reqId, uid, username, introMessage.take(240))
            }

            reqId
        }
    }

    suspend fun sendPreConversationMessage(requestId: String, messageBody: String): Boolean {
        return withContext(Dispatchers.IO) {
            val uid = auth.currentUser?.uid ?: return@withContext false
            val username = auth.currentUser?.displayName ?: "User"

            val reqDoc = firestore.collection("requests").document(requestId).get().await()
            if (reqDoc.getString("status") != "pending") return@withContext false

            // Max 3 messages per user per request (Section 3.5)
            val existing = firestore.collection("requests").document(requestId)
                .collection("messages")
                .whereEqualTo("authorId", uid)
                .get().await()
            if (existing.size() >= 3) return@withContext false

            sendMessage(requestId, uid, username, messageBody.take(240))
            true
        }
    }

    private suspend fun sendMessage(requestId: String, authorId: String, authorName: String, body: String) {
        val now = System.currentTimeMillis()
        firestore.collection("requests").document(requestId)
            .collection("messages")
            .add(
                mapOf(
                    "requestId" to requestId,
                    "authorId" to authorId,
                    "authorName" to authorName,
                    "body" to body,
                    "createdAt" to now
                )
            ).await()
    }

    suspend fun acceptConnection(requestId: String) {
        withContext(Dispatchers.IO) {
            firestore.collection("requests").document(requestId)
                .update("status", "accepted", "updatedAt", System.currentTimeMillis()).await()
        }
    }

    suspend fun declineConnection(requestId: String) {
        withContext(Dispatchers.IO) {
            firestore.collection("requests").document(requestId)
                .update("status", "declined", "updatedAt", System.currentTimeMillis()).await()
        }
    }

    // ── Ping ──────────────────────────────────────────────────────────────────

    suspend fun submitPing() {
        withContext(Dispatchers.IO) {
            val placeId = _currentPlace.value?.id?.toString() ?: return@withContext
            // Atomically increment ping counter in Firestore
            firestore.collection("venues").document(placeId)
                .set(
                    mapOf("pingCount" to FieldValue.increment(1)),
                    com.google.firebase.firestore.SetOptions.merge()
                ).await()
            _bellRingTrigger.emit(Unit)
        }
    }
}
