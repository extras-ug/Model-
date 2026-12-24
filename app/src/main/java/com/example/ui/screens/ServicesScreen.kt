package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.RequestQuote
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Architecture
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.RequestQuote
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.AdCampaign
import com.example.data.model.BankAccount
import com.example.data.model.BankTransaction
import com.example.data.model.LoanRecord
import com.example.data.model.PersonAccount
import com.example.data.model.Reel
import com.example.data.model.SavingsVault
import com.example.data.model.ServiceSection
import com.example.payments.ObPayPurpose
import com.example.studio.StudioToolId
import com.example.ui.components.CurrencySelectorRow
import com.example.ui.components.ObPayCollectDialog
import com.example.ui.components.formatWalletAmount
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

data class ObPaySheetRequest(
    val purpose: ObPayPurpose = ObPayPurpose.WALLET_TOPUP,
    val targetId: String = "",
    val targetLabel: String = "",
    val ugxAmount: Double? = null,
    val currency: String = ""
)

@Composable
fun ServicesScreen(
    selectedSection: ServiceSection,
    bankAccount: BankAccount?,
    people: List<PersonAccount>,
    selectedPersonId: String,
    selectedPersonTransactions: List<BankTransaction>,
    transactions: List<BankTransaction>,
    savingsVaults: List<SavingsVault>,
    loans: List<LoanRecord>,
    adCampaigns: List<AdCampaign>,
    availableReels: List<Reel>,
    onSelectSection: (ServiceSection) -> Unit,
    onSelectPerson: (String) -> Unit,
    onOpenActivity: () -> Unit,
    onUpdateMyAccountId: (String) -> Unit,
    onRequestTreasuryDisbursement: (String, Double, String) -> Unit,
    onTransferBetweenPeople: (String, String, Double, String) -> Unit,
    onTransferByAccountId: (String, String, Double, String) -> Unit,
    onCreateSavingsVault: (String, Double, Double, Double, String) -> Unit,
    onDepositToVault: (SavingsVault, Double) -> Unit,
    onWithdrawFromVault: (SavingsVault, Double) -> Unit,
    onClaimVaultInterest: (SavingsVault) -> Unit,
    onApplyForLoan: (String, Double, Int) -> Unit,
    onRepayLoan: (LoanRecord, Double) -> Unit,
    onLaunchAdCampaign: (String, String, String, String, Double, Int) -> Unit,
    onToggleAdStatus: (AdCampaign) -> Unit,
    onOpenReel: (Reel) -> Unit,
    onPayServiceBill: (String, String, Double) -> Unit,
    onClaimCreatorEarnings: () -> Unit,
    onToggleCardFrozen: () -> Unit,
    onUpdateCardSpendLimit: (Double) -> Unit,
    onOpenCreateReel: () -> Unit,
    onOpenStudio: (StudioToolId) -> Unit,
    obPayState: com.example.payments.ObPayUiState = com.example.payments.ObPayUiState(),
    defaultObPayPhone: String = "",
    defaultObPayName: String = "",
    defaultObPayEmail: String = "",
    onCollectObPayPayment: (
        phone: String,
        amount: Double,
        customerName: String,
        customerEmail: String,
        reference: String,
        purpose: ObPayPurpose,
        targetId: String,
        targetLabel: String,
        currency: String
    ) -> Unit = { _, _, _, _, _, _, _, _, _ -> },
    onClearObPayResult: () -> Unit = {}
) {
    val context = LocalContext.current
    var hideBalance by remember { mutableStateOf(false) }
    var activeObPayRequest by remember { mutableStateOf<ObPaySheetRequest?>(null) }

    val checkingBalance = bankAccount?.balance ?: 0.0
    val totalSaved = savingsVaults.sumOf { it.savedAmount }
    val activeDebt = loans.filter { it.status == "ACTIVE" }.sumOf { it.remainingAmount }
    val netWorth = checkingBalance + totalSaved - activeDebt
    val accountIdLabel = bankAccount?.accountNumber?.takeIf { it.isNotBlank() } ?: "Assigning..."
    val copyAccountId: () -> Unit = {
        val rawId = bankAccount?.accountNumber?.trim().orEmpty()
        if (rawId.isNotBlank()) {
            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            cb?.setPrimaryClip(ClipData.newPlainText("Account ID", rawId))
            Toast.makeText(context, "Copied Account ID: $rawId", Toast.LENGTH_SHORT).show()
        }
    }

    val walletCurrency = bankAccount?.currency?.takeIf { it.isNotBlank() } ?: "UGX"
    var chosenCurrency by remember(walletCurrency) { mutableStateOf(walletCurrency) }
    val convertedNetWorth = com.example.data.model.CountryCurrencyHelper.convertAmount(
        netWorth,
        walletCurrency,
        chosenCurrency
    )
    val balanceText = if (hideBalance) {
        "••••••"
    } else {
        formatWalletAmount(convertedNetWorth, chosenCurrency)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBlack)
            .statusBarsPadding()
    ) {
        // Top Header Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = stringResource(R.string.services_hub_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = stringResource(R.string.services_hub_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MistGray
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ElectricViolet.copy(alpha = 0.22f),
                    modifier = Modifier
                        .border(1.dp, ElectricViolet, RoundedCornerShape(14.dp))
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onOpenStudio(StudioToolId.PDF) }
                        .minimumInteractiveComponentSize()
                        .testTag("services_open_studio_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Architecture,
                            contentDescription = "Creative & Architecture Suite",
                            tint = NeonCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Studio & CAD",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                IconButton(
                    onClick = onOpenActivity,
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(ObsidianSurface)
                        .testTag("services_activity_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.History,
                        contentDescription = stringResource(R.string.tab_inbox),
                        tint = NeonCyan
                    )
                }
            }
        }

        // Net Worth & Account Hero Banner
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = Color.Transparent,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
                .border(1.dp, NeonCyan.copy(alpha = 0.35f), RoundedCornerShape(24.dp))
                .clip(RoundedCornerShape(24.dp))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                ObsidianElevated,
                                Color(0xFF152036),
                                ElectricViolet.copy(alpha = 0.25f)
                            )
                        )
                    )
                    .padding(18.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "TOTAL NET WORTH",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyan,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = bankAccount?.tierLabel ?: "Checking • Zero Fee",
                                style = MaterialTheme.typography.bodySmall,
                                color = MistGray
                            )
                        }
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = ObsidianBlack.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .border(1.dp, ObsidianOutline, RoundedCornerShape(10.dp))
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { copyAccountId() }
                                    .testTag("copy_hero_account_id")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "ID $accountIdLabel",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Icon(
                                        Icons.Rounded.ContentCopy,
                                        contentDescription = "Copy Account ID",
                                        tint = NeonCyan,
                                        modifier = Modifier.size(13.dp)
                                    )
                                }
                            }
                            IconButton(
                                onClick = { hideBalance = !hideBalance },
                                modifier = Modifier
                                    .size(36.dp)
                                    .minimumInteractiveComponentSize()
                                    .testTag("toggle_balance_visibility")
                            ) {
                                Icon(
                                    imageVector = if (hideBalance) Icons.Rounded.Visibility else Icons.Rounded.VisibilityOff,
                                    contentDescription = "Toggle balance visibility",
                                    tint = MistGray,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    Text(
                        text = balanceText,
                        style = MaterialTheme.typography.displaySmall,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )

                    CurrencySelectorRow(
                        selectedCurrency = chosenCurrency,
                        onSelectCurrency = { chosenCurrency = it },
                        testTagPrefix = "services_hero_currency"
                    )

                    val convertedChecking = com.example.data.model.CountryCurrencyHelper.convertAmount(
                        checkingBalance,
                        walletCurrency,
                        chosenCurrency
                    )
                    val convertedSaved = com.example.data.model.CountryCurrencyHelper.convertAmount(
                        totalSaved,
                        walletCurrency,
                        chosenCurrency
                    )
                    val convertedDebt = com.example.data.model.CountryCurrencyHelper.convertAmount(
                        activeDebt,
                        walletCurrency,
                        chosenCurrency
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NetWorthPill(
                            label = "Checking",
                            value = if (hideBalance) "••••" else formatWalletAmount(convertedChecking, chosenCurrency, compact = true),
                            accent = NeonCyan,
                            modifier = Modifier.weight(1f)
                        )
                        NetWorthPill(
                            label = "Vaults",
                            value = if (hideBalance) "••••" else formatWalletAmount(convertedSaved, chosenCurrency, compact = true),
                            accent = SuccessMint,
                            modifier = Modifier.weight(1f)
                        )
                        NetWorthPill(
                            label = "Credit",
                            value = if (hideBalance) "••••" else formatWalletAmount(convertedDebt, chosenCurrency, compact = true),
                            accent = WarningAmber,
                            modifier = Modifier.weight(1f)
                        )
                    }

                    val vipUgxWallet = remember(people, bankAccount) {
                        people.firstOrNull {
                            it.isOwner && (
                                it.id == com.example.data.repository.VibeReelRepository.VIP_UGX_ACCOUNT_ID ||
                                    it.accountNumber == com.example.data.repository.VibeReelRepository.VIP_UGX_ACCOUNT_NUMBER
                                )
                        }?.takeIf { it.accountNumber != bankAccount?.accountNumber }
                    }
                    if (vipUgxWallet != null) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = WarningAmber.copy(alpha = 0.14f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, WarningAmber.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    onSelectPerson(vipUgxWallet.id)
                                    onSelectSection(ServiceSection.BANKING)
                                }
                                .testTag("hero_vip_ugx_pill")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "VIP Account • ${vipUgxWallet.accountNumber}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = WarningAmber,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (hideBalance) "••••••" else formatWalletAmount(vipUgxWallet.balance, vipUgxWallet.currency),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Service Category Pill Switcher
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(ServiceSection.entries) { section ->
                val isSelected = selectedSection == section
                val (label, icon, accent) = sectionMeta(section, isSelected)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isSelected) accent.copy(alpha = 0.22f) else ObsidianSurface,
                    modifier = Modifier
                        .border(
                            1.dp,
                            if (isSelected) accent else ObsidianOutline,
                            RoundedCornerShape(16.dp)
                        )
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onSelectSection(section) }
                        .minimumInteractiveComponentSize()
                        .testTag("service_tab_${section.name.lowercase()}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = if (isSelected) accent else MistGray,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) Color.White else MistGray,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
            item {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ObsidianSurface,
                    modifier = Modifier
                        .border(1.dp, NeonCyan.copy(alpha = 0.65f), RoundedCornerShape(16.dp))
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { onOpenStudio(StudioToolId.ARCHITECTURE) }
                        .minimumInteractiveComponentSize()
                        .testTag("service_tab_creative_suite")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "PDF, PS, AI, PR, AU, CAD",
                            tint = NeonCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "PDF • PS • CAD",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            when (selectedSection) {
                ServiceSection.BANKING -> BankingSectionContent(
                    bankAccount = bankAccount,
                    people = people,
                    selectedPersonId = selectedPersonId,
                    selectedPersonTransactions = selectedPersonTransactions,
                    allTransactions = transactions,
                    obPayState = obPayState,
                    onOpenMobileMoney = { req ->
                        onClearObPayResult()
                        activeObPayRequest = req
                    },
                    onSelectPerson = onSelectPerson,
                    onUpdateMyAccountId = onUpdateMyAccountId,
                    onRequestTreasuryDisbursement = onRequestTreasuryDisbursement,
                    onTransferBetweenPeople = onTransferBetweenPeople,
                    onTransferByAccountId = onTransferByAccountId,
                    onQuickJumpSection = onSelectSection
                )

                ServiceSection.SAVINGS -> SavingsSectionContent(
                    vaults = savingsVaults,
                    bankBalance = checkingBalance,
                    walletCurrency = walletCurrency,
                    hideBalance = hideBalance,
                    onCreateVault = onCreateSavingsVault,
                    onDepositToVault = onDepositToVault,
                    onWithdrawFromVault = onWithdrawFromVault,
                    onClaimInterest = onClaimVaultInterest,
                    onOpenMobileMoney = { req ->
                        onClearObPayResult()
                        activeObPayRequest = req
                    }
                )

                ServiceSection.LOANS -> LoansSectionContent(
                    loans = loans,
                    bankBalance = checkingBalance,
                    walletCurrency = walletCurrency,
                    onApplyForLoan = onApplyForLoan,
                    onRepayLoan = onRepayLoan,
                    onOpenMobileMoney = { req ->
                        onClearObPayResult()
                        activeObPayRequest = req
                    }
                )

                ServiceSection.ADS -> AdsSectionContent(
                    campaigns = adCampaigns,
                    availableReels = availableReels,
                    bankBalance = checkingBalance,
                    walletCurrency = walletCurrency,
                    onLaunchCampaign = onLaunchAdCampaign,
                    onToggleStatus = onToggleAdStatus,
                    onOpenReel = onOpenReel,
                    onOpenCreateReel = onOpenCreateReel,
                    onOpenMobileMoney = { req ->
                        onClearObPayResult()
                        activeObPayRequest = req
                    }
                )

                ServiceSection.MORE -> MoreServicesSectionContent(
                    bankAccount = bankAccount,
                    savingsVaults = savingsVaults,
                    loans = loans,
                    transactions = transactions,
                    onPayServiceBill = onPayServiceBill,
                    onClaimCreatorEarnings = onClaimCreatorEarnings,
                    onToggleCardFrozen = onToggleCardFrozen,
                    onUpdateCardSpendLimit = onUpdateCardSpendLimit,
                    onCopyAccountId = copyAccountId,
                    onOpenActivity = onOpenActivity,
                    onOpenAds = { onSelectSection(ServiceSection.ADS) },
                    onOpenStudio = onOpenStudio,
                    onOpenMobileMoney = { req ->
                        onClearObPayResult()
                        activeObPayRequest = req
                    }
                )
            }
        }
    }

    activeObPayRequest?.let { req ->
        ObPayCollectDialog(
            obPayState = obPayState,
            defaultPhone = defaultObPayPhone,
            defaultCustomerName = defaultObPayName.ifBlank { bankAccount?.accountHolder.orEmpty() },
            defaultCustomerEmail = defaultObPayEmail,
            initialPurpose = req.purpose,
            initialTargetId = req.targetId,
            initialTargetLabel = req.targetLabel,
            initialUgxAmount = req.ugxAmount,
            initialCurrency = req.currency.ifBlank { chosenCurrency },
            savingsVaults = savingsVaults,
            loans = loans,
            onCollect = onCollectObPayPayment,
            onClearResult = onClearObPayResult,
            onDismiss = {
                onClearObPayResult()
                activeObPayRequest = null
            }
        )
    }
}

