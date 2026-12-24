package com.example.ui.screens

import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AdCampaign
import com.example.data.model.FeedMode
import com.example.data.model.LiveStream
import com.example.data.model.Reel
import com.example.data.model.UiState
import com.example.ui.components.AdAudioEqualizerBars
import com.example.ui.components.ReelVideoPlayer
import com.example.ui.components.SpinningSoundDisc
import com.example.ui.components.formatCompactCount
import com.example.ui.components.parseHexColor
import com.example.ui.components.rememberAdAudioController
import com.example.ui.theme.MistGray
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.creatorFollowKey
import kotlin.math.roundToInt

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FeedScreen(
    reelsState: UiState<List<Reel>>,
    feedMode: FeedMode,
    likedReelIds: Set<String>,
    savedReelIds: Set<String>,
    followingIds: Set<String>,
    promotedReelIds: Set<String> = emptySet(),
    adCampaigns: List<AdCampaign> = emptyList(),
    isMuted: Boolean,
    initialReelId: String? = null,
    isOverlayViewer: Boolean = false,
    onBackOverlay: (() -> Unit)? = null,
    onSelectFeedMode: (FeedMode) -> Unit,
    onOpenDiscover: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleLike: (Reel, Boolean) -> Unit,
    onOpenComments: (Reel) -> Unit,
    onToggleBookmark: (Reel) -> Unit,
    onToggleFollow: (Reel) -> Unit,
    onRecordShare: (Reel) -> Unit,
    onOpenSound: (String) -> Unit,
    onOpenCreator: (Reel) -> Unit,
    onTapHashtag: (String) -> Unit,
    onRecordAdImpression: (String) -> Unit = {},
    onRecordAdClick: (String) -> Unit = {},
    onOpenAdReel: (Reel) -> Unit = {},
    onOpenAdsManager: () -> Unit = {},
    unreadInboxCount: Int = 0,
    onOpenInbox: () -> Unit = {},
    unreadMessagesCount: Int = 0,
    onOpenMessages: () -> Unit = onOpenInbox,
    activeLiveCount: Int = 0,
    activeLiveStreams: List<LiveStream> = emptyList(),
    hasUnviewedStories: Boolean = false,
    onOpenLive: () -> Unit = {},
    onOpenLiveStream: (LiveStream) -> Unit = { onOpenLive() },
    onMessageLiveHost: (LiveStream) -> Unit = {},
    onGiftLiveHost: (LiveStream) -> Unit = {},
    onOpenStories: () -> Unit = {},
    onOpenGift: (Reel) -> Unit = {}
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
    ) {
        when (reelsState) {
            is UiState.Loading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = PulseCoral)
                }
            }

            is UiState.Error -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = reelsState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center
                    )
                }
            }

            is UiState.Success -> {
                val allReels = reelsState.data
                val displayedReels = remember(allReels, feedMode, followingIds, isOverlayViewer) {
                    if (isOverlayViewer || feedMode == FeedMode.FOR_YOU) {
                        allReels
                    } else {
                        allReels.filter { followingIds.contains(it.creatorFollowKey()) }
                    }
                }

                if (displayedReels.isEmpty() && activeLiveStreams.isEmpty()) {
                    FeedEmptyState(
                        isFollowingEmpty = feedMode == FeedMode.FOLLOWING && !isOverlayViewer,
                        onSwitchToForYou = { onSelectFeedMode(FeedMode.FOR_YOU) }
                    )
                } else {
                    val activeCampaigns = remember(adCampaigns) {
                        adCampaigns.filter { it.status == "ACTIVE" }.ifEmpty { adCampaigns }
                    }
                    val reelsById = remember(allReels) { allReels.associateBy { it.id } }

                    val isInfinite = !isOverlayViewer
                    val virtualCount = if (isInfinite) Int.MAX_VALUE else displayedReels.size
                    val initialReelIndex = remember(initialReelId, displayedReels) {
                        if (initialReelId == null || displayedReels.isEmpty()) 0
                        else displayedReels.indexOfFirst { it.id == initialReelId }.coerceAtLeast(0)
                    }
                    val startIndex = remember(initialReelId, isInfinite, displayedReels.size) {
                        if (isInfinite && displayedReels.isNotEmpty()) {
                            resolveInfiniteStartPage(displayedReels.size, initialReelIndex)
                        } else if (isInfinite) {
                            (Int.MAX_VALUE / 2)
                        } else {
                            initialReelIndex
                        }
                    }
                    val pagerState = rememberPagerState(
                        initialPage = startIndex,
                        pageCount = { virtualCount }
                    )

                    VerticalPager(
                        state = pagerState,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("feed_vertical_pager"),
                        beyondViewportPageCount = 1
                    ) { page ->
                        val isCurrentPage = pagerState.settledPage == page
                        val slot = if (isInfinite) {
                            resolveFeedSlotWithLives(
                                page = page,
                                displayedReels = displayedReels,
                                allReelsById = reelsById,
                                activeCampaigns = activeCampaigns,
                                activeLiveStreams = activeLiveStreams
                            )
                        } else {
                            val idx = page.coerceIn(0, displayedReels.lastIndex)
                            FeedSlot.ReelEntry(reel = displayedReels[idx], reelNumber = idx + 1)
                        }
                        when (slot) {
                            is FeedSlot.ReelEntry -> {
                                val reel = slot.reel
                                ReelPageItem(
                                    reel = reel,
                                    isActive = isCurrentPage,
                                    isLiked = likedReelIds.contains(reel.id),
                                    isSaved = savedReelIds.contains(reel.id),
                                    isFollowing = followingIds.contains(reel.creatorFollowKey()),
                                    isPromoted = promotedReelIds.contains(reel.id),
                                    isMuted = isMuted,
                                    onToggleLike = { onlyIfNotLiked -> onToggleLike(reel, onlyIfNotLiked) },
                                    onOpenComments = { onOpenComments(reel) },
                                    onToggleBookmark = { onToggleBookmark(reel) },
                                    onToggleFollow = { onToggleFollow(reel) },
                                    onRecordShare = { onRecordShare(reel) },
                                    onOpenSound = { onOpenSound(reel.soundTitle) },
                                    onOpenCreator = { onOpenCreator(reel) },
                                    onTapHashtag = onTapHashtag,
                                    onOpenGift = { onOpenGift(reel) }
                                )
                            }

                            is FeedSlot.LiveEntry -> {
                                LivePreviewPageItem(
                                    stream = slot.stream,
                                    isActive = isCurrentPage,
                                    isMuted = isMuted,
                                    onWatchLive = { onOpenLiveStream(slot.stream) },
                                    onMessageHost = { onMessageLiveHost(slot.stream) },
                                    onGiftHost = { onGiftLiveHost(slot.stream) }
                                )
                            }

                            is FeedSlot.AdBreak -> {
                                LaunchedEffect(isCurrentPage, slot.slotId) {
                                    if (isCurrentPage && !slot.campaign.id.startsWith("featured_")) {
                                        onRecordAdImpression(slot.campaign.id)
                                    }
                                }
                                AdBreakPageItem(
                                    adBreak = slot,
                                    isActive = isCurrentPage,
                                    isMuted = isMuted,
                                    onToggleMute = onToggleMute,
                                    onCtaClick = {
                                        if (!slot.campaign.id.startsWith("featured_")) {
                                            onRecordAdClick(slot.campaign.id)
                                        }
                                        onOpenAdReel(slot.linkedReel)
                                    },
                                    onOpenAdsManager = onOpenAdsManager
                                )
                            }
                        }
                    }
                }
            }
        }

        // Top Floating Navigation Overlay
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .align(Alignment.TopCenter),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!isOverlayViewer) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    // TikTok-style LIVE entry pill
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = if (activeLiveCount > 0) PulseCoral.copy(alpha = 0.88f) else ObsidianBlack.copy(alpha = 0.62f),
                        modifier = Modifier
                            .border(1.dp, PulseCoral.copy(alpha = 0.85f), RoundedCornerShape(22.dp))
                            .clip(RoundedCornerShape(22.dp))
                            .clickable(onClick = onOpenLive)
                            .minimumInteractiveComponentSize()
                            .testTag("feed_live_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RadioButtonChecked,
                                contentDescription = "LIVE",
                                tint = if (activeLiveCount > 0) Color.White else PulseCoral,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (activeLiveCount > 0) "LIVE $activeLiveCount" else "LIVE",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }
                    }

                    // Messages pill
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = ObsidianBlack.copy(alpha = 0.62f),
                        modifier = Modifier
                            .border(1.dp, SuccessMint.copy(alpha = 0.65f), RoundedCornerShape(22.dp))
                            .clip(RoundedCornerShape(22.dp))
                            .clickable(onClick = onOpenMessages)
                            .minimumInteractiveComponentSize()
                            .testTag("feed_messages_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ChatBubble,
                                contentDescription = "Messaging",
                                tint = SuccessMint,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Messages",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                            val badgeCountText = if (unreadMessagesCount > 99) "99+" else unreadMessagesCount.toString()
                            val hasUnread = unreadMessagesCount > 0
                            Surface(
                                shape = CircleShape,
                                color = if (hasUnread) SuccessMint else Color.White.copy(alpha = 0.14f),
                                modifier = Modifier.testTag("feed_messages_count_badge")
                            ) {
                                Text(
                                    text = badgeCountText,
                                    color = if (hasUnread) Color.Black else Color.White.copy(alpha = 0.9f),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    // Status / Stories quick pill
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = ObsidianBlack.copy(alpha = 0.62f),
                        modifier = Modifier
                            .border(
                                1.dp,
                                if (hasUnviewedStories) NeonCyan else NeonCyan.copy(alpha = 0.55f),
                                RoundedCornerShape(22.dp)
                            )
                            .clip(RoundedCornerShape(22.dp))
                            .clickable(onClick = onOpenStories)
                            .minimumInteractiveComponentSize()
                            .testTag("feed_stories_button")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoStories,
                                contentDescription = "Status and Stories",
                                tint = NeonCyan,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Status",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                            if (hasUnviewedStories) {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .clip(CircleShape)
                                        .background(PulseCoral)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (isOverlayViewer && onBackOverlay != null) {
                    IconButton(
                        onClick = onBackOverlay,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(ObsidianBlack.copy(alpha = 0.45f))
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.weight(1f))
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = onOpenDiscover,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(ObsidianBlack.copy(alpha = 0.35f))
                            .testTag("feed_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = stringResource(R.string.tab_discover),
                            tint = Color.White
                        )
                    }
                }
            }

            if (!isOverlayViewer && activeLiveStreams.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("feed_live_people_strip"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(activeLiveStreams, key = { it.id }) { stream ->
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = ObsidianBlack.copy(alpha = 0.68f),
                            modifier = Modifier
                                .border(1.5.dp, PulseCoral, RoundedCornerShape(999.dp))
                                .clip(RoundedCornerShape(999.dp))
                                .clickable { onOpenLiveStream(stream) }
                                .testTag("feed_live_person_chip_${stream.id}")
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 4.dp, end = 10.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(listOf(PulseCoral, WarningAmber))),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = stream.hostName.firstOrNull()?.uppercaseChar()?.toString() ?: "L",
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Column {
                                    Text(
                                        text = stream.hostName,
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "LIVE • ${formatCompactCount(stream.viewerCount)}",
                                        color = PulseCoral,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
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

@Composable
private fun LivePreviewPageItem(
    stream: LiveStream,
    isActive: Boolean,
    isMuted: Boolean,
    onWatchLive: () -> Unit,
    onMessageHost: () -> Unit,
    onGiftHost: () -> Unit
) {
    val accent = parseHexColor(stream.accentColorHex, PulseCoral)
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .clickable(onClick = onWatchLive)
            .testTag("feed_live_page_${stream.id}")
    ) {
        if (stream.stageVideoUrl.isNotBlank()) {
            ReelVideoPlayer(
                videoUrl = stream.stageVideoUrl,
                isActive = isActive,
                isPausedByUser = false,
                isMuted = isMuted,
                accentColor = accent,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            listOf(accent.copy(alpha = 0.5f), ObsidianBlack, Color(0xFF0A1624))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(110.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(PulseCoral, NeonCyan)))
                        .border(3.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stream.hostName.firstOrNull()?.uppercaseChar()?.toString() ?: "L",
                        style = MaterialTheme.typography.displaySmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.52f),
                        0.32f to Color.Transparent,
                        0.62f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.88f)
                    )
                )
        )

        // Right Action Rail (Message + Gift)
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 12.dp, bottom = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            ReelActionIcon(
                icon = Icons.Rounded.ChatBubble,
                tint = SuccessMint,
                countText = "Message",
                contentDescription = "Message live host",
                onClick = onMessageHost,
                modifier = Modifier.testTag("feed_live_message_${stream.id}")
            )
            ReelActionIcon(
                icon = Icons.Rounded.CardGiftcard,
                tint = WarningAmber,
                countText = "Gift",
                contentDescription = "Gift live host",
                onClick = onGiftHost,
                modifier = Modifier.testTag("feed_live_gift_${stream.id}")
            )
        }

        // Bottom Live Info + Tap to Watch CTA
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(0.78f)
                .padding(start = 16.dp, bottom = 26.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(shape = RoundedCornerShape(6.dp), color = PulseCoral) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RadioButtonChecked,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = "LIVE",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Surface(shape = RoundedCornerShape(999.dp), color = Color.Black.copy(alpha = 0.56f)) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Visibility,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "${formatCompactCount(stream.viewerCount)} watching",
                            color = Color.White,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
            Text(
                text = stream.hostName,
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (stream.title.isNotBlank()) {
                Text(
                    text = "${stream.title} • ${stream.category}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.9f),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Button(
                onClick = onWatchLive,
                colors = ButtonDefaults.buttonColors(containerColor = PulseCoral),
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("feed_watch_live_button_${stream.id}")
            ) {
                Icon(Icons.Rounded.RadioButtonChecked, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Tap to Watch LIVE", color = Color.White, fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun AdBreakPageItem(
    adBreak: FeedSlot.AdBreak,
    isActive: Boolean,
    isMuted: Boolean,
    onToggleMute: () -> Unit,
    onCtaClick: () -> Unit,
    onOpenAdsManager: () -> Unit
) {
    val campaign = adBreak.campaign
    val linkedReel = adBreak.linkedReel
    val videoUrl = linkedReel.videoUrl.ifBlank {
        com.example.data.model.VibeReelCatalog.DEFAULT_FALLBACK_VIDEO_URL
    }
    val accent = parseHexColor(linkedReel.accentColorHex.ifBlank { "#FF2D55" })
    var isPausedByUser by remember(adBreak.slotId) { mutableStateOf(false) }
    var progress by remember(adBreak.slotId) { mutableFloatStateOf(0f) }

    val narrationScript = remember(campaign, linkedReel) {
        buildAdNarrationScript(campaign, linkedReel)
    }
    val adAudio = rememberAdAudioController(
        slotId = adBreak.slotId,
        narrationScript = narrationScript,
        isActive = isActive,
        isPausedByUser = isPausedByUser,
        isMuted = isMuted
    )

    Box(modifier = Modifier.fillMaxSize()) {
        // Ad Video layer (plays video + any embedded video audio alongside ad jingle & voiceover)
        ReelVideoPlayer(
            videoUrl = videoUrl,
            isActive = isActive,
            isPausedByUser = isPausedByUser,
            isMuted = isMuted,
            accentColor = accent,
            onProgressChanged = { progress = it },
            modifier = Modifier
                .fillMaxSize()
                .clickable { isPausedByUser = !isPausedByUser }
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to ObsidianBlack.copy(alpha = 0.62f),
                        0.22f to Color.Transparent,
                        0.50f to Color.Transparent,
                        1.0f to ObsidianBlack.copy(alpha = 0.94f)
                    )
                )
        )

        // Center pause/play feedback
        AnimatedVisibility(
            visible = isPausedByUser,
            enter = fadeIn() + scaleIn(initialScale = 0.8f),
            exit = fadeOut() + scaleOut(targetScale = 0.8f),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(ObsidianBlack.copy(alpha = 0.58f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Ad Paused",
                    tint = Color.White.copy(alpha = 0.92f),
                    modifier = Modifier.size(42.dp)
                )
            }
        }

        // Bottom Text + Audio Controls + CTA Card
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(999.dp),
                color = ObsidianBlack.copy(alpha = 0.6f)
            ) {
                Text(
                    text = "Swipe up for next 10 videos",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White.copy(alpha = 0.88f),
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                )
            }

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = ObsidianSurface.copy(alpha = 0.94f),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.5.dp, PulseCoral, RoundedCornerShape(22.dp))
                    .testTag("feed_ad_break_card_${campaign.id}")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = PulseCoral
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Campaign,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "SPONSORED AD",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        Text(
                            text = "After ${adBreak.afterReelNumber} videos • ${campaign.goal}",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    // Live Ad Audio Bar (Voiceover + Music Bed + Controls)
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = ObsidianElevated,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .clickable(onClick = onToggleMute)
                            ) {
                                AdAudioEqualizerBars(
                                    isPlaying = !isMuted && !isPausedByUser && (adAudio.isMusicPlaying || adAudio.isVoiceSpeaking),
                                    color = if (adAudio.isVoiceSpeaking) WarningAmber else NeonCyan
                                )
                                Text(
                                    text = when {
                                        isMuted -> "Ad audio muted • Tap to unmute"
                                        isPausedByUser -> "Ad paused • Tap video to resume"
                                        adAudio.isVoiceSpeaking -> "Voiceover & soundtrack playing"
                                        else -> "Audio & text ad active"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isMuted) MistGray else Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = adAudio.replayVoiceover,
                                    enabled = !isMuted && !isPausedByUser,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("ad_replay_audio_${campaign.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Replay,
                                        contentDescription = "Replay ad voiceover",
                                        tint = if (!isMuted && !isPausedByUser) NeonCyan else MistGray,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = onToggleMute,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("ad_mute_toggle_${campaign.id}")
                                ) {
                                    Icon(
                                        imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                        contentDescription = if (isMuted) "Unmute ad audio" else "Mute ad audio",
                                        tint = if (isMuted) MistGray else SuccessMint,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = campaign.campaignTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    val creatorText = "${linkedReel.creatorHandle} • ${linkedReel.caption.ifBlank { "Featured on Elijah AH Ads" }}"
                    Text(
                        text = creatorText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MistGray,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${formatCompactCount(campaign.impressions)} views",
                            style = MaterialTheme.typography.labelSmall,
                            color = SuccessMint
                        )
                        Text(
                            text = "${formatCompactCount(campaign.clicks)} clicks",
                            style = MaterialTheme.typography.labelSmall,
                            color = WarningAmber
                        )
                        Text(
                            text = campaign.targetAudience,
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onCtaClick,
                            colors = ButtonDefaults.buttonColors(containerColor = PulseCoral),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("ad_cta_button_${campaign.id}")
                        ) {
                            Text("Explore Offer", fontWeight = FontWeight.Bold, maxLines = 1)
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ObsidianElevated,
                            modifier = Modifier
                                .height(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(onClick = onOpenAdsManager)
                                .padding(horizontal = 14.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "Promote",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = NeonCyan,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }
        }

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(3.dp)
                .align(Alignment.BottomCenter),
            color = WarningAmber,
            trackColor = Color.White.copy(alpha = 0.2f)
        )
    }
}

@Composable
private fun FeedModeTab(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 4.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) Color.White else Color.White.copy(alpha = 0.65f)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Box(
            modifier = Modifier
                .width(if (selected) 26.dp else 0.dp)
                .height(3.dp)
                .clip(CircleShape)
                .background(if (selected) PulseCoral else Color.Transparent)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ReelPageItem(
    reel: Reel,
    isActive: Boolean,
    isLiked: Boolean,
    isSaved: Boolean,
    isFollowing: Boolean,
    isPromoted: Boolean,
    isMuted: Boolean,
    onToggleLike: (Boolean) -> Unit,
    onOpenComments: () -> Unit,
    onToggleBookmark: () -> Unit,
    onToggleFollow: () -> Unit,
    onRecordShare: () -> Unit,
    onOpenSound: () -> Unit,
    onOpenCreator: () -> Unit,
    onTapHashtag: (String) -> Unit,
    onOpenGift: () -> Unit = {}
) {
    val context = LocalContext.current
    val accent = parseHexColor(reel.accentColorHex)
    var isPausedByUser by remember(reel.id) { mutableStateOf(false) }
    var progress by remember(reel.id) { mutableFloatStateOf(0f) }
    var captionExpanded by remember(reel.id) { mutableStateOf(false) }

    var heartTapOffset by remember { mutableStateOf<Offset?>(null) }
    var heartBurstCounter by remember { mutableStateOf(0) }
    val heartScale = remember { Animatable(0f) }
    val heartAlpha = remember { Animatable(0f) }

    LaunchedEffect(heartBurstCounter) {
        if (heartBurstCounter > 0) {
            heartScale.snapTo(0.4f)
            heartAlpha.snapTo(1f)
            heartScale.animateTo(1.25f, spring(dampingRatio = Spring.DampingRatioMediumBouncy))
            heartAlpha.animateTo(0f, tween(380))
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val density = LocalDensity.current

        if (reel.isImagePost) {
            val imageSource = reel.resolvedImageSource
            val decodedPostBitmap = remember(imageSource) {
                com.example.data.repository.ImageUploadHelper.decodeBitmapOrNull(imageSource)
            }
            val tapModifier = Modifier
                .fillMaxSize()
                .pointerInput(reel.id) {
                    detectTapGestures(
                        onTap = { isPausedByUser = !isPausedByUser },
                        onDoubleTap = { offset ->
                            heartTapOffset = offset
                            heartBurstCounter++
                            onToggleLike(true)
                        }
                    )
                }
            Box(
                modifier = tapModifier.background(ObsidianBlack),
                contentAlignment = Alignment.Center
            ) {
                if (decodedPostBitmap != null) {
                    androidx.compose.foundation.Image(
                        bitmap = decodedPostBitmap.asImageBitmap(),
                        contentDescription = reel.caption.ifBlank { "Uploaded image post" },
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    coil.compose.AsyncImage(
                        model = imageSource,
                        contentDescription = reel.caption.ifBlank { "Uploaded image post" },
                        contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        } else {
            ReelVideoPlayer(
                videoUrl = reel.videoUrl,
                isActive = isActive,
                isPausedByUser = isPausedByUser,
                isMuted = isMuted,
                accentColor = accent,
                onProgressChanged = { progress = it },
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(reel.id) {
                        detectTapGestures(
                            onTap = { isPausedByUser = !isPausedByUser },
                            onDoubleTap = { offset ->
                                heartTapOffset = offset
                                heartBurstCounter++
                                onToggleLike(true)
                            }
                        )
                    }
            )
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to ObsidianBlack.copy(alpha = 0.55f),
                        0.18f to Color.Transparent,
                        0.60f to Color.Transparent,
                        1.0f to ObsidianBlack.copy(alpha = 0.88f)
                    )
                )
        )

        AnimatedVisibility(
            visible = isPausedByUser,
            enter = fadeIn() + scaleIn(initialScale = 0.8f),
            exit = fadeOut() + scaleOut(targetScale = 0.8f),
            modifier = Modifier.align(Alignment.Center)
        ) {
            Box(
                modifier = Modifier
                    .size(72.dp)
                    .clip(CircleShape)
                    .background(ObsidianBlack.copy(alpha = 0.55f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isPausedByUser) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                    contentDescription = "Paused",
                    tint = Color.White.copy(alpha = 0.9f),
                    modifier = Modifier.size(42.dp)
                )
            }
        }

        val tapPos = heartTapOffset
        if (tapPos != null && heartAlpha.value > 0.01f) {
            val iconSizePx = with(density) { 96.dp.toPx() }
            Icon(
                imageVector = Icons.Rounded.Favorite,
                contentDescription = null,
                tint = PulseCoral,
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (tapPos.x - iconSizePx / 2f).roundToInt(),
                            (tapPos.y - iconSizePx / 2f).roundToInt()
                        )
                    }
                    .size(96.dp)
                    .scale(heartScale.value)
                    .alpha(heartAlpha.value)
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(end = 12.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .padding(bottom = 8.dp)
                    .clickable(onClick = onOpenCreator),
                contentAlignment = Alignment.BottomCenter
            ) {
                Box(
                    modifier = Modifier
                        .size(50.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(accent, NeonCyan)))
                        .border(2.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    val creatorAvatar = reel.creatorAvatarUrl.orEmpty()
                    val decodedCreatorAvatar = remember(creatorAvatar) {
                        if (com.example.data.repository.ImageUploadHelper.isDataImageUrl(creatorAvatar)) {
                            com.example.data.repository.ImageUploadHelper.decodeBitmapOrNull(creatorAvatar)?.asImageBitmap()
                        } else null
                    }
                    when {
                        decodedCreatorAvatar != null -> androidx.compose.foundation.Image(
                            bitmap = decodedCreatorAvatar,
                            contentDescription = reel.creatorName,
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        com.example.data.repository.ImageUploadHelper.isRemoteHttpsUrl(creatorAvatar) -> coil.compose.AsyncImage(
                            model = creatorAvatar,
                            contentDescription = reel.creatorName,
                            contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        else -> {
                            val initial = reel.creatorName.firstOrNull()?.uppercaseChar() ?: 'V'
                            Text(
                                text = initial.toString(),
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = if (isFollowing) ObsidianElevated else PulseCoral,
                    modifier = Modifier
                        .offset(y = 10.dp)
                        .size(24.dp)
                        .clickable(onClick = onToggleFollow)
                        .testTag("reel_follow_badge_${reel.id}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isFollowing) Icons.Rounded.Check else Icons.Rounded.Add,
                            contentDescription = stringResource(if (isFollowing) R.string.action_following else R.string.action_follow),
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            val likeScale by animateFloatAsState(
                targetValue = if (isLiked) 1.18f else 1f,
                animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
                label = "like_scale"
            )

            ReelActionIcon(
                icon = if (isLiked) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder,
                tint = if (isLiked) PulseCoral else Color.White,
                countText = formatCompactCount(reel.likesCount),
                contentDescription = stringResource(R.string.action_like),
                iconScale = likeScale,
                onClick = { onToggleLike(false) },
                modifier = Modifier.testTag("reel_like_button_${reel.id}")
            )

            ReelActionIcon(
                icon = Icons.Outlined.ChatBubbleOutline,
                tint = Color.White,
                countText = formatCompactCount(reel.commentsCount),
                contentDescription = stringResource(R.string.action_comment),
                onClick = onOpenComments,
                modifier = Modifier.testTag("reel_comment_button_${reel.id}")
            )

            ReelActionIcon(
                icon = if (isSaved) Icons.Rounded.Bookmark else Icons.Outlined.BookmarkBorder,
                tint = if (isSaved) WarningAmber else Color.White,
                countText = formatCompactCount(reel.bookmarksCount),
                contentDescription = stringResource(R.string.action_bookmark),
                onClick = onToggleBookmark,
                modifier = Modifier.testTag("reel_bookmark_button_${reel.id}")
            )

            ReelActionIcon(
                icon = Icons.Rounded.Share,
                tint = Color.White,
                countText = formatCompactCount(reel.sharesCount),
                contentDescription = stringResource(R.string.action_share),
                onClick = {
                    onRecordShare()
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(
                            Intent.EXTRA_TEXT,
                            "Watch ${reel.creatorHandle}'s reel on ZR AH: ${reel.caption}"
                        )
                    }
                    context.startActivity(Intent.createChooser(shareIntent, "Share Reel"))
                },
                modifier = Modifier.testTag("reel_share_button_${reel.id}")
            )

            ReelActionIcon(
                icon = Icons.Rounded.CardGiftcard,
                tint = WarningAmber,
                countText = "Gift",
                contentDescription = "Send gift to creator",
                onClick = onOpenGift,
                modifier = Modifier.testTag("reel_gift_button_${reel.id}")
            )

            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clickable(onClick = onOpenSound)
                    .testTag("reel_sound_disc_${reel.id}")
            ) {
                SpinningSoundDisc(
                    isSpinning = isActive && !isPausedByUser,
                    accentColor = accent
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth(0.76f)
                .padding(start = 16.dp, bottom = 22.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.clickable(onClick = onOpenCreator)
            ) {
                Text(
                    text = reel.creatorHandle,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
                if (isFollowing) {
                    Surface(
                        color = Color.White.copy(alpha = 0.18f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.action_following),
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
                if (isPromoted) {
                    Surface(
                        color = PulseCoral.copy(alpha = 0.85f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = "Sponsored",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }

            if (reel.caption.isNotBlank()) {
                Text(
                    text = reel.caption,
                    style = MaterialTheme.typography.bodyMedium,
                    color = Color.White.copy(alpha = 0.94f),
                    maxLines = if (captionExpanded) 5 else 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.clickable { captionExpanded = !captionExpanded }
                )
            }

            if (reel.hashtags.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    reel.hashtags.take(4).forEach { tag ->
                        Text(
                            text = tag,
                            style = MaterialTheme.typography.labelMedium,
                            color = NeonCyan,
                            modifier = Modifier
                                .clip(RoundedCornerShape(6.dp))
                                .clickable { onTapHashtag(tag) }
                                .padding(vertical = 2.dp, horizontal = 2.dp)
                        )
                    }
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(ObsidianBlack.copy(alpha = 0.42f))
                    .clickable(onClick = onOpenSound)
                    .padding(horizontal = 10.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = NeonCyan,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = reel.soundTitle,
                    style = MaterialTheme.typography.labelMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        LinearProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .height(2.5.dp)
                .align(Alignment.BottomCenter),
            color = PulseCoral,
            trackColor = Color.White.copy(alpha = 0.2f)
        )
    }
}

@Composable
private fun ReelActionIcon(
    icon: ImageVector,
    tint: Color,
    countText: String,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    iconScale: Float = 1f
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier
                .size(32.dp)
                .scale(iconScale)
        )
        Spacer(modifier = Modifier.height(2.dp))
        Text(
            text = countText,
            style = MaterialTheme.typography.labelSmall,
            color = Color.White,
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun FeedEmptyState(
    isFollowingEmpty: Boolean,
    onSwitchToForYou: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.img_empty_reels_1796826358507),
            contentDescription = null,
            modifier = Modifier
                .size(180.dp)
                .clip(RoundedCornerShape(24.dp))
        )
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = stringResource(
                if (isFollowingEmpty) R.string.feed_empty_following else R.string.feed_empty_all
            ),
            style = MaterialTheme.typography.bodyLarge,
            color = MistGray,
            textAlign = TextAlign.Center
        )
        if (isFollowingEmpty) {
            Spacer(modifier = Modifier.height(16.dp))
            Button(
                onClick = onSwitchToForYou,
                colors = ButtonDefaults.buttonColors(containerColor = PulseCoral)
            ) {
                Text(stringResource(R.string.feed_explore_cta))
            }
        }
    }
}
