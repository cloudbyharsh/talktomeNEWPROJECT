package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.PlaceEntity
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    currentUsername: String,
    gpsLat: Double,
    gpsLng: Double,
    nearbyPlaces: List<PlaceEntity>,
    isLoadingPlaces: Boolean,
    searchResults: List<PlaceEntity> = emptyList(),
    currentDeepLinkedPlace: PlaceEntity? = null,
    onCoordinateChanged: (Double, Double) -> Unit,
    onQueryPlacesClicked: () -> Unit,
    onSearchQueryChanged: (String) -> Unit = {},
    onCreateCustomPlace: (String, String) -> Unit = { _, _ -> },
    onResolveDeepLink: (Long) -> Unit = {},
    onJoinClicked: (PlaceEntity, String, String, Boolean, Boolean) -> Unit,
    onLogoutClicked: () -> Unit,
    onClearDeepLinkedPlace: () -> Unit = {}
) {
    var selectedPlace by remember { mutableStateOf<PlaceEntity?>(null) }
    var moodEmoji by remember { mutableStateOf("☕") }
    var introBio by remember { mutableStateOf("") }
    var isReadyToTalk by remember { mutableStateOf(true) }
    var isFindable by remember { mutableStateOf(true) }

    var searchQuery by remember { mutableStateOf("") }
    var resolveUrlInput by remember { mutableStateOf("") }
    var showCreateDialog by remember { mutableStateOf(false) }
    var customNameInput by remember { mutableStateOf("") }
    var customAmenityInput by remember { mutableStateOf("cafe") }

    LaunchedEffect(currentDeepLinkedPlace) {
        if (currentDeepLinkedPlace != null) {
            selectedPlace = currentDeepLinkedPlace
        }
    }

    val emojis = listOf("☕", "📚", "💻", "🍵", "🧠", "✈️", "🍕", "🎨", "🎵", "💬", "🍻")

    // Location Presets
    val presets = listOf(
        LocationPreset("DNTN San Francisco", 37.7749, -122.4194),
        LocationPreset("Univ of Washington (Seattle)", 47.6553, -122.3035),
        LocationPreset("Downtown Vancouver", 49.2827, -123.1207),
        LocationPreset("Central London (Soho)", 51.5136, -0.1365),
        LocationPreset("Shibuya Cross Tokyo", 35.6580, 139.7016)
    )

    // Initial load nearby venues
    LaunchedEffect(gpsLat, gpsLng) {
        onQueryPlacesClicked()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RtBackground)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
        ) {
            // Profile Top Header Row
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Hello, $currentUsername",
                        style = MaterialTheme.typography.displayMedium,
                        color = RtInk
                    )
                    Text(
                        text = "Step 1: Check in to a venue nearby",
                        style = MaterialTheme.typography.bodyMedium,
                        color = RtInkSoft,
                        fontWeight = FontWeight.Bold
                    )
                }

                TextButton(
                    onClick = onLogoutClicked,
                    colors = ButtonDefaults.textButtonColors(contentColor = Color(0xFFDC2626)),
                    modifier = Modifier.testTag("logout_button")
                ) {
                    Text("Sign Out", fontWeight = FontWeight.Bold)
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Section: Coordinates & GPS Mock Picker
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier.fillMaxWidth().padding(bottom = 16.dp).testTag("gps_controller_card")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = "GPS",
                            tint = RtAccent,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "LOCATION ENGINE",
                            style = MaterialTheme.typography.labelLarge,
                            color = RtInk,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = "Your simulated GPS coordinate is active. Swap venues by picking a city preset below:",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.Gray,
                        modifier = Modifier.padding(bottom = 12.dp)
                    )

                    // Presets pills
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    ) {
                        items(presets) { preset ->
                            val isSelected = Math.abs(preset.lat - gpsLat) < 0.001
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(if (isSelected) RtAccent else RtAccentSoft)
                                    .clickable {
                                        onCoordinateChanged(preset.lat, preset.lng)
                                        selectedPlace = null // reset
                                    }
                                    .padding(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text(
                                    text = preset.name,
                                    color = if (isSelected) Color.White else RtInkSoft,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Precise numbers
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Coords: ${String.format("%.4f", gpsLat)}°, ${String.format("%.4f", gpsLng)}°",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            color = RtInkSoft
                        )

                        Button(
                            onClick = onQueryPlacesClicked,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = RtAccent,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("refresh_places_button")
                        ) {
                            Text("Fetch Venues", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Section: Search & Invite Link Resolver
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 16.dp)
                    .testTag("discovery_card")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    // Header
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = "Search",
                            tint = RtAccent,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "VENUE DISCOVERY & LINKS",
                            style = MaterialTheme.typography.labelLarge,
                            color = RtInk,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Deep Link Alert Banner if active
                    if (currentDeepLinkedPlace != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(RtAccentSoft)
                                .border(BorderStroke(1.dp, RtAccent), RoundedCornerShape(12.dp))
                                .padding(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "📍 Link pre-selected:",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = RtAccentStrong
                                    )
                                    Text(
                                        text = currentDeepLinkedPlace.name,
                                        fontSize = 14.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = RtInk
                                    )
                                }
                                IconButton(
                                    onClick = { 
                                        onClearDeepLinkedPlace()
                                        selectedPlace = null
                                    },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Text("✕", fontSize = 12.sp, color = RtInkSoft, fontWeight = FontWeight.Black)
                                }
                            }
                        }
                    }

                    // 1. Live Search Input
                    Text(
                        text = "Search registered venues by name or type:",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = RtInk,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )

                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = {
                            searchQuery = it
                            onSearchQueryChanged(it)
                        },
                        placeholder = { Text("Search (e.g., 'Blue Bottle', 'Library')...") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = RtAccent,
                            unfocusedBorderColor = RtBorder
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("venue_search_input")
                    )

                    // Display Search Matches
                    if (searchQuery.isNotBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        if (searchResults.isEmpty()) {
                            // Empty results block with custom registration offer!
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(Color(0xFFFEF3C7))
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = "Haven't found your spot? Create and check in to '$searchQuery' on-the-fly!",
                                    fontSize = 12.sp,
                                    color = Color(0xFF92400E),
                                    fontWeight = FontWeight.Bold
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Button(
                                    onClick = {
                                        customNameInput = searchQuery
                                        showCreateDialog = true
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD97706)),
                                    shape = RoundedCornerShape(8.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("create_custom_venue_btn")
                                ) {
                                    Text("Create and Select Venue", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                                }
                            }
                        } else {
                            // Search Results Matching List
                            Column(
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                            ) {
                                Text(
                                    text = "SEARCH MATCHES:",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = RtInkSoft
                                )
                                searchResults.take(5).forEach { result ->
                                    val isCurrentSelected = selectedPlace?.id == result.id || selectedPlace?.osmId == result.osmId
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(if (isCurrentSelected) RtAccentSoft else Color(0xFFF9FAFB))
                                            .clickable { 
                                                selectedPlace = result
                                                searchQuery = ""
                                                onSearchQueryChanged("")
                                            }
                                            .padding(10.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column {
                                            Text(result.name, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = RtInk)
                                            Text(result.amenity.replaceFirstChar { it.uppercase() }, fontSize = 11.sp, color = Color.Gray)
                                        }
                                        if (isCurrentSelected) {
                                            Text("✓", color = RtAccent, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))
                    Spacer(modifier = Modifier.fillMaxWidth().height(1.dp).background(RtBorder))
                    Spacer(modifier = Modifier.height(12.dp))

                    // 2. Resolve shareable link manually
                    Text(
                        text = "Resolve Invite Link or Enter Place ID:",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = RtInk,
                        modifier = Modifier.padding(bottom = 6.dp)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = resolveUrlInput,
                            onValueChange = { resolveUrlInput = it },
                            placeholder = { Text("e.g. 1001 or talktome.app/join/1001") },
                            singleLine = true,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = RtAccent,
                                unfocusedBorderColor = RtBorder
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("resolve_url_input")
                        )

                        Button(
                            onClick = {
                                if (resolveUrlInput.isNotBlank()) {
                                    val parsedId = resolveUrlInput
                                        .substringAfter("join/")
                                        .substringAfter("placeId=")
                                        .trim()
                                        .toLongOrNull()
                                    if (parsedId != null) {
                                        onResolveDeepLink(parsedId)
                                        resolveUrlInput = ""
                                    }
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = RtAccent),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                            modifier = Modifier.testTag("resolve_url_button")
                        ) {
                            Text("Join Code", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        }
                    }
                }
            }

            if (showCreateDialog) {
                AlertDialog(
                    onDismissRequest = { showCreateDialog = false },
                    title = { Text("Create Custom Venue", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium) },
                    text = {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text("Register this location so other ready participants can check in together here.", fontSize = 12.sp, color = Color.Gray)
                            
                            OutlinedTextField(
                                value = customNameInput,
                                onValueChange = { customNameInput = it },
                                label = { Text("Venue Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("custom_venue_name_input")
                            )

                            OutlinedTextField(
                                value = customAmenityInput,
                                onValueChange = { customAmenityInput = it },
                                label = { Text("Venue Type (e.g., cafe, library, coworking)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("custom_venue_type_input")
                            )
                        }
                    },
                    confirmButton = {
                        Button(
                            onClick = {
                                if (customNameInput.isNotBlank()) {
                                    onCreateCustomPlace(customNameInput.trim(), customAmenityInput.trim())
                                    showCreateDialog = false
                                    searchQuery = ""
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = RtAccent),
                            modifier = Modifier.testTag("custom_venue_confirm")
                        ) {
                            Text("Register & Select", color = Color.White)
                        }
                    },
                    dismissButton = {
                        TextButton(onClick = { showCreateDialog = false }) {
                            Text("Cancel", color = Color.Gray)
                        }
                    }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Section: Nearby Places (Section 3.2 - Radius 120m)
            Text(
                text = "NEARBY VENUES (120 METER RADIUS)",
                style = MaterialTheme.typography.labelSmall,
                color = RtInkSoft,
                modifier = Modifier.padding(bottom = 8.dp)
            )

            if (isLoadingPlaces) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = RtAccent)
                }
            } else if (nearbyPlaces.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(80.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color.White)
                        .padding(16.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No venues returned. Grab coordinates or click Fetch Venues above.",
                        color = Color.Gray,
                        style = MaterialTheme.typography.bodyMedium,
                        textAlign = TextAlign.Center
                    )
                }
            } else {
                // List of places
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    nearbyPlaces.take(8).forEach { place ->
                        val isSelected = selectedPlace?.osmId == place.osmId
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            border = if (isSelected) BorderStroke(2.dp, RtAccent) else null,
                            colors = CardDefaults.cardColors(
                                containerColor = if (isSelected) RtAccentSoft else Color.White
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { selectedPlace = place }
                                .testTag("venue_item_${place.osmId}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(if (isSelected) RtAccent else Color(0xFFF0F2FF)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = when (place.amenity) {
                                                "cafe" -> "☕"
                                                "library" -> "📚"
                                                "coworking", "office" -> "💻"
                                                "park" -> "🌳"
                                                "pub", "bar" -> "🍺"
                                                "college", "university" -> "🎓"
                                                else -> "📍"
                                            },
                                            fontSize = 20.sp
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(12.dp))

                                    Column {
                                        Text(
                                            text = place.name,
                                            fontWeight = FontWeight.Bold,
                                            style = MaterialTheme.typography.bodyLarge,
                                            color = RtInk
                                        )
                                        Text(
                                            text = place.amenity.replaceFirstChar { it.uppercase() },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = Color.Gray
                                        )
                                    }
                                }

                                if (isSelected) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(RtAccent),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text("✓", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Step 2: Set your Presence Status
            AnimatedVisibility(
                visible = selectedPlace != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically()
            ) {
                Column {
                    Text(
                        text = "STEP 2: CUSTOMIZE YOUR PRESENCE",
                        style = MaterialTheme.typography.labelSmall,
                        color = RtInkSoft,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    Card(
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = Color.White),
                        modifier = Modifier.fillMaxWidth().testTag("presence_config_card")
                    ) {
                        Column(modifier = Modifier.padding(20.dp)) {
                            // Mood Emoji selector
                            Text(
                                text = "Choose a Mood Emoji:",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = RtInk,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )

                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 16.dp)
                            ) {
                                items(emojis) { emojiOption ->
                                    val isEmojiSelected = moodEmoji == emojiOption
                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .clip(CircleShape)
                                            .background(if (isEmojiSelected) RtAccentSoft else Color(0xFFF3F4F6))
                                            .border(
                                                width = if (isEmojiSelected) 2.dp else 0.dp,
                                                color = if (isEmojiSelected) RtAccent else Color.Transparent,
                                                shape = CircleShape
                                            )
                                            .clickable { moodEmoji = emojiOption }
                                            .testTag("emoji_$emojiOption"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(text = emojiOption, fontSize = 22.sp)
                                    }
                                }
                            }

                            // Intro Bio (240 characters max limit)
                            Text(
                                text = "Pre-Conversation Intro Bio (Max 240 chars):",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = RtInk,
                                modifier = Modifier.padding(bottom = 6.dp)
                            )

                            OutlinedTextField(
                                value = introBio,
                                onValueChange = { if (it.length <= 240) introBio = it },
                                placeholder = { Text("e.g. Working on a Compose app. Down to discuss cafe recommendations!") },
                                shape = RoundedCornerShape(12.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = RtAccent,
                                    unfocusedBorderColor = RtBorder
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(110.dp)
                                    .testTag("intro_bio_input")
                            )

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                horizontalArrangement = Arrangement.End
                            ) {
                                Text(
                                    text = "${introBio.length}/240",
                                    fontSize = 11.sp,
                                    color = if (introBio.length >= 240) Color.Red else Color.Gray,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Spacer(modifier = Modifier.height(16.dp))

                            // Independent Presence Status Toggles (Section 3.6 & 3.3)
                            Text(
                                text = "Signals & Visibility:",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = RtInk,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )

                            // Toggles
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                // Ready to Talk Switch
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Ready to Talk Status",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = RtInk
                                        )
                                        Text(
                                            text = "Broadcast 'I am open to talk right now'",
                                            fontSize = 11.sp,
                                            color = Color.Gray
                                        )
                                    }
                                    Switch(
                                        checked = isReadyToTalk,
                                        onCheckedChange = { isReadyToTalk = it },
                                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = RtAccent),
                                        modifier = Modifier.testTag("ready_toggle")
                                    )
                                }

                                // Finder Mode Switch
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Finder Mode Visibility",
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = RtInk
                                        )
                                        Text(
                                            text = "Let others search and send you chat cards",
                                            fontSize = 11.sp,
                                            color = Color.Gray
                                        )
                                    }
                                    Switch(
                                        checked = isFindable,
                                        onCheckedChange = { isFindable = it },
                                        colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = RtAccent),
                                        modifier = Modifier.testTag("findable_toggle")
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(24.dp))

                            // Join / Check In submission button
                            Button(
                                onClick = {
                                    val venue = selectedPlace ?: return@Button
                                    onJoinClicked(
                                        venue,
                                        moodEmoji,
                                        introBio.trim(),
                                        isReadyToTalk,
                                        isFindable
                                    )
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = RtAccentStrong),
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.CenterHorizontally)
                                    .height(54.dp)
                                    .testTag("check_in_submit")
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(Icons.Default.LocationOn, contentDescription = "Join", tint = Color.White)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Join Lobby @ ${selectedPlace?.name}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

data class LocationPreset(
    val name: String,
    val lat: Double,
    val lng: Double
)
