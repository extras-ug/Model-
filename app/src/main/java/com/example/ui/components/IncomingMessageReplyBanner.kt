package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.ChatConversation
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.MistGray
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SubtleGray
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.WarningAmber
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private const val BANNER_AUTO_DISMISS_MS = 12_000L
private const val BANNER_TICK_MS = 80L

private val QUICK_REPLY_CHIPS = listOf("👍", "On it!", "Call you soon", "Thanks!")

@Composable
fun IncomingMessageReplyBanner(
    conversation: ChatConversation?,
    currentUserId: String,
    onReply: (ChatConversation, String) -> Unit,
    onAudioCall: (ChatConversation) -> Unit,
    onVideoCall: (ChatConversation) -> Unit,
    onGift: (ChatConversation) -> Unit,
    onOpenChat: (ChatConversation) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    var visibleConv by remember { mutableStateOf<ChatConversation?>(conversation) }

    LaunchedEffect(conversation) {
        if (conversation != null) {
            visibleConv = conversation
        }
    }

    AnimatedVisibility(
        visible = conversation != null,
        enter = slideInVertically(
            initialOffsetY = { -it },
            animationSpec = tween(durationMillis = 260)
        ) + fadeIn(animationSpec = tween(durationMillis = 200)),
        exit = slideOutVertically(
            targetOffsetY = { -it },
            animationSpec = tween(durationMillis = 220)
        ) + fadeOut(animationSpec = tween(durationMillis = 180)),
        modifier = modifier
    ) {
        val conv = conversation ?: visibleConv ?: return@AnimatedVisibility
        val messageKey = "${conv.id}_${conv.lastMessageAt}"
        val senderName = remember(conv, currentUserId) {
            conv.otherName(currentUserId).ifBlank { "New message" }
        }
        val preview = remember(conv.lastMessage) {
            conv.lastMessage.ifBlank { "Sent you a message" }
        }

        var replyDraft by remember(messageKey) { mutableStateOf("") }
        var isInputFocused by remember(messageKey) { mutableStateOf(false) }
        var elapsedMs by remember(messageKey) { mutableFloatStateOf(0f) }
        var dragOffsetY by remember(messageKey) { mutableFloatStateOf(0f) }
        val pauseTimer = isInputFocused || replyDraft.isNotBlank()

        LaunchedEffect(messageKey, pauseTimer) {
            while (!pauseTimer && elapsedMs < BANNER_AUTO_DISMISS_MS) {
                delay(BANNER_TICK_MS)
                elapsedMs += BANNER_TICK_MS
                if (elapsedMs >= BANNER_AUTO_DISMISS_MS) {
                    onDismiss()
                    break
                }
            }
        }

        val remainingFraction = (1f - (elapsedMs / BANNER_AUTO_DISMISS_MS)).coerceIn(0f, 1f)

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .imePadding()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            Surface(
                color = ObsidianSurface.copy(alpha = 0.98f),
                shape = RoundedCornerShape(22.dp),
                shadowElevation = 16.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp)
                    .offset { IntOffset(0, dragOffsetY.coerceAtMost(0f).roundToInt()) }
                    .border(
                        width = 1.5.dp,
                        brush = Brush.linearGradient(listOf(SuccessMint, NeonCyan.copy(alpha = 0.7f))),
                        shape = RoundedCornerShape(22.dp)
                    )
                    .pointerInput(messageKey) {
                        detectVerticalDragGestures(
                            onDragEnd = {
                                if (dragOffsetY < -85f) {
                                    keyboardController?.hide()
                                    onDismiss()
                                } else {
                                    dragOffsetY = 0f
                                }
                            },
                            onDragCancel = { dragOffsetY = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                val next = dragOffsetY + dragAmount
                                dragOffsetY = next.coerceAtMost(0f)
                            }
                        )
                    }
                    .testTag("incoming_message_reply_banner")
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 6.dp, top = 10.dp, bottom = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Header row: Avatar, Name, "New message" badge, Dismiss
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(Brush.linearGradient(listOf(SuccessMint, NeonCyan)))
                                    .clickable {
                                        keyboardController?.hide()
                                        onOpenChat(conv)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = senderName.firstOrNull()?.uppercaseChar()?.toString() ?: "M",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.Black,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }

                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable {
                                        keyboardController?.hide()
                                        onOpenChat(conv)
                                    }
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = senderName,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = CrispWhite,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Surface(
                                        color = SuccessMint.copy(alpha = 0.18f),
                                        shape = RoundedCornerShape(999.dp)
                                    ) {
                                        Text(
                                            text = "New message",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = SuccessMint,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = preview,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MistGray,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            IconButton(
                                onClick = {
                                    keyboardController?.hide()
                                    onDismiss()
                                },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("banner_dismiss_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Dismiss message banner",
                                    tint = MistGray,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }

                        // Quick reply chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 6.dp)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            QUICK_REPLY_CHIPS.forEachIndexed { idx, chipText ->
                                Surface(
                                    color = ObsidianElevated,
                                    shape = RoundedCornerShape(999.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(999.dp))
                                        .border(1.dp, ObsidianOutline, RoundedCornerShape(999.dp))
                                        .clickable {
                                            keyboardController?.hide()
                                            onReply(conv, chipText)
                                        }
                                        .testTag("banner_quick_reply_chip_$idx")
                                ) {
                                    Text(
                                        text = chipText,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CrispWhite,
                                        fontWeight = FontWeight.Medium,
                                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }

                        // Inline reply input + circular Send button
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedTextField(
                                value = replyDraft,
                                onValueChange = { replyDraft = it },
                                placeholder = {
                                    Text(
                                        text = "Reply to $senderName…",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = SubtleGray,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodySmall.copy(color = CrispWhite),
                                shape = RoundedCornerShape(999.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = ObsidianElevated,
                                    unfocusedContainerColor = ObsidianElevated,
                                    focusedBorderColor = SuccessMint,
                                    unfocusedBorderColor = ObsidianOutline,
                                    cursorColor = SuccessMint
                                ),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                                keyboardActions = KeyboardActions(
                                    onSend = {
                                        val clean = replyDraft.trim()
                                        if (clean.isNotEmpty()) {
                                            keyboardController?.hide()
                                            onReply(conv, clean)
                                        }
                                    }
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .onFocusChanged { isInputFocused = it.isFocused }
                                    .testTag("banner_reply_input")
                            )

                            val canSend = replyDraft.isNotBlank()
                            Surface(
                                shape = CircleShape,
                                color = if (canSend) SuccessMint else ObsidianElevated,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .border(
                                        1.dp,
                                        if (canSend) SuccessMint else ObsidianOutline,
                                        CircleShape
                                    )
                            ) {
                                IconButton(
                                    enabled = canSend,
                                    onClick = {
                                        val clean = replyDraft.trim()
                                        if (clean.isNotEmpty()) {
                                            keyboardController?.hide()
                                            onReply(conv, clean)
                                        }
                                    },
                                    modifier = Modifier.testTag("banner_send_reply_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.Send,
                                        contentDescription = "Send quick reply",
                                        tint = if (canSend) Color.Black else SubtleGray,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }

                        // Quick activities row: Audio Call, Video Call, Gift, Open full chat
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            BannerActionPill(
                                icon = Icons.Rounded.Call,
                                label = "Call",
                                tint = SuccessMint,
                                tag = "banner_audio_call_button",
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    keyboardController?.hide()
                                    onAudioCall(conv)
                                }
                            )
                            BannerActionPill(
                                icon = Icons.Rounded.Videocam,
                                label = "Video",
                                tint = NeonCyan,
                                tag = "banner_video_call_button",
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    keyboardController?.hide()
                                    onVideoCall(conv)
                                }
                            )
                            BannerActionPill(
                                icon = Icons.Rounded.CardGiftcard,
                                label = "Gift",
                                tint = WarningAmber,
                                tag = "banner_gift_button",
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    keyboardController?.hide()
                                    onGift(conv)
                                }
                            )
                            BannerActionPill(
                                icon = Icons.AutoMirrored.Rounded.OpenInNew,
                                label = "Open",
                                tint = CrispWhite,
                                tag = "banner_open_chat_button",
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    keyboardController?.hide()
                                    onOpenChat(conv)
                                }
                            )
                        }
                    }

                    // Thin auto-dismiss countdown progress indicator (pauses while typing/focused)
                    LinearProgressIndicator(
                        progress = { if (pauseTimer) 1f else remainingFraction },
                        color = if (pauseTimer) NeonCyan.copy(alpha = 0.7f) else SuccessMint,
                        trackColor = ObsidianOutline.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun BannerActionPill(
    icon: ImageVector,
    label: String,
    tint: Color,
    tag: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        color = tint.copy(alpha = 0.12f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
            .height(40.dp)
            .clip(RoundedCornerShape(12.dp))
            .border(0.8.dp, tint.copy(alpha = 0.32f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = tint,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
