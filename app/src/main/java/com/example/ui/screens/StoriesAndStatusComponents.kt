package com.example.ui.screens

import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.model.LiveAndStoriesCatalog
import com.example.data.model.LiveStream
import com.example.data.model.StoryGroup
import com.example.data.model.StoryItem
import com.example.data.model.VibeReelCatalog
import com.example.ui.components.ReelVideoPlayer
import com.example.ui.components.parseHexColor
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.MistGray
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.WarningAmber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun StoriesAndLiveStrip(
    storyGroups: List<StoryGroup>,
    activeLiveStreams: List<LiveStream>,
    myDisplayName: String,
    currentUserId: String,
    onAddStoryClick: () -> Unit,
    onOpenStoryGroup: (StoryGroup) -> Unit,
    onOpenLiveStream: (LiveStream) -> Unit,
    onGoLiveClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val myGroup = remember(storyGroups) { storyGroups.firstOrNull { it.isMine } }
    val otherGroups = remember(storyGroups) { storyGroups.filterNot { it.isMine } }

    LazyRow(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Go LIVE quick tile
        item(key = "strip_go_live") {
            StoryAvatarBubble(
                label = "Go LIVE",
                initial = "L",
                ringColors = listOf(PulseCoral, WarningAmber),
                badgeText = "LIVE",
                badgeColor = PulseCoral,
                showPlus = false,
                centerIcon = Icons.Rounded.RadioButtonChecked,
                onClick = onGoLiveClick,
                testTag = "strip_go_live_button"
            )
        }

        // Active LIVE creator bubbles
        items(activeLiveStreams, key = { "live_ring_${it.id}" }) { stream ->
            StoryAvatarBubble(
                label = stream.hostName.substringBefore(' '),
                initial = stream.hostName.firstOrNull()?.uppercaseChar()?.toString() ?: "L",
                ringColors = listOf(PulseCoral, Color(0xFFFF6B8A)),
                badgeText = "LIVE",
                badgeColor = PulseCoral,
                showPlus = false,
                onClick = { onOpenLiveStream(stream) },
                testTag = "strip_live_${stream.id}"
            )
        }

        // My Status / Story bubble
        item(key = "strip_my_story") {
            val hasMyStories = myGroup != null && myGroup.stories.isNotEmpty()
            StoryAvatarBubble(
                label = if (hasMyStories) "My status" else "Add status",
                initial = myDisplayName.firstOrNull()?.uppercaseChar()?.toString() ?: "Y",
                ringColors = if (hasMyStories) listOf(SuccessMint, NeonCyan) else listOf(ObsidianOutline, ObsidianOutline),
                badgeText = null,
                badgeColor = SuccessMint,
                showPlus = true,
                onClick = {
                    if (myGroup != null && myGroup.stories.isNotEmpty()) onOpenStoryGroup(myGroup) else onAddStoryClick()
                },
                onPlusClick = onAddStoryClick,
                testTag = "strip_my_status_button"
            )
        }

        // Other users' 24h stories/statuses
        items(otherGroups, key = { "story_ring_${it.userId}" }) { group ->
            StoryAvatarBubble(
                label = group.authorName.substringBefore(' '),
                initial = group.authorName.firstOrNull()?.uppercaseChar()?.toString() ?: "S",
                ringColors = if (group.hasUnviewed) {
                    listOf(PulseCoral, ElectricViolet, NeonCyan)
                } else {
                    listOf(MistGray.copy(alpha = 0.45f), MistGray.copy(alpha = 0.45f))
                },
                badgeText = if (group.stories.size > 1) "${group.stories.size}" else null,
                badgeColor = NeonCyan,
                showPlus = false,
                onClick = { onOpenStoryGroup(group) },
                testTag = "strip_story_${group.userId}"
            )
        }
    }
}

