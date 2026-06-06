package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.MessageEntity
import com.example.data.local.PlaceEntity
import com.example.data.local.PresenceEntity
import com.example.data.local.RequestEntity
import com.example.ui.theme.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaceScreen(
    currentUsername: String,
    currentPlace: PlaceEntity,
    presences: List<PresenceEntity>,
    requests: List<RequestEntity>,
    activeRequest: RequestEntity?,
    activeMessages: List<MessageEntity>,
    activePartner: PresenceEntity?,
    pingCount: Int,
    isBellRinging: Boolean,
    toastNotification: String?,
    onToggleReady: (Boolean) -> Unit,
    onToggleFindable: (Boolean) -> Unit,
    onSendConnectRequest: (String, String) -> Unit,
    onSendChatMessage: (String) -> Unit,
    onAcceptRequest: () -> Unit,
    onDeclineRequest: () -> Unit,
    onPingClicked: () -> Unit,
    onSwitchPlaceClicked: () -> Unit,
    onClearToast: () -> Unit
) {
    var isReady by remember { mutableStateOf(presences.find { it.username == currentUsername }?.isReady ?: true) }
    var isFindable by remember { mutableStateOf(presences.find { it.username == currentUsername }?.isFindable ?: true) }

    // Bottom sheet state for sending a new connect request
    var showRequestSheet by remember { mutableStateOf(false) }
    var showShareDialog by remember { mutableStateOf(false) }
    var requestTarget by remember { mutableStateOf<PresenceEntity?>(null) }
    var introMessageBody by remember { mutableStateOf("") }

    // Bottom sheet state for pre-conversation thread
    var showPreConversationThreadSheet by remember { mutableStateOf(false) }
    var preConversationInputText by remember { mutableStateOf("") }

    // Synchronize switches with presence changes
    LaunchedEffect(presences) {
        val me = presences.find { it.username == currentUsername && !it.isSimulated }
        if (me != null) {
            isReady = me.isReady
            isFindable = me.isFindable
        }
    }

    // Bell animation rotational float
    val bellShakeAngle by animateFloatAsState(
        targetValue = if (isBellRinging) 18f else 0f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioHighBouncy, stiffness = Spring.StiffnessMedium)
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(RtBackground)
            .statusBarsPadding()
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            
            // LOBBY HEADER
            Card(
                shape = RoundedCornerShape(bottomStart = 32.dp, bottomEnd = 32.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                border = BorderStroke(1.dp, RtBorder),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("lobby_header_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp)
                ) {
                    // Back button row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { onSwitchPlaceClicked() }
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                                tint = RtAccent,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "SWITCH PLACE",
                                style = MaterialTheme.typography.labelSmall,
                                color = RtAccent,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        // Current Public Pseudonym Indicator
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(RtAccentSoft)
                                .border(BorderStroke(1.dp, RtBorder), RoundedCornerShape(8.dp))
                                .padding(horizontal = 10.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "👤 $currentUsername",
                                color = RtInk,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Black
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Place Info Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "CURRENT VENUE",
                                style = MaterialTheme.typography.labelSmall,
                                color = RtAccentStrong,
                                fontWeight = FontWeight.Black,
                                modifier = Modifier.padding(bottom = 2.dp)
                            )
                            Text(
                                text = currentPlace.name,
                                style = MaterialTheme.typography.displayMedium,
                                color = RtInk,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            
                            val liveCount = presences.size
                            Spacer(modifier = Modifier.height(4.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(Color(0xFF10B981))
                                )
                                Text(
                                    text = "$liveCount ${if (liveCount == 1) "person" else "people"} here",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = RtInkSoft,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // PING BELL (Section 3.7 with Ring + Number Pop)
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(start = 12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(RtAccentSoft)
                                    .border(BorderStroke(1.dp, RtBorder), RoundedCornerShape(16.dp))
                                    .clickable { onPingClicked() }
                                    .rotate(bellShakeAngle)
                                    .testTag("ping_bell_circle"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Notifications,
                                    contentDescription = "Ping Space",
                                    tint = RtAccent,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            
                            Spacer(modifier = Modifier.height(4.dp))
                            
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "$pingCount",
                                    fontSize = 12.sp,
                                    color = RtInk,
                                    fontWeight = FontWeight.Black,
                                    modifier = Modifier.testTag("ping_count_num")
                                )
                                Text(
                                    text = " PINGS",
                                    fontSize = 9.sp,
                                    color = RtInkSoft,
                                    letterSpacing = 1.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // SHARE & QR CODE BUTTON
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(start = 12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(RtAccentSoft)
                                    .border(BorderStroke(1.dp, RtBorder), RoundedCornerShape(16.dp))
                                    .clickable { showShareDialog = true }
                                    .testTag("share_qr_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Share,
                                    contentDescription = "Share",
                                    tint = RtAccent,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "INVITE",
                                    fontSize = 9.sp,
                                    color = RtInkSoft,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp
                                )
                            }
                        }
                    }
                }
            }

            if (showShareDialog) {
                val currentContext = androidx.compose.ui.platform.LocalContext.current
                val clipboardManager = androidx.compose.ui.platform.LocalClipboardManager.current
                val shareLink = "https://talktome.app/join/${currentPlace.id}"
                
                AlertDialog(
                    onDismissRequest = { showShareDialog = false },
                    title = {
                        Text(
                            text = "Lobby Invite Code",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = RtInk
                        )
                    },
                    text = {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Share this venue so friends can check in here instantly and connect with you live!",
                                style = MaterialTheme.typography.bodyMedium,
                                color = RtInkSoft,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                            
                            // Stylized high-density dynamic QR canvas representation
                            StylizedQrCanvas(placeIdString = currentPlace.id.toString())
                            
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(RtAccentSoft)
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = "VENUE ID: ${currentPlace.id}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = RtAccentStrong,
                                    letterSpacing = 2.sp
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = shareLink,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = RtInk,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center
                                )
                            }
                            
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        clipboardManager.setText(androidx.compose.ui.text.AnnotatedString(shareLink))
                                        android.widget.Toast.makeText(currentContext, "Link copied to clipboard!", android.widget.Toast.LENGTH_SHORT).show()
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = RtAccent),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).testTag("copy_invite_link_btn")
                                ) {
                                    Text("Copy Link", color = Color.White)
                                }
                                
                                Button(
                                    onClick = {
                                        val sendIntent = android.content.Intent().apply {
                                            action = android.content.Intent.ACTION_SEND
                                            putExtra(android.content.Intent.EXTRA_TEXT, "Join me on TalkToMe at ${currentPlace.name}! Click to check in: $shareLink")
                                            type = "text/plain"
                                        }
                                        val shareIntent = android.content.Intent.createChooser(sendIntent, null)
                                        currentContext.startActivity(shareIntent)
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = RtAccentStrong),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f).testTag("system_share_btn")
                                ) {
                                    Text("Share...", color = Color.White)
                                }
                            }
                        }
                    },
                    confirmButton = {
                        TextButton(
                            onClick = { showShareDialog = false },
                            modifier = Modifier.testTag("dismiss_share_dialog_btn")
                        ) {
                            Text("Close", color = RtAccent)
                        }
                    }
                )
            }

            // FLOATING NOTIFICATION TOP TOAST (from simulation agent pings etc)
            AnimatedVisibility(
                visible = toastNotification != null,
                enter = slideInVertically() + fadeIn(),
                exit = slideOutVertically() + fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(RtAccentStrong)
                        .clickable { onClearToast() }
                        .padding(16.dp)
                        .testTag("notification_toast")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = toastNotification ?: "",
                            color = Color.White,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f)
                        )
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Hide",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            // INC_NOTICE BANNER for incoming requests (Section 3.4)
            val amIReceiver = activeRequest != null && activeRequest.receiverId == presences.find { it.username == currentUsername }?.userId
            val isRequestPending = activeRequest?.status == "pending"

            AnimatedVisibility(
                visible = isRequestPending && amIReceiver && activePartner != null,
                enter = slideInVertically() + fadeIn(),
                exit = slideOutVertically() + fadeOut(),
                modifier = Modifier.testTag("incoming_request_banner")
            ) {
                activePartner?.let { partner ->
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = RtAccentSoft),
                        border = BorderStroke(2.dp, RtBorderStrong),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color.White),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(partner.emoji, fontSize = 18.sp)
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Text(
                                    text = "${partner.username} is nearby and open to talking!",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 14.sp,
                                    color = RtInk
                                )
                            }

                            if (activeMessages.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color.White)
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        text = "“${activeMessages.last().body}”",
                                        fontStyle = androidx.compose.ui.text.font.FontStyle.Italic,
                                        fontSize = 13.sp,
                                        color = RtInkSoft
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(14.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onAcceptRequest,
                                    colors = ButtonDefaults.buttonColors(containerColor = RtAccentStrong),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1.5f)
                                        .height(44.dp)
                                        .testTag("incoming_accept")
                                ) {
                                    Text("Accept & Connect", fontWeight = FontWeight.Black, fontSize = 13.sp)
                                }

                                Button(
                                    onClick = onDeclineRequest,
                                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFE5E7EB), contentColor = Color.DarkGray),
                                    shape = RoundedCornerShape(10.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(44.dp)
                                        .testTag("incoming_decline")
                                ) {
                                    Text("Decline", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                                }
                            }
                        }
                    }
                }
            }

            // DUAL-TOGGLES CARD FOR ACTIVE USER (Section 3.3)
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = Color.White),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp)
                    .testTag("lobby_toggles_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // Ready Switch
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isReady) RtAccentSoft else Color(0xFFF3F4F6))
                            .clickable {
                                isReady = !isReady
                                onToggleReady(isReady)
                            }
                            .padding(12.dp)
                            .testTag("lobby_ready_toggle_box")
                    ) {
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Ready to Talk", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = RtInk)
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(if (isReady) Color(0xFF10B981) else Color.Gray)
                                )
                            }
                            Text(
                                text = if (isReady) "Open to talk right now" else "Checked in, silent",
                                fontSize = 10.sp,
                                color = Color.Gray
                            )
                        }
                    }

                    // Finder Switch
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isFindable) RtAccentSoft else Color(0xFFF3F4F6))
                            .clickable {
                                isFindable = !isFindable
                                onToggleFindable(isFindable)
                            }
                            .padding(12.dp)
                            .testTag("lobby_finder_toggle_box")
                    ) {
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Finder Mode", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = RtInk)
                                Icon(
                                    imageVector = if (isFindable) Icons.Default.Search else Icons.Default.Clear,
                                    contentDescription = "Searchable",
                                    tint = if (isFindable) RtAccent else Color.Gray,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = if (isFindable) "Discoverable in lists" else "Hidden from lists",
                                fontSize = 10.sp,
                                color = Color.Gray
                            )
                        }
                    }
                }
            }

            // ACTIVE STAGE ACTIVE / ACCEPTED CONVERSATION PANEL (Section 3.4)
            val isRequestAccepted = activeRequest?.status == "accepted"

            if (isRequestAccepted && activePartner != null) {
                // Connection Accepted prominent banner (rt-connection-accepted)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(RtAccentStrong)
                        .padding(16.dp)
                        .testTag("active_conversation_panel")
                ) {
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(Color.White),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(activePartner.emoji, fontSize = 24.sp)
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "YOU ARE TALKING NOW!",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = RtAccentSoft,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "With ${activePartner.username}",
                                    fontWeight = FontWeight.Black,
                                    color = Color.White,
                                    fontSize = 18.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Text(
                            text = "Walk up and introduce yourself in person! Look for: “${activePartner.bio}”",
                            color = RtAccentSoft,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Trigger pre-conversation or continuous chat message logs
                        Button(
                            onClick = { showPreConversationThreadSheet = true },
                            colors = ButtonDefaults.buttonColors(containerColor = Color.White),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(42.dp)
                                .testTag("open_active_chat_button")
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Chat", tint = RtAccentStrong)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Open Chat Thread (${activeMessages.size})",
                                    fontWeight = FontWeight.Bold,
                                    color = RtAccentStrong,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            }

            // ROSTER PANELS
            val otherPresences = presences.filter { it.username != currentUsername }
            val readyUsers = otherPresences.filter { it.isReady }
            val finderUsers = otherPresences.filter { !it.isReady && it.isFindable }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp)
            ) {
                // Section 1: Ready to Talk
                item {
                    Text(
                        text = "READY TO TALK RIGHT NOW (${readyUsers.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = RtInkSoft,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(top = 10.dp, bottom = 8.dp)
                    )
                }

                if (readyUsers.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(100.dp)
                                .padding(bottom = 12.dp)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(16.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = "☕ Nobody else is marked 'Ready' yet. Be the first to switch your status to toggle the buzz!",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.Gray,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                } else {
                    itemsIndexed(readyUsers) { index, presence ->
                        PresenceCardItem(
                            presence = presence,
                            onClick = {
                                if (!isRequestAccepted) {
                                    val localMe = presences.find { it.username == currentUsername }
                                    if (activeRequest != null && activeRequest.status == "pending" && activeRequest.senderId == localMe?.userId) {
                                        // Open chat log for existing outgoing request
                                        showPreConversationThreadSheet = true
                                    } else {
                                        // Prompt new connect request sheet
                                        requestTarget = presence
                                        introMessageBody = ""
                                        showRequestSheet = true
                                    }
                                }
                            },
                            modifier = Modifier.testTag("presence_card_${presence.userId}")
                        )
                    }
                }

                // Section 2: Finder List (Section 3.6)
                item {
                    Text(
                        text = "BROWSE DISCOVERABLE FINDERS (${finderUsers.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = RtInkSoft,
                        fontWeight = FontWeight.Black,
                        modifier = Modifier.padding(top = 14.dp, bottom = 8.dp)
                    )
                }

                if (finderUsers.isEmpty()) {
                    item {
                        Card(
                            shape = RoundedCornerShape(16.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(80.dp)
                                .padding(bottom = 20.dp)
                        ) {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "No finders browseable.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.Gray
                                )
                            }
                        }
                    }
                } else {
                    items(finderUsers) { presence ->
                        PresenceCardItem(
                            presence = presence,
                            onClick = {
                                if (!isRequestAccepted) {
                                    val localMe = presences.find { it.username == currentUsername }
                                    if (activeRequest != null && activeRequest.status == "pending" && activeRequest.senderId == localMe?.userId) {
                                        showPreConversationThreadSheet = true
                                    } else {
                                        requestTarget = presence
                                        introMessageBody = ""
                                        showRequestSheet = true
                                    }
                                }
                            },
                            modifier = Modifier.testTag("finder_card_${presence.userId}")
                        )
                    }
                }
            }
        }

        // CONNECT REQUEST BOTTOM SHEET SLIDE-UP (Section 3.4 & 3.5)
        if (showRequestSheet && requestTarget != null) {
            val target = requestTarget!!
            ModalBottomSheet(
                onDismissRequest = { showRequestSheet = false },
                containerColor = Color.White,
                tonalElevation = 16.dp,
                modifier = Modifier.testTag("connect_request_bottom_sheet")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .padding(bottom = 34.dp)
                ) {
                    Text(
                        text = "CONNECT WITH ${target.username.uppercase()}",
                        style = MaterialTheme.typography.labelLarge,
                        color = RtAccentStrong,
                        fontWeight = FontWeight.ExtraBold
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(RtAccentSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(target.emoji, fontSize = 24.sp)
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = target.username,
                                fontWeight = FontWeight.Bold,
                                fontSize = 16.sp,
                                color = RtInk
                            )
                            Text(
                                text = "“${target.bio}”",
                                fontSize = 13.sp,
                                color = Color.Gray
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Text(
                        text = "Customize Pre-Conversation Message (Max 240 chars):",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold,
                        color = RtInk,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    OutlinedTextField(
                        value = introMessageBody,
                        onValueChange = { if (it.length <= 240) introMessageBody = it },
                        placeholder = { Text("Hi! Spotted your bio. Mind if I say hello in person?") },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(100.dp)
                            .testTag("intro_message_input")
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        Text(
                            text = "${introMessageBody.length}/240",
                            fontSize = 11.sp,
                            color = if (introMessageBody.length >= 240) Color.Red else Color.Gray,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    Button(
                        onClick = {
                            val localMe = presences.find { it.username == currentUsername }
                            if (localMe != null) {
                                onSendConnectRequest(target.userId, introMessageBody.trim())
                                showRequestSheet = false
                                // Automatically slide in Chat logs so they can monitor pre-conversation message thread!
                                showPreConversationThreadSheet = true
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = RtAccentStrong),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("send_request_submit_button")
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Send Connection Signal", fontWeight = FontWeight.Black)
                        }
                    }
                }
            }
        }

        // PRE-CONVERSATION CHAT LOGS PRE-ACCEPT SHEET OVERLAY (Section 3.5)
        if (showPreConversationThreadSheet && activePartner != null && activeRequest != null) {
            val partner = activePartner!!
            val req = activeRequest!!
            val localMe = presences.find { it.username == currentUsername }

            ModalBottomSheet(
                onDismissRequest = { showPreConversationThreadSheet = false },
                containerColor = Color.White,
                modifier = Modifier.testTag("chat_messages_bottom_sheet")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .padding(bottom = 34.dp)
                ) {
                    // Chat Header Row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(RtAccentSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(partner.emoji, fontSize = 20.sp)
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = partner.username,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = RtInk
                                )
                                Text(
                                    text = if (req.status == "accepted") "Connected" else "Pre-Conversation Signal Block",
                                    fontSize = 11.sp,
                                    color = if (req.status == "accepted") Color(0xFF10B981) else Color.Gray,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // Close button
                        IconButton(onClick = { showPreConversationThreadSheet = false }) {
                            Icon(Icons.Default.Close, contentDescription = "Close", tint = RtInkSoft)
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    // Chat messages scroll column
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                            .background(Color(0xFFF9FAFB), RoundedCornerShape(12.dp))
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(activeMessages) { msg ->
                            val myMessage = msg.authorId == localMe?.userId
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = if (myMessage) Alignment.End else Alignment.Start
                            ) {
                                Box(
                                    modifier = Modifier
                                        .clip(
                                            RoundedCornerShape(
                                                topStart = 12.dp,
                                                topEnd = 12.dp,
                                                bottomStart = if (myMessage) 12.dp else 0.dp,
                                                bottomEnd = if (myMessage) 0.dp else 12.dp
                                            )
                                        )
                                        .background(if (myMessage) RtAccent else Color(0xFFE5E7EB))
                                        .padding(horizontal = 14.dp, vertical = 9.dp)
                                ) {
                                    Text(
                                        text = msg.body,
                                        color = if (myMessage) Color.White else Color.Black,
                                        fontSize = 13.sp
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = if (myMessage) "Me" else msg.authorName,
                                    fontSize = 9.sp,
                                    color = Color.LightGray,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Reply block (Limit 3 pre-messages total per rules of Section 6)
                    val senderMsgCount = activeMessages.count { it.authorId == localMe?.userId }
                    val allowedToChat = req.status == "accepted" || senderMsgCount < 3

                    if (allowedToChat) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedTextField(
                                value = preConversationInputText,
                                onValueChange = { if (it.length <= 240) preConversationInputText = it },
                                placeholder = {
                                    val countText = if (req.status == "accepted") "Type a message..." else "Pre-chat ($senderMsgCount/3 limit)"
                                    Text(countText)
                                },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("chat_input_textfield")
                            )

                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .background(RtAccent)
                                    .clickable {
                                        if (preConversationInputText.isNotBlank()) {
                                            onSendChatMessage(preConversationInputText.trim())
                                            preConversationInputText = ""
                                        }
                                    }
                                    .testTag("chat_send_button"),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send", tint = Color.White, modifier = Modifier.size(20.dp))
                            }
                        }
                        
                        if (req.status != "accepted") {
                            Text(
                                text = "*Pre-conversation is limited to 3 messages per user to reduce spam.",
                                fontSize = 10.sp,
                                color = Color.Gray,
                                modifier = Modifier.padding(top = 4.dp)
                            )
                        }
                    } else {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(Color(0xFFFFEAEC))
                                .padding(12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "💬 Pre-conversation message limit (3) reached. Wait for them to Accept and meet in person!",
                                color = Color(0xFFDC2626),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PresenceCardItem(
    presence: PresenceEntity,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(1.dp, RtBorder),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 5.dp)
            .clickable { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // EMOJI CONTAINER WITH STATUS DOT
            Box(contentAlignment = Alignment.BottomEnd) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(RtAccentSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Text(presence.emoji, fontSize = 26.sp)
                }
                if (presence.isReady) {
                    Box(
                        modifier = Modifier
                            .offset(x = 2.dp, y = 2.dp)
                            .size(16.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF10B981))
                            .border(2.dp, Color.White, CircleShape)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // BIO INFO
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = presence.username,
                        fontWeight = FontWeight.Bold,
                        color = RtInk,
                        fontSize = 15.sp
                    )
                    
                    Spacer(modifier = Modifier.width(6.dp))

                    // Status Indicator
                    if (presence.isReady) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFFE6FBF3))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text("READY", color = Color(0xFF10B981), fontSize = 8.sp, fontWeight = FontWeight.Black)
                        }
                    } else if (presence.isFindable) {
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .background(Color(0xFFEEF2FF))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        ) {
                            Text("FINDER", color = RtAccentStrong, fontSize = 8.sp, fontWeight = FontWeight.Black)
                        }
                    }
                }

                Text(
                    text = presence.bio,
                    color = RtInkSoft,
                    fontSize = 13.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            // Tap prompt icon styled like modern interactive pill: waved hand circle target
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .border(BorderStroke(1.dp, RtBorder), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text("👋", fontSize = 14.sp)
            }
        }
    }
}

@Composable
fun StylizedQrCanvas(placeIdString: String) {
    androidx.compose.foundation.Canvas(
        modifier = Modifier
            .size(160.dp)
            .background(Color.White)
            .border(BorderStroke(4.dp, RtBorder), RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        val sizePx = size.width
        val cols = 15
        val cellSize = sizePx / cols
        
        // Pseudo-random checkerboard patterns using place string hashCode
        val seed = placeIdString.hashCode()
        val random = java.util.Random(seed.toLong())
        
        // Finder patterns at 3 corners
        val finderPatternSize = 5 * cellSize
        
        // Top-Left Finder
        drawRect(RtInk, topLeft = androidx.compose.ui.geometry.Offset(0f, 0f), size = androidx.compose.ui.geometry.Size(finderPatternSize, finderPatternSize))
        drawRect(Color.White, topLeft = androidx.compose.ui.geometry.Offset(cellSize, cellSize), size = androidx.compose.ui.geometry.Size(3 * cellSize, 3 * cellSize))
        drawRect(RtAccent, topLeft = androidx.compose.ui.geometry.Offset(1.5f * cellSize, 1.5f * cellSize), size = androidx.compose.ui.geometry.Size(2 * cellSize, 2 * cellSize))
        
        // Top-Right Finder
        drawRect(RtInk, topLeft = androidx.compose.ui.geometry.Offset(sizePx - finderPatternSize, 0f), size = androidx.compose.ui.geometry.Size(finderPatternSize, finderPatternSize))
        drawRect(Color.White, topLeft = androidx.compose.ui.geometry.Offset(sizePx - finderPatternSize + cellSize, cellSize), size = androidx.compose.ui.geometry.Size(3 * cellSize, 3 * cellSize))
        drawRect(RtAccent, topLeft = androidx.compose.ui.geometry.Offset(sizePx - finderPatternSize + 1.5f * cellSize, 1.5f * cellSize), size = androidx.compose.ui.geometry.Size(2 * cellSize, 2 * cellSize))
        
        // Bottom-Left Finder
        drawRect(RtInk, topLeft = androidx.compose.ui.geometry.Offset(0f, sizePx - finderPatternSize), size = androidx.compose.ui.geometry.Size(finderPatternSize, finderPatternSize))
        drawRect(Color.White, topLeft = androidx.compose.ui.geometry.Offset(cellSize, sizePx - finderPatternSize + cellSize), size = androidx.compose.ui.geometry.Size(3 * cellSize, 3 * cellSize))
        drawRect(RtAccent, topLeft = androidx.compose.ui.geometry.Offset(1.5f * cellSize, sizePx - finderPatternSize + 1.5f * cellSize), size = androidx.compose.ui.geometry.Size(2 * cellSize, 2 * cellSize))
        
        // Draw details
        for (r in 0 until cols) {
            for (c in 0 until cols) {
                val isTopLeftFinder = r < 5 && c < 5
                val isTopRightFinder = r < 5 && c >= cols - 5
                val isBottomLeftFinder = r >= cols - 5 && c < 5
                
                if (!isTopLeftFinder && !isTopRightFinder && !isBottomLeftFinder) {
                    if (random.nextBoolean()) {
                        drawRect(
                            color = if (random.nextBoolean()) RtAccent else RtInk,
                            topLeft = androidx.compose.ui.geometry.Offset(c * cellSize, r * cellSize),
                            size = androidx.compose.ui.geometry.Size(cellSize, cellSize)
                        )
                    }
                }
            }
        }
        
        // Centered target dot
        val center = sizePx / 2
        val dotRadius = cellSize * 1.8f
        drawCircle(Color.White, radius = dotRadius, center = androidx.compose.ui.geometry.Offset(center, center))
        drawCircle(RtAccentStrong, radius = dotRadius - 4f, center = androidx.compose.ui.geometry.Offset(center, center))
    }
}
