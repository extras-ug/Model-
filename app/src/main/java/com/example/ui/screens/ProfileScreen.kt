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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Login
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.rounded.AddAPhoto
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.Phone
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import com.example.data.repository.ImageUploadHelper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import android.widget.Toast
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.auth.AuthManager
import com.example.auth.CloudflareAuthClient
import com.example.auth.PhoneLoginHelper
import com.example.data.model.CountryCurrencyHelper
import com.example.data.model.Reel
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.ui.components.formatCompactCount
import com.example.ui.theme.MistGray
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.WarningAmber
import kotlinx.coroutines.launch

@Composable
fun ProfileScreen(
    userProfile: UserProfile?,
    myReels: List<Reel>,
    publicReelsState: UiState<List<Reel>>,
    likedReelIds: Set<String>,
    savedReelIds: Set<String>,
    followingCount: Int,
    unreadAlertsCount: Int = 0,
    accountNumber: String = "",
    phoneNumber: String = "",
    isPhoneVerified: Boolean = false,
    giftCoins: Long = 0L,
    giftDiamonds: Long = 0L,
    onOpenGiftsHub: () -> Unit = {},
    onUpdateProfile: (displayName: String, handle: String, bio: String) -> Unit,
    onUploadProfilePhoto: (android.net.Uri) -> Unit = {},
    onRemoveProfilePhoto: () -> Unit = {},
    onDeleteReel: (String) -> Unit,
    onSelectReel: (Reel) -> Unit,
    onOpenActivity: () -> Unit,
    onVerifyPhoneSaved: (String) -> Unit = {},
    onSignOut: () -> Unit = {},
    onDeleteAccount: () -> Unit = {},
    isGuestMode: Boolean = false,
    onSignInWithGoogle: () -> Unit = {}
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    var selectedTab by remember { mutableIntStateOf(0) }
    var showEditDialog by remember { mutableStateOf(false) }
    var showVerifyPhoneDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }

    val avatarPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onUploadProfilePhoto(uri)
        }
    }
    val avatarUrl = userProfile?.avatarUrl.orEmpty()
    val decodedAvatarBitmap = remember(avatarUrl) {
        if (ImageUploadHelper.isDataImageUrl(avatarUrl)) {
            ImageUploadHelper.decodeBitmapOrNull(avatarUrl)?.asImageBitmap()
        } else null
    }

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

    val displayName = userProfile?.displayName?.ifBlank { "Creator" } ?: "Creator"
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
                Box {
                    IconButton(
                        onClick = onOpenActivity,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("profile_activity_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChatBubble,
                            contentDescription = "Chats",
                            tint = SuccessMint
                        )
                    }
                    if (unreadAlertsCount > 0) {
                        Surface(
                            shape = CircleShape,
                            color = PulseCoral,
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 6.dp, end = 6.dp)
                        ) {
                            Text(
                                text = if (unreadAlertsCount > 99) "99+" else unreadAlertsCount.toString(),
                                color = Color.White,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                            )
                        }
                    }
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
                if (!isGuestMode || CloudflareAuthClient.currentSession(context) != null) {
                    IconButton(
                        onClick = { showDeleteAccountDialog = true },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("profile_delete_account_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Delete Account",
                            tint = PulseCoral.copy(alpha = 0.85f)
                        )
                    }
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
                    .size(92.dp)
                    .clickable {
                        avatarPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    }
                    .testTag("profile_avatar_upload_button"),
                contentAlignment = Alignment.Center
            ) {
                Box(
                    modifier = Modifier
                        .size(84.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(PulseCoral, NeonCyan)))
                        .border(2.dp, Color.White.copy(alpha = 0.7f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    when {
                        decodedAvatarBitmap != null -> Image(
                            bitmap = decodedAvatarBitmap,
                            contentDescription = "Profile photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        ImageUploadHelper.isRemoteHttpsUrl(avatarUrl) -> AsyncImage(
                            model = avatarUrl,
                            contentDescription = "Profile photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        else -> Text(
                            text = displayName.firstOrNull()?.uppercaseChar()?.toString() ?: "C",
                            style = MaterialTheme.typography.displaySmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = NeonCyan,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(28.dp)
                        .border(2.dp, ObsidianBlack, CircleShape)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AddAPhoto,
                            contentDescription = "Upload profile photo",
                            tint = Color.Black,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }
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

            val localVerifiedPhone = remember(phoneNumber, isPhoneVerified) {
                isPhoneVerified || PhoneLoginHelper.isPhoneVerified(context, phoneNumber.ifBlank { null })
            }
            val shownPhone = phoneNumber.ifBlank { PhoneLoginHelper.getVerifiedPhone(context) }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (localVerifiedPhone) SuccessMint.copy(alpha = 0.45f) else NeonCyan.copy(alpha = 0.35f),
                        RoundedCornerShape(14.dp)
                    )
                    .testTag("profile_id_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = "Verified ID",
                        tint = if (localVerifiedPhone) SuccessMint else NeonCyan,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Elijah ID: ${accountNumber.ifBlank { "Assigning…" }}",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        val formattedShownPhone = remember(shownPhone) {
                            if (shownPhone.isNotBlank()) PhoneLoginHelper.formatPhoneDisplay(shownPhone) else ""
                        }
                        Text(
                            text = when {
                                formattedShownPhone.isNotBlank() && localVerifiedPhone -> "Phone: $formattedShownPhone • Verified"
                                formattedShownPhone.isNotBlank() -> "Phone: $formattedShownPhone • Unverified"
                                else -> "No verified phone linked yet"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (localVerifiedPhone) SuccessMint else WarningAmber
                        )
                    }
                    TextButton(
                        onClick = { showVerifyPhoneDialog = true },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("profile_verify_phone_button")
                    ) {
                        Text(
                            text = if (localVerifiedPhone) "Change" else "Verify Phone",
                            color = if (localVerifiedPhone) NeonCyan else SuccessMint,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                    if (accountNumber.isNotBlank()) {
                        IconButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(accountNumber))
                                Toast.makeText(context, "Copied Elijah ID: $accountNumber", Toast.LENGTH_SHORT).show()
                            },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("copy_profile_id_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = "Copy Elijah ID",
                                tint = NeonCyan,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = ObsidianSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, WarningAmber.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onOpenGiftsHub)
                    .testTag("profile_gifts_hub_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(36.dp)
                                .clip(CircleShape)
                                .background(WarningAmber.copy(alpha = 0.18f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CardGiftcard,
                                contentDescription = "Gifts and Coins",
                                tint = WarningAmber,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Gifts & Coins",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Top up coins, cash out diamonds & history",
                                style = MaterialTheme.typography.labelSmall,
                                color = MistGray
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(14.dp))
                            Text(
                                text = formatCompactCount(giftCoins),
                                color = WarningAmber,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(Icons.Rounded.Diamond, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(14.dp))
                            Text(
                                text = formatCompactCount(giftDiamonds),
                                color = NeonCyan,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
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
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .size(48.dp)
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

    if (showDeleteAccountDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteAccountDialog = false },
            containerColor = ObsidianSurface,
            titleContentColor = Color.White,
            title = { Text("Delete Account?", fontWeight = FontWeight.Bold) },
            text = {
                Text(
                    text = "This permanently deletes your Elijah profile and phone/handle lookup records from Firestore and signs you out. (Android does not allow apps to run code automatically during uninstall, so use this before uninstalling if you want your account removed.)",
                    style = MaterialTheme.typography.bodySmall,
                    color = MistGray
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteAccountDialog = false
                        onDeleteAccount()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PulseCoral,
                        contentColor = Color.White
                    ),
                    modifier = Modifier.testTag("confirm_delete_account_button")
                ) {
                    Text("Delete Permanently", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAccountDialog = false }) {
                    Text(stringResource(R.string.cancel), color = MistGray)
                }
            }
        )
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
                Column(
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = {
                                avatarPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("edit_profile_upload_photo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AddAPhoto,
                                contentDescription = null,
                                tint = NeonCyan,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (avatarUrl.isBlank()) "Upload Photo" else "Change Photo", color = Color.White)
                        }
                        if (avatarUrl.isNotBlank()) {
                            TextButton(
                                onClick = onRemoveProfilePhoto,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("edit_profile_remove_photo_button")
                            ) {
                                Text("Remove", color = PulseCoral)
                            }
                        }
                    }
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

    if (showVerifyPhoneDialog) {
        VerifyPhoneDialog(
            initialPhone = phoneNumber.ifBlank { PhoneLoginHelper.getLastPhone(context) },
            onVerified = { verifiedE164 ->
                onVerifyPhoneSaved(verifiedE164)
                showVerifyPhoneDialog = false
            },
            onDismiss = { showVerifyPhoneDialog = false }
        )
    }
}

@Composable
private fun VerifyPhoneDialog(
    initialPhone: String,
    onVerified: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val savedCountry = remember {
        CountryCurrencyHelper.findByIso(PhoneLoginHelper.getSavedCountryIso(context))
            ?: CountryCurrencyHelper.detectDeviceCountry(context)
    }
    var phoneInput by remember(initialPhone) { mutableStateOf(initialPhone) }
    var otpInput by remember { mutableStateOf("") }
    var challengeToken by remember { mutableStateOf<String?>(null) }
    var activeE164 by remember { mutableStateOf("") }
    var isProcessing by remember { mutableStateOf(false) }
    var statusText by remember { mutableStateOf<String?>(null) }
    var errorText by remember { mutableStateOf<String?>(null) }

    val defaultDialDigits = remember(savedCountry) {
        savedCountry.dialCode.filter { it.isDigit() }.ifBlank { "256" }
    }
    val previewE164 = remember(phoneInput, defaultDialDigits) {
        PhoneLoginHelper.toE164Phone(phoneInput, defaultDialDigits)
    }
    val phoneValid = remember(phoneInput) { PhoneLoginHelper.isValidLoginPhone(phoneInput) }

    AlertDialog(
        onDismissRequest = { if (!isProcessing) onDismiss() },
        containerColor = ObsidianSurface,
        titleContentColor = Color.White,
        textContentColor = Color.White,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.VerifiedUser, contentDescription = null, tint = SuccessMint)
                Text("Verify Phone Number", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Verify your number with a 6-digit SMS code sent by our Cloudflare backend, or use Instant SIM verification.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MistGray
                )

                Button(
                    onClick = {
                        if (isProcessing) return@Button
                        isProcessing = true
                        errorText = null
                        statusText = null
                        scope.launch {
                            AuthManager.verifyWithFirebasePnv(context)
                                .onSuccess { verified ->
                                    PhoneLoginHelper.saveVerifiedPhone(context, verified)
                                    isProcessing = false
                                    onVerified(verified)
                                }
                                .onFailure { err ->
                                    isProcessing = false
                                    errorText = err.localizedMessage
                                        ?: "Instant SIM verification unavailable. Use SMS verification below."
                                }
                        }
                    },
                    enabled = !isProcessing,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan, contentColor = Color.Black),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("profile_pnv_verify_button")
                ) {
                    if (isProcessing && challengeToken == null) {
                        CircularProgressIndicator(color = Color.Black, modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                    } else {
                        Icon(Icons.Rounded.VerifiedUser, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text("Instant SIM Verify (Zero SMS Wait)", fontWeight = FontWeight.Bold)
                }

                HorizontalDivider(color = ObsidianOutline)

                OutlinedTextField(
                    value = phoneInput,
                    onValueChange = {
                        if (it.length <= 24) {
                            phoneInput = it
                            errorText = null
                        }
                    },
                    label = { Text("Phone Number") },
                    placeholder = { Text("0712345678 or +256…") },
                    leadingIcon = { Icon(Icons.Rounded.Phone, contentDescription = null, tint = SuccessMint) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("profile_verify_phone_input")
                )

                if (phoneValid) {
                    Text(
                        text = "SMS Destination: ${PhoneLoginHelper.formatPhoneDisplay(previewE164, defaultDialDigits)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = SuccessMint
                    )
                }

                if (phoneInput.isNotBlank() || PhoneLoginHelper.getLastPhone(context).isNotBlank()) {
                    TextButton(
                        onClick = {
                            PhoneLoginHelper.clearAllSavedPhones(context)
                            phoneInput = ""
                            otpInput = ""
                            challengeToken = null
                            activeE164 = ""
                            errorText = null
                            statusText = "Saved phone cleared from this device."
                        },
                        enabled = !isProcessing,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("profile_clear_saved_phone_button")
                    ) {
                        Text(
                            text = "Clear saved phone on this device",
                            style = MaterialTheme.typography.labelMedium,
                            color = PulseCoral,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (challengeToken != null) {
                    OutlinedTextField(
                        value = otpInput,
                        onValueChange = { raw ->
                            otpInput = raw.filter { it.isDigit() }.take(6)
                            errorText = null
                        },
                        label = { Text("6-Digit SMS Code") },
                        placeholder = { Text("123456") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_verify_otp_input")
                    )
                }

                if (!statusText.isNullOrBlank()) {
                    Text(
                        text = statusText.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = NeonCyan
                    )
                }
                if (!errorText.isNullOrBlank()) {
                    Text(
                        text = errorText.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = PulseCoral
                    )
                }
            }
        },
        confirmButton = {
            if (challengeToken == null) {
                Button(
                    onClick = {
                        if (isProcessing) return@Button
                        val e164 = PhoneLoginHelper.toE164Phone(phoneInput, defaultDialDigits)
                        if (!PhoneLoginHelper.isValidE164Phone(e164)) {
                            errorText = "Enter a valid phone number with country code."
                            return@Button
                        }
                        isProcessing = true
                        errorText = null
                        statusText = null
                        activeE164 = e164
                        scope.launch {
                            CloudflareAuthClient.sendVerificationCode(
                                e164Phone = e164,
                                purpose = "LINK_PHONE"
                            ).onSuccess { challenge ->
                                challengeToken = challenge.challengeToken
                                statusText = "Code sent via Cloudflare to ${challenge.maskedPhone}."
                            }.onFailure { err ->
                                errorText = err.localizedMessage ?: "Could not send SMS code right now."
                            }
                            isProcessing = false
                        }
                    },
                    enabled = !isProcessing && phoneValid,
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessMint, contentColor = Color.Black),
                    modifier = Modifier.testTag("profile_send_sms_code_button")
                ) {
                    Icon(Icons.Rounded.Sms, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Send SMS Code", fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = {
                        val token = challengeToken ?: return@Button
                        isProcessing = true
                        errorText = null
                        scope.launch {
                            val hasCfSession = CloudflareAuthClient.currentSession(context) != null
                            CloudflareAuthClient.verifyCode(
                                context = context,
                                e164Phone = activeE164,
                                otpCode = otpInput,
                                challengeToken = token,
                                countryIso = savedCountry.isoCode,
                                persistSession = hasCfSession
                            ).onSuccess { session ->
                                val confirmed = session.user.phone.ifBlank { activeE164 }
                                PhoneLoginHelper.saveVerifiedPhone(context, confirmed)
                                isProcessing = false
                                onVerified(confirmed)
                            }.onFailure { err ->
                                errorText = err.localizedMessage ?: "Invalid verification code."
                                isProcessing = false
                            }
                        }
                    },
                    enabled = !isProcessing && otpInput.length == 6,
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessMint, contentColor = Color.Black),
                    modifier = Modifier.testTag("profile_confirm_otp_button")
                ) {
                    Text("Confirm Code", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isProcessing) {
                Text(stringResource(R.string.cancel), color = MistGray)
            }
        }
    )
}

