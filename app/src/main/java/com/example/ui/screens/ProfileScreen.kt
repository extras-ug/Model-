package com.example.ui.screens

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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.clickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Architecture
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.RequestQuote
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.Reel
import com.example.data.model.ServiceSection
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.studio.StudioToolId
import com.example.ui.components.formatCompactCount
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

@Composable
fun ProfileScreen(
    userProfile: UserProfile?,
    myReels: List<Reel>,
    publicReelsState: UiState<List<Reel>>,
    likedReelIds: Set<String>,
    savedReelIds: Set<String>,
    followingCount: Int,
    bankBalance: Double,
    onUpdateProfile: (displayName: String, handle: String, bio: String) -> Unit,
    onDeleteReel: (String) -> Unit,
    onSelectReel: (Reel) -> Unit,
    onOpenServiceSection: (ServiceSection) -> Unit,
    onOpenStudio: (StudioToolId) -> Unit,
    onOpenActivity: () -> Unit,
    onSignOut: () -> Unit = {},
    isGuestMode: Boolean = false,
    onSignInWithGoogle: () -> Unit = {}
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showEditDialog by remember { mutableStateOf(false) }

    val allPublic = (publicReelsState as? UiState.Success)?.data ?: emptyList()
    val combinedById = remember(myReels, allPublic) {
        (myReels + allPublic).associateBy { it.id }
    }
    val likedReels = remember(combinedById, likedReelIds) {
        likedReelIds.mapNotNull { combinedById[it] }
    }
    val savedReels = remember(combinedById, savedReelIds) {
        savedReelIds.mapNotNull { combinedById[it] }
    }

    val displayedReels = when (selectedTab) {
        0 -> myReels
        1 -> likedReels
        else -> savedReels
    }

    val displayName = userProfile?.displayName?.ifBlank { "Elijah Creator" } ?: "Elijah Creator"
    val handle = userProfile?.handle?.ifBlank { "@elijah_creator" } ?: "@elijah_creator"
    val bio = userProfile?.bio?.ifBlank { "Creating reels, mixes & designs on Elijah" } ?: "Creating reels, mixes & designs on Elijah"

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding()
    ) {
        // Top Action Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = handle,
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(
                    onClick = onOpenActivity,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("profile_activity_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = stringResource(R.string.tab_inbox),
                        tint = NeonCyan
                    )
                }
                IconButton(
                    onClick = { showEditDialog = true },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("top_edit_profile_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Edit,
                        contentDescription = stringResource(R.string.profile_edit),
                        tint = MistGray
                    )
                }
                IconButton(
                    onClick = if (isGuestMode) onSignInWithGoogle else onSignOut,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag(if (isGuestMode) "profile_top_sign_in_button" else "profile_sign_out_button")
                ) {
                    Icon(
                        imageVector = if (isGuestMode) Icons.AutoMirrored.Rounded.Login else Icons.AutoMirrored.Rounded.Logout,
                        contentDescription = if (isGuestMode) "Sign in with Google" else "Sign Out",
                        tint = if (isGuestMode) NeonCyan else PulseCoral
                    )
                }
            }
        }

        // Profile Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(84.dp)
                    .clip(CircleShape)
                    .background(Brush.linearGradient(listOf(PulseCoral, NeonCyan)))
                    .border(2.dp, Color.White.copy(alpha = 0.7f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "C",
                    style = MaterialTheme.typography.displaySmall,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = displayName,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = bio,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MistGray,
                    textAlign = TextAlign.Center
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(32.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                StatCounter(label = "Following", value = followingCount.toString())
                StatCounter(label = "Reels", value = myReels.size.toString())
                StatCounter(
                    label = "Likes",
                    value = formatCompactCount(myReels.sumOf { it.likesCount })
                )
            }

            OutlinedButton(
                onClick = { showEditDialog = true },
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("edit_profile_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Edit,
                    contentDescription = null,
                    tint = NeonCyan,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = stringResource(R.string.profile_edit),
                    color = Color.White
                )
            }

            if (isGuestMode) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = NeonCyan.copy(alpha = 0.12f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, NeonCyan.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Guest Mode (Local Session)",
                                style = MaterialTheme.typography.labelLarge,
                                color = NeonCyan,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Sign in to sync your wallet, reels & lab files to Cloud Firestore.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MistGray
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Button(
                            onClick = onSignInWithGoogle,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = NeonCyan,
                                contentColor = Color.Black
                            ),
                            modifier = Modifier.testTag("profile_google_sign_in_button")
                        ) {
                            Text("Sign In", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            // Wallet & Creator Services Quick Access
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = ObsidianSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, ObsidianOutline, RoundedCornerShape(16.dp))
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Elijah Bank Wallet",
                            style = MaterialTheme.typography.labelLarge,
                            color = MistGray
                        )
                        Text(
                            text = "$${"%,.2f".format(bankBalance)}",
                            style = MaterialTheme.typography.titleMedium,
                            color = SuccessMint,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        ProfileServicePill(
                            label = "Bank",
                            icon = Icons.Rounded.AccountBalance,
                            tint = NeonCyan,
                            onClick = { onOpenServiceSection(ServiceSection.BANKING) }
                        )
                        ProfileServicePill(
                            label = "Save",
                            icon = Icons.Rounded.Savings,
                            tint = SuccessMint,
                            onClick = { onOpenServiceSection(ServiceSection.SAVINGS) }
                        )
                        ProfileServicePill(
                            label = "Loans",
                            icon = Icons.Rounded.RequestQuote,
                            tint = WarningAmber,
                            onClick = { onOpenServiceSection(ServiceSection.LOANS) }
                        )
                        ProfileServicePill(
                            label = "Ads",
                            icon = Icons.Rounded.Campaign,
                            tint = PulseCoral,
                            onClick = { onOpenServiceSection(ServiceSection.ADS) }
                        )
                        ProfileServicePill(
                            label = "Studio",
                            icon = Icons.Rounded.Architecture,
                            tint = ElectricViolet,
                            onClick = { onOpenStudio(StudioToolId.PDF) }
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(16.dp))

        // Sub-tabs: Videos / Liked / Saved
        TabRow(
            selectedTabIndex = selectedTab,
            containerColor = ObsidianBlack,
            contentColor = Color.White,
            indicator = { tabPositions ->
                TabRowDefaults.SecondaryIndicator(
                    modifier = Modifier.tabIndicatorOffset(tabPositions[selectedTab]),
                    color = PulseCoral
                )
            }
        ) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                icon = { Icon(Icons.Outlined.VideoLibrary, contentDescription = stringResource(R.string.profile_tab_videos)) },
                text = { Text(stringResource(R.string.profile_tab_videos)) }
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                icon = { Icon(Icons.Outlined.FavoriteBorder, contentDescription = stringResource(R.string.profile_tab_liked)) },
                text = { Text(stringResource(R.string.profile_tab_liked)) }
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                icon = { Icon(Icons.Outlined.BookmarkBorder, contentDescription = stringResource(R.string.profile_tab_saved)) },
                text = { Text(stringResource(R.string.profile_tab_saved)) }
            )
        }

        if (displayedReels.isEmpty()) {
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
                        .size(136.dp)
                        .clip(RoundedCornerShape(20.dp))
                )
                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = stringResource(
                        when (selectedTab) {
                            0 -> R.string.profile_empty_videos
                            1 -> R.string.profile_empty_liked
                            else -> R.string.profile_empty_saved
                        }
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MistGray,
                    textAlign = TextAlign.Center
                )
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                contentPadding = PaddingValues(12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(displayedReels, key = { "${selectedTab}_${it.id}" }) { reel ->
                    Box {
                        MiniReelTile(
                            reel = reel,
                            onClick = { onSelectReel(reel) }
                        )
                        if (selectedTab == 0) {
                            Surface(
                                shape = CircleShape,
                                color = ObsidianBlack.copy(alpha = 0.7f),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(4.dp)
                            ) {
                                IconButton(
                                    onClick = { onDeleteReel(reel.id) },
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.DeleteOutline,
                                        contentDescription = stringResource(R.string.delete),
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showEditDialog) {
        var nameInput by remember { mutableStateOf(displayName) }
        var handleInput by remember { mutableStateOf(handle) }
        var bioInput by remember { mutableStateOf(bio) }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            containerColor = ObsidianSurface,
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text(stringResource(R.string.edit_profile_title)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { if (it.length <= 50) nameInput = it },
                        label = { Text("Display Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = handleInput,
                        onValueChange = { if (it.length <= 32) handleInput = it },
                        label = { Text("Handle") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = bioInput,
                        onValueChange = { if (it.length <= 160) bioInput = it },
                        label = { Text("Bio") },
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateProfile(nameInput, handleInput, bioInput)
                        showEditDialog = false
                    },
                    enabled = nameInput.isNotBlank() && handleInput.trim().length >= 2,
                    colors = ButtonDefaults.buttonColors(containerColor = PulseCoral)
                ) {
                    Text(stringResource(R.string.save_changes))
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text(stringResource(R.string.cancel), color = MistGray)
                }
            }
        )
    }
}

@Composable
private fun ProfileServicePill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianElevated)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Icon(imageVector = icon, contentDescription = label, tint = tint, modifier = Modifier.size(18.dp))
        Spacer(modifier = Modifier.height(3.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = Color.White)
    }
}

