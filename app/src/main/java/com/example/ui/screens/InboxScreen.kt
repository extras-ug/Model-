package com.example.ui.screens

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Reel
import com.example.data.model.UiState
import com.example.ui.theme.MistGray
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.WarningAmber
import com.example.ui.viewmodel.creatorFollowKey

private data class ActivityEntry(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val tint: Color,
    val reel: Reel? = null
)

@Composable
fun InboxScreen(
    reelsState: UiState<List<Reel>>,
    likedReelIds: Set<String>,
    savedReelIds: Set<String>,
    followingIds: Set<String>,
    onSelectReel: (Reel) -> Unit
) {
    val allReels = (reelsState as? UiState.Success)?.data ?: emptyList()

    val entries = remember(allReels, likedReelIds, savedReelIds, followingIds) {
        buildList {
            allReels.filter { likedReelIds.contains(it.id) }.forEach { reel ->
                add(
                    ActivityEntry(
                        id = "like_${reel.id}",
                        title = "You liked ${reel.creatorHandle}'s reel",
                        subtitle = reel.caption.ifBlank { reel.soundTitle },
                        icon = Icons.Rounded.Favorite,
                        tint = PulseCoral,
                        reel = reel
                    )
                )
            }
            allReels.filter { savedReelIds.contains(it.id) }.forEach { reel ->
                add(
                    ActivityEntry(
                        id = "save_${reel.id}",
                        title = "Saved ${reel.creatorHandle}'s clip",
                        subtitle = reel.soundTitle,
                        icon = Icons.Rounded.Bookmark,
                        tint = WarningAmber,
                        reel = reel
                    )
                )
            }
            allReels
                .distinctBy { it.creatorFollowKey() }
                .filter { followingIds.contains(it.creatorFollowKey()) }
                .forEach { reel ->
                    add(
                        ActivityEntry(
                            id = "follow_${reel.creatorFollowKey()}",
                            title = "Following ${reel.creatorHandle}",
                            subtitle = "${reel.creatorName} • Latest reels appear in Following",
                            icon = Icons.Rounded.PersonAdd,
                            tint = NeonCyan,
                            reel = reel
                        )
                    )
                }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding()
    ) {
        Text(
            text = stringResource(R.string.inbox_title),
            style = MaterialTheme.typography.headlineMedium,
            color = Color.White,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
        )

        if (entries.isEmpty()) {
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
                        .size(160.dp)
                        .clip(RoundedCornerShape(24.dp))
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = stringResource(R.string.inbox_empty),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MistGray,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(entries, key = { it.id }) { entry ->
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = ObsidianSurface,
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, ObsidianOutline, MaterialTheme.shapes.medium)
                            .clip(MaterialTheme.shapes.medium)
                            .clickable(enabled = entry.reel != null) {
                                entry.reel?.let(onSelectReel)
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .background(entry.tint.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = entry.icon,
                                    contentDescription = null,
                                    tint = entry.tint
                                )
                            }
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = entry.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = entry.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MistGray,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            if (entry.reel != null) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Open reel",
                                    tint = MistGray
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
