package com.example

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.*
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.core.app.ActivityCompat
import com.example.data.local.PlaceEntity
import com.example.data.local.UserEntity
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.PlaceScreen
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.viewmodel.TalkToMeViewModel
import com.google.android.gms.location.LocationServices

class MainActivity : ComponentActivity() {

    private val viewModel: TalkToMeViewModel by viewModels()

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        if (permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        ) {
            fetchRealCoordinates()
        } else {
            Toast.makeText(this, "Using mock coordinate presets for testing.", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Handle incoming deep link on launch
        handleDeepLinkIntent(intent)

        // Ask for permissions on startup
        locationPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        )

        setContent {
            MyApplicationTheme {
                val currentUser by viewModel.currentUserFlow.collectAsState(initial = null)
                val currentPlace by viewModel.currentPlace.collectAsState()

                Scaffold(modifier = Modifier.fillMaxSize()) { innerPadding ->
                    Box(modifier = Modifier.fillMaxSize()) {
                        // CROSSROUTE REACTIVE ANIMATED NAVIGATION SWITCH (Section 3)
                        AnimatedContent(
                            targetState = NavigationState.getState(currentUser, currentPlace),
                            transitionSpec = {
                                fadeIn() togetherWith fadeOut()
                            },
                            label = "screen_routing"
                        ) { state ->
                            when (state) {
                                NavigationState.AUTH -> {
                                    AuthScreen(
                                        onLoginSuccess = { /* automatic state sync */ },
                                        onRegisterSuccess = { /* automatic state sync */ },
                                        onLoginClicked = { username, password, result ->
                                            viewModel.login(username, password, result)
                                        },
                                        onRegisterClicked = { username, email, password, result ->
                                            viewModel.register(username, email, password, result)
                                        }
                                    )
                                }

                                NavigationState.ONBOARDING -> {
                                    val gpsLat by viewModel.gpsLatitude.collectAsState()
                                    val gpsLng by viewModel.gpsLongitude.collectAsState()
                                    val nearbyPlaces by viewModel.nearbyPlaces.collectAsState()
                                    val isLoadingPlaces by viewModel.isLoadingPlaces.collectAsState()
                                    val searchResults by viewModel.searchResults.collectAsState()
                                    val currentDeepLinkedPlace by viewModel.currentDeepLinkedPlace.collectAsState()

                                    OnboardingScreen(
                                        currentUsername = currentUser?.username ?: "User",
                                        gpsLat = gpsLat,
                                        gpsLng = gpsLng,
                                        nearbyPlaces = nearbyPlaces,
                                        isLoadingPlaces = isLoadingPlaces,
                                        searchResults = searchResults,
                                        currentDeepLinkedPlace = currentDeepLinkedPlace,
                                        onCoordinateChanged = { lat, lng ->
                                            viewModel.setCoordinates(lat, lng)
                                        },
                                        onQueryPlacesClicked = {
                                            viewModel.refreshNearbyPlaces()
                                        },
                                        onSearchQueryChanged = { query ->
                                            viewModel.searchVenues(query)
                                        },
                                        onCreateCustomPlace = { name, amenity ->
                                            viewModel.createAndSelectCustomPlace(name, amenity) { _ -> }
                                        },
                                        onResolveDeepLink = { id ->
                                            viewModel.selectPlaceById(id) { _ -> }
                                        },
                                        onJoinClicked = { venue, emoji, bio, isReady, isFindable ->
                                            viewModel.joinVenue(venue, emoji, bio, isReady, isFindable) {
                                                // join completed
                                            }
                                        },
                                        onLogoutClicked = {
                                            viewModel.logout()
                                        },
                                        onClearDeepLinkedPlace = {
                                            viewModel.clearDeepLinkedPlace()
                                        }
                                    )
                                }

                                NavigationState.LOBBY -> {
                                    val place = currentPlace!!
                                    val presences by viewModel.presences.collectAsState()
                                    val requests by viewModel.requests.collectAsState()
                                    val activeRequest by viewModel.activeRequest.collectAsState()
                                    val activeMessages by viewModel.activeMessages.collectAsState()
                                    val activePartner by viewModel.activePartner.collectAsState()
                                    val pingCount by viewModel.pingCount.collectAsState()
                                    val isBellRinging by viewModel.isBellRinging.collectAsState()
                                    val toastNotification by viewModel.toastNotification.collectAsState()

                                    PlaceScreen(
                                        currentUsername = currentUser?.username ?: "",
                                        currentPlace = place,
                                        presences = presences,
                                        requests = requests,
                                        activeRequest = activeRequest,
                                        activeMessages = activeMessages,
                                        activePartner = activePartner,
                                        pingCount = pingCount,
                                        isBellRinging = isBellRinging,
                                        toastNotification = toastNotification,
                                        onToggleReady = { ready ->
                                            viewModel.toggleReadyStatus(ready)
                                        },
                                        onToggleFindable = { findable ->
                                            viewModel.toggleFindableStatus(findable)
                                        },
                                        onSendConnectRequest = { targetId, introMsg ->
                                            viewModel.sendRequest(targetId, introMsg)
                                        },
                                        onSendChatMessage = { body ->
                                            viewModel.sendMessage(body)
                                        },
                                        onAcceptRequest = {
                                            viewModel.acceptActiveRequest()
                                        },
                                        onDeclineRequest = {
                                            viewModel.declineActiveRequest()
                                        },
                                        onPingClicked = {
                                            viewModel.triggerPing()
                                        },
                                        onSwitchPlaceClicked = {
                                            viewModel.switchPlace {
                                                // switched
                                            }
                                        },
                                        onClearToast = {
                                            viewModel.clearToast()
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        handleDeepLinkIntent(intent)
    }

    private fun handleDeepLinkIntent(intent: android.content.Intent?) {
        val data = intent?.data ?: return
        try {
            var placeIdStr: String? = null
            if (data.scheme == "talktome" && data.host == "join") {
                placeIdStr = data.lastPathSegment
            } else if ((data.scheme == "http" || data.scheme == "https") && data.host?.contains("talktome.app") == true) {
                val pathSegments = data.pathSegments
                if (pathSegments.size >= 2 && pathSegments[0] == "join") {
                    placeIdStr = pathSegments[1]
                } else {
                    placeIdStr = data.getQueryParameter("placeId")
                }
            }
            
            if (!placeIdStr.isNullOrBlank()) {
                val placeId = placeIdStr.toLongOrNull()
                if (placeId != null) {
                    viewModel.selectPlaceById(placeId) { place ->
                        if (place != null) {
                            Toast.makeText(this, "Deep link loaded: ${place.name}", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun fetchRealCoordinates() {
        val fusedLocationClient = LocationServices.getFusedLocationProviderClient(this)
        try {
            if (ActivityCompat.checkSelfPermission(
                    this,
                    Manifest.permission.ACCESS_FINE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED ||
                ActivityCompat.checkSelfPermission(
                    this,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
            ) {
                fusedLocationClient.lastLocation.addOnSuccessListener { location ->
                    if (location != null) {
                        viewModel.setCoordinates(location.latitude, location.longitude)
                        viewModel.refreshNearbyPlaces()
                    }
                }
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}

enum class NavigationState {
    AUTH, ONBOARDING, LOBBY;

    companion object {
        fun getState(user: UserEntity?, place: PlaceEntity?): NavigationState {
            return when {
                user == null -> AUTH
                place == null -> ONBOARDING
                else -> LOBBY
            }
        }
    }
}
