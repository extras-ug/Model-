package com.example.ui.screens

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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Architecture
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Brush
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PhotoFilter
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AdCampaign
import com.example.data.model.BankAccount
import com.example.data.model.Reel
import com.example.studio.StudioToolId
import com.example.ui.components.formatCompactCount
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.MistGray
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.WarningAmber

@Composable
fun AdsSectionContent(
    campaigns: List<AdCampaign>,
    availableReels: List<Reel>,
    bankBalance: Double,
    onLaunchCampaign: (String, String, String, String, Double, Int) -> Unit,
    onToggleStatus: (AdCampaign) -> Unit,
    onBoostPerformance: (AdCampaign) -> Unit,
    onOpenCreateReel: () -> Unit
) {
    var showCreateAdDialog by remember { mutableStateOf(false) }

    val totalImpressions = campaigns.sumOf { it.impressions }
    val totalClicks = campaigns.sumOf { it.clicks }
    val activeCount = campaigns.count { it.status == "ACTIVE" }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = ObsidianSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, PulseCoral.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "VibeAds Studio",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Promote reels to For You & Discover",
                                style = MaterialTheme.typography.bodySmall,
                                color = MistGray
                            )
                        }
                        Button(
                            onClick = { showCreateAdDialog = true },
                            colors = ButtonDefaults.buttonColors(containerColor = PulseCoral),
                            modifier = Modifier.testTag("launch_ad_button")
                        ) {
                            Icon(Icons.Rounded.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Boost Reel")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        AdStatPill(label = "Impressions", value = formatCompactCount(totalImpressions), accent = NeonCyan)
                        AdStatPill(label = "Clicks", value = formatCompactCount(totalClicks), accent = SuccessMint)
                        AdStatPill(label = "Active Ads", value = activeCount.toString(), accent = WarningAmber)
                    }
                }
            }
        }

        if (campaigns.isEmpty()) {
            item {
                EmptyFinanceCard(
                    title = "No ad campaigns running",
                    subtitle = "Tap Boost Reel to promote any video clip and drive views & followers."
                )
            }
        } else {
            items(campaigns, key = { it.id }) { campaign ->
                val isActive = campaign.status == "ACTIVE"
                val ctr = if (campaign.impressions > 0L) {
                    (campaign.clicks.toDouble() / campaign.impressions.toDouble()) * 100.0
                } else {
                    0.0
                }
                val linkedReel = availableReels.firstOrNull { it.id == campaign.reelId }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ObsidianSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, ObsidianOutline, RoundedCornerShape(18.dp))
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = campaign.campaignTitle,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${campaign.goal} • ${campaign.targetAudience} • Budget $${"%.0f".format(campaign.totalBudget)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NeonCyan
                                )
                                if (linkedReel != null) {
                                    Text(
                                        text = "Reel: ${linkedReel.creatorHandle} — ${linkedReel.caption}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MistGray,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isActive) SuccessMint.copy(alpha = 0.2f) else MistGray.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = campaign.status,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isActive) SuccessMint else MistGray,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${formatCompactCount(campaign.impressions)} views",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                            Text(
                                text = "${formatCompactCount(campaign.clicks)} clicks",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White
                            )
                            Text(
                                text = "${"%.1f".format(ctr)}% CTR",
                                style = MaterialTheme.typography.labelMedium,
                                color = SuccessMint
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { onToggleStatus(campaign) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = if (isActive) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (isActive) "Pause" else "Resume", color = Color.White)
                            }
                            Button(
                                onClick = { onBoostPerformance(campaign) },
                                enabled = isActive,
                                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.TrendingUp,
                                    contentDescription = null,
                                    tint = Color.Black,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Refresh Stats", color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateAdDialog) {
        var selectedReelId by remember { mutableStateOf(availableReels.firstOrNull()?.id.orEmpty()) }
        var titleInput by remember { mutableStateOf("Viral Reel Boost") }
        var selectedGoal by remember { mutableStateOf("Views") }
        var audienceTag by remember { mutableStateOf("#vibe") }
        var dailyBudgetInput by remember { mutableStateOf("20") }
        var durationDays by remember { mutableIntStateOf(5) }

        val daily = dailyBudgetInput.toDoubleOrNull() ?: 0.0
        val totalCost = daily * durationDays
        val estimatedReach = (totalCost * 420).toLong()

        AlertDialog(
            onDismissRequest = { showCreateAdDialog = false },
            containerColor = ObsidianSurface,
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text("Create Reel Ad Campaign") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (availableReels.isEmpty()) {
                        Text(
                            text = "Publish a reel first to promote it.",
                            style = MaterialTheme.typography.bodySmall,
                            color = WarningAmber
                        )
                        OutlinedButton(onClick = {
                            showCreateAdDialog = false
                            onOpenCreateReel()
                        }) {
                            Text("Create Reel Now", color = NeonCyan)
                        }
                    } else {
                        Text("Target Reel", style = MaterialTheme.typography.labelMedium, color = MistGray)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(availableReels.take(8), key = { it.id }) { reel ->
                                FilterChip(
                                    selected = selectedReelId == reel.id,
                                    onClick = { selectedReelId = reel.id },
                                    label = {
                                        Text(
                                            text = reel.creatorHandle,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                )
                            }
                        }
                        OutlinedTextField(
                            value = titleInput,
                            onValueChange = { titleInput = it },
                            label = { Text("Campaign Title") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("Views", "Followers", "Clicks").forEach { goal ->
                                FilterChip(
                                    selected = selectedGoal == goal,
                                    onClick = { selectedGoal = goal },
                                    label = { Text(goal) }
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = dailyBudgetInput,
                                onValueChange = { dailyBudgetInput = it },
                                label = { Text("Daily ($)") },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = audienceTag,
                                onValueChange = { audienceTag = it },
                                label = { Text("Audience Tag") },
                                singleLine = true,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf(3, 5, 7).forEach { days ->
                                FilterChip(
                                    selected = durationDays == days,
                                    onClick = { durationDays = days },
                                    label = { Text("${days}d") }
                                )
                            }
                        }
                        Text(
                            text = "Total: $${"%,.2f".format(totalCost)} • Est. ${formatCompactCount(estimatedReach)} views (Bank: $${"%,.2f".format(bankBalance)})",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onLaunchCampaign(selectedReelId, titleInput, selectedGoal, audienceTag, daily, durationDays)
                        showCreateAdDialog = false
                    },
                    enabled = selectedReelId.isNotBlank() && daily in 5.0..500.0 && totalCost <= bankBalance,
                    colors = ButtonDefaults.buttonColors(containerColor = PulseCoral)
                ) {
                    Text("Launch Ad")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateAdDialog = false }) {
                    Text("Cancel", color = MistGray)
                }
            }
        )
    }
}

@Composable
fun MoreServicesSectionContent(
    bankAccount: BankAccount?,
    onPayServiceBill: (String, String, Double) -> Unit,
    onClaimCreatorEarnings: () -> Unit,
    onToggleCardFrozen: () -> Unit,
    onUpdateCardSpendLimit: (Double) -> Unit,
    onOpenActivity: () -> Unit,
    onOpenAds: () -> Unit,
    onOpenStudio: (StudioToolId) -> Unit
) {
    var activeBillCategory by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showLimitDialog by remember { mutableStateOf(false) }

    val cardFrozen = bankAccount?.cardFrozen == true

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Virtual Debit Card
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Transparent,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (cardFrozen) ErrorRed.copy(alpha = 0.6f) else ElectricViolet.copy(alpha = 0.6f),
                        RoundedCornerShape(20.dp)
                    )
                    .clip(RoundedCornerShape(20.dp))
            ) {
                Column(
                    modifier = Modifier
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    ObsidianElevated,
                                    ElectricViolet.copy(alpha = 0.25f)
                                )
                            )
                        )
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Rounded.CreditCard, contentDescription = null, tint = NeonCyan)
                            Text(
                                text = "VibeCard Virtual •••• ${bankAccount?.virtualCardLast4 ?: "8419"}",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = if (cardFrozen) ErrorRed.copy(alpha = 0.22f) else SuccessMint.copy(alpha = 0.22f)
                        ) {
                            Text(
                                text = if (cardFrozen) "FROZEN" else "ACTIVE",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (cardFrozen) ErrorRed else SuccessMint,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }

                    Text(
                        text = "Monthly spend limit: $${"%,.0f".format(bankAccount?.monthlySpendLimit ?: 5000.0)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MistGray
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = onToggleCardFrozen,
                            modifier = Modifier.weight(1f).testTag("toggle_card_freeze_button")
                        ) {
                            Icon(
                                imageVector = if (cardFrozen) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = if (cardFrozen) SuccessMint else WarningAmber,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (cardFrozen) "Unfreeze" else "Freeze Card", color = Color.White)
                        }
                        OutlinedButton(
                            onClick = { showLimitDialog = true },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Set Limit", color = NeonCyan)
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Creative & Architecture Suite",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        item {
            ServiceActionRowCard(
                title = ".PDF Document Studio",
                subtitle = "Create, spec & preview real multi-page .pdf files",
                icon = Icons.Rounded.PictureAsPdf,
                accent = PulseCoral,
                buttonLabel = "Open .PDF",
                onClick = { onOpenStudio(StudioToolId.PDF) },
                testTag = "service_open_pdf"
            )
        }

        item {
            ServiceActionRowCard(
                title = "PS Raster Photo Lab",
                subtitle = "Color grading, contrast/saturation sliders & PNG export",
                icon = Icons.Rounded.PhotoFilter,
                accent = NeonCyan,
                buttonLabel = "Open PS",
                onClick = { onOpenStudio(StudioToolId.PHOTOSHOP) },
                testTag = "service_open_ps"
            )
        }

        item {
            ServiceActionRowCard(
                title = "Illustrator Vector Studio",
                subtitle = "Logo emblems, shapes & clean .SVG vector export",
                icon = Icons.Rounded.Brush,
                accent = WarningAmber,
                buttonLabel = "Open AI",
                onClick = { onOpenStudio(StudioToolId.ILLUSTRATOR) },
                testTag = "service_open_illustrator"
            )
        }

        item {
            ServiceActionRowCard(
                title = "Premiere Timeline Pro",
                subtitle = "Trim cuts, speed ramps, LUTs & 9:16 reel framing",
                icon = Icons.Rounded.Movie,
                accent = ElectricViolet,
                buttonLabel = "Open PR",
                onClick = { onOpenStudio(StudioToolId.PREMIERE) },
                testTag = "service_open_premiere"
            )
        }

        item {
            ServiceActionRowCard(
                title = "Audition Audio Mixer",
                subtitle = "Multi-track stem faders, noise gate & EQ mastering",
                icon = Icons.Rounded.GraphicEq,
                accent = SuccessMint,
                buttonLabel = "Open AU",
                onClick = { onOpenStudio(StudioToolId.AUDITION) },
                testTag = "service_open_audition"
            )
        }

        item {
            ServiceActionRowCard(
                title = "Architecture CAD & BIM",
                subtitle = "2D floor plans, area/paint/flooring takeoff & .PDF",
                icon = Icons.Rounded.Architecture,
                accent = NeonCyan,
                buttonLabel = "Open CAD",
                onClick = { onOpenStudio(StudioToolId.ARCHITECTURE) },
                testTag = "service_open_architecture"
            )
        }

        item {
            Text(
                text = "More Creator & Payment Services",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        item {
            ServiceActionRowCard(
                title = "Creator Rewards & Payouts",
                subtitle = "Claim instant earnings from your reel engagement",
                icon = Icons.Rounded.AutoAwesome,
                accent = SuccessMint,
                buttonLabel = "Claim",
                onClick = onClaimCreatorEarnings,
                testTag = "service_claim_rewards_button"
            )
        }

        item {
            ServiceActionRowCard(
                title = "Airtime & Mobile Data",
                subtitle = "Instant top-up for mobile calls and 5G bundles",
                icon = Icons.Rounded.PhoneAndroid,
                accent = NeonCyan,
                buttonLabel = "Top Up",
                onClick = { activeBillCategory = "Airtime & Data Top-Up" to "Phone Number" },
                testTag = "service_airtime_button"
            )
        }

        item {
            ServiceActionRowCard(
                title = "Fiber Internet & Studio Wi-Fi",
                subtitle = "Pay home or studio broadband bills seamlessly",
                icon = Icons.Rounded.Wifi,
                accent = ElectricViolet,
                buttonLabel = "Pay Bill",
                onClick = { activeBillCategory = "Studio Fiber Internet" to "Account / Router ID" },
                testTag = "service_internet_button"
            )
        }

        item {
            ServiceActionRowCard(
                title = "Electricity & Utility Bills",
                subtitle = "Settle power & studio utility meters in one tap",
                icon = Icons.Rounded.Bolt,
                accent = WarningAmber,
                buttonLabel = "Pay",
                onClick = { activeBillCategory = "Studio Power Utility" to "Meter Number" },
                testTag = "service_power_button"
            )
        }

        item {
            ServiceActionRowCard(
                title = "Promote Reels with VibeAds",
                subtitle = "Launch targeted ad campaigns for your clips",
                icon = Icons.Rounded.Campaign,
                accent = PulseCoral,
                buttonLabel = "Open Ads",
                onClick = onOpenAds,
                testTag = "service_open_ads_button"
            )
        }

        item {
            ServiceActionRowCard(
                title = "Likes, Saves & Follows Activity",
                subtitle = "Review your recent social interactions",
                icon = Icons.Rounded.History,
                accent = MistGray,
                buttonLabel = "View",
                onClick = onOpenActivity,
                testTag = "service_open_activity_button"
            )
        }
    }

    activeBillCategory?.let { (serviceTitle, refLabel) ->
        var referenceInput by remember { mutableStateOf("") }
        var amountInput by remember { mutableStateOf("25") }
        AlertDialog(
            onDismissRequest = { activeBillCategory = null },
            containerColor = ObsidianSurface,
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text(serviceTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Bank Balance: $${"%,.2f".format(bankAccount?.balance ?: 0.0)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = NeonCyan
                    )
                    OutlinedTextField(
                        value = referenceInput,
                        onValueChange = { referenceInput = it },
                        label = { Text(refLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it },
                        label = { Text("Amount (USD)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                val parsed = amountInput.toDoubleOrNull() ?: 0.0
                Button(
                    onClick = {
                        onPayServiceBill(serviceTitle, referenceInput, parsed)
                        activeBillCategory = null
                    },
                    enabled = referenceInput.isNotBlank() && parsed > 0.0,
                    colors = ButtonDefaults.buttonColors(containerColor = PulseCoral)
                ) {
                    Text("Pay Now")
                }
            },
            dismissButton = {
                TextButton(onClick = { activeBillCategory = null }) {
                    Text("Cancel", color = MistGray)
                }
            }
        )
    }

    if (showLimitDialog) {
        var limitInput by remember { mutableStateOf((bankAccount?.monthlySpendLimit ?: 5000.0).toInt().toString()) }
        AlertDialog(
            onDismissRequest = { showLimitDialog = false },
            containerColor = ObsidianSurface,
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text("Set Monthly Card Limit") },
            text = {
                OutlinedTextField(
                    value = limitInput,
                    onValueChange = { limitInput = it },
                    label = { Text("Limit ($100 - $25,000)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                val parsed = limitInput.toDoubleOrNull() ?: 0.0
                Button(
                    onClick = {
                        onUpdateCardSpendLimit(parsed)
                        showLimitDialog = false
                    },
                    enabled = parsed in 100.0..25000.0,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan)
                ) {
                    Text("Save", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showLimitDialog = false }) {
                    Text("Cancel", color = MistGray)
                }
            }
        )
    }
}

@Composable
private fun AdStatPill(label: String, value: String, accent: Color) {
    Column {
        Text(text = value, style = MaterialTheme.typography.titleMedium, color = accent, fontWeight = FontWeight.Bold)
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MistGray)
    }
}

@Composable
private fun ServiceActionRowCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accent: Color,
    buttonLabel: String,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ObsidianSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianOutline, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = accent)
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MistGray,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = accent.copy(alpha = 0.18f),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Text(
                    text = buttonLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = accent,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                )
            }
        }
    }
}