@Composable
private fun NetWorthPill(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(ObsidianBlack.copy(alpha = 0.42f))
            .border(1.dp, accent.copy(alpha = 0.25f), RoundedCornerShape(12.dp))
            .padding(horizontal = 10.dp, vertical = 7.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MistGray, maxLines = 1)
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge,
            color = accent,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

private fun sectionMeta(
    section: ServiceSection,
    selected: Boolean
): Triple<String, ImageVector, Color> = when (section) {
    ServiceSection.BANKING -> Triple(
        "Banking",
        if (selected) Icons.Rounded.AccountBalance else Icons.Outlined.AccountBalance,
        NeonCyan
    )
    ServiceSection.SAVINGS -> Triple(
        "Savings",
        if (selected) Icons.Rounded.Savings else Icons.Outlined.Savings,
        SuccessMint
    )
    ServiceSection.LOANS -> Triple(
        "Loans",
        if (selected) Icons.Rounded.RequestQuote else Icons.Outlined.RequestQuote,
        WarningAmber
    )
    ServiceSection.ADS -> Triple(
        "Ads",
        if (selected) Icons.Rounded.Campaign else Icons.Outlined.Campaign,
        PulseCoral
    )
    ServiceSection.MORE -> Triple(
        "More",
        if (selected) Icons.Rounded.GridView else Icons.Outlined.GridView,
        ElectricViolet
    )
}