@Composable
private fun StoryAvatarBubble(
    label: String,
    initial: String,
    ringColors: List<Color>,
    badgeText: String?,
    badgeColor: Color,
    showPlus: Boolean,
    centerIcon: androidx.compose.ui.graphics.vector.ImageVector? = null,
    onClick: () -> Unit,
    onPlusClick: (() -> Unit)? = null,
    testTag: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(66.dp)
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Box(modifier = Modifier.size(60.dp), contentAlignment = Alignment.Center) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(Brush.sweepGradient(ringColors))
                    .padding(2.5.dp)
                    .clip(CircleShape)
                    .background(ObsidianBlack)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(
                        if (centerIcon != null) {
                            Brush.linearGradient(listOf(PulseCoral, Color(0xFFFF5E7E)))
                        } else {
                            Brush.linearGradient(listOf(ObsidianElevated, ObsidianSurface))
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                if (centerIcon != null) {
                    Icon(centerIcon, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                } else {
                    Text(
                        text = initial,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (badgeText != null) {
                Surface(
                    shape = RoundedCornerShape(4.dp),
                    color = badgeColor,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .border(1.5.dp, ObsidianBlack, RoundedCornerShape(4.dp))
                ) {
                    Text(
                        text = badgeText,
                        color = if (badgeColor == NeonCyan) Color.Black else Color.White,
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            } else if (showPlus) {
                Surface(
                    shape = CircleShape,
                    color = SuccessMint,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(22.dp)
                        .border(2.dp, ObsidianBlack, CircleShape)
                        .clickable { (onPlusClick ?: onClick)() }
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Add, contentDescription = "Add status", tint = Color.Black, modifier = Modifier.size(14.dp))
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White.copy(alpha = 0.92f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center
        )
    }
}

@Composable
fun StoryViewerOverlay(
    group: StoryGroup,
    currentUserId: String,
    onClose: () -> Unit,
    onViewed: (StoryItem) -> Unit,
    onReact: (storyId: String, emoji: String) -> Unit,
    onDelete: (storyId: String) -> Unit,
    onReplyToStory: (StoryItem, String) -> Unit = { _, _ -> },
    onOpenGift: (StoryItem) -> Unit = {}
) {
    BackHandler(onBack = onClose)

    var currentIndex by remember(group.userId) { mutableIntStateOf(0) }
    val safeIndex = currentIndex.coerceIn(0, (group.stories.lastIndex).coerceAtLeast(0))
    val story = group.stories.getOrNull(safeIndex) ?: run {
        onClose()
        return
    }
    var replyDraft by remember { mutableStateOf("") }
    var isPaused by remember { mutableStateOf(false) }
    val progress = remember(story.id) { Animatable(0f) }

    LaunchedEffect(story.id) {
        onViewed(story)
        progress.snapTo(0f)
    }

    LaunchedEffect(story.id, isPaused) {
        if (!isPaused) {
            val remainingMs = ((1f - progress.value) * 6000f).toLong().coerceAtLeast(250L)
            progress.animateTo(1f, tween(remainingMs.toInt(), easing = LinearEasing))
            if (safeIndex < group.stories.lastIndex) {
                currentIndex = safeIndex + 1
            } else {
                onClose()
            }
        }
    }

    val startColor = remember(story.backgroundHex) { parseHexColor(story.backgroundHex, PulseCoral) }
    val endColor = remember(story.backgroundEndHex) { parseHexColor(story.backgroundEndHex, ElectricViolet) }
    val decodedBitmap = remember(story.mediaDataBase64) {
        if (story.mediaDataBase64.isBlank()) null
        else runCatching {
            val bytes = Base64.decode(story.mediaDataBase64, Base64.NO_WRAP)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        }.getOrNull()
    }
    val timeLabel = remember(story.createdAt) {
        if (story.createdAt <= 0L) "Just now"
        else SimpleDateFormat("h:mm a", Locale.getDefault()).format(Date(story.createdAt))
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(startColor, endColor)))
            .pointerInput(story.id, group.stories.size) {
                detectTapGestures(
                    onPress = {
                        isPaused = true
                        tryAwaitRelease()
                        isPaused = false
                    },
                    onTap = { offset ->
                        if (offset.x < size.width * 0.33f) {
                            if (safeIndex > 0) currentIndex = safeIndex - 1
                        } else {
                            if (safeIndex < group.stories.lastIndex) currentIndex = safeIndex + 1
                            else onClose()
                        }
                    }
                )
            }
    ) {
        when (story.mediaType) {
            "IMAGE" -> {
                if (decodedBitmap != null) {
                    Image(
                        bitmap = decodedBitmap.asImageBitmap(),
                        contentDescription = story.caption,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (story.mediaUrl.isNotBlank()) {
                    AsyncImage(
                        model = story.mediaUrl,
                        contentDescription = story.caption,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            "VIDEO" -> {
                if (story.mediaUrl.isNotBlank()) {
                    ReelVideoPlayer(
                        videoUrl = story.mediaUrl,
                        isActive = true,
                        isPausedByUser = isPaused,
                        isMuted = false,
                        accentColor = startColor,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
            else -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 28.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = story.caption.ifBlank { "Status update" },
                        style = MaterialTheme.typography.headlineMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                }
            }
        }

        // Top & bottom scrim for legibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.55f),
                        0.22f to Color.Transparent,
                        0.76f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.78f)
                    )
                )
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Segmented progress bars
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                group.stories.forEachIndexed { idx, _ ->
                    val segProgress = when {
                        idx < safeIndex -> 1f
                        idx == safeIndex -> progress.value
                        else -> 0f
                    }
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(3.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(Color.White.copy(alpha = 0.35f))
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(segProgress.coerceIn(0f, 1f))
                                .background(Color.White)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(SuccessMint, NeonCyan))),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = group.authorName.firstOrNull()?.uppercaseChar()?.toString() ?: "S",
                            color = Color.Black,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Column {
                        Text(
                            text = if (group.isMine) "My status" else group.authorName,
                            color = Color.White,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "$timeLabel • ${if (story.privacy == "CONTACTS") "Contacts" else "Public"}",
                            color = Color.White.copy(alpha = 0.8f),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (story.userId == currentUserId) {
                        IconButton(
                            onClick = {
                                onDelete(story.id)
                                if (group.stories.size <= 1) onClose()
                            },
                            modifier = Modifier.testTag("story_delete_button")
                        ) {
                            Icon(Icons.Outlined.DeleteOutline, contentDescription = "Delete status", tint = Color.White)
                        }
                    }
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("story_close_button")
                    ) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close status", tint = Color.White)
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .imePadding()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (story.mediaType != "TEXT" && story.caption.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = Color.Black.copy(alpha = 0.5f)
                ) {
                    Text(
                        text = story.caption,
                        color = Color.White,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    )
                }
            }

            if (story.userId == currentUserId) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.Black.copy(alpha = 0.55f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.Visibility, contentDescription = null, tint = SuccessMint, modifier = Modifier.size(16.dp))
                            Text(
                                text = "${story.viewerIds.size} views • ${story.totalReactions} reactions",
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    LiveAndStoriesCatalog.storyReactions.forEach { emoji ->
                        val count = story.reactions[emoji] ?: 0L
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.Black.copy(alpha = 0.48f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { onReact(story.id, emoji) }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(text = emoji, fontSize = 16.sp)
                                if (count > 0) {
                                    Text(text = count.toString(), color = Color.White, style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = replyDraft,
                        onValueChange = { if (it.length <= 200) replyDraft = it },
                        placeholder = { Text("Reply to status…", color = Color.White.copy(alpha = 0.72f)) },
                        singleLine = true,
                        shape = RoundedCornerShape(999.dp),
                        trailingIcon = {
                            if (replyDraft.isNotBlank()) {
                                IconButton(
                                    onClick = {
                                        val text = replyDraft.trim()
                                        replyDraft = ""
                                        onReplyToStory(story, text)
                                    }
                                ) {
                                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send reply", tint = SuccessMint)
                                }
                            }
                        },
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = Color.Black.copy(alpha = 0.55f),
                            unfocusedContainerColor = Color.Black.copy(alpha = 0.45f),
                            focusedBorderColor = SuccessMint,
                            unfocusedBorderColor = Color.White.copy(alpha = 0.3f),
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("story_reply_input")
                    )
                    Surface(
                        shape = CircleShape,
                        color = WarningAmber.copy(alpha = 0.28f),
                        modifier = Modifier
                            .size(48.dp)
                            .border(1.dp, WarningAmber.copy(alpha = 0.8f), CircleShape)
                            .clip(CircleShape)
                            .clickable { onOpenGift(story) }
                            .testTag("story_gift_button")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.CardGiftcard,
                                contentDescription = "Send gift",
                                tint = WarningAmber
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun CreateStoryScreen(
    isPublishing: Boolean,
    onClose: () -> Unit,
    onPublish: (
        mediaType: String,
        caption: String,
        backgroundHex: String,
        backgroundEndHex: String,
        privacy: String,
        imageUri: Uri?,
        videoUrl: String
    ) -> Unit
) {
    BackHandler(onBack = onClose)

    var mediaType by remember { mutableStateOf("TEXT") }
    var caption by remember { mutableStateOf("") }
    var selectedPreset by remember { mutableStateOf(LiveAndStoriesCatalog.storyGradients.first()) }
    var privacy by remember { mutableStateOf("PUBLIC") }
    var pickedImageUri by remember { mutableStateOf<Uri?>(null) }
    var pickedVideoUrl by remember { mutableStateOf(VibeReelCatalog.libraryVideoClips.first().videoUrl) }

    val imagePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedImageUri = uri
            mediaType = "IMAGE"
        }
    }

    val startColor = parseHexColor(selectedPreset.startHex, PulseCoral)
    val endColor = parseHexColor(selectedPreset.endHex, ElectricViolet)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(startColor, endColor)))
    ) {
        when (mediaType) {
            "IMAGE" -> pickedImageUri?.let { uri ->
                AsyncImage(
                    model = uri,
                    contentDescription = "Selected status photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
            "VIDEO" -> ReelVideoPlayer(
                videoUrl = pickedVideoUrl,
                isActive = true,
                isPausedByUser = false,
                isMuted = true,
                accentColor = startColor,
                modifier = Modifier.fillMaxSize()
            )
            else -> Unit
        }

        // Top controls
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .align(Alignment.TopCenter),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = onClose,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = mediaType == "TEXT",
                    onClick = { mediaType = "TEXT" },
                    leadingIcon = { Icon(Icons.Rounded.TextFields, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Text") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color.White.copy(alpha = 0.25f),
                        selectedLabelColor = Color.White,
                        selectedLeadingIconColor = Color.White,
                        containerColor = Color.Black.copy(alpha = 0.4f),
                        labelColor = Color.White
                    )
                )
                FilterChip(
                    selected = mediaType == "IMAGE",
                    onClick = {
                        imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    leadingIcon = { Icon(Icons.Rounded.Image, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Photo") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color.White.copy(alpha = 0.25f),
                        selectedLabelColor = Color.White,
                        selectedLeadingIconColor = Color.White,
                        containerColor = Color.Black.copy(alpha = 0.4f),
                        labelColor = Color.White
                    )
                )
                FilterChip(
                    selected = mediaType == "VIDEO",
                    onClick = { mediaType = "VIDEO" },
                    leadingIcon = { Icon(Icons.Rounded.Videocam, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Video") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = Color.White.copy(alpha = 0.25f),
                        selectedLabelColor = Color.White,
                        selectedLeadingIconColor = Color.White,
                        containerColor = Color.Black.copy(alpha = 0.4f),
                        labelColor = Color.White
                    )
                )
            }
        }

        // Center Text Preview
        if (mediaType == "TEXT") {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = caption.ifBlank { "Type your 24h status…" },
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White.copy(alpha = if (caption.isBlank()) 0.6f else 1f),
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
            }
        }

        // Bottom Composer Controls
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .imePadding()
                .background(Color.Black.copy(alpha = 0.52f))
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (mediaType == "TEXT") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(LiveAndStoriesCatalog.storyGradients, key = { it.id }) { preset ->
                        val selected = preset.id == selectedPreset.id
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        listOf(parseHexColor(preset.startHex), parseHexColor(preset.endHex))
                                    )
                                )
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) Color.White else Color.White.copy(alpha = 0.35f),
                                    shape = CircleShape
                                )
                                .clickable { selectedPreset = preset }
                        )
                    }
                }
            } else if (mediaType == "VIDEO") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(VibeReelCatalog.libraryVideoClips, key = { it.id }) { clip ->
                        FilterChip(
                            selected = pickedVideoUrl == clip.videoUrl,
                            onClick = { pickedVideoUrl = clip.videoUrl },
                            label = { Text(clip.label, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonCyan.copy(alpha = 0.28f),
                                selectedLabelColor = Color.White,
                                containerColor = ObsidianSurface,
                                labelColor = MistGray
                            )
                        )
                    }
                }
            }

            OutlinedTextField(
                value = caption,
                onValueChange = { if (it.length <= 300) caption = it },
                placeholder = { Text(if (mediaType == "TEXT") "Write your status…" else "Add a caption…", color = MistGray) },
                maxLines = 3,
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = ObsidianSurface.copy(alpha = 0.9f),
                    unfocusedContainerColor = ObsidianSurface.copy(alpha = 0.85f),
                    focusedBorderColor = SuccessMint,
                    unfocusedBorderColor = ObsidianOutline,
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("create_story_caption_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = privacy == "PUBLIC",
                        onClick = { privacy = "PUBLIC" },
                        label = { Text("Public") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = SuccessMint.copy(alpha = 0.24f),
                            selectedLabelColor = SuccessMint,
                            containerColor = ObsidianElevated,
                            labelColor = MistGray
                        )
                    )
                    FilterChip(
                        selected = privacy == "CONTACTS",
                        onClick = { privacy = "CONTACTS" },
                        label = { Text("Contacts") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NeonCyan.copy(alpha = 0.24f),
                            selectedLabelColor = NeonCyan,
                            containerColor = ObsidianElevated,
                            labelColor = MistGray
                        )
                    )
                }

                Button(
                    onClick = {
                        onPublish(
                            mediaType,
                            caption,
                            selectedPreset.startHex,
                            selectedPreset.endHex,
                            privacy,
                            pickedImageUri,
                            if (mediaType == "VIDEO") pickedVideoUrl else ""
                        )
                    },
                    enabled = !isPublishing && (mediaType != "TEXT" || caption.isNotBlank()) && (mediaType != "IMAGE" || pickedImageUri != null),
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessMint),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier.testTag("publish_story_button")
                ) {
                    Text(
                        text = if (isPublishing) "Posting…" else "Post Status",
                        color = Color.Black,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
