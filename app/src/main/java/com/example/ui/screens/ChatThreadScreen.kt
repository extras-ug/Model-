package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Reply
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.automirrored.rounded.CallMade
import androidx.compose.material.icons.automirrored.rounded.CallReceived
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Done
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.ChatConversation
import com.example.data.model.ChatMessage
import com.example.data.model.ChatUploadState
import com.example.data.repository.ChatMediaHelper
import com.example.ui.components.AudioMessageContent
import com.example.ui.components.AudioToneComposerSheet
import com.example.ui.components.CallMessageContent
import com.example.ui.components.ChatAttachmentSheet
import com.example.ui.components.ChatUploadProgressBanner
import com.example.ui.components.ChatVoiceRecorder
import com.example.ui.components.ChatVoiceRecordingBar
import com.example.ui.components.FileMessageContent
import com.example.ui.components.FullscreenImageDialog
import com.example.ui.components.FullscreenVideoDialog
import com.example.ui.components.ImageMessageContent
import com.example.ui.components.ToneMessageContent
import com.example.ui.components.VideoLinkDialog
import com.example.ui.components.VideoMessageContent
import com.example.ui.theme.MistGray
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.WarningAmber
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun ChatThreadScreen(
    conversation: ChatConversation,
    messages: List<ChatMessage>,
    currentUserId: String,
    uploadState: ChatUploadState = ChatUploadState(),
    resolvedMediaPaths: Map<String, String> = emptyMap(),
    loadingMediaIds: Set<String> = emptySet(),
    onBack: () -> Unit,
    onSendMessage: (text: String, replyToText: String) -> Unit,
    onSendMediaUri: (uri: Uri, caption: String, replyToText: String) -> Unit = { _, _, _ -> },
    onSendVoiceNote: (file: File, durationMs: Long, replyToText: String) -> Unit = { _, _, _ -> },
    onSendVideoLink: (url: String, caption: String, replyToText: String) -> Unit = { _, _, _ -> },
    onSendTone: (wavBytes: ByteArray, fileName: String, durationMs: Long, label: String, replyToText: String) -> Unit = { _, _, _, _, _ -> },
    onStartAudioCall: () -> Unit = {},
    onStartVideoCall: () -> Unit = {},
    onOpenGift: () -> Unit = {},
    isContactSaved: Boolean = true,
    onSaveContact: () -> Unit = {},
    onLoadMedia: (message: ChatMessage, onReady: (File) -> Unit) -> Unit = { _, _ -> },
    onMarkRead: () -> Unit,
    onDeleteMessage: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    var draftText by remember { mutableStateOf("") }
    var replyQuote by remember { mutableStateOf("") }
    var messageFilter by remember { mutableIntStateOf(0) } // 0=All, 1=Sent, 2=Received
    var showAttachmentSheet by remember { mutableStateOf(false) }
    var showVideoLinkDialog by remember { mutableStateOf(false) }
    var showToneComposerSheet by remember { mutableStateOf(false) }
    var fullscreenImage by remember { mutableStateOf<Pair<String, String>?>(null) }
    var fullscreenVideo by remember { mutableStateOf<Pair<String, String>?>(null) }

    val voiceRecorder = remember { ChatVoiceRecorder() }
    var isRecordingVoice by remember { mutableStateOf(false) }
    var recordingElapsedMs by remember { mutableLongStateOf(0L) }

    DisposableEffect(Unit) {
        onDispose { voiceRecorder.cancel() }
    }

    LaunchedEffect(isRecordingVoice) {
        while (isRecordingVoice) {
            recordingElapsedMs = voiceRecorder.elapsedMs()
            delay(200L)
        }
    }

    // Zero-permission system pickers (Google Play compliant)
    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onSendMediaUri(uri, draftText.trim(), replyQuote)
            draftText = ""
            replyQuote = ""
        }
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onSendMediaUri(uri, draftText.trim(), replyQuote)
            draftText = ""
            replyQuote = ""
        }
    }

    val audioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onSendMediaUri(uri, draftText.trim(), replyQuote)
            draftText = ""
            replyQuote = ""
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            onSendMediaUri(uri, draftText.trim(), replyQuote)
            draftText = ""
            replyQuote = ""
        }
    }

    val startRecording = {
        voiceRecorder.start(context)
            .onSuccess {
                recordingElapsedMs = 0L
                isRecordingVoice = true
            }
            .onFailure { err ->
                Toast.makeText(context, err.localizedMessage ?: "Unable to record audio", Toast.LENGTH_SHORT).show()
            }
    }

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startRecording()
        } else {
            Toast.makeText(context, "Microphone permission is needed for voice notes", Toast.LENGTH_SHORT).show()
        }
    }

    val listState = rememberLazyListState()
    val otherUid = remember(conversation, currentUserId) { conversation.otherUid(currentUserId) }
    val otherName = remember(conversation, currentUserId) { conversation.otherName(currentUserId) }
    val otherHandle = remember(conversation, currentUserId) { conversation.otherHandle(currentUserId) }
    val sentCount = remember(messages, currentUserId) { messages.count { it.senderId == currentUserId } }
    val receivedCount = remember(messages, currentUserId) { messages.count { it.senderId != currentUserId } }
    val displayedMessages = remember(messages, messageFilter, currentUserId) {
        when (messageFilter) {
            1 -> messages.filter { it.senderId == currentUserId }
            2 -> messages.filter { it.senderId != currentUserId }
            else -> messages
        }
    }

    LaunchedEffect(displayedMessages.size, conversation.id, messageFilter) {
        if (displayedMessages.isNotEmpty()) {
            listState.animateScrollToItem(displayedMessages.lastIndex)
        }
        onMarkRead()
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0B141A))
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // WhatsApp-style Thread Top Bar
        Surface(
            color = Color(0xFF1F2C34),
            modifier = Modifier
                .fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("chat_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Back",
                        tint = Color.White
                    )
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(
                            when {
                                conversation.isGroup -> Brush.linearGradient(listOf(com.example.ui.theme.ElectricViolet, PulseCoral))
                                conversation.isChannel -> Brush.linearGradient(listOf(NeonCyan, com.example.ui.theme.ElectricViolet))
                                else -> Brush.linearGradient(listOf(SuccessMint, NeonCyan))
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        conversation.isGroup -> Icon(
                            imageVector = Icons.Rounded.Groups,
                            contentDescription = "Group chat",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                        conversation.isChannel -> Icon(
                            imageVector = Icons.Rounded.Campaign,
                            contentDescription = "Broadcast channel",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                        else -> Text(
                            text = otherName.firstOrNull()?.uppercaseChar()?.toString() ?: "M",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.Black,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = otherName,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = when {
                            conversation.isChannel -> "$otherHandle • Broadcast Channel"
                            conversation.isGroup -> "$otherHandle • Group Chat"
                            else -> "$otherHandle • Calls, Tones & Media"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (conversation.isChannel) NeonCyan else SuccessMint,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (!conversation.isGroup && !conversation.isChannel) {
                    if (!isContactSaved) {
                        IconButton(
                            onClick = onSaveContact,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("chat_save_contact_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PersonAdd,
                                contentDescription = "Save to contacts",
                                tint = WarningAmber
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenGift,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chat_gift_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CardGiftcard,
                            contentDescription = "Send gift",
                            tint = WarningAmber
                        )
                    }
                    IconButton(
                        onClick = onStartAudioCall,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chat_audio_call_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Call,
                            contentDescription = "Start audio call",
                            tint = SuccessMint
                        )
                    }
                    IconButton(
                        onClick = onStartVideoCall,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("chat_video_call_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Videocam,
                            contentDescription = "Start video call",
                            tint = NeonCyan
                        )
                    }
                }
            }
        }

        // Sent vs Received Filter Strip
        if (messages.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianSurface.copy(alpha = 0.92f))
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = messageFilter == 0,
                        onClick = { messageFilter = 0 },
                        label = { Text("All (${messages.size})", maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = Color.White.copy(alpha = 0.16f),
                            selectedLabelColor = Color.White,
                            containerColor = ObsidianElevated,
                            labelColor = MistGray
                        ),
                        modifier = Modifier.testTag("chat_filter_all")
                    )
                    FilterChip(
                        selected = messageFilter == 1,
                        onClick = { messageFilter = 1 },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.CallMade,
                                contentDescription = null,
                                tint = SuccessMint,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Sent ($sentCount)", maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SuccessMint.copy(alpha = 0.24f),
                            selectedLabelColor = SuccessMint,
                            containerColor = ObsidianElevated,
                            labelColor = SuccessMint.copy(alpha = 0.85f)
                        ),
                        modifier = Modifier.testTag("chat_filter_sent")
                    )
                    FilterChip(
                        selected = messageFilter == 2,
                        onClick = { messageFilter = 2 },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.CallReceived,
                                contentDescription = null,
                                tint = NeonCyan,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text("Received ($receivedCount)", maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NeonCyan.copy(alpha = 0.24f),
                            selectedLabelColor = NeonCyan,
                            containerColor = ObsidianElevated,
                            labelColor = NeonCyan.copy(alpha = 0.85f)
                        ),
                        modifier = Modifier.testTag("chat_filter_received")
                    )
                }
                HorizontalDivider(thickness = 0.5.dp, color = ObsidianOutline)
            }
        }

        // Messages List
        if (messages.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(28.dp),
                contentAlignment = Alignment.Center
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ObsidianSurface,
                    modifier = Modifier.border(1.dp, ObsidianOutline, RoundedCornerShape(16.dp))
                ) {
                    Text(
                        text = "Start a conversation with $otherName. Send texts, voice notes, videos, photos, and files in real time.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MistGray,
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp)
                    )
                }
            }
        } else if (displayedMessages.isEmpty()) {
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(28.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = if (messageFilter == 1) "No sent messages yet." else "No received messages yet.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MistGray
                )
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .drawBehind {
                        // Subtle WhatsApp-inspired dark doodle motif background
                        val ink = Color(0xFF18262E)
                        val step = 112.dp.toPx()
                        var rowIdx = 0
                        var y = step * 0.4f
                        while (y < size.height + step) {
                            var colIdx = 0
                            var x = if (rowIdx % 2 == 0) step * 0.35f else step * 0.85f
                            while (x < size.width + step) {
                                when ((rowIdx + colIdx) % 4) {
                                    0 -> drawCircle(color = ink, radius = 9.dp.toPx(), center = Offset(x, y), style = Stroke(width = 1.3.dp.toPx()))
                                    1 -> drawRoundRect(color = ink, topLeft = Offset(x - 10.dp.toPx(), y - 7.dp.toPx()), size = Size(20.dp.toPx(), 13.dp.toPx()), cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()), style = Stroke(width = 1.2.dp.toPx()))
                                    2 -> drawLine(color = ink, start = Offset(x - 8.dp.toPx(), y + 6.dp.toPx()), end = Offset(x + 8.dp.toPx(), y - 6.dp.toPx()), strokeWidth = 1.3.dp.toPx())
                                    else -> drawCircle(color = ink, radius = 3.dp.toPx(), center = Offset(x, y))
                                }
                                x += step
                                colIdx++
                            }
                            y += step * 0.88f
                            rowIdx++
                        }
                    },
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                itemsIndexed(displayedMessages, key = { _, it -> it.id }) { index, msg ->
                    val isMine = msg.senderId == currentUserId
                    val prevMsg = displayedMessages.getOrNull(index - 1)
                    val dateLabel = remember(msg.createdAt) { formatWhatsAppDateLabel(msg.createdAt) }
                    val showDateHeader = prevMsg == null || formatWhatsAppDateLabel(prevMsg.createdAt) != dateLabel
                    val switchedSender = prevMsg != null && prevMsg.senderId != msg.senderId
                    val isReadByOther = msg.readBy.contains(otherUid)
                    val resolvedPath = resolvedMediaPaths[msg.id]
                    val isCached = !resolvedPath.isNullOrBlank() && File(resolvedPath).exists() ||
                        ChatMediaHelper.getCachedMediaFile(context, msg.id, msg.mediaName) != null ||
                        msg.mediaUrl.startsWith("file://")
                    if (showDateHeader) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = Color(0xFF182229)
                            ) {
                                Text(
                                    text = dateLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color(0xFF8FA3AD),
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                    ChatBubbleItem(
                        message = msg,
                        isMine = isMine,
                        senderLabel = if (isMine) "You" else msg.senderName.ifBlank { otherName },
                        showSenderHeader = (conversation.isGroup || conversation.isChannel) && (prevMsg == null || switchedSender || showDateHeader),
                        topSpacing = if (switchedSender) 10.dp else 0.dp,
                        isReadByOther = isReadByOther,
                        resolvedPath = resolvedPath ?: ChatMediaHelper.getCachedMediaFile(context, msg.id, msg.mediaName)?.absolutePath,
                        isLoadingMedia = loadingMediaIds.contains(msg.id),
                        isCached = isCached,
                        onRequestLoadMedia = { onLoadMedia(msg) {} },
                        onOpenImage = { src -> fullscreenImage = src to msg.mediaName },
                        onPlayVideo = {
                            val local = resolvedPath ?: ChatMediaHelper.getCachedMediaFile(context, msg.id, msg.mediaName)?.absolutePath
                            when {
                                !local.isNullOrBlank() && File(local).exists() -> fullscreenVideo = local to msg.mediaName
                                msg.mediaUrl.startsWith("http") || msg.mediaUrl.startsWith("file://") -> fullscreenVideo = msg.mediaUrl to msg.mediaName
                                else -> onLoadMedia(msg) { file -> fullscreenVideo = file.absolutePath to msg.mediaName }
                            }
                        },
                        onTapFile = {
                            val openLocal: (File) -> Unit = { file ->
                                ChatMediaHelper.openFileExternally(context, file, msg.mediaMimeType)
                                    .onFailure {
                                        Toast.makeText(context, "Could not open file", Toast.LENGTH_SHORT).show()
                                    }
                            }
                            val local = resolvedPath ?: ChatMediaHelper.getCachedMediaFile(context, msg.id, msg.mediaName)?.absolutePath
                            when {
                                !local.isNullOrBlank() && File(local).exists() -> openLocal(File(local))
                                msg.mediaUrl.startsWith("file://") -> openLocal(File(Uri.parse(msg.mediaUrl).path.orEmpty()))
                                else -> onLoadMedia(msg, openLocal)
                            }
                        },
                        onCallBack = { isVideo ->
                            if (isVideo) onStartVideoCall() else onStartAudioCall()
                        },
                        onReply = { replyQuote = msg.text.take(120) },
                        onDelete = { onDeleteMessage(msg.id) }
                    )
                }
            }
        }

        // Upload progress strip
        ChatUploadProgressBanner(uploadState = uploadState)

        // Reply quote strip
        if (replyQuote.isNotBlank()) {
            Surface(
                color = ObsidianElevated,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(3.dp)
                            .height(28.dp)
                            .background(SuccessMint, RoundedCornerShape(2.dp))
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = replyQuote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MistGray,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = { replyQuote = "" },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Cancel reply",
                            tint = MistGray,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        // Composer Bar (read-only banner for non-admin channel subscribers)
        if (!conversation.canSendMessage(currentUserId)) {
            Surface(
                color = ObsidianSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(0.5.dp, ObsidianOutline)
                    .padding(horizontal = 16.dp, vertical = 14.dp)
            ) {
                Text(
                    text = "Only channel admins can post messages in this channel.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MistGray,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else if (isRecordingVoice) {
            ChatVoiceRecordingBar(
                elapsedMs = recordingElapsedMs,
                onCancel = {
                    voiceRecorder.cancel()
                    isRecordingVoice = false
                    recordingElapsedMs = 0L
                },
                onSend = {
                    val recorded = voiceRecorder.stopAndFinalize()
                    isRecordingVoice = false
                    recordingElapsedMs = 0L
                    if (recorded != null) {
                        onSendVoiceNote(recorded.first, recorded.second, replyQuote)
                        replyQuote = ""
                    } else {
                        Toast.makeText(context, "Recording was too short", Toast.LENGTH_SHORT).show()
                    }
                }
            )
        } else {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(ObsidianSurface)
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = { showAttachmentSheet = true },
                    enabled = !uploadState.isUploading,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("chat_attach_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AttachFile,
                        contentDescription = "Attach file, video, photo, audio, or tone",
                        tint = if (uploadState.isUploading) MistGray else NeonCyan
                    )
                }
                IconButton(
                    onClick = { showToneComposerSheet = true },
                    enabled = !uploadState.isUploading,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("chat_tone_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GraphicEq,
                        contentDescription = "Send audio tone message",
                        tint = if (uploadState.isUploading) MistGray else com.example.ui.theme.ElectricViolet
                    )
                }

                OutlinedTextField(
                    value = draftText,
                    onValueChange = { if (it.length <= 1000) draftText = it },
                    placeholder = { Text("Message", color = MistGray) },
                    maxLines = 4,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ObsidianElevated,
                        unfocusedContainerColor = ObsidianElevated,
                        focusedBorderColor = SuccessMint,
                        unfocusedBorderColor = ObsidianOutline,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_message_input")
                )

                val hasText = draftText.isNotBlank()
                Surface(
                    shape = CircleShape,
                    color = SuccessMint,
                    modifier = Modifier.size(48.dp)
                ) {
                    IconButton(
                        onClick = {
                            if (hasText) {
                                val toSend = draftText.trim()
                                onSendMessage(toSend, replyQuote)
                                draftText = ""
                                replyQuote = ""
                            } else if (!uploadState.isUploading) {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) startRecording()
                                else recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        modifier = Modifier.testTag(if (hasText) "chat_send_button" else "chat_voice_button")
                    ) {
                        Icon(
                            imageVector = if (hasText) Icons.AutoMirrored.Rounded.Send else Icons.Rounded.Mic,
                            contentDescription = if (hasText) "Send" else "Record voice note",
                            tint = Color.Black,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }
        }
    }

    if (showAttachmentSheet) {
        ChatAttachmentSheet(
            onDismiss = { showAttachmentSheet = false },
            onPickImage = {
                imagePickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onPickVideo = {
                videoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                )
            },
            onPickAudio = {
                audioPickerLauncher.launch(arrayOf("audio/*"))
            },
            onPickFile = {
                filePickerLauncher.launch(arrayOf("*/*"))
            },
            onPasteVideoLink = {
                showVideoLinkDialog = true
            },
            onComposeTone = {
                showToneComposerSheet = true
            }
        )
    }

    if (showToneComposerSheet) {
        AudioToneComposerSheet(
            onDismiss = { showToneComposerSheet = false },
            onSendTone = { wavBytes, fileName, durationMs, label ->
                onSendTone(wavBytes, fileName, durationMs, label, replyQuote)
                replyQuote = ""
            }
        )
    }

    if (showVideoLinkDialog) {
        VideoLinkDialog(
            onDismiss = { showVideoLinkDialog = false },
            onSend = { url, caption ->
                showVideoLinkDialog = false
                onSendVideoLink(url, caption, replyQuote)
                replyQuote = ""
            }
        )
    }

    fullscreenImage?.let { (src, title) ->
        FullscreenImageDialog(source = src, title = title, onDismiss = { fullscreenImage = null })
    }

    fullscreenVideo?.let { (src, title) ->
        FullscreenVideoDialog(source = src, title = title, onDismiss = { fullscreenVideo = null })
    }
}

@Composable
private fun ChatBubbleItem(
    message: ChatMessage,
    isMine: Boolean,
    senderLabel: String,
    showSenderHeader: Boolean,
    topSpacing: androidx.compose.ui.unit.Dp = 0.dp,
    isReadByOther: Boolean,
    resolvedPath: String?,
    isLoadingMedia: Boolean,
    isCached: Boolean,
    onRequestLoadMedia: () -> Unit,
    onOpenImage: (String) -> Unit,
    onPlayVideo: () -> Unit,
    onTapFile: () -> Unit,
    onCallBack: (isVideo: Boolean) -> Unit,
    onReply: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val timeText = remember(message.createdAt) {
        SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(message.createdAt))
    }

    val bubbleShape = if (isMine) {
        RoundedCornerShape(topStart = 18.dp, topEnd = 4.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
    } else {
        RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp)
    }
    val bubbleColor = if (isMine) Color(0xFF005C4B) else Color(0xFF202C33)
    val accentBorder = if (isMine) Color(0xFF0D7A66).copy(alpha = 0.4f) else Color.White.copy(alpha = 0.06f)
    val labelTint = if (isMine) SuccessMint else NeonCyan
    val isRichMedia = message.messageType != "TEXT"

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = if (isMine) 52.dp else 0.dp,
                end = if (isMine) 0.dp else 52.dp,
                top = topSpacing
            ),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
    ) {
        if (showSenderHeader) {
            Text(
                text = senderLabel,
                style = MaterialTheme.typography.labelSmall,
                color = labelTint,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
        Box {
            Surface(
                shape = bubbleShape,
                color = bubbleColor,
                tonalElevation = 1.dp,
                modifier = Modifier
                    .widthIn(min = if (isRichMedia) 220.dp else 0.dp, max = 286.dp)
                    .border(
                        width = 0.5.dp,
                        color = accentBorder,
                        shape = bubbleShape
                    )
                    .clickable { menuExpanded = true }
                    .testTag(if (isMine) "chat_bubble_sent_${message.id}" else "chat_bubble_received_${message.id}")
            ) {
                Column(modifier = Modifier.padding(horizontal = 11.dp, vertical = 8.dp)) {
                    if (message.replyToText.isNotBlank()) {
                        Surface(
                            color = Color.Black.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(2.dp)
                                        .height(16.dp)
                                        .background(NeonCyan)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = message.replyToText,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MistGray,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    when (message.messageType) {
                        "IMAGE" -> ImageMessageContent(
                            message = message,
                            resolvedPath = resolvedPath,
                            isLoading = isLoadingMedia,
                            onRequestLoad = onRequestLoadMedia,
                            onOpenFullscreen = onOpenImage
                        )
                        "VIDEO" -> VideoMessageContent(
                            message = message,
                            resolvedPath = resolvedPath,
                            isLoading = isLoadingMedia,
                            onRequestPlay = onPlayVideo
                        )
                        "AUDIO" -> AudioMessageContent(
                            message = message,
                            resolvedPath = resolvedPath,
                            isLoading = isLoadingMedia,
                            onRequestLoad = onRequestLoadMedia
                        )
                        "TONE" -> ToneMessageContent(
                            message = message,
                            resolvedPath = resolvedPath,
                            isLoading = isLoadingMedia,
                            onRequestLoad = onRequestLoadMedia
                        )
                        "CALL" -> CallMessageContent(
                            message = message,
                            onCallBack = {
                                val isVideo = message.mediaMimeType.contains("video") ||
                                    message.text.contains("Video", ignoreCase = true)
                                onCallBack(isVideo)
                            }
                        )
                        "FILE" -> FileMessageContent(
                            message = message,
                            isLoading = isLoadingMedia,
                            isCached = isCached,
                            onTapFile = onTapFile
                        )
                        else -> Text(
                            text = message.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White
                        )
                    }

                    Spacer(modifier = Modifier.height(3.dp))
                    Row(
                        modifier = Modifier.align(Alignment.End),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = timeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.65f)
                        )
                        if (isMine) {
                            Icon(
                                imageVector = if (isReadByOther) Icons.Rounded.DoneAll else Icons.Rounded.Done,
                                contentDescription = if (isReadByOther) "Read" else "Sent",
                                tint = if (isReadByOther) Color(0xFF53BDEB) else Color.White.copy(alpha = 0.65f),
                                modifier = Modifier.size(15.dp)
                            )
                        }
                    }
                }
            }

            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false }
            ) {
                DropdownMenuItem(
                    text = { Text("Reply") },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.Reply, contentDescription = null) },
                    onClick = {
                        menuExpanded = false
                        onReply()
                    }
                )
                if (isMine) {
                    DropdownMenuItem(
                        text = { Text("Delete", color = PulseCoral) },
                        leadingIcon = { Icon(Icons.Outlined.DeleteOutline, contentDescription = null, tint = PulseCoral) },
                        onClick = {
                            menuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

private fun formatWhatsAppDateLabel(timestampMs: Long): String {
    if (timestampMs <= 0L) return "Today"
    val now = Calendar.getInstance()
    val msg = Calendar.getInstance().apply { timeInMillis = timestampMs }
    val sameYear = now.get(Calendar.YEAR) == msg.get(Calendar.YEAR)
    val dayDiff = now.get(Calendar.DAY_OF_YEAR) - msg.get(Calendar.DAY_OF_YEAR)
    return when {
        sameYear && dayDiff == 0 -> "Today"
        sameYear && dayDiff == 1 -> "Yesterday"
        else -> SimpleDateFormat("MMM d, yyyy", Locale.getDefault()).format(Date(timestampMs))
    }
}
