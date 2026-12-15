package com.example.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.GiftBurstEvent
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.WarningAmber
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.delay

@Composable
fun GiftBurstOverlay(
    event: GiftBurstEvent,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = remember(event.accentHex) { parseHexColor(event.accentHex, WarningAmber) }
    val isLuxury = event.giftTier == "LUXURY"
    val isPremium = event.giftTier == "PREMIUM" || isLuxury
    val bannerScale = remember(event.id) { Animatable(0.65f) }
    val bannerAlpha = remember(event.id) { Animatable(0f) }
    val particleProgress = remember(event.id) { Animatable(0f) }

    LaunchedEffect(event.id) {
        bannerAlpha.animateTo(1f, tween(180))
        bannerScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium))
        particleProgress.animateTo(1f, tween(durationMillis = if (isLuxury) 1750 else 1250, easing = LinearEasing))
        delay(if (isLuxury) 900L else 550L)
        bannerAlpha.animateTo(0f, tween(320, easing = FastOutSlowInEasing))
        onFinished()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                if (isLuxury) {
                    Brush.radialGradient(
                        listOf(accent.copy(alpha = 0.28f * bannerAlpha.value), Color.Transparent)
                    )
                } else {
                    Brush.verticalGradient(listOf(Color.Transparent, Color.Transparent))
                }
            )
    ) {
        // Particle burst centered on screen
        val particleCount = when {
            isLuxury -> 14
            isPremium -> 9
            else -> 6
        }
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(280.dp),
            contentAlignment = Alignment.Center
        ) {
            val p = particleProgress.value
            val pAlpha = (1f - p).coerceIn(0f, 1f) * bannerAlpha.value
            repeat(particleCount) { idx ->
                val angle = (idx * (360f / particleCount)) * (Math.PI / 180.0)
                val radiusDp = (if (isLuxury) 145f else 108f) * p
                val xDp = (cos(angle) * radiusDp).toFloat()
                val yDp = (sin(angle) * radiusDp).toFloat()
                Text(
                    text = event.giftEmoji,
                    fontSize = if (isLuxury) 28.sp else 22.sp,
                    modifier = Modifier
                        .offset { IntOffset(xDp.dp.roundToPx(), yDp.dp.roundToPx()) }
                        .scale(0.65f + 0.55f * (1f - p))
                        .alpha(pAlpha)
                )
            }

            // Center hero gift icon for Premium/Luxury gifts
            if (isPremium) {
                Text(
                    text = event.giftEmoji,
                    fontSize = if (isLuxury) 92.sp else 68.sp,
                    modifier = Modifier
                        .scale(bannerScale.value * (1f + 0.12f * sin(p * Math.PI).toFloat()))
                        .alpha(bannerAlpha.value)
                )
            }
        }

        // Top celebration banner
        Surface(
            shape = RoundedCornerShape(999.dp),
            color = ObsidianBlack.copy(alpha = 0.88f),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(top = 74.dp, start = 16.dp, end = 16.dp)
                .scale(bannerScale.value)
                .alpha(bannerAlpha.value)
                .border(
                    width = if (isLuxury) 2.dp else 1.5.dp,
                    brush = Brush.horizontalGradient(listOf(accent, WarningAmber, accent)),
                    shape = RoundedCornerShape(999.dp)
                )
        ) {
            Row(
                modifier = Modifier.padding(start = 8.dp, end = 16.dp, top = 7.dp, bottom = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(accent.copy(alpha = 0.25f))
                        .border(1.dp, accent.copy(alpha = 0.7f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(text = event.giftEmoji, fontSize = 22.sp)
                }
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = event.senderName,
                            color = Color.White,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (event.quantity > 1) {
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = WarningAmber
                            ) {
                                Text(
                                    text = "×${event.quantity}",
                                    color = Color.Black,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = "sent ${event.giftName} to ${event.recipientName} • ${event.totalCoins} coins",
                        color = accent,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (event.note.isNotBlank()) {
                        Text(
                            text = "\"${event.note}\"",
                            color = Color.White.copy(alpha = 0.85f),
                            style = MaterialTheme.typography.labelSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
