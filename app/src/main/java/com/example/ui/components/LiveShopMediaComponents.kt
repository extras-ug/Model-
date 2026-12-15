package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material.icons.rounded.VolumeOff
import androidx.compose.material.icons.rounded.VolumeUp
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
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.unit.Dp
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
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PulseCoral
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
 * Renders a shop item's real photo, video poster frame (with play badge), or gradient emoji fallback.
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
    contentDescription: String = "Product media"
) {
    val bitmap = rememberDecodedBase64Bitmap(mediaDataBase64)
    val accent = parseHexColor(accentHex, SuccessMint)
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
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.62f))
                        .border(1.dp, Color.White.copy(alpha = 0.7f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Video product",
                        tint = Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        } else if (isVideo) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(30.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Videocam,
                        contentDescription = "Product video",
                        tint = NeonCyan,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        } else {
            Text(text = emoji.ifBlank { "🛍️" }, fontSize = emojiFontSize)
        }
    }
}

/**
 * Full-width product showcase dialog displaying the large product image or looping video
 * alongside details, stock, quantity selector, and Buy/Manage actions.
 */
@Composable
fun ShopItemShowcaseDialog(
    item: LiveShopItem,
    isHost: Boolean,
    isProcessing: Boolean,
    onBuy: (Int) -> Unit,
    onPinToggle: () -> Unit,
    onRestock: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    var qty by remember(item.id, item.stock) { mutableIntStateOf(1) }
    var isMuted by remember { mutableStateOf(true) }
    val accent = parseHexColor(item.accentHex, SuccessMint)
    val bitmap = rememberDecodedBase64Bitmap(item.mediaDataBase64)
    val isPlayableVideo = item.mediaType == "VIDEO" && item.mediaUrl.isNotBlank()

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = ObsidianSurface,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
                .testTag("shop_item_showcase_dialog")
        ) {
            Column(modifier = Modifier.fillMaxWidth()) {
                // Full-bleed Product Photo / Video Hero
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                        .background(
                            Brush.linearGradient(listOf(accent.copy(alpha = 0.35f), ObsidianElevated))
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
                            Text(text = item.emoji, fontSize = 68.sp)
                        }
                    }

                    // Top bar badges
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
                            color = Color.Black.copy(alpha = 0.6f)
                        ) {
                            Text(
                                text = when (item.mediaType) {
                                    "VIDEO" -> "PRODUCT VIDEO"
                                    "IMAGE" -> "PRODUCT PHOTO"
                                    else -> item.category.uppercase()
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = if (item.mediaType == "VIDEO") NeonCyan else SuccessMint,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (isPlayableVideo) {
                                IconButton(
                                    onClick = { isMuted = !isMuted },
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color.Black.copy(alpha = 0.6f))
                                ) {
                                    Icon(
                                        imageVector = if (isMuted) Icons.Rounded.VolumeOff else Icons.Rounded.VolumeUp,
                                        contentDescription = "Toggle product video sound",
                                        tint = Color.White,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = onDismiss,
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.6f))
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Close product view",
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleLarge,
                                color = CrispWhite,
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${item.category} • Sold by ${item.sellerName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MistGray
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "$${"%,.2f".format(item.priceUsd)}",
                            style = MaterialTheme.typography.headlineSmall,
                            color = SuccessMint,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    if (item.description.isNotBlank()) {
                        Text(
                            text = item.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = CrispWhite.copy(alpha = 0.85f)
                        )
                    }

                    Text(
                        text = if (item.stock > 0) "${item.stock} available • ${item.soldCount} sold" else "Sold out • ${item.soldCount} sold",
                        style = MaterialTheme.typography.labelMedium,
                        color = if (item.stock > 0) NeonCyan else ErrorRed
                    )

                    if (isHost) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = onPinToggle,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    Icons.Rounded.PushPin,
                                    contentDescription = null,
                                    tint = if (item.isPinned) SuccessMint else CrispWhite,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (item.isPinned) "Unpin" else "Pin to LIVE", color = if (item.isPinned) SuccessMint else CrispWhite)
                            }
                            Button(
                                onClick = { onRestock(item.stock + 5) },
                                colors = ButtonDefaults.buttonColors(containerColor = SuccessMint),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("+5 Stock", color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(ObsidianElevated)
                                        .border(1.dp, ObsidianOutline, CircleShape)
                                        .clickable(enabled = qty > 1) { qty-- },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Remove, contentDescription = "Decrease quantity", tint = CrispWhite, modifier = Modifier.size(18.dp))
                                }
                                Text("$qty", color = CrispWhite, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(ObsidianElevated)
                                        .border(1.dp, ObsidianOutline, CircleShape)
                                        .clickable(enabled = qty < item.stock) { qty++ },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = "Increase quantity", tint = CrispWhite, modifier = Modifier.size(18.dp))
                                }
                            }
                            Button(
                                enabled = item.inStock && !isProcessing,
                                onClick = {
                                    onBuy(qty)
                                    onDismiss()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = PulseCoral),
                                shape = RoundedCornerShape(999.dp),
                                contentPadding = PaddingValues(vertical = 12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("showcase_buy_button")
                            ) {
                                Text(
                                    text = if (item.inStock) "Buy • $${"%,.2f".format(item.priceUsd * qty)}" else "Sold Out",
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
