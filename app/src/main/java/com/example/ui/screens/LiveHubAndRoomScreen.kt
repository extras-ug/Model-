package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Cameraswitch
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VideocamOff
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.data.model.LiveAndStoriesCatalog
import com.example.data.model.LiveComment
import com.example.data.model.LiveGiftOption
import com.example.data.model.LiveStream
import com.example.data.model.VibeReelCatalog
import com.example.ui.components.LiveCameraStagePreview
import com.example.ui.components.ReelVideoPlayer
import com.example.ui.components.formatCompactCount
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
import java.util.UUID
import kotlin.math.roundToInt
import kotlin.random.Random
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class FloatingHeart(
    val id: String,
    val color: Color,
    val xOffsetDp: Float
)

@Composable
fun LiveHubAndRoomScreen(
    streams: List<LiveStream>,
    activeComments: List<LiveComment>,
    hostStream: LiveStream?,
    currentUserId: String,
    myDisplayName: String,
    myHandle: String,
    isStartingLive: Boolean,
    initialStreamId: String? = null,
    startInGoLiveSetup: Boolean = false,
    onClose: () -> Unit,
    onJoinStream: (LiveStream) -> Unit,
    onLeaveStream: () -> Unit,
    onStartLive: (title: String, category: String, accentHex: String, stageVideoUrl: String) -> Unit,
    onEndHostLive: () -> Unit,
    onToggleHostControls: (isMuted: Boolean, isCameraOn: Boolean) -> Unit,
    onSendComment: (streamId: String, text: String) -> Unit,
    onSendLikeBurst: (streamId: String, count: Int) -> Unit,
    onSendGift: (streamId: String, gift: LiveGiftOption) -> Unit,
    onOpenGiftSheet: (stream: LiveStream, initialTab: Int) -> Unit = { _, _ -> },
    onMessageHost: (stream: LiveStream) -> Unit = {},
    onOpenMessages: () -> Unit = {}
) {
    var showGoLiveSetup by remember(startInGoLiveSetup) { mutableStateOf(startInGoLiveSetup) }

    BackHandler {
        when {
            hostStream != null -> onEndHostLive()
            showGoLiveSetup -> showGoLiveSetup = false
            else -> {
                onLeaveStream()
                onClose()
            }
        }
    }

    when {
        hostStream != null -> {
            val liveSynced = streams.firstOrNull { it.id == hostStream.id } ?: hostStream
            LiveStageRoom(
                stream = liveSynced,
                comments = activeComments,
                isHost = true,
                currentUserId = currentUserId,
                onClose = onEndHostLive,
                onToggleHostControls = onToggleHostControls,
                onSendComment = { text -> onSendComment(liveSynced.id, text) },
                onSendLikeBurst = { count -> onSendLikeBurst(liveSynced.id, count) },
                onSendGift = { gift -> onSendGift(liveSynced.id, gift) },
                onOpenGiftSheet = { tab -> onOpenGiftSheet(liveSynced, tab) },
                onMessageHost = { onOpenMessages() },
                onOpenGoLive = {}
            )
        }

        showGoLiveSetup -> {
            GoLiveSetupScreen(
                hostName = myDisplayName,
                isStarting = isStartingLive,
                onBack = {
                    showGoLiveSetup = false
                    if (startInGoLiveSetup && streams.isEmpty()) onClose()
                },
                onGoLive = { title, category, accentHex, stageUrl ->
                    showGoLiveSetup = false
                    onStartLive(title, category, accentHex, stageUrl)
                }
            )
        }

        streams.isEmpty() -> {
            EmptyLiveHubScreen(
                onClose = onClose,
                onGoLive = { showGoLiveSetup = true }
            )
        }

        else -> {
            val startIndex = remember(initialStreamId, streams.size) {
                if (initialStreamId == null) 0
                else streams.indexOfFirst { it.id == initialStreamId }.coerceAtLeast(0)
            }
            val pagerState = rememberPagerState(initialPage = startIndex, pageCount = { streams.size })

            LaunchedEffect(pagerState.settledPage, streams) {
                streams.getOrNull(pagerState.settledPage)?.let(onJoinStream)
            }
            DisposableEffect(Unit) {
                onDispose { onLeaveStream() }
            }

            VerticalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxSize()
                    .background(ObsidianBlack)
                    .testTag("live_vertical_pager")
            ) { page ->
                val stream = streams[page]
                val isCurrent = pagerState.settledPage == page
                LiveStageRoom(
                    stream = stream,
                    comments = if (isCurrent) activeComments else emptyList(),
                    isHost = stream.hostUid == currentUserId,
                    currentUserId = currentUserId,
                    onClose = {
                        onLeaveStream()
                        onClose()
                    },
                    onToggleHostControls = onToggleHostControls,
                    onSendComment = { text -> onSendComment(stream.id, text) },
                    onSendLikeBurst = { count -> onSendLikeBurst(stream.id, count) },
                    onSendGift = { gift -> onSendGift(stream.id, gift) },
                    onOpenGiftSheet = { tab -> onOpenGiftSheet(stream, tab) },
                    onMessageHost = {
                        if (stream.hostUid == currentUserId) onOpenMessages()
                        else onMessageHost(stream)
                    },
                    onOpenGoLive = { showGoLiveSetup = true }
                )
            }
        }
    }
}

