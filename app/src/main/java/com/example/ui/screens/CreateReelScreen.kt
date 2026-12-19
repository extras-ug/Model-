package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.ui.layout.ContentScale
import coil.compose.AsyncImage
import coil.request.ImageRequest
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.LibraryVideoClip
import com.example.data.model.SoundTrack
import com.example.data.model.VibeReelCatalog
import com.example.ui.components.ReelVideoPlayer
import com.example.ui.components.parseHexColor
import com.example.ui.theme.MistGray
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PulseCoral

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreateReelScreen(
    libraryClips: List<LibraryVideoClip>,
    sounds: List<SoundTrack>,
    hashtags: List<String>,
    initialSoundTitle: String? = null,
    initialVideoUri: Uri? = null,
    isPublishing: Boolean,
    onClose: () -> Unit,
    onPublish: (
        pickedLocalUri: Uri?,
        remoteVideoUrl: String?,
        caption: String,
        soundTitle: String,
        hashtags: List<String>,
        accentColorHex: String,
        visibility: String,
        pickedImageUri: Uri?
    ) -> Unit
) {
    BackHandler(onBack = onClose)

    val activeClips = libraryClips.ifEmpty { VibeReelCatalog.libraryVideoClips }
    val activeSounds = sounds.ifEmpty { VibeReelCatalog.sounds }
    val activeHashtags = hashtags.ifEmpty { VibeReelCatalog.trendingHashtags }

    val context = LocalContext.current
    val initialIsRemote = initialVideoUri?.scheme?.startsWith("http") == true
    var pickedLocalUri by remember(initialVideoUri) {
        mutableStateOf(if (initialVideoUri != null && !initialIsRemote) initialVideoUri else null)
    }
    var pickedImageUri by remember { mutableStateOf<Uri?>(null) }
    var selectedClip by remember { mutableStateOf(activeClips.first()) }
    var useLocalVideo by remember(initialVideoUri) {
        mutableStateOf(initialVideoUri != null && !initialIsRemote)
    }
    var useLocalImage by remember { mutableStateOf(false) }

    var caption by remember { mutableStateOf(selectedClip.defaultCaption) }
    var selectedSound by remember {
        mutableStateOf(initialSoundTitle ?: selectedClip.defaultSound)
    }
    var selectedTags by remember { mutableStateOf(selectedClip.defaultHashtags) }
    var visibility by remember { mutableStateOf("public") }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedLocalUri = uri
            useLocalVideo = true
            useLocalImage = false
            pickedImageUri = null
        }
    }

    val imagePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            pickedImageUri = uri
            useLocalImage = true
            useLocalVideo = false
        }
    }

    val previewUrl = if (useLocalVideo && pickedLocalUri != null) {
        pickedLocalUri.toString()
    } else {
        selectedClip.videoUrl
    }

    Surface(
        color = ObsidianBlack,
        modifier = Modifier.fillMaxSize()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .widthIn(max = 600.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.cancel),
                        tint = Color.White
                    )
                }
                Text(
                    text = stringResource(R.string.create_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White
                )
                Spacer(modifier = Modifier.width(48.dp))
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                // Live Video / Photo Preview Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.56f)
                        .aspectRatio(9f / 15f)
                        .align(Alignment.CenterHorizontally)
                        .clip(RoundedCornerShape(20.dp))
                        .border(1.dp, ObsidianOutline, RoundedCornerShape(20.dp))
                ) {
                    if (useLocalImage && pickedImageUri != null) {
                        AsyncImage(
                            model = remember(pickedImageUri) {
                                ImageRequest.Builder(context)
                                    .data(pickedImageUri)
                                    .crossfade(true)
                                    .build()
                            },
                            contentDescription = "Selected image preview",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        ReelVideoPlayer(
                            videoUrl = previewUrl,
                            isActive = true,
                            isPausedByUser = false,
                            isMuted = true,
                            accentColor = parseHexColor(selectedClip.accentHex)
                        )
                    }
                }

                // Zero-permission Photo Picker buttons (Video or Image)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            videoPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("pick_video_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VideoLibrary,
                            contentDescription = null,
                            tint = NeonCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (useLocalVideo && pickedLocalUri != null) "Video Ready" else "Pick Video",
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            imagePickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                            )
                        },
                        modifier = Modifier
                            .weight(1f)
                            .height(50.dp)
                            .testTag("pick_image_button"),
                        shape = MaterialTheme.shapes.medium
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AddPhotoAlternate,
                            contentDescription = null,
                            tint = PulseCoral,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (useLocalImage && pickedImageUri != null) "Image Ready" else "Upload Image",
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                }

                // Elijah Media Library row
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.create_use_library),
                        style = MaterialTheme.typography.labelLarge,
                        color = MistGray
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(activeClips) { clip ->
                            val isSelected = !useLocalVideo && !useLocalImage && selectedClip.id == clip.id
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    useLocalVideo = false
                                    useLocalImage = false
                                    pickedImageUri = null
                                    selectedClip = clip
                                    caption = clip.defaultCaption
                                    selectedSound = clip.defaultSound
                                    selectedTags = clip.defaultHashtags
                                },
                                label = { Text(clip.label) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = ObsidianSurface,
                                    labelColor = MistGray,
                                    selectedContainerColor = NeonCyan.copy(alpha = 0.22f),
                                    selectedLabelColor = NeonCyan
                                )
                            )
                        }
                    }
                }

                // Caption input
                OutlinedTextField(
                    value = caption,
                    onValueChange = { if (it.length <= 300) caption = it },
                    label = { Text(stringResource(R.string.create_caption_label)) },
                    placeholder = { Text(stringResource(R.string.create_caption_hint), color = MistGray) },
                    minLines = 2,
                    maxLines = 4,
                    shape = MaterialTheme.shapes.medium,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ObsidianSurface,
                        unfocusedContainerColor = ObsidianSurface,
                        focusedBorderColor = PulseCoral,
                        unfocusedBorderColor = ObsidianOutline,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("create_caption_input")
                )

                // Sound track picker
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.create_sound_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MistGray
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(activeSounds) { sound ->
                            val isSelected = selectedSound == sound.title
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedSound = sound.title },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.MusicNote,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(sound.title) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = ObsidianSurface,
                                    labelColor = MistGray,
                                    selectedContainerColor = PulseCoral,
                                    selectedLabelColor = Color.White
                                )
                            )
                        }
                    }
                }

                // Hashtags picker
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = stringResource(R.string.create_hashtags_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MistGray
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        activeHashtags.filter { it != "All" }.forEach { tag ->
                            val isSelected = selectedTags.contains(tag)
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    selectedTags = if (isSelected) {
                                        selectedTags - tag
                                    } else {
                                        (selectedTags + tag).take(8)
                                    }
                                },
                                label = { Text(tag) },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = ObsidianSurface,
                                    labelColor = MistGray,
                                    selectedContainerColor = ObsidianElevated,
                                    selectedLabelColor = NeonCyan
                                )
                            )
                        }
                    }
                }

                // Visibility selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    VisibilityCard(
                        title = stringResource(R.string.create_visibility_public),
                        icon = Icons.Rounded.Public,
                        selected = visibility == "public",
                        onClick = { visibility = "public" },
                        modifier = Modifier.weight(1f)
                    )
                    VisibilityCard(
                        title = stringResource(R.string.create_visibility_private),
                        icon = Icons.Rounded.Lock,
                        selected = visibility == "private",
                        onClick = { visibility = "private" },
                        modifier = Modifier.weight(1f)
                    )
                }

                Button(
                    onClick = {
                        onPublish(
                            if (useLocalVideo) pickedLocalUri else null,
                            if (!useLocalVideo && !useLocalImage) selectedClip.videoUrl else null,
                            caption,
                            selectedSound,
                            selectedTags,
                            selectedClip.accentHex,
                            visibility,
                            if (useLocalImage) pickedImageUri else null
                        )
                    },
                    enabled = !isPublishing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("publish_reel_button"),
                    shape = MaterialTheme.shapes.large,
                    colors = ButtonDefaults.buttonColors(containerColor = PulseCoral)
                ) {
                    if (isPublishing) {
                        CircularProgressIndicator(
                            color = Color.White,
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(stringResource(R.string.create_publishing))
                    } else {
                        Text(
                            text = stringResource(R.string.create_publish),
                            style = MaterialTheme.typography.titleMedium
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun VisibilityCard(
    title: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (selected) PulseCoral.copy(alpha = 0.16f) else ObsidianSurface,
        modifier = modifier
            .border(
                width = 1.dp,
                color = if (selected) PulseCoral else ObsidianOutline,
                shape = MaterialTheme.shapes.medium
            )
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) PulseCoral else MistGray,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) Color.White else MistGray
            )
        }
    }
}
