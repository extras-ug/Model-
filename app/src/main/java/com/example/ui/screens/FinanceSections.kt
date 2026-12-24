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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddCard
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Badge
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.RequestQuote
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.BankAccount
import com.example.data.model.BankTransaction
import com.example.data.model.CountryCurrencyHelper
import com.example.data.model.LoanRecord
import com.example.data.model.PersonAccount
import com.example.data.model.SavingsVault
import com.example.data.model.ServiceSection
import com.example.data.model.TransactionCategory
import com.example.payments.ObPayPurpose
import com.example.payments.ObPayUiState
import com.example.ui.components.CashFlowBarCard
import com.example.ui.components.ObPayCollectionsCard
import com.example.ui.components.SavingsOverviewCard
import com.example.ui.components.StatementShareHelper
import com.example.ui.components.TopUpDepositDialog
import com.example.ui.components.TransactionReceiptDialog
import com.example.ui.components.calculateLoanEmi
import com.example.ui.components.formatTxTimestamp
import com.example.ui.components.formatWalletAmount
import com.example.ui.components.parseHexColor
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.MistGray
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.WarningAmber

@Composable
fun BankingSectionContent(
    bankAccount: BankAccount?,
    people: List<PersonAccount>,
    selectedPersonId: String,
    selectedPersonTransactions: List<BankTransaction>,
    allTransactions: List<BankTransaction>,
    obPayState: ObPayUiState = ObPayUiState(),
    onOpenMobileMoney: (ObPaySheetRequest) -> Unit = {},
    onSelectPerson: (String) -> Unit,
    onUpdateMyAccountId: (newAccountId: String) -> Unit,
    onRequestTreasuryDisbursement: (targetAccountId: String, amount: Double, reason: String) -> Unit,
    onTransferBetweenPeople: (fromId: String, toId: String, amount: Double, note: String) -> Unit,
    onTransferByAccountId: (fromId: String, recipientAccountId: String, amount: Double, note: String) -> Unit,
    onQuickJumpSection: (ServiceSection) -> Unit
) {
    val context = LocalContext.current
    var showTransferDialog by remember { mutableStateOf(false) }
    var showTopUpDialog by remember { mutableStateOf(false) }
    var showClaimIdDialog by remember { mutableStateOf(false) }
    var activeReceiptTx by remember { mutableStateOf<BankTransaction?>(null) }
    var txQuery by remember { mutableStateOf("") }
    var txFilter by remember { mutableStateOf("ALL") }
    var transferPresetFromId by remember { mutableStateOf<String?>(null) }
    var transferPresetToId by remember { mutableStateOf<String?>(null) }

    val visiblePeople = remember(people) { people.filter { !it.isTreasury && it.isOwner } }
    val ownerWallet = remember(visiblePeople) { visiblePeople.firstOrNull { it.isOwner } }
    val selectedPerson = remember(visiblePeople, selectedPersonId, ownerWallet) {
        visiblePeople.firstOrNull { it.id == selectedPersonId } ?: ownerWallet ?: visiblePeople.firstOrNull()
    }
    val selectedCurrency = selectedPerson?.currency?.ifBlank { "UGX" }
        ?: bankAccount?.currency?.ifBlank { "UGX" }
        ?: "UGX"
    val displayedTransactions = if (selectedPerson != null) {
        selectedPersonTransactions
    } else {
        allTransactions
    }
    val totalIn = displayedTransactions.filter { it.isCredit }.sumOf { it.amount }
    val totalOut = displayedTransactions.filter { !it.isCredit }.sumOf { it.amount }

    val filteredTransactions = remember(displayedTransactions, txQuery, txFilter) {
        val q = txQuery.trim().lowercase()
        displayedTransactions.filter { tx ->
            val matchesFilter = when (txFilter) {
                "IN" -> tx.isCredit
                "OUT" -> !tx.isCredit
                "TRANSFER" -> tx.category == TransactionCategory.TRANSFER
                "SAVINGS" -> tx.category == TransactionCategory.SAVINGS
                "LOAN" -> tx.category == TransactionCategory.LOAN
                "BILLS" -> tx.category == TransactionCategory.UTILITY || tx.category == TransactionCategory.AD_SPEND
                else -> true
            }
            val matchesQuery = q.isEmpty() ||
                tx.title.lowercase().contains(q) ||
                tx.subtitle.lowercase().contains(q) ||
                tx.fromAccountNumber.lowercase().contains(q) ||
                tx.toAccountNumber.lowercase().contains(q) ||
                tx.fromName.lowercase().contains(q) ||
                tx.toName.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Quick Banking Action Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                QuickActionTile(
                    label = "Send",
                    icon = Icons.AutoMirrored.Rounded.Send,
                    accent = NeonCyan,
                    onClick = {
                        val defaultFrom = ownerWallet?.id ?: selectedPerson?.id ?: visiblePeople.firstOrNull()?.id
                        val defaultTo = visiblePeople.firstOrNull { it.id != defaultFrom }?.id
                        transferPresetFromId = defaultFrom
                        transferPresetToId = defaultTo
                        showTransferDialog = true
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bank_send_button")
                )
                QuickActionTile(
                    label = "Top Up",
                    icon = Icons.Rounded.AddCard,
                    accent = SuccessMint,
                    onClick = { showTopUpDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bank_topup_button")
                )
                QuickActionTile(
                    label = "ST",
                    icon = Icons.Rounded.PhoneAndroid,
                    accent = SuccessMint,
                    onClick = { onOpenMobileMoney(ObPaySheetRequest(purpose = ObPayPurpose.WALLET_TOPUP)) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bank_obpay_button")
                )
                QuickActionTile(
                    label = "Save",
                    icon = Icons.Rounded.Savings,
                    accent = ElectricViolet,
                    onClick = { onQuickJumpSection(ServiceSection.SAVINGS) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bank_jump_savings_button")
                )
                QuickActionTile(
                    label = "Loan",
                    icon = Icons.Rounded.RequestQuote,
                    accent = WarningAmber,
                    onClick = { onQuickJumpSection(ServiceSection.LOANS) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bank_jump_loans_button")
                )
                QuickActionTile(
                    label = "Bills",
                    icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                    accent = PulseCoral,
                    onClick = { onQuickJumpSection(ServiceSection.MORE) },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bank_jump_bills_button")
                )
            }
        }

        // ELIJAH Mobile Money Hub Card
        item {
            ObPayCollectionsCard(
                obPayState = obPayState,
                onOpenCollectDialog = { purpose ->
                    onOpenMobileMoney(ObPaySheetRequest(purpose = purpose))
                }
            )
        }

        // Wallets Directory Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Wallets (${visiblePeople.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Send and receive peer-to-peer funds by Account ID",
                        style = MaterialTheme.typography.bodySmall,
                        color = MistGray
                    )
                }
            }
        }

        // Wallet Cards
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(visiblePeople, key = { it.id }) { person ->
                    val isSelected = selectedPerson?.id == person.id
                    val accent = parseHexColor(person.accentColorHex)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) accent.copy(alpha = 0.2f) else ObsidianSurface,
                        modifier = Modifier
                            .width(184.dp)
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = if (isSelected) accent else ObsidianOutline,
                                shape = RoundedCornerShape(16.dp)
                            )
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSelectPerson(person.id) }
                            .testTag("person_card_${person.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = 0.28f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = person.name.firstOrNull()?.uppercaseChar()?.toString() ?: "U",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = person.name,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val isOwnVipUgx = person.isOwner && (
                                        person.id == com.example.data.repository.VibeReelRepository.VIP_UGX_ACCOUNT_ID ||
                                            person.accountNumber == com.example.data.repository.VibeReelRepository.VIP_UGX_ACCOUNT_NUMBER
                                        )
                                    Text(
                                        text = when {
                                            isOwnVipUgx -> "VIP • UGX"
                                            person.isOwner -> "MY WALLET"
                                            else -> person.handle
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isOwnVipUgx) WarningAmber else MistGray,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Text(
                                text = formatWalletAmount(person.balance, person.currency),
                                style = MaterialTheme.typography.titleMedium,
                                color = accent,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "ID ${person.accountNumber}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MistGray
                            )
                        }
                    }
                }
            }
        }

        // Selected Wallet Ledger Summary Card
        if (selectedPerson != null) {
            item {
                val accent = parseHexColor(selectedPerson.accentColorHex)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = ObsidianSurface,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${selectedPerson.name}'s Real Ledger",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${selectedPerson.handle} • Account ID: ${selectedPerson.accountNumber}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MistGray
                                )
                            }
                            Text(
                                text = formatWalletAmount(selectedPerson.balance, selectedPerson.currency),
                                style = MaterialTheme.typography.titleLarge,
                                color = if (selectedPerson.currency.equals("UGX", ignoreCase = true)) WarningAmber else SuccessMint,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        CashFlowBarCard(
                            totalIn = totalIn,
                            totalOut = totalOut,
                            txCount = displayedTransactions.size,
                            currency = selectedCurrency
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    transferPresetFromId = ownerWallet?.id ?: selectedPerson.id
                                    transferPresetToId = if (selectedPerson.id != ownerWallet?.id) selectedPerson.id else null
                                    showTransferDialog = true
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(if (selectedPerson.isOwner) "Send Money" else "Pay User", color = Color.Black, fontWeight = FontWeight.Bold, maxLines = 1)
                            }
                            if (selectedPerson.isOwner) {
                                OutlinedButton(
                                    onClick = { showClaimIdDialog = true },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Badge,
                                        contentDescription = null,
                                        tint = SuccessMint,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Edit ID", color = Color.White, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = {
                                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cb?.setPrimaryClip(ClipData.newPlainText("Account ID", selectedPerson.accountNumber))
                                        Toast.makeText(context, "Copied ID ${selectedPerson.accountNumber}", Toast.LENGTH_SHORT).show()
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("copy_wallet_id_button")
                                ) {
                                    Icon(
                                        Icons.Rounded.ContentCopy,
                                        contentDescription = "Copy ID",
                                        tint = NeonCyan,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Ledger Header + Search & Category Filters
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (selectedPerson != null) {
                            "${selectedPerson.name} — Ledger"
                        } else {
                            "Banking History"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${filteredTransactions.size} of ${displayedTransactions.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MistGray
                    )
                }

                if (displayedTransactions.isNotEmpty()) {
                    OutlinedTextField(
                        value = txQuery,
                        onValueChange = { txQuery = it },
                        placeholder = { Text("Search title, note, or Account ID...") },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = MistGray) },
                        trailingIcon = {
                            if (txQuery.isNotEmpty()) {
                                IconButton(onClick = { txQuery = "" }) {
                                    Icon(Icons.Rounded.Clear, contentDescription = "Clear search", tint = MistGray)
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("ledger_search_input")
                    )

                    val filters = listOf(
                        "ALL" to "All",
                        "IN" to "Inflow",
                        "OUT" to "Outflow",
                        "TRANSFER" to "Transfers",
                        "SAVINGS" to "Savings",
                        "LOAN" to "Loans",
                        "BILLS" to "Bills"
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(filters, key = { it.first }) { (code, label) ->
                            FilterChip(
                                selected = txFilter == code,
                                onClick = { txFilter = code },
                                label = { Text(label) }
                            )
                        }
                    }

                    val isFilterActive = txQuery.isNotBlank() || txFilter != "ALL"
                    if (isFilterActive && filteredTransactions.isNotEmpty()) {
                        val filteredIn = filteredTransactions.filter { it.isCredit }.sumOf { it.amount }
                        val filteredOut = filteredTransactions.filter { !it.isCredit }.sumOf { it.amount }
                        val filteredNet = filteredIn - filteredOut
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ObsidianSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, NeonCyan.copy(alpha = 0.35f), RoundedCornerShape(14.dp))
                                .testTag("ledger_filtered_summary_card")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(
                                    modifier = Modifier.weight(1f),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "Filtered Subtotal (${filteredTransactions.size})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MistGray,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "+${formatWalletAmount(filteredIn, selectedCurrency)}  •  -${formatWalletAmount(filteredOut, selectedCurrency)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "Net: ${if (filteredNet >= 0) "+" else ""}${formatWalletAmount(filteredNet, selectedCurrency)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (filteredNet >= 0) SuccessMint else PulseCoral
                                    )
                                }
                                TextButton(
                                    onClick = {
                                        val label = filters.firstOrNull { it.first == txFilter }?.second ?: "Filtered"
                                        val summaryBody = buildString {
                                            appendLine("ZR AH Filtered Statement ($label)")
                                            if (txQuery.isNotBlank()) appendLine("Search: ${txQuery.trim()}")
                                            appendLine("Inflow: +${formatWalletAmount(filteredIn, selectedCurrency)}")
                                            appendLine("Outflow: -${formatWalletAmount(filteredOut, selectedCurrency)}")
                                            appendLine("Net: ${if (filteredNet >= 0) "+" else ""}${formatWalletAmount(filteredNet, selectedCurrency)}")
                                            appendLine("------------------------------")
                                            filteredTransactions.take(20).forEach { tx ->
                                                val sign = if (tx.isCredit) "+" else "-"
                                                appendLine("• ${tx.title}: $sign${formatWalletAmount(tx.amount, selectedCurrency)}")
                                            }
                                        }
                                        StatementShareHelper.shareText(
                                            context = context,
                                            subject = "ZR AH Statement — $label",
                                            body = summaryBody
                                        )
                                    },
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .testTag("share_filtered_ledger_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Share,
                                        contentDescription = "Share filtered statement",
                                        tint = NeonCyan,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Share", color = NeonCyan, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        if (filteredTransactions.isEmpty()) {
            item {
                EmptyFinanceCard(
                    title = if (displayedTransactions.isEmpty()) {
                        "No transactions for ${selectedPerson?.name ?: "this wallet"}"
                    } else {
                        "No matching transactions"
                    },
                    subtitle = if (displayedTransactions.isEmpty()) {
                        "Tap Top Up to add funds or Send to transfer to any registered Account ID."
                    } else {
                        "Try clearing your search or switching category filters."
                    }
                )
            }
        } else {
            items(filteredTransactions, key = { it.id }) { tx ->
                TransactionRowCard(
                    tx = tx,
                    currency = selectedCurrency,
                    onClick = { activeReceiptTx = tx }
                )
            }
        }
    }

    if (showTransferDialog && visiblePeople.isNotEmpty()) {
        val senderId = ownerWallet?.id ?: visiblePeople.firstOrNull()?.id.orEmpty()
        var fromId by remember {
            mutableStateOf(
                transferPresetFromId?.takeIf { it == senderId } ?: senderId
            )
        }
        val initialPresetRecipient = people.firstOrNull { it.id == transferPresetToId && it.id != fromId }
        var recipientAccountIdInput by remember {
            mutableStateOf(initialPresetRecipient?.accountNumber.orEmpty())
        }
        var amountInput by remember { mutableStateOf("25") }
        var noteInput by remember { mutableStateOf("") }

        val fromPerson = people.firstOrNull { it.id == fromId }
        val cleanRecipientInput = recipientAccountIdInput.trim()
        val cleanRecipientId = cleanRecipientInput.replace(" ", "")
        val matchedPerson = people.firstOrNull { person ->
            person.id != fromId && (
                person.accountNumber.equals(cleanRecipientId, ignoreCase = true) ||
                    com.example.auth.PhoneLoginHelper.matchesRegisteredPhone(person.accountNumber, cleanRecipientInput)
                )
        }
        val isSendingToSelf = fromPerson != null && (
            fromPerson.accountNumber.equals(cleanRecipientId, ignoreCase = true) ||
                com.example.auth.PhoneLoginHelper.matchesRegisteredPhone(fromPerson.accountNumber, cleanRecipientInput)
            )

        AlertDialog(
            onDismissRequest = { showTransferDialog = false },
            containerColor = ObsidianSurface,
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text("Send Real P2P Funds by Account ID") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "From: ${fromPerson?.name ?: "My Wallet"} (ID ${fromPerson?.accountNumber ?: ""}) • Balance: ${formatWalletAmount(fromPerson?.balance ?: 0.0, fromPerson?.currency ?: selectedCurrency)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = NeonCyan
                    )

                    OutlinedTextField(
                        value = recipientAccountIdInput,
                        onValueChange = { recipientAccountIdInput = it.filter { ch -> ch.isLetterOrDigit() || ch == '+' || ch == ' ' || ch == '-' || ch == '_' } },
                        label = { Text("Recipient Phone or Account ID") },
                        placeholder = { Text("+256 712 345 678 or 0712345678") },
                        supportingText = {
                            Text(
                                text = when {
                                    isSendingToSelf -> "Enter a recipient number different from your own wallet ID"
                                    matchedPerson != null -> "Verified Wallet: ${matchedPerson.name} (${matchedPerson.handle})"
                                    cleanRecipientId.isNotEmpty() -> "Accepts formatted phone (+256 712 345 678), local (07...), or Account ID"
                                    else -> "Enter the recipient's registered phone number or Account ID"
                                },
                                color = if (isSendingToSelf) PulseCoral else if (matchedPerson != null) SuccessMint else MistGray
                            )
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Ascii),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("transfer_recipient_id_input")
                    )

                    val otherAccounts = visiblePeople.filter { it.id != fromId }
                    if (otherAccounts.isNotEmpty()) {
                        Text("Registered Wallets", style = MaterialTheme.typography.labelSmall, color = MistGray)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(otherAccounts, key = { "to_${it.id}" }) { person ->
                                FilterChip(
                                    selected = cleanRecipientId.equals(person.accountNumber, ignoreCase = true) ||
                                        com.example.auth.PhoneLoginHelper.matchesRegisteredPhone(person.accountNumber, cleanRecipientInput),
                                    onClick = { recipientAccountIdInput = person.accountNumber },
                                    label = { Text("${person.name} • ${person.accountNumber}") }
                                )
                            }
                        }
                    }

                    val senderBal = fromPerson?.balance ?: 0.0
                    val sendCurrency = fromPerson?.currency ?: selectedCurrency
                    val presets = if (sendCurrency.equals("UGX", ignoreCase = true)) {
                        listOf(5000, 10000, 25000, 50000, 100000)
                    } else {
                        listOf(10, 25, 50, 100, 250)
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(presets) { preset ->
                            FilterChip(
                                selected = amountInput == preset.toString(),
                                onClick = { amountInput = preset.toString() },
                                label = { Text(formatWalletAmount(preset.toDouble(), sendCurrency, compact = true)) }
                            )
                        }
                        if (senderBal >= 2.0) {
                            item {
                                val halfVal = "%.2f".format(senderBal / 2.0)
                                FilterChip(
                                    selected = amountInput == halfVal,
                                    onClick = { amountInput = halfVal },
                                    label = { Text("Half") }
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it },
                        label = { Text("Amount ($sendCurrency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("transfer_amount_input")
                    )
                    OutlinedTextField(
                        value = noteInput,
                        onValueChange = { noteInput = it },
                        label = { Text("Note / Reason") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                val parsed = amountInput.toDoubleOrNull() ?: 0.0
                val senderBal = fromPerson?.balance ?: 0.0
                Button(
                    onClick = {
                        if (matchedPerson != null) {
                            onTransferBetweenPeople(fromId, matchedPerson.id, parsed, noteInput)
                        } else {
                            onTransferByAccountId(fromId, cleanRecipientId, parsed, noteInput)
                        }
                        showTransferDialog = false
                    },
                    enabled = fromId.isNotBlank() && cleanRecipientId.isNotEmpty() && !isSendingToSelf && parsed > 0.0 && parsed <= senderBal,
                    colors = ButtonDefaults.buttonColors(containerColor = PulseCoral),
                    modifier = Modifier.testTag("confirm_id_transfer_button")
                ) {
                    Text(
                        if (matchedPerson != null) "Send to ${matchedPerson.name}"
                        else "Send to ID ${cleanRecipientId.ifBlank { "..." }}"
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showTransferDialog = false }) {
                    Text("Cancel", color = MistGray)
                }
            }
        )
    }

    if (showClaimIdDialog) {
        var newIdInput by remember { mutableStateOf(ownerWallet?.accountNumber ?: bankAccount?.accountNumber ?: "") }
        val cleanCandidate = newIdInput.trim().replace(Regex("[^a-zA-Z0-9_-]"), "")
        AlertDialog(
            onDismissRequest = { showClaimIdDialog = false },
            containerColor = ObsidianSurface,
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text("Claim Your Account ID") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Other users send you real funds using this ID (independent of telecom networks).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MistGray
                    )
                    OutlinedTextField(
                        value = newIdInput,
                        onValueChange = { newIdInput = it.filter { ch -> ch.isLetterOrDigit() || ch == '-' || ch == '_' }.take(24) },
                        label = { Text("Account ID (e.g. 0712345678)") },
                        placeholder = { Text("0712345678") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("claim_my_id_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onUpdateMyAccountId(cleanCandidate)
                        showClaimIdDialog = false
                    },
                    enabled = cleanCandidate.length >= 4 && cleanCandidate != "0700000001",
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan)
                ) {
                    Text("Save My ID", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClaimIdDialog = false }) {
                    Text("Cancel", color = MistGray)
                }
            }
        )
    }
    if (showTopUpDialog) {
        val targetId = ownerWallet?.id ?: bankAccount?.accountId ?: selectedPerson?.id.orEmpty()
        val targetName = ownerWallet?.name ?: bankAccount?.accountHolder ?: "My Wallet"
        val targetNumber = ownerWallet?.accountNumber ?: bankAccount?.accountNumber.orEmpty()
        val topUpCurrency = ownerWallet?.currency ?: bankAccount?.currency ?: selectedCurrency
        TopUpDepositDialog(
            walletName = targetName,
            accountNumber = targetNumber,
            currency = topUpCurrency,
            onConfirm = { amount, reason ->
                if (targetId.isNotBlank()) {
                    onRequestTreasuryDisbursement(targetId, amount, reason)
                }
                showTopUpDialog = false
            },
            onOpenObPay = { amountInChosen, chosenCurrency ->
                val ugxEquivalent = CountryCurrencyHelper.convertAmount(amountInChosen ?: 0.0, chosenCurrency, "UGX")
                    .takeIf { it > 0.0 }
                onOpenMobileMoney(
                    ObPaySheetRequest(
                        purpose = ObPayPurpose.WALLET_TOPUP,
                        targetLabel = targetName,
                        ugxAmount = ugxEquivalent,
                        currency = chosenCurrency
                    )
                )
            },
            onDismiss = { showTopUpDialog = false }
        )
    }

    activeReceiptTx?.let { tx ->
        TransactionReceiptDialog(
            tx = tx,
            currency = selectedCurrency,
            onShare = {
                StatementShareHelper.shareText(
                    context = context,
                    subject = "ZR AH Receipt — ${tx.title}",
                    body = StatementShareHelper.buildReceiptText(tx, selectedCurrency)
                )
            },
            onDismiss = { activeReceiptTx = null }
        )
    }
}

@Composable
fun SavingsSectionContent(
    vaults: List<SavingsVault>,
    bankBalance: Double,
    walletCurrency: String = "USD",
    hideBalance: Boolean = false,
    onCreateVault: (String, Double, Double, Double, String) -> Unit,
    onDepositToVault: (SavingsVault, Double) -> Unit,
    onWithdrawFromVault: (SavingsVault, Double) -> Unit,
    onClaimInterest: (SavingsVault) -> Unit,
    onOpenMobileMoney: (ObPaySheetRequest) -> Unit = {}
) {
    var showNewVaultDialog by remember { mutableStateOf(false) }
    var activeDepositVault by remember { mutableStateOf<SavingsVault?>(null) }
    var activeWithdrawVault by remember { mutableStateOf<SavingsVault?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            SavingsOverviewCard(vaults = vaults, hideBalance = hideBalance, currency = walletCurrency)
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Savings Goals (${vaults.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Earn up to 7.5% APY on locked targets",
                        style = MaterialTheme.typography.bodySmall,
                        color = MistGray
                    )
                }
                Button(
                    onClick = { showNewVaultDialog = true },
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessMint),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                    modifier = Modifier.testTag("create_savings_goal_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, tint = Color.Black, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("New Goal", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        }

        items(vaults, key = { it.id }) { vault ->
            val accent = parseHexColor(vault.accentColorHex)
            val progress = if (vault.targetAmount > 0.0) {
                (vault.savedAmount / vault.targetAmount).toFloat().coerceIn(0f, 1f)
            } else {
                0f
            }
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
                    val isComplete = vault.targetAmount > 0.0 && vault.savedAmount >= vault.targetAmount
                    val annualYield = vault.savedAmount * (vault.apyPercent / 100.0)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = vault.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                if (isComplete) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = SuccessMint.copy(alpha = 0.2f)
                                    ) {
                                        Text(
                                            text = "DONE",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = SuccessMint,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            Text(
                                text = "${vault.apyPercent}% APY • +${formatWalletAmount(annualYield, walletCurrency)}/yr • Goal ${formatWalletAmount(vault.targetAmount, walletCurrency)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent
                            )
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text(
                                text = if (hideBalance) "••••" else formatWalletAmount(vault.savedAmount, walletCurrency),
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${(progress * 100).toInt()}% reached",
                                style = MaterialTheme.typography.labelSmall,
                                color = MistGray
                            )
                        }
                    }

                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape),
                        color = if (isComplete) SuccessMint else accent,
                        trackColor = ObsidianElevated
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { activeDepositVault = vault },
                            colors = ButtonDefaults.buttonColors(containerColor = accent),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Save", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { activeWithdrawVault = vault },
                            enabled = vault.savedAmount > 0.0,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Withdraw", color = Color.White)
                        }
                        OutlinedButton(
                            onClick = { onClaimInterest(vault) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("+Yield", color = SuccessMint)
                        }
                    }
                }
            }
        }
    }

    if (showNewVaultDialog) {
        val isZeroDec = (CountryCurrencyHelper.findByCurrency(walletCurrency)?.decimals ?: 2) == 0
        val defaultTarget = CountryCurrencyHelper.convertAmount(1000.0, "USD", walletCurrency)
        val defaultDeposit = CountryCurrencyHelper.convertAmount(50.0, "USD", walletCurrency)
        var nameInput by remember { mutableStateOf("") }
        var targetInput by remember {
            mutableStateOf(if (isZeroDec) defaultTarget.toLong().toString() else "%.0f".format(defaultTarget))
        }
        var depositInput by remember {
            mutableStateOf(if (isZeroDec) defaultDeposit.toLong().toString() else "%.0f".format(defaultDeposit))
        }
        var selectedApy by remember { mutableStateOf(6.5) }
        var selectedHex by remember { mutableStateOf("#00F0FF") }
        var fundWithMobileMoney by remember { mutableStateOf(false) }
        val templates = listOf(
            Triple("Emergency Fund", CountryCurrencyHelper.convertAmount(500.0, "USD", walletCurrency), "#10E5A1"),
            Triple("Studio Gear", CountryCurrencyHelper.convertAmount(300.0, "USD", walletCurrency), "#00F0FF"),
            Triple("School Fees", CountryCurrencyHelper.convertAmount(400.0, "USD", walletCurrency), "#FFB800"),
            Triple("Travel", CountryCurrencyHelper.convertAmount(450.0, "USD", walletCurrency), "#9D4EDD"),
            Triple("Business", CountryCurrencyHelper.convertAmount(800.0, "USD", walletCurrency), "#FF4D6D")
        ).map { (tName, tAmt, tColor) ->
            Triple(tName, if (isZeroDec) tAmt.toLong().toString() else "%.0f".format(tAmt), tColor)
        }
        val colorChoices = listOf("#00F0FF", "#10E5A1", "#FFB800", "#9D4EDD", "#FF4D6D")
        AlertDialog(
            onDismissRequest = { showNewVaultDialog = false },
            containerColor = ObsidianSurface,
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text("Create Savings Vault") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Quick Templates", style = MaterialTheme.typography.labelSmall, color = MistGray)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(templates) { (tplName, tplTarget, tplColor) ->
                            FilterChip(
                                selected = nameInput == tplName,
                                onClick = {
                                    nameInput = tplName
                                    targetInput = tplTarget
                                    selectedHex = tplColor
                                },
                                label = { Text(tplName) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Goal Name (e.g. Studio Mic)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = targetInput,
                        onValueChange = { targetInput = it },
                        label = { Text("Target Amount ($walletCurrency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = depositInput,
                        onValueChange = { depositInput = it },
                        label = { Text("Initial Deposit ($walletCurrency)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Funding Source", style = MaterialTheme.typography.labelSmall, color = MistGray)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !fundWithMobileMoney,
                            onClick = { fundWithMobileMoney = false },
                            label = { Text("Wallet") }
                        )
                        FilterChip(
                            selected = fundWithMobileMoney,
                            onClick = { fundWithMobileMoney = true },
                            label = { Text("ST") }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5.5, 6.5, 7.5).forEach { apy ->
                            FilterChip(
                                selected = selectedApy == apy,
                                onClick = { selectedApy = apy },
                                label = { Text("${apy}% APY") }
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Color", style = MaterialTheme.typography.labelSmall, color = MistGray)
                        colorChoices.forEach { hex ->
                            val dotColor = parseHexColor(hex)
                            Box(
                                modifier = Modifier
                                    .size(26.dp)
                                    .clip(CircleShape)
                                    .background(dotColor)
                                    .border(
                                        width = if (selectedHex == hex) 2.dp else 0.dp,
                                        color = Color.White,
                                        shape = CircleShape
                                    )
                                    .clickable { selectedHex = hex }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                val target = targetInput.toDoubleOrNull() ?: 0.0
                val deposit = depositInput.toDoubleOrNull() ?: 0.0
                Button(
                    onClick = {
                        if (fundWithMobileMoney) {
                            onCreateVault(nameInput, target, 0.0, selectedApy, selectedHex)
                            val ugxAmt = CountryCurrencyHelper.convertAmount(deposit, walletCurrency, "UGX")
                                .takeIf { it > 0.0 }
                            showNewVaultDialog = false
                            onOpenMobileMoney(
                                ObPaySheetRequest(
                                    purpose = ObPayPurpose.SAVINGS_DEPOSIT,
                                    targetLabel = nameInput.trim(),
                                    ugxAmount = ugxAmt
                                )
                            )
                        } else {
                            onCreateVault(nameInput, target, deposit, selectedApy, selectedHex)
                            showNewVaultDialog = false
                        }
                    },
                    enabled = nameInput.isNotBlank() && target > 0.0 && (fundWithMobileMoney || deposit <= bankBalance),
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessMint)
                ) {
                    Text(
                        text = if (fundWithMobileMoney) "Create & Pay" else "Create",
                        color = Color.Black,
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showNewVaultDialog = false }) {
                    Text("Cancel", color = MistGray)
                }
            }
        )
    }

    activeDepositVault?.let { vault ->
        AmountPromptDialog(
            title = "Save to ${vault.name}",
            subtitle = "Wallet balance: ${formatWalletAmount(bankBalance, walletCurrency)}",
            confirmLabel = "Move to Vault",
            confirmColor = SuccessMint,
            currency = walletCurrency,
            onDismiss = { activeDepositVault = null },
            onPayWithMobileMoney = { amount ->
                val ugxAmt = CountryCurrencyHelper.convertAmount(amount, walletCurrency, "UGX")
                    .takeIf { it > 0.0 }
                activeDepositVault = null
                onOpenMobileMoney(
                    ObPaySheetRequest(
                        purpose = ObPayPurpose.SAVINGS_DEPOSIT,
                        targetId = vault.id,
                        targetLabel = vault.name,
                        ugxAmount = ugxAmt
                    )
                )
            },
            onConfirm = { amount ->
                onDepositToVault(vault, amount)
                activeDepositVault = null
            }
        )
    }

    activeWithdrawVault?.let { vault ->
        AmountPromptDialog(
            title = "Withdraw from ${vault.name}",
            subtitle = "Vault balance: ${formatWalletAmount(vault.savedAmount, walletCurrency)}",
            confirmLabel = "Move to Bank",
            confirmColor = NeonCyan,
            currency = walletCurrency,
            onDismiss = { activeWithdrawVault = null },
            onConfirm = { amount ->
                onWithdrawFromVault(vault, amount)
                activeWithdrawVault = null
            }
        )
    }
}

@Composable
fun LoansSectionContent(
    loans: List<LoanRecord>,
    bankBalance: Double,
    walletCurrency: String = "USD",
    onApplyForLoan: (String, Double, Int) -> Unit,
    onRepayLoan: (LoanRecord, Double) -> Unit,
    onOpenMobileMoney: (ObPaySheetRequest) -> Unit = {}
) {
    var showApplyDialog by remember { mutableStateOf(false) }
    var activeRepayLoan by remember { mutableStateOf<LoanRecord?>(null) }

    val activeLoans = loans.filter { it.status == "ACTIVE" && it.remainingAmount > 0.0 }
    val activeTotalDebt = activeLoans.sumOf { it.remainingAmount }
    val activeMonthlyTotal = activeLoans.sumOf { it.monthlyPayment }
    val totalLimit = 5000.0
    val creditLimitRemaining = (totalLimit - activeTotalDebt).coerceAtLeast(0.0)
    val utilization = (activeTotalDebt / totalLimit).toFloat().coerceIn(0f, 1f)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = ObsidianSurface,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, WarningAmber.copy(alpha = 0.5f), RoundedCornerShape(20.dp))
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
                        Column {
                            Text(
                                text = "Pre-Approved ZR AH Credit",
                                style = MaterialTheme.typography.labelMedium,
                                color = WarningAmber
                            )
                            Text(
                                text = "${formatWalletAmount(creditLimitRemaining, walletCurrency)} Available",
                                style = MaterialTheme.typography.headlineSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Button(
                            onClick = { showApplyDialog = true },
                            enabled = creditLimitRemaining >= 50.0,
                            colors = ButtonDefaults.buttonColors(containerColor = WarningAmber),
                            modifier = Modifier.testTag("apply_loan_button")
                        ) {
                            Text("Borrow", color = Color.Black, fontWeight = FontWeight.Bold)
                        }
                    }

                    LinearProgressIndicator(
                        progress = { utilization },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape),
                        color = if (utilization > 0.75f) PulseCoral else WarningAmber,
                        trackColor = ObsidianElevated
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Used: ${formatWalletAmount(activeTotalDebt, walletCurrency, compact = true)} / ${formatWalletAmount(totalLimit, walletCurrency, compact = true)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MistGray
                        )
                        Text(
                            text = if (activeMonthlyTotal > 0.0) {
                                "Monthly: ${formatWalletAmount(activeMonthlyTotal, walletCurrency)}/mo"
                            } else {
                                "8.9% APR • 0 fees"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = if (activeMonthlyTotal > 0.0) WarningAmber else SuccessMint,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }

        if (loans.isEmpty()) {
            item {
                EmptyFinanceCard(
                    title = "No active loans",
                    subtitle = "Need studio gear or ad budget? Tap Borrow for instant zero-paperwork credit."
                )
            }
        } else {
            items(loans, key = { it.id }) { loan ->
                val isPaid = loan.status == "PAID" || loan.remainingAmount <= 0.0
                val totalTarget = (loan.principalAmount * (1.0 + (loan.aprPercent / 100.0) * (loan.termMonths / 12.0)))
                    .coerceAtLeast(loan.principalAmount)
                val paidFraction = (1.0 - (loan.remainingAmount / totalTarget)).toFloat().coerceIn(0f, 1f)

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
                                    text = loan.purpose,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${loan.termMonths} mo @ ${loan.aprPercent}% APR • ${formatWalletAmount(loan.monthlyPayment, walletCurrency)}/mo",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MistGray
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isPaid) SuccessMint.copy(alpha = 0.2f) else WarningAmber.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = if (isPaid) "PAID" else "${formatWalletAmount(loan.remainingAmount, walletCurrency)} left",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isPaid) SuccessMint else WarningAmber,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        LinearProgressIndicator(
                            progress = { if (isPaid) 1f else paidFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(CircleShape),
                            color = if (isPaid) SuccessMint else WarningAmber,
                            trackColor = ObsidianElevated
                        )

                        if (!isPaid) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        onRepayLoan(loan, loan.monthlyPayment.coerceAtMost(loan.remainingAmount))
                                    },
                                    colors = ButtonDefaults.buttonColors(containerColor = PulseCoral),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Pay ${formatWalletAmount(loan.monthlyPayment.coerceAtMost(loan.remainingAmount), walletCurrency, compact = true)}", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = {
                                        val nextPay = loan.monthlyPayment.coerceAtMost(loan.remainingAmount)
                                        val ugxAmt = CountryCurrencyHelper.convertAmount(nextPay, walletCurrency, "UGX")
                                            .takeIf { it > 0.0 }
                                        onOpenMobileMoney(
                                            ObPaySheetRequest(
                                                purpose = ObPayPurpose.LOAN_REPAYMENT,
                                                targetId = loan.id,
                                                targetLabel = loan.purpose,
                                                ugxAmount = ugxAmt
                                            )
                                        )
                                    },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("ST", color = SuccessMint, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = { activeRepayLoan = loan },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Custom", color = Color.White, maxLines = 1)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showApplyDialog) {
        var purposeInput by remember { mutableStateOf("Studio Lighting & Camera") }
        var amountInput by remember { mutableStateOf("500") }
        var selectedTerm by remember { mutableIntStateOf(6) }
        val maxBorrow = creditLimitRemaining.coerceAtMost(5000.0)
        val parsed = amountInput.toDoubleOrNull() ?: 0.0
        val previewEmi = calculateLoanEmi(parsed, aprPercent = 8.9, termMonths = selectedTerm)
        AlertDialog(
            onDismissRequest = { showApplyDialog = false },
            containerColor = ObsidianSurface,
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text("Apply for Instant Loan") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = purposeInput,
                        onValueChange = { purposeInput = it },
                        label = { Text("Loan Purpose") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(listOf(100, 250, 500, 1000).filter { it <= maxBorrow }) { preset ->
                            FilterChip(
                                selected = amountInput == preset.toString(),
                                onClick = { amountInput = preset.toString() },
                                label = { Text(formatWalletAmount(preset.toDouble(), walletCurrency, compact = true)) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it },
                        label = {
                            Text("Amount (${formatWalletAmount(50.0, walletCurrency, compact = true)} - ${formatWalletAmount(maxBorrow, walletCurrency, compact = true)})")
                        },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text("Repayment Term", style = MaterialTheme.typography.labelMedium, color = MistGray)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(3, 6, 12).forEach { months ->
                            FilterChip(
                                selected = selectedTerm == months,
                                onClick = { selectedTerm = months },
                                label = { Text("${months}m") }
                            )
                        }
                    }
                    if (parsed >= 50.0) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = ObsidianElevated,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("Est. Monthly", style = MaterialTheme.typography.labelSmall, color = MistGray)
                                    Text("${formatWalletAmount(previewEmi.monthlyPayment, walletCurrency)}/mo", style = MaterialTheme.typography.labelLarge, color = WarningAmber, fontWeight = FontWeight.Bold)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Total Repay (8.9% APR)", style = MaterialTheme.typography.labelSmall, color = MistGray)
                                    Text(formatWalletAmount(previewEmi.totalRepayment, walletCurrency), style = MaterialTheme.typography.labelLarge, color = Color.White, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onApplyForLoan(purposeInput, parsed, selectedTerm)
                        showApplyDialog = false
                    },
                    enabled = purposeInput.isNotBlank() && parsed in 50.0..maxBorrow,
                    colors = ButtonDefaults.buttonColors(containerColor = WarningAmber)
                ) {
                    Text("Get Funds", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showApplyDialog = false }) {
                    Text("Cancel", color = MistGray)
                }
            }
        )
    }

    activeRepayLoan?.let { loan ->
        val presets = listOf(
            "25%" to (loan.remainingAmount * 0.25),
            "50%" to (loan.remainingAmount * 0.50),
            "Full" to loan.remainingAmount
        )
        AmountPromptDialog(
            title = "Repay ${loan.purpose}",
            subtitle = "Remaining: ${formatWalletAmount(loan.remainingAmount, walletCurrency)} • Wallet: ${formatWalletAmount(bankBalance, walletCurrency)}",
            confirmLabel = "Repay Loan",
            confirmColor = PulseCoral,
            currency = walletCurrency,
            presetAmounts = presets,
            onDismiss = { activeRepayLoan = null },
            onPayWithMobileMoney = { amount ->
                val ugxAmt = CountryCurrencyHelper.convertAmount(amount, walletCurrency, "UGX")
                    .takeIf { it > 0.0 }
                activeRepayLoan = null
                onOpenMobileMoney(
                    ObPaySheetRequest(
                        purpose = ObPayPurpose.LOAN_REPAYMENT,
                        targetId = loan.id,
                        targetLabel = loan.purpose,
                        ugxAmount = ugxAmt
                    )
                )
            },
            onConfirm = { amount ->
                onRepayLoan(loan, amount)
                activeRepayLoan = null
            }
        )
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    accent: Color,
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
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = label, tint = accent, modifier = Modifier.size(18.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TransactionRowCard(
    tx: BankTransaction,
    currency: String = "USD",
    onClick: () -> Unit
) {
    val (icon, tint) = when (tx.category) {
        TransactionCategory.DISBURSEMENT -> Icons.Rounded.AccountBalance to WarningAmber
        TransactionCategory.DEPOSIT -> Icons.Rounded.ArrowDownward to SuccessMint
        TransactionCategory.TRANSFER -> Icons.Rounded.ArrowUpward to PulseCoral
        TransactionCategory.SAVINGS -> Icons.Rounded.Savings to NeonCyan
        TransactionCategory.LOAN -> Icons.Rounded.RequestQuote to WarningAmber
        TransactionCategory.AD_SPEND -> Icons.Rounded.Campaign to PulseCoral
        TransactionCategory.UTILITY -> Icons.Rounded.Payments to ElectricViolet
        TransactionCategory.REWARD -> Icons.Rounded.AutoAwesome to SuccessMint
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = ObsidianSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianOutline, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("tx_row_${tx.id}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = tx.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = tx.subtitle.ifBlank { formatTxTimestamp(tx.createdAt) },
                    style = MaterialTheme.typography.bodySmall,
                    color = MistGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${if (tx.isCredit) "+" else "-"}${formatWalletAmount(tx.amount, currency)}",
                    style = MaterialTheme.typography.titleSmall,
                    color = if (tx.isCredit) SuccessMint else Color.White,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Receipt",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonCyan
                )
            }
        }
    }
}

@Composable
fun EmptyFinanceCard(title: String, subtitle: String) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ObsidianSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianOutline, RoundedCornerShape(18.dp))
    ) {
        Column(
            modifier = Modifier.padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MistGray)
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = Color.White)
            Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = MistGray)
        }
    }
}

@Composable
fun AmountPromptDialog(
    title: String,
    subtitle: String,
    confirmLabel: String,
    confirmColor: Color,
    currency: String = "USD",
    presetAmounts: List<Pair<String, Double>>? = null,
    onPayWithMobileMoney: ((Double) -> Unit)? = null,
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    val effectivePresets = remember(presetAmounts, currency) {
        presetAmounts ?: if (currency.equals("UGX", ignoreCase = true)) {
            listOf(5000.0, 10000.0, 25000.0, 50000.0, 100000.0).map { amt ->
                formatWalletAmount(amt, currency, compact = true) to amt
            }
        } else {
            val isZeroDec = (CountryCurrencyHelper.findByCurrency(currency)?.decimals ?: 2) == 0
            listOf(10.0, 25.0, 50.0, 100.0, 250.0).map { usd ->
                val converted = if (currency.equals("USD", ignoreCase = true)) usd
                else CountryCurrencyHelper.convertAmount(usd, "USD", currency)
                val cleanVal = if (isZeroDec) kotlin.math.round(converted) else converted
                formatWalletAmount(cleanVal, currency, compact = true) to cleanVal
            }
        }
    }
    var amountInput by remember(effectivePresets) {
        val defaultAmt = effectivePresets.getOrNull(2)?.second ?: effectivePresets.firstOrNull()?.second ?: 50.0
        mutableStateOf(if (defaultAmt % 1.0 == 0.0) defaultAmt.toLong().toString() else "%.2f".format(defaultAmt))
    }
    var useMobileMoney by remember { mutableStateOf(false) }
    val parsed = amountInput.toDoubleOrNull() ?: 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        titleContentColor = Color.White,
        textContentColor = Color.White,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(subtitle, style = MaterialTheme.typography.labelMedium, color = NeonCyan)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(effectivePresets) { (label, value) ->
                        val formatted = if (value % 1.0 == 0.0) value.toLong().toString() else "%.2f".format(value)
                        FilterChip(
                            selected = amountInput == formatted,
                            onClick = { amountInput = formatted },
                            label = { Text(label) }
                        )
                    }
                }
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it },
                    label = { Text("Amount ($currency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (onPayWithMobileMoney != null) {
                    Text("Payment Method", style = MaterialTheme.typography.labelSmall, color = MistGray)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = !useMobileMoney,
                            onClick = { useMobileMoney = false },
                            label = { Text("Wallet") }
                        )
                        FilterChip(
                            selected = useMobileMoney,
                            onClick = { useMobileMoney = true },
                            label = { Text("ST") }
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (useMobileMoney && onPayWithMobileMoney != null) {
                Button(
                    onClick = { onPayWithMobileMoney(parsed) },
                    enabled = parsed > 0.0,
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessMint)
                ) {
                    Text("Pay via ST", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            } else {
                Button(
                    onClick = { onConfirm(parsed) },
                    enabled = parsed > 0.0,
                    colors = ButtonDefaults.buttonColors(containerColor = confirmColor)
                ) {
                    Text(confirmLabel, color = Color.Black, fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MistGray)
            }
        }
    )
}
