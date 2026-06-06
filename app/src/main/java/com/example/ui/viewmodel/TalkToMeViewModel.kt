package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.MessageEntity
import com.example.data.local.PlaceEntity
import com.example.data.local.PresenceEntity
import com.example.data.local.RequestEntity
import com.example.data.local.UserEntity
import com.example.data.repository.TalkToMeRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class TalkToMeViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = TalkToMeRepository(application)

    // Session flows
    val currentUserFlow: Flow<UserEntity?> = repository.currentUserFlow
    val currentPlace: StateFlow<PlaceEntity?> = repository.currentPlace
    val pingCount: StateFlow<Int> = repository.pingCount

    // UI state streams
    private val _nearbyPlaces = MutableStateFlow<List<PlaceEntity>>(emptyList())
    val nearbyPlaces: StateFlow<List<PlaceEntity>> = _nearbyPlaces.asStateFlow()

    private val _searchResults = MutableStateFlow<List<PlaceEntity>>(emptyList())
    val searchResults: StateFlow<List<PlaceEntity>> = _searchResults.asStateFlow()

    private val _currentDeepLinkedPlace = MutableStateFlow<PlaceEntity?>(null)
    val currentDeepLinkedPlace: StateFlow<PlaceEntity?> = _currentDeepLinkedPlace.asStateFlow()

    private val _isLoadingPlaces = MutableStateFlow(false)
    val isLoadingPlaces: StateFlow<Boolean> = _isLoadingPlaces.asStateFlow()

    private val _isBellRinging = MutableStateFlow(false)
    val isBellRinging: StateFlow<Boolean> = _isBellRinging.asStateFlow()

    private val _toastNotification = MutableStateFlow<String?>(null)
    val toastNotification: StateFlow<String?> = _toastNotification.asStateFlow()

    private val _gpsLatitude = MutableStateFlow(37.7749)
    val gpsLatitude: StateFlow<Double> = _gpsLatitude.asStateFlow()

    private val _gpsLongitude = MutableStateFlow(-122.4194)
    val gpsLongitude: StateFlow<Double> = _gpsLongitude.asStateFlow()

    // Active place feeds
    private val _presences = MutableStateFlow<List<PresenceEntity>>(emptyList())
    val presences: StateFlow<List<PresenceEntity>> = _presences.asStateFlow()

    private val _requests = MutableStateFlow<List<RequestEntity>>(emptyList())
    val requests: StateFlow<List<RequestEntity>> = _requests.asStateFlow()

    private val _activeMessages = MutableStateFlow<List<MessageEntity>>(emptyList())
    val activeMessages: StateFlow<List<MessageEntity>> = _activeMessages.asStateFlow()

    private val _activeRequest = MutableStateFlow<RequestEntity?>(null)
    val activeRequest: StateFlow<RequestEntity?> = _activeRequest.asStateFlow()

    private val _activePartner = MutableStateFlow<PresenceEntity?>(null)
    val activePartner: StateFlow<PresenceEntity?> = _activePartner.asStateFlow()

    private var placeCollectionJob: Job? = null
    private var requestCollectionJob: Job? = null
    private var messageCollectionJob: Job? = null

    init {
        viewModelScope.launch {
            repository.bellRingTrigger.collect { triggerBellAnimation() }
        }

        viewModelScope.launch {
            repository.incomingNotificationFlow.collect { showToast(it) }
        }

        viewModelScope.launch {
            currentPlace.collect { place ->
                if (place != null) subscribeToPlaceFeeds(place.id)
                else unsubscribeFromPlaceFeeds()
            }
        }
    }

    private fun subscribeToPlaceFeeds(placeId: Long) {
        placeCollectionJob?.cancel()
        requestCollectionJob?.cancel()

        placeCollectionJob = viewModelScope.launch {
            repository.getPresencesFlow(placeId).collect { roster ->
                _presences.value = roster
                updateActivePartner()
            }
        }

        requestCollectionJob = viewModelScope.launch {
            val user = currentUserFlow.firstOrNull() ?: return@launch
            repository.getRequestsFlow(placeId, user.id).collect { reqList ->
                _requests.value = reqList

                val active = reqList.firstOrNull { it.status == "accepted" }
                    ?: reqList.firstOrNull { it.status == "pending" }
                _activeRequest.value = active
                updateActivePartner()

                if (active != null) subscribeToMessageFeeds(active.id)
                else {
                    messageCollectionJob?.cancel()
                    _activeMessages.value = emptyList()
                }
            }
        }
    }

    private fun unsubscribeFromPlaceFeeds() {
        placeCollectionJob?.cancel()
        requestCollectionJob?.cancel()
        messageCollectionJob?.cancel()
        _presences.value = emptyList()
        _requests.value = emptyList()
        _activeRequest.value = null
        _activeMessages.value = emptyList()
        _activePartner.value = null
    }

    private fun subscribeToMessageFeeds(requestId: String) {
        messageCollectionJob?.cancel()
        messageCollectionJob = viewModelScope.launch {
            repository.getMessagesFlow(requestId).collect { messages ->
                _activeMessages.value = messages
            }
        }
    }

    private fun updateActivePartner() {
        val req = _activeRequest.value ?: run { _activePartner.value = null; return }
        viewModelScope.launch {
            val user = currentUserFlow.firstOrNull() ?: return@launch
            val partnerId = if (req.senderId == user.id) req.receiverId else req.senderId
            _activePartner.value = _presences.value.find { it.userId == partnerId }
        }
    }

    // ── Auth ──────────────────────────────────────────────────────────────────

    fun register(username: String, email: String, password: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            onResult(repository.signUp(username, email, password))
        }
    }

    fun login(username: String, password: String, onResult: (Boolean) -> Unit) {
        viewModelScope.launch {
            onResult(repository.signIn(username, password))
        }
    }

    fun logout() {
        viewModelScope.launch {
            repository.signOut()
            unsubscribeFromPlaceFeeds()
        }
    }

    // ── GPS ───────────────────────────────────────────────────────────────────

    fun setCoordinates(latitude: Double, longitude: Double) {
        _gpsLatitude.value = latitude
        _gpsLongitude.value = longitude
    }

    fun refreshNearbyPlaces() {
        viewModelScope.launch {
            _isLoadingPlaces.value = true
            _nearbyPlaces.value = repository.fetchNearbyPlaces(_gpsLatitude.value, _gpsLongitude.value)
            _isLoadingPlaces.value = false
        }
    }

    fun searchVenues(query: String) {
        if (query.isBlank()) { _searchResults.value = emptyList(); return }
        viewModelScope.launch {
            _searchResults.value = repository.searchPlaces(query)
        }
    }

    fun createAndSelectCustomPlace(name: String, amenity: String, onCompleted: (PlaceEntity) -> Unit) {
        viewModelScope.launch {
            val created = repository.createCustomPlace(name, amenity, _gpsLatitude.value, _gpsLongitude.value)
            refreshNearbyPlaces()
            onCompleted(created)
        }
    }

    fun selectPlaceById(placeId: Long, onResult: (PlaceEntity?) -> Unit) {
        viewModelScope.launch {
            var place = repository.getPlaceById(placeId) ?: repository.getPlaceByOsmId(placeId)
            if (place == null) {
                place = PlaceEntity(
                    osmId = placeId, name = "Venue #$placeId",
                    lat = _gpsLatitude.value, lng = _gpsLongitude.value, amenity = "cafe"
                )
            }
            _currentDeepLinkedPlace.value = place
            onResult(place)
        }
    }

    fun clearDeepLinkedPlace() { _currentDeepLinkedPlace.value = null }

    fun joinVenue(place: PlaceEntity, emoji: String, bio: String, isReady: Boolean, isFindable: Boolean, onDone: () -> Unit) {
        viewModelScope.launch {
            repository.joinPlace(place, emoji, bio, isReady, isFindable)
            onDone()
        }
    }

    fun switchPlace(onDone: () -> Unit) {
        viewModelScope.launch {
            repository.leavePlace()  // removes Firestore presence, keeps Firebase Auth session
            unsubscribeFromPlaceFeeds()
            onDone()
        }
    }

    fun toggleReadyStatus(isReady: Boolean) {
        viewModelScope.launch { repository.toggleReadyStatus(isReady) }
    }

    fun toggleFindableStatus(isFindable: Boolean) {
        viewModelScope.launch { repository.toggleFindableStatus(isFindable) }
    }

    // ── Connect flow ──────────────────────────────────────────────────────────

    fun sendRequest(receiverId: String, introMessage: String) {
        if (introMessage.length > 240) return
        viewModelScope.launch { repository.sendConnectionRequest(receiverId, introMessage) }
    }

    fun sendMessage(msgBody: String) {
        val req = _activeRequest.value ?: return
        if (msgBody.length > 240) return
        viewModelScope.launch { repository.sendPreConversationMessage(req.id, msgBody) }
    }

    fun acceptActiveRequest() {
        val req = _activeRequest.value ?: return
        viewModelScope.launch {
            repository.acceptConnection(req.id)
            showToast("Connection accepted! Start talking!")
        }
    }

    fun declineActiveRequest() {
        val req = _activeRequest.value ?: return
        viewModelScope.launch {
            repository.declineConnection(req.id)
            showToast("Connection declined.")
        }
    }

    fun triggerPing() {
        viewModelScope.launch { repository.submitPing() }
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private fun triggerBellAnimation() {
        viewModelScope.launch {
            _isBellRinging.value = true
            delay(500)
            _isBellRinging.value = false
        }
    }

    private fun showToast(msg: String) {
        _toastNotification.value = msg
        viewModelScope.launch {
            delay(4000)
            if (_toastNotification.value == msg) _toastNotification.value = null
        }
    }

    fun clearToast() { _toastNotification.value = null }
}