@Composable
private fun EmptyLiveHubScreen(
    onClose: () -> Unit,
    onGoLive: () -> Unit
) {
    val pulse by rememberInfiniteTransition(label = "live_empty_pulse").animateFloat(
        initialValue = 0.94f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(tween(900, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "live_empty_scale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF2B0814), ObsidianBlack, Color(0xFF0A1624))
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        IconButton(
            onClick = onClose,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(12.dp)
                .size(48.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.12f))
                .testTag("live_close_button")
        ) {
            Icon(Icons.Rounded.Close, contentDescription = "Close LIVE", tint = Color.White)
        }

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .scale(pulse)
                    .clip(CircleShape)
                    .background(PulseCoral.copy(alpha = 0.22f))
                    .border(2.dp, PulseCoral, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.LiveTv,
                    contentDescription = null,
                    tint = PulseCoral,
                    modifier = Modifier.size(42.dp)
                )
            }
            Text(
                text = "Go LIVE on VibeReel",
                style = MaterialTheme.typography.headlineSmall,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "No one is streaming right now. Start a live broadcast with real-time chat, hearts, and virtual gifts.",
                style = MaterialTheme.typography.bodyMedium,
                color = MistGray,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Button(
                onClick = onGoLive,
                colors = ButtonDefaults.buttonColors(containerColor = PulseCoral),
                shape = RoundedCornerShape(999.dp),
                contentPadding = PaddingValues(horizontal = 28.dp, vertical = 14.dp),
                modifier = Modifier.testTag("live_empty_go_live_button")
            ) {
                Icon(Icons.Rounded.RadioButtonChecked, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Go LIVE Now", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun GoLiveSetupScreen(
    hostName: String,
    isStarting: Boolean,
    onBack: () -> Unit,
    onGoLive: (title: String, category: String, accentHex: String, stageVideoUrl: String) -> Unit
) {
    val context = LocalContext.current
    var title by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf(LiveAndStoriesCatalog.liveCategories.first()) }
    var useFrontCamera by remember { mutableStateOf(true) }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { perms ->
        hasCameraPermission = perms[Manifest.permission.CAMERA] == true
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            permLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        if (hasCameraPermission) {
            LiveCameraStagePreview(
                useFrontCamera = useFrontCamera,
                accentColor = PulseCoral,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Brush.verticalGradient(listOf(Color(0xFF3A0B1B), ObsidianBlack, Color(0xFF0A1D2B))))
            )
        }

        // Scrim for legibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Black.copy(alpha = 0.55f),
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.85f)
                        )
                    )
                )
        )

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
                onClick = onBack,
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Cancel", tint = Color.White)
            }
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = PulseCoral
            ) {
                Text(
                    text = "LIVE",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                )
            }
            IconButton(
                onClick = { useFrontCamera = !useFrontCamera },
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.45f))
            ) {
                Icon(Icons.Rounded.Cameraswitch, contentDescription = "Flip camera", tint = Color.White)
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .imePadding()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = ObsidianSurface.copy(alpha = 0.88f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ObsidianOutline, RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Add a title to go LIVE",
                        style = MaterialTheme.typography.titleSmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = title,
                        onValueChange = { if (it.length <= 100) title = it },
                        placeholder = { Text("Live with ${hostName.ifBlank { "me" }}…", color = MistGray) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = PulseCoral,
                            unfocusedBorderColor = ObsidianOutline,
                            focusedTextColor = Color.White,
                            unfocusedTextColor = Color.White,
                            focusedContainerColor = ObsidianElevated,
                            unfocusedContainerColor = ObsidianElevated
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("go_live_title_input")
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(LiveAndStoriesCatalog.liveCategories) { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                label = { Text(cat, maxLines = 1) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = PulseCoral.copy(alpha = 0.28f),
                                    selectedLabelColor = Color.White,
                                    containerColor = ObsidianElevated,
                                    labelColor = MistGray
                                )
                            )
                        }
                    }
                }
            }

            Button(
                onClick = {
                    val sampleStageUrl = VibeReelCatalog.libraryVideoClips.random().videoUrl
                    onGoLive(
                        title.trim().ifBlank { "LIVE • $selectedCategory" },
                        selectedCategory,
                        "#FF2D55",
                        sampleStageUrl
                    )
                },
                enabled = !isStarting,
                colors = ButtonDefaults.buttonColors(containerColor = PulseCoral),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
                    .testTag("confirm_go_live_button")
            ) {
                Icon(Icons.Rounded.RadioButtonChecked, contentDescription = null, tint = Color.White)
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = if (isStarting) "Starting LIVE…" else "Go LIVE",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LiveStageRoom(
    stream: LiveStream,
    comments: List<LiveComment>,
    isHost: Boolean,
    currentUserId: String,
    onClose: () -> Unit,
    onToggleHostControls: (isMuted: Boolean, isCameraOn: Boolean) -> Unit,
    onSendComment: (String) -> Unit,
    onSendLikeBurst: (Int) -> Unit,
    onSendGift: (LiveGiftOption) -> Unit,
    onOpenGiftSheet: (initialTab: Int) -> Unit = {},
    onMessageHost: () -> Unit = {},
    onOpenGoLive: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val commentsListState = rememberLazyListState()
    var commentDraft by remember { mutableStateOf("") }
    var useFrontCamera by remember { mutableStateOf(true) }
    var elapsedSec by remember(stream.id) { mutableLongStateOf(0L) }
    var tapBuffer by remember(stream.id) { mutableIntStateOf(0) }
    val floatingHearts = remember { mutableStateListOf<FloatingHeart>() }

    val accent = remember(stream.accentColorHex) { parseHexColor(stream.accentColorHex, PulseCoral) }
    val hasCameraPermission = remember {
        ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    }

    LaunchedEffect(stream.id) {
        while (true) {
            delay(1000L)
            elapsedSec++
        }
    }

    LaunchedEffect(comments.size) {
        if (comments.isNotEmpty()) {
            commentsListState.animateScrollToItem(comments.lastIndex)
        }
    }

    // Batch heart taps so Firestore writes stay lightweight
    LaunchedEffect(tapBuffer) {
        if (tapBuffer > 0) {
            delay(650L)
            val count = tapBuffer
            tapBuffer = 0
            onSendLikeBurst(count)
        }
    }

    val spawnHeart = {
        val colors = listOf(PulseCoral, NeonCyan, WarningAmber, ElectricViolet, SuccessMint)
        val heart = FloatingHeart(
            id = UUID.randomUUID().toString(),
            color = colors.random(),
            xOffsetDp = Random.nextInt(-28, 12).toFloat()
        )
        floatingHearts.add(heart)
        if (floatingHearts.size > 16) floatingHearts.removeAt(0)
        tapBuffer++
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .pointerInput(stream.id) {
                detectTapGestures(
                    onDoubleTap = {
                        repeat(3) { spawnHeart() }
                    }
                )
            }
    ) {
        // Stage Background
        if (isHost && stream.isCameraOn && hasCameraPermission) {
            LiveCameraStagePreview(
                useFrontCamera = useFrontCamera,
                accentColor = accent,
                modifier = Modifier.fillMaxSize()
            )
        } else if (!isHost && stream.stageVideoUrl.isNotBlank()) {
            ReelVideoPlayer(
                videoUrl = stream.stageVideoUrl,
                isActive = true,
                isPausedByUser = false,
                isMuted = stream.isMuted,
                accentColor = accent,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(accent.copy(alpha = 0.55f), ObsidianBlack, Color(0xFF0C1829))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(
                        modifier = Modifier
                            .size(96.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(PulseCoral, NeonCyan)))
                            .border(3.dp, Color.White, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stream.hostName.firstOrNull()?.uppercaseChar()?.toString() ?: "L",
                            style = MaterialTheme.typography.headlineLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = if (stream.isCameraOn) stream.hostName else "Camera off • Audio LIVE",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        // Top & Bottom Gradients
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.62f),
                        0.28f to Color.Transparent,
                        0.58f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.86f)
                    )
                )
        )

        // Top Header Bar (Host info + LIVE badge + Viewer count + Close)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .align(Alignment.TopCenter),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color.Black.copy(alpha = 0.48f),
                modifier = Modifier
                    .border(1.dp, PulseCoral.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                    .clip(RoundedCornerShape(999.dp))
                    .clickable(onClick = onMessageHost)
                    .testTag("live_host_profile_chip")
            ) {
                Row(
                    modifier = Modifier.padding(start = 4.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(PulseCoral, ElectricViolet)))
                            .border(1.5.dp, PulseCoral, CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = stream.hostName.firstOrNull()?.uppercaseChar()?.toString() ?: "H",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    Column {
                        Text(
                            text = stream.hostName,
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${formatCompactCount(stream.likesCount + tapBuffer)} likes • ${stream.category}",
                            color = MistGray,
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (!isHost) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = PulseCoral.copy(alpha = 0.9f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onOpenGoLive)
                            .testTag("live_go_live_top_button")
                    ) {
                        Text(
                            text = "Go LIVE",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.52f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Visibility,
                            contentDescription = "Viewers",
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = formatCompactCount(stream.viewerCount),
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(if (isHost) PulseCoral else Color.Black.copy(alpha = 0.52f))
                        .testTag("live_close_room_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = if (isHost) "End LIVE" else "Leave LIVE",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Pulsing LIVE Badge + Title + Timer
        Row(
            modifier = Modifier
                .align(Alignment.TopStart)
                .statusBarsPadding()
                .padding(top = 60.dp, start = 14.dp, end = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PulsingLiveBadge(elapsedSec = elapsedSec, showTimer = isHost)
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = Color.Black.copy(alpha = 0.5f),
                modifier = Modifier
                    .border(1.dp, WarningAmber.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                    .clip(RoundedCornerShape(999.dp))
                    .clickable { onOpenGiftSheet(1) }
                    .testTag("live_leaderboard_pill")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(text = "🎁", fontSize = 11.sp)
                    Text(
                        text = formatCompactCount(stream.giftsCount),
                        color = WarningAmber,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (stream.title.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = Color.Black.copy(alpha = 0.45f)
                ) {
                    Text(
                        text = stream.title,
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }
        }

        // Floating Hearts Column (Right Edge)
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 20.dp, bottom = 92.dp)
                .width(72.dp)
                .height(260.dp)
        ) {
            floatingHearts.forEach { heart ->
                FloatingHeartBubble(
                    heart = heart,
                    onFinished = { floatingHearts.removeAll { it.id == heart.id } }
                )
            }
        }

        // Bottom Live Comments + Composer + Actions
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LazyColumn(
                state = commentsListState,
                modifier = Modifier
                    .fillMaxWidth(0.84f)
                    .heightIn(max = 220.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(comments, key = { it.id }) { comment ->
                    LiveCommentPill(comment = comment)
                }
            }

            if (isHost) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LiveHostIconChip(
                            icon = if (stream.isMuted) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                            tint = if (stream.isMuted) WarningAmber else Color.White,
                            contentDescription = "Toggle mic",
                            onClick = { onToggleHostControls(!stream.isMuted, stream.isCameraOn) }
                        )
                        LiveHostIconChip(
                            icon = if (stream.isCameraOn) Icons.Rounded.Videocam else Icons.Rounded.VideocamOff,
                            tint = if (stream.isCameraOn) Color.White else WarningAmber,
                            contentDescription = "Toggle camera",
                            onClick = { onToggleHostControls(stream.isMuted, !stream.isCameraOn) }
                        )
                        LiveHostIconChip(
                            icon = Icons.Rounded.Cameraswitch,
                            tint = NeonCyan,
                            contentDescription = "Flip camera",
                            onClick = { useFrontCamera = !useFrontCamera }
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = PulseCoral,
                        modifier = Modifier
                            .clip(RoundedCornerShape(999.dp))
                            .clickable(onClick = onClose)
                            .testTag("live_host_end_button")
                    ) {
                        Text(
                            text = "End LIVE",
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = commentDraft,
                    onValueChange = { if (it.length <= 200) commentDraft = it },
                    placeholder = {
                        Text(
                            text = "Message on LIVE…",
                            color = Color.White.copy(alpha = 0.72f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(999.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            val text = commentDraft.trim()
                            if (text.isNotEmpty()) {
                                commentDraft = ""
                                onSendComment(text)
                            }
                        }
                    ),
                    trailingIcon = {
                        if (commentDraft.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    val text = commentDraft.trim()
                                    commentDraft = ""
                                    onSendComment(text)
                                },
                                modifier = Modifier.testTag("live_send_comment_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = "Send live message", tint = SuccessMint)
                            }
                        }
                    },
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.Black.copy(alpha = 0.5f),
                        unfocusedContainerColor = Color.Black.copy(alpha = 0.42f),
                        focusedBorderColor = NeonCyan,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.25f),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("live_comment_input")
                )

                Surface(
                    shape = CircleShape,
                    color = SuccessMint.copy(alpha = 0.24f),
                    modifier = Modifier
                        .size(48.dp)
                        .border(1.dp, SuccessMint.copy(alpha = 0.8f), CircleShape)
                        .clip(CircleShape)
                        .clickable(onClick = onMessageHost)
                        .testTag("live_direct_message_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.ChatBubble,
                            contentDescription = if (isHost) "Open messages" else "Message host",
                            tint = SuccessMint,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = WarningAmber.copy(alpha = 0.24f),
                    modifier = Modifier
                        .size(48.dp)
                        .border(1.dp, WarningAmber.copy(alpha = 0.7f), CircleShape)
                        .clip(CircleShape)
                        .clickable { onOpenGiftSheet(0) }
                        .testTag("live_gift_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.CardGiftcard, contentDescription = "Send gift", tint = WarningAmber)
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = PulseCoral.copy(alpha = 0.28f),
                    modifier = Modifier
                        .size(48.dp)
                        .border(1.dp, PulseCoral.copy(alpha = 0.85f), CircleShape)
                        .clip(CircleShape)
                        .clickable { spawnHeart() }
                        .testTag("live_heart_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Favorite, contentDescription = "Send heart", tint = PulseCoral)
                    }
                }
            }
        }
    }
}

@Composable
private fun PulsingLiveBadge(elapsedSec: Long, showTimer: Boolean) {
    val alpha by rememberInfiniteTransition(label = "live_dot").animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "live_dot_alpha"
    )
    Surface(shape = RoundedCornerShape(6.dp), color = PulseCoral) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .alpha(alpha)
                    .clip(CircleShape)
                    .background(Color.White)
            )
            Text(
                text = if (showTimer) {
                    val m = elapsedSec / 60
                    val s = elapsedSec % 60
                    "LIVE %02d:%02d".format(m, s)
                } else "LIVE",
                color = Color.White,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun LiveCommentPill(comment: LiveComment) {
    val isGift = comment.kind == "GIFT"
    val isSystem = comment.kind == "SYSTEM" || comment.kind == "JOIN"
    val bg = when {
        isGift -> PulseCoral.copy(alpha = 0.36f)
        isSystem -> NeonCyan.copy(alpha = 0.16f)
        else -> Color.Black.copy(alpha = 0.42f)
    }
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = bg,
        modifier = if (isGift) Modifier.border(1.dp, WarningAmber.copy(alpha = 0.7f), RoundedCornerShape(14.dp)) else Modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (isGift && comment.giftIcon.isNotBlank()) {
                Text(text = comment.giftIcon, fontSize = 15.sp)
            }
            Text(
                text = "${comment.senderName}: ${comment.text}",
                style = MaterialTheme.typography.labelMedium,
                color = if (isGift) Color.White else if (isSystem) NeonCyan else Color.White.copy(alpha = 0.94f),
                fontWeight = if (isGift) FontWeight.Bold else FontWeight.Normal,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun LiveHostIconChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    contentDescription: String,
    onClick: () -> Unit
) {
    Surface(
        shape = CircleShape,
        color = Color.Black.copy(alpha = 0.5f),
        modifier = Modifier
            .size(44.dp)
            .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
            .clip(CircleShape)
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, contentDescription = contentDescription, tint = tint, modifier = Modifier.size(20.dp))
        }
    }
}

@Composable
private fun FloatingHeartBubble(
    heart: FloatingHeart,
    onFinished: () -> Unit
) {
    val progress = remember(heart.id) { Animatable(0f) }
    LaunchedEffect(heart.id) {
        progress.animateTo(1f, tween(durationMillis = 1600, easing = LinearEasing))
        onFinished()
    }
    val yOffset = (-220f * progress.value).roundToInt()
    val alpha = (1f - progress.value).coerceIn(0f, 1f)
    val scale = (0.7f + 0.5f * kotlin.math.sin(progress.value * Math.PI).toFloat())

    Icon(
        imageVector = Icons.Rounded.Favorite,
        contentDescription = null,
        tint = heart.color,
        modifier = Modifier
            .offset { IntOffset(heart.xOffsetDp.dp.roundToPx(), yOffset.dp.roundToPx() + 210.dp.roundToPx()) }
            .scale(scale)
            .alpha(alpha)
            .size(28.dp)
    )
}
