package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.model.LiveShopItem
import com.example.ui.theme.CrispWhite
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.MistGray
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.SuccessMint

@Composable
fun rememberDecodedBase64Bitmap(base64: String): ImageBitmap? {
    return remember(base64) {
        if (base64.isBlank()) null
        else runCatching {
            val bytes = Base64.decode(base64, Base64.NO_WRAP)
            val bmp: Bitmap? = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            bmp?.asImageBitmap()
        }.getOrNull()
    }
}

/**
 * Renders a LIVE media entry's photo, video poster frame (with play badge), or clean media placeholder.
 */
@Composable
fun ShopItemMediaBox(
    mediaType: String,
    mediaDataBase64: String,
    emoji: String,
    accentHex: String,
    modifier: Modifier = Modifier,
    emojiFontSize: TextUnit = 24.sp,
    showVideoBadge: Boolean = true,
    contentDescription: String = "LIVE media"
) {
    val bitmap = rememberDecodedBase64Bitmap(mediaDataBase64)
    val accent = parseHexColor(accentHex, NeonCyan)
    val isVideo = mediaType == "VIDEO"

    Box(
        modifier = modifier
            .background(
                Brush.linearGradient(
                    listOf(
                        accent.copy(alpha = 0.35f),
                        ObsidianElevated
                    )
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        if (bitmap != null) {
            Image(
                bitmap = bitmap,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (isVideo && showVideoBadge) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.65f))
                        .border(1.2.dp, Color.White.copy(alpha = 0.8f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Play video",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        } else if (isVideo) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.58f))
                    .border(1.dp, NeonCyan.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Videocam,
                    contentDescription = "Video",
                    tint = NeonCyan,
                    modifier = Modifier.size(20.dp)
                )
            }
        } else if (emoji.isNotBlank() && emoji != "🛍️") {
            Text(text = emoji, fontSize = emojiFontSize)
        } else {
            Icon(
                imageVector = Icons.Rounded.PhotoLibrary,
                contentDescription = contentDescription,
                tint = NeonCyan.copy(alpha = 0.85f),
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

/**
 * Full-bleed Images & Videos showcase dialog displaying the photo or looping video
 * with mute toggle, caption, creator attribution, and host pin/delete controls.
 */
@Composable
fun ShopItemShowcaseDialog(
    item: LiveShopItem,
    isHost: Boolean,
    isProcessing: Boolean,
    onBuy: (Int) -> Unit = {},
    onPinToggle: () -> Unit,
    onRestock: (Int) -> Unit = {},
    onDelete: () -> Unit = {},
    onDismiss: () -> Unit
) {
    var isMuted by remember { mutableStateOf(false) }
    val isVideo = item.mediaType == "VIDEO"
    val accent = if (isVideo) NeonCyan else SuccessMint
    val bitmap = rememberDecodedBase64Bitmap(item.mediaDataBase64)
    val isPlayableVideo = isVideo && item.mediaUrl.isNotBlank()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = ObsidianSurface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .border(1.dp, accent.copy(alpha = 0.65f), RoundedCornerShape(24.dp))
                .testTag("live_media_showcase_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Full-bleed Photo / Video Hero
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(340.dp)
                        .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                        .background(
                            Brush.linearGradient(listOf(accent.copy(alpha = 0.30f), ObsidianElevated))
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        isPlayableVideo -> {
                            ReelVideoPlayer(
                                videoUrl = item.mediaUrl,
                                isActive = true,
                                isPausedByUser = false,
                                isMuted = isMuted,
                                accentColor = accent,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        bitmap != null -> {
                            Image(
                                bitmap = bitmap,
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        else -> {
                            Icon(
                                imageVector = if (isVideo) Icons.Rounded.Videocam else Icons.Rounded.PhotoLibrary,
                                contentDescription = item.title,
                                tint = accent,
                                modifier = Modifier.size(64.dp)
                            )
                        }
                    }

                    // Top bar badges & close
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = Color.Black.copy(alpha = 0.65f)
                        ) {
                            Text(
                                text = if (isVideo) "VIDEO" else "PHOTO",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (isPlayableVideo) {
                                IconButton(
                                    onClick = { isMuted = !isMuted },
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.62f))
                                        .testTag("showcase_video_mute_toggle")
                                ) {
                                    Icon(
                                        imageVector = if (isMuted) Icons.AutoMirrored.Rounded.VolumeOff else Icons.AutoMirrored.Rounded.VolumeUp,
                                        contentDescription = if (isMuted) "Unmute video" else "Mute video",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.62f))
                                    .testTag("showcase_close_icon_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close media view",
                                    tint = Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = CrispWhite,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Shared by ${item.sellerName}" + if (item.isPinned) " • Pinned on LIVE" else "",
                        style = MaterialTheme.typography.labelSmall,
                        color = MistGray
                    )

                    if (item.description.isNotBlank()) {
                        Text(
                            text = item.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = CrispWhite.copy(alpha = 0.88f)
                        )
                    }

                    if (isHost) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onPinToggle,
                                enabled = !isProcessing,
                                shape = RoundedCornerShape(999.dp),
                                contentPadding = PaddingValues(vertical = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("showcase_pin_toggle_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PushPin,
                                    contentDescription = null,
                                    tint = if (item.isPinned) SuccessMint else CrispWhite,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (item.isPinned) "Unpin" else "Pin to LIVE",
                                    color = if (item.isPinned) SuccessMint else CrispWhite,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    onDelete()
                                    onDismiss()
                                },
                                enabled = !isProcessing,
                                shape = RoundedCornerShape(999.dp),
                                contentPadding = PaddingValues(vertical = 10.dp),
                                modifier = Modifier
                                    .weight(0.8f)
                                    .testTag("showcase_delete_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Delete,
                                    contentDescription = null,
                                    tint = ErrorRed,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Remove", color = ErrorRed, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        Button(
                            onClick = onDismiss,
                            colors = ButtonDefaults.buttonColors(containerColor = accent),
                            shape = RoundedCornerShape(999.dp),
                            contentPadding = PaddingValues(vertical = 12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("showcase_done_button")
                        ) {
                            Text(
                                text = "Done",
                                color = Color.Black,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }
    }
}
