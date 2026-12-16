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
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PhotoFilter
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.WaterDrop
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AdCampaign
import com.example.data.model.BankAccount
import com.example.data.model.BankTransaction
import com.example.data.model.CountryCurrencyHelper
import com.example.data.model.LoanRecord
import com.example.data.model.Reel
import com.example.data.model.SavingsVault
import com.example.payments.ObPayPurpose
import com.example.studio.StudioToolId
import com.example.ui.components.FinancialCalculatorsCard
import com.example.ui.components.StatementShareHelper
import com.example.ui.components.VirtualBankCardView
import com.example.ui.components.formatCompactCount
import com.example.ui.components.formatWalletAmount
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
    walletCurrency: String = "USD",
    onLaunchCampaign: (String, String, String, String, Double, Int) -> Unit,
    onToggleStatus: (AdCampaign) -> Unit,
    onOpenReel: (Reel) -> Unit,
    onOpenCreateReel: () -> Unit,
    onOpenMobileMoney: (ObPaySheetRequest) -> Unit = {}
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Ads Manager",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Active ads appear automatically after every 10 reels",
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
                        AdStatPill(label = "Real Views", value = formatCompactCount(totalImpressions), accent = NeonCyan)
                        AdStatPill(label = "Real Clicks", value = formatCompactCount(totalClicks), accent = SuccessMint)
                        AdStatPill(label = "Active Ads", value = activeCount.toString(), accent = WarningAmber)
                    }
                }
            }
        }

        if (campaigns.isEmpty()) {
            item {
                EmptyFinanceCard(
                    title = "No ad campaigns running",
                    subtitle = "Tap Boost Reel to promote a video into the 10-reel feed ad slot."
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
                            if (linkedReel != null) {
                                Button(
                                    onClick = { onOpenReel(linkedReel) },
                                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Visibility,
                                        contentDescription = null,
                                        tint = Color.Black,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Preview Reel", color = Color.Black, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCreateAdDialog) {
        var selectedReelId by remember { mutableStateOf(availableReels.firstOrNull()?.id.orEmpty()) }
        var titleInput by remember { mutableStateOf("Spotlight Boost") }
        var selectedGoal by remember { mutableStateOf("Views") }
        var audienceTag by remember { mutableStateOf("#elijah") }
        var dailyBudgetInput by remember { mutableStateOf("20") }
        var durationDays by remember { mutableIntStateOf(5) }
        var payWithMobileMoney by remember { mutableStateOf(false) }

        val daily = dailyBudgetInput.toDoubleOrNull() ?: 0.0
        val totalCost = daily * durationDays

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
                            items(availableReels.take(12), key = { it.id }) { reel ->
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
                                label = { Text("Daily ($walletCurrency)") },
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
                        Text("Payment Method", style = MaterialTheme.typography.labelSmall, color = MistGray)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilterChip(
                                selected = !payWithMobileMoney,
                                onClick = { payWithMobileMoney = false },
                                label = { Text("Wallet") }
                            )
                            FilterChip(
                                selected = payWithMobileMoney,
                                onClick = { payWithMobileMoney = true },
                                label = { Text("Mobile Money") }
                            )
                        }
                        Text(
                            text = "Total Charge: ${formatWalletAmount(totalCost, walletCurrency)} (Wallet: ${formatWalletAmount(bankBalance, walletCurrency)})",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan
                        )
                    }
                }
            },
            confirmButton = {
                if (payWithMobileMoney) {
                    Button(
                        onClick = {
                            val ugxAmount = CountryCurrencyHelper.convertAmount(totalCost, walletCurrency, "UGX")
                                .takeIf { it > 0.0 }
                            showCreateAdDialog = false
                            onOpenMobileMoney(
                                ObPaySheetRequest(
                                    purpose = ObPayPurpose.AD_BOOST,
                                    targetId = selectedReelId,
                                    targetLabel = titleInput.ifBlank { "Reel Boost" },
                                    ugxAmount = ugxAmount
                                )
                            )
                        },
                        enabled = selectedReelId.isNotBlank() && totalCost > 0.0,
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessMint)
                    ) {
                        Text("Pay via Mobile Money", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                } else {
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
    savingsVaults: List<SavingsVault> = emptyList(),
    loans: List<LoanRecord> = emptyList(),
    transactions: List<BankTransaction> = emptyList(),
    onPayServiceBill: (String, String, Double) -> Unit,
    onClaimCreatorEarnings: () -> Unit,
    onToggleCardFrozen: () -> Unit,
    onUpdateCardSpendLimit: (Double) -> Unit,
    onCopyAccountId: () -> Unit = {},
    onOpenActivity: () -> Unit,
    onOpenAds: () -> Unit,
    onOpenStudio: (StudioToolId) -> Unit,
    onOpenMobileMoney: (ObPaySheetRequest) -> Unit = {}
) {
    val context = LocalContext.current
    val walletCurrency = bankAccount?.currency?.ifBlank { "USD" } ?: "USD"
    var activeBillCategory by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showLimitDialog by remember { mutableStateOf(false) }

    val thirtyDaysAgo = remember { System.currentTimeMillis() - 30L * 24L * 60L * 60L * 1000L }
    val spentThisMonth = remember(transactions) {
        transactions
            .filter { !it.isCredit && (it.createdAt == 0L || it.createdAt >= thirtyDaysAgo) }
            .sumOf { it.amount }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Upgraded Virtual Debit Card
        item {
            VirtualBankCardView(
                bankAccount = bankAccount,
                totalSpentThisMonth = spentThisMonth,
                onToggleFrozen = onToggleCardFrozen,
                onEditLimit = { showLimitDialog = true },
                onCopyAccountId = onCopyAccountId
            )
        }

        // Bills & Payments Grid
        item {
            Text(
                text = "Bills & Payments",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        item {
            val billTiles = listOf(
                BillTileSpec("Electricity", "Studio Power Utility", "Meter Number", Icons.Rounded.Bolt, WarningAmber, "service_power_button"),
                BillTileSpec("Water", "City Water Utility", "Account / Meter ID", Icons.Rounded.WaterDrop, NeonCyan, "service_water_button"),
                BillTileSpec("Internet", "Studio Fiber Internet", "Account / Router ID", Icons.Rounded.Wifi, ElectricViolet, "service_internet_button"),
                BillTileSpec("Airtime", "Airtime & Data Top-Up", "Phone Number", Icons.Rounded.PhoneAndroid, SuccessMint, "service_airtime_button"),
                BillTileSpec("TV & Stream", "TV & Streaming Bundle", "SmartCard / Email", Icons.Rounded.Tv, PulseCoral, "service_tv_button"),
                BillTileSpec("Rent", "Property & Studio Rent", "Landlord / Unit ID", Icons.Rounded.Home, NeonCyan, "service_rent_button")
            )
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                billTiles.chunked(2).forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { spec ->
                            BillGridTile(
                                spec = spec,
                                onClick = { activeBillCategory = spec.serviceTitle to spec.refLabel },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }

        // Live Financial Calculators (FX, Loan EMI, Savings Growth)
        item {
            FinancialCalculatorsCard()
        }

        // Creator Payouts, Statement Export, Ads & Activity
        item {
            Text(
                text = "Financial Services",
                style = MaterialTheme.typography.titleMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        item {
            ServiceActionRowCard(
                title = "Mobile Money Payments",
                subtitle = "Pay bills, add wallet funds & settle goals via MTN / Airtel",
                icon = Icons.Rounded.PhoneAndroid,
                accent = SuccessMint,
                buttonLabel = "Pay",
                onClick = { onOpenMobileMoney(ObPaySheetRequest(purpose = ObPayPurpose.BILL_PAYMENT)) },
                testTag = "service_obpay_button"
            )
        }

        item {
            ServiceActionRowCard(
                title = "Export Account Statement",
                subtitle = "Share net worth, vaults, credit & recent ledger summary",
                icon = Icons.Rounded.Description,
                accent = NeonCyan,
                buttonLabel = "Export",
                onClick = {
                    val statement = StatementShareHelper.buildStatementText(
                        bankAccount = bankAccount,
                        vaults = savingsVaults,
                        loans = loans,
                        transactions = transactions
                    )
                    StatementShareHelper.shareText(
                        context = context,
                        subject = "Elijah Account Statement",
                        body = statement
                    )
                },
                testTag = "service_export_statement_button"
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
                title = "Promote Reels with Elijah Ads",
                subtitle = "Launch targeted ad campaigns for the 10-reel feed break",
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
                subtitle = "Create, import & inspect real multi-page .pdf files",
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
                subtitle = "Color grading, rotate/flip & real PNG/JPG export",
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
                subtitle = "Logo emblems, .SVG vector & crisp .PNG export",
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
                subtitle = "Real MediaMuxer MP4 trim, framing & publish to Reels",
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
                subtitle = "Mic voice capture, audio track import & playable .WAV mix",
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
                subtitle = "Persistent floor plans, cost takeoff, .SVG & CAD .PDF",
                icon = Icons.Rounded.Architecture,
                accent = NeonCyan,
                buttonLabel = "Open CAD",
                onClick = { onOpenStudio(StudioToolId.ARCHITECTURE) },
                testTag = "service_open_architecture"
            )
        }
    }

    activeBillCategory?.let { (serviceTitle, refLabel) ->
        val isUgx = walletCurrency.equals("UGX", ignoreCase = true)
        var referenceInput by remember { mutableStateOf("") }
        var amountInput by remember { mutableStateOf(if (isUgx) "20000" else "25") }
        var payWithMobileMoney by remember { mutableStateOf(isUgx) }
        val presets = if (isUgx) listOf(5000, 10000, 20000, 50000, 100000) else listOf(10, 25, 50, 100, 250)
        val parsed = amountInput.toDoubleOrNull() ?: 0.0

        AlertDialog(
            onDismissRequest = { activeBillCategory = null },
            containerColor = ObsidianSurface,
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text(serviceTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Wallet Balance: ${formatWalletAmount(bankAccount?.balance ?: 0.0, walletCurrency)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = NeonCyan
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(presets) { preset ->
                            FilterChip(
                                selected = amountInput == preset.toString(),
                                onClick = { amountInput = preset.toString() },
                                label = { Text(formatWalletAmount(preset.toDouble(), walletCurrency, compact = true)) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = referenceInput,
                        onValueChange = { referenceInput = it },
                        label = { Text(refLabel) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it.filter { ch -> ch.isDigit() || ch == '.' }.take(14) },
                        label = { Text("Amount ($walletCurrency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Payment Method", style = MaterialTheme.typography.labelSmall, color = MistGray)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !payWithMobileMoney,
                            onClick = { payWithMobileMoney = false },
                            label = { Text("Elijah Wallet") }
                        )
                        FilterChip(
                            selected = payWithMobileMoney,
                            onClick = { payWithMobileMoney = true },
                            label = { Text("Mobile Money") }
                        )
                    }
                }
            },
            confirmButton = {
                if (payWithMobileMoney) {
                    Button(
                        onClick = {
                            val ugxAmount = CountryCurrencyHelper.convertAmount(parsed, walletCurrency, "UGX")
                                .takeIf { it > 0.0 }
                            val label = if (referenceInput.isNotBlank()) "$serviceTitle (${referenceInput.trim()})" else serviceTitle
                            activeBillCategory = null
                            onOpenMobileMoney(
                                ObPaySheetRequest(
                                    purpose = ObPayPurpose.BILL_PAYMENT,
                                    targetLabel = label,
                                    ugxAmount = ugxAmount
                                )
                            )
                        },
                        enabled = referenceInput.isNotBlank() && parsed > 0.0,
                        colors = ButtonDefaults.buttonColors(containerColor = SuccessMint)
                    ) {
                        Text("Pay via Mobile Money", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                } else {
                    Button(
                        onClick = {
                            onPayServiceBill(serviceTitle, referenceInput, parsed)
                            activeBillCategory = null
                        },
                        enabled = referenceInput.isNotBlank() && parsed > 0.0,
                        colors = ButtonDefaults.buttonColors(containerColor = PulseCoral)
                    ) {
                        Text("Pay ${if (parsed > 0.0) formatWalletAmount(parsed, walletCurrency) else "0"}")
                    }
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

private data class BillTileSpec(
    val shortTitle: String,
    val serviceTitle: String,
    val refLabel: String,
    val icon: ImageVector,
    val accent: Color,
    val testTag: String
)

@Composable
private fun BillGridTile(
    spec: BillTileSpec,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ObsidianSurface,
        modifier = modifier
            .border(1.dp, ObsidianOutline, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .minimumInteractiveComponentSize()
            .testTag(spec.testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(spec.accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(spec.icon, contentDescription = spec.shortTitle, tint = spec.accent, modifier = Modifier.size(20.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = spec.shortTitle,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Pay now",
                    style = MaterialTheme.typography.labelSmall,
                    color = MistGray
                )
            }
        }
    }
}
