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
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Campaign
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.PersonAdd
import androidx.compose.material.icons.rounded.RequestQuote
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.BankAccount
import com.example.data.model.BankTransaction
import com.example.data.model.LoanRecord
import com.example.data.model.PersonAccount
import com.example.data.model.SavingsVault
import com.example.data.model.ServiceSection
import com.example.data.model.TransactionCategory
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
    onSelectPerson: (String) -> Unit,
    onAddPerson: (name: String, handle: String, initialBalance: Double, customAccountId: String) -> Unit,
    onDepositToPerson: (personId: String, amount: Double, sourceLabel: String) -> Unit,
    onTransferBetweenPeople: (fromId: String, toId: String, amount: Double, note: String) -> Unit,
    onTransferByAccountId: (fromId: String, recipientAccountId: String, recipientLabelIfNew: String, amount: Double, note: String) -> Unit,
    onQuickJumpSection: (ServiceSection) -> Unit
) {
    var showDepositDialog by remember { mutableStateOf(false) }
    var showTransferDialog by remember { mutableStateOf(false) }
    var showAddPersonDialog by remember { mutableStateOf(false) }
    var transferPresetFromId by remember { mutableStateOf<String?>(null) }
    var transferPresetToId by remember { mutableStateOf<String?>(null) }
    var depositTargetPersonId by remember { mutableStateOf<String?>(null) }

    val selectedPerson = remember(people, selectedPersonId) {
        people.firstOrNull { it.id == selectedPersonId } ?: people.firstOrNull()
    }
    val displayedTransactions = if (selectedPerson != null) {
        selectedPersonTransactions
    } else {
        allTransactions
    }
    val totalIn = displayedTransactions.filter { it.isCredit }.sumOf { it.amount }
    val totalOut = displayedTransactions.filter { !it.isCredit }.sumOf { it.amount }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Quick Banking Action Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                QuickActionTile(
                    label = "Deposit",
                    icon = Icons.Rounded.Add,
                    accent = SuccessMint,
                    onClick = {
                        depositTargetPersonId = selectedPerson?.id
                        showDepositDialog = true
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bank_add_money_button")
                )
                QuickActionTile(
                    label = "P2P Send",
                    icon = Icons.AutoMirrored.Rounded.Send,
                    accent = NeonCyan,
                    onClick = {
                        val ownerId = people.firstOrNull { it.isOwner }?.id ?: people.firstOrNull()?.id
                        val otherId = people.firstOrNull { it.id != ownerId }?.id
                        transferPresetFromId = selectedPerson?.id ?: ownerId
                        transferPresetToId = if (transferPresetFromId == otherId) ownerId else otherId
                        showTransferDialog = true
                    },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bank_send_button")
                )
                QuickActionTile(
                    label = "Add Person",
                    icon = Icons.Rounded.PersonAdd,
                    accent = PulseCoral,
                    onClick = { showAddPersonDialog = true },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("bank_add_person_button")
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
            }
        }

        // People Directory Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "People & Wallets (${people.size})",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Tap a person to inspect their balance & personal ledger",
                        style = MaterialTheme.typography.bodySmall,
                        color = MistGray
                    )
                }
            }
        }

        // People Horizontal Wallet Cards
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                items(people, key = { it.id }) { person ->
                    val isSelected = selectedPerson?.id == person.id
                    val accent = parseHexColor(person.accentColorHex)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (isSelected) accent.copy(alpha = 0.2f) else ObsidianSurface,
                        modifier = Modifier
                            .width(172.dp)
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
                                        text = person.name.firstOrNull()?.uppercaseChar()?.toString() ?: "P",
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
                                    Text(
                                        text = person.handle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MistGray,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Text(
                                text = "$${"%,.2f".format(person.balance)}",
                                style = MaterialTheme.typography.titleMedium,
                                color = accent,
                                fontWeight = FontWeight.Bold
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

        // Selected Person Ledger Summary Card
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
                                    text = "${selectedPerson.name}'s Account Ledger",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "${selectedPerson.handle} • Elijah ID: ${selectedPerson.accountNumber}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MistGray
                                )
                            }
                            Text(
                                text = "$${"%,.2f".format(selectedPerson.balance)}",
                                style = MaterialTheme.typography.titleLarge,
                                color = SuccessMint,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Received: +$${"%,.2f".format(totalIn)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = SuccessMint
                            )
                            Text(
                                text = "Sent/Out: -$${"%,.2f".format(totalOut)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = PulseCoral
                            )
                            Text(
                                text = "${displayedTransactions.size} txns",
                                style = MaterialTheme.typography.labelSmall,
                                color = NeonCyan
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    transferPresetFromId = selectedPerson.id
                                    transferPresetToId = people.firstOrNull { it.id != selectedPerson.id }?.id
                                    showTransferDialog = true
                                },
                                enabled = people.size >= 2,
                                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Send From", color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = {
                                    depositTargetPersonId = selectedPerson.id
                                    showDepositDialog = true
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, tint = SuccessMint, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Add Money", color = Color.White)
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (selectedPerson != null) {
                        "${selectedPerson.name} — History"
                    } else {
                        "Banking History"
                    },
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "${displayedTransactions.size} entries",
                    style = MaterialTheme.typography.labelMedium,
                    color = MistGray
                )
            }
        }

        if (displayedTransactions.isEmpty()) {
            item {
                EmptyFinanceCard(
                    title = "No transactions for ${selectedPerson?.name ?: "this account"}",
                    subtitle = "Deposit funds or send a P2P transfer between people to record ledger history."
                )
            }
        } else {
            items(displayedTransactions, key = { it.id }) { tx ->
                TransactionRowCard(tx = tx)
            }
        }
    }

    if (showDepositDialog) {
        val targetId = depositTargetPersonId ?: people.firstOrNull()?.id.orEmpty()
        val targetPerson = people.firstOrNull { it.id == targetId }
        var amountInput by remember { mutableStateOf("250") }
        var sourceInput by remember { mutableStateOf("Bank Card •• 4242") }
        AlertDialog(
            onDismissRequest = { showDepositDialog = false },
            containerColor = ObsidianSurface,
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text("Add Money to ${targetPerson?.name ?: "Elijah Bank"}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it },
                        label = { Text("Amount (USD)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = sourceInput,
                        onValueChange = { sourceInput = it },
                        label = { Text("Funding Source") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("100", "250", "500").forEach { preset ->
                            FilterChip(
                                selected = amountInput == preset,
                                onClick = { amountInput = preset },
                                label = { Text("$$preset") }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                val parsed = amountInput.toDoubleOrNull() ?: 0.0
                Button(
                    onClick = {
                        if (targetId.isNotBlank()) {
                            onDepositToPerson(targetId, parsed, sourceInput)
                        }
                        showDepositDialog = false
                    },
                    enabled = targetId.isNotBlank() && parsed > 0.0,
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessMint)
                ) {
                    Text("Deposit", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDepositDialog = false }) {
                    Text("Cancel", color = MistGray)
                }
            }
        )
    }

    if (showTransferDialog && people.isNotEmpty()) {
        var fromId by remember {
            mutableStateOf(
                transferPresetFromId ?: people.firstOrNull()?.id.orEmpty()
            )
        }
        val initialPresetRecipient = people.firstOrNull { it.id == transferPresetToId && it.id != fromId }
        var recipientAccountIdInput by remember {
            mutableStateOf(initialPresetRecipient?.accountNumber.orEmpty())
        }
        var recipientLabelInput by remember { mutableStateOf("") }
        var amountInput by remember { mutableStateOf("50") }
        var noteInput by remember { mutableStateOf("") }

        val fromPerson = people.firstOrNull { it.id == fromId }
        val cleanRecipientId = recipientAccountIdInput.trim().replace(" ", "")
        val matchedPerson = people.firstOrNull {
            it.id != fromId && it.accountNumber.equals(cleanRecipientId, ignoreCase = true)
        }
        val isSendingToSelf = fromPerson != null && fromPerson.accountNumber.equals(cleanRecipientId, ignoreCase = true)

        AlertDialog(
            onDismissRequest = { showTransferDialog = false },
            containerColor = ObsidianSurface,
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text("Transfer by Elijah Account ID") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("From Account", style = MaterialTheme.typography.labelMedium, color = MistGray)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(people, key = { "from_${it.id}" }) { person ->
                            FilterChip(
                                selected = fromId == person.id,
                                onClick = { fromId = person.id },
                                label = { Text("${person.name} ($${"%.0f".format(person.balance)})") }
                            )
                        }
                    }

                    Text(
                        text = "${fromPerson?.name ?: "Sender"} (ID ${fromPerson?.accountNumber ?: ""}) • Balance: $${"%,.2f".format(fromPerson?.balance ?: 0.0)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = NeonCyan
                    )

                    OutlinedTextField(
                        value = recipientAccountIdInput,
                        onValueChange = { recipientAccountIdInput = it.filter { ch -> ch.isLetterOrDigit() || ch == '-' || ch == '_' } },
                        label = { Text("Recipient Account ID (e.g. 0732884216)") },
                        placeholder = { Text("0732884216") },
                        supportingText = {
                            Text(
                                text = when {
                                    isSendingToSelf -> "Enter a recipient ID different from sender ID"
                                    matchedPerson != null -> "Matched Wallet: ${matchedPerson.name} (${matchedPerson.handle})"
                                    cleanRecipientId.isNotEmpty() -> "Elijah Ledger ID (standalone ID, not a telecom network)"
                                    else -> "Enter Elijah Account ID such as 0732884216"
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

                    if (cleanRecipientId.isNotEmpty() && matchedPerson == null && !isSendingToSelf) {
                        OutlinedTextField(
                            value = recipientLabelInput,
                            onValueChange = { recipientLabelInput = it },
                            label = { Text("Recipient Name (Optional)") },
                            placeholder = { Text("Account Holder for ID $cleanRecipientId") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Text("Quick-Fill Saved IDs", style = MaterialTheme.typography.labelSmall, color = MistGray)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(people.filter { it.id != fromId }, key = { "to_${it.id}" }) { person ->
                            FilterChip(
                                selected = cleanRecipientId.equals(person.accountNumber, ignoreCase = true),
                                onClick = { recipientAccountIdInput = person.accountNumber },
                                label = { Text("${person.name} • ${person.accountNumber}") }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it },
                        label = { Text("Amount (USD)") },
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
                            onTransferByAccountId(fromId, cleanRecipientId, recipientLabelInput, parsed, noteInput)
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

    if (showAddPersonDialog) {
        var nameInput by remember { mutableStateOf("") }
        var handleInput by remember { mutableStateOf("") }
        var customIdInput by remember { mutableStateOf("") }
        var startBalanceInput by remember { mutableStateOf("500") }
        AlertDialog(
            onDismissRequest = { showAddPersonDialog = false },
            containerColor = ObsidianSurface,
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text("Add Person to Elijah Bank") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text("Full Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = customIdInput,
                        onValueChange = { customIdInput = it.filter { ch -> ch.isLetterOrDigit() || ch == '-' || ch == '_' } },
                        label = { Text("Elijah Account ID (Optional, e.g. 0732884216)") },
                        placeholder = { Text("0732884216") },
                        supportingText = { Text("Account ID only — independent of telecom/mobile networks", color = MistGray) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = handleInput,
                        onValueChange = { handleInput = it },
                        label = { Text("Handle (e.g. @alex)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = startBalanceInput,
                        onValueChange = { startBalanceInput = it },
                        label = { Text("Opening Balance (USD)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                val opening = startBalanceInput.toDoubleOrNull() ?: 0.0
                Button(
                    onClick = {
                        onAddPerson(nameInput, handleInput, opening, customIdInput)
                        showAddPersonDialog = false
                    },
                    enabled = nameInput.isNotBlank() && opening >= 0.0,
                    colors = ButtonDefaults.buttonColors(containerColor = NeonCyan)
                ) {
                    Text("Create Account", color = Color.Black, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddPersonDialog = false }) {
                    Text("Cancel", color = MistGray)
                }
            }
        )
    }
}

@Composable
fun SavingsSectionContent(
    vaults: List<SavingsVault>,
    bankBalance: Double,
    onCreateVault: (String, Double, Double, Double, String) -> Unit,
    onDepositToVault: (SavingsVault, Double) -> Unit,
    onWithdrawFromVault: (SavingsVault, Double) -> Unit,
    onClaimInterest: (SavingsVault) -> Unit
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "High-Yield Savings Vaults",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Earn up to 7.5% APY on locked Elijah goals",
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = vault.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "${vault.apyPercent}% APY • Target $${"%,.0f".format(vault.targetAmount)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = accent
                            )
                        }
                        Text(
                            text = "$${"%,.2f".format(vault.savedAmount)}",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape),
                        color = accent,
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
        var nameInput by remember { mutableStateOf("") }
        var targetInput by remember { mutableStateOf("1000") }
        var depositInput by remember { mutableStateOf("100") }
        var selectedApy by remember { mutableStateOf(6.5) }
        AlertDialog(
            onDismissRequest = { showNewVaultDialog = false },
            containerColor = ObsidianSurface,
            titleContentColor = Color.White,
            textContentColor = Color.White,
            title = { Text("Create Savings Vault") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                        label = { Text("Target Amount ($)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = depositInput,
                        onValueChange = { depositInput = it },
                        label = { Text("Initial Deposit ($)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(5.5, 6.5, 7.5).forEach { apy ->
                            FilterChip(
                                selected = selectedApy == apy,
                                onClick = { selectedApy = apy },
                                label = { Text("${apy}% APY") }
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
                        onCreateVault(nameInput, target, deposit, selectedApy, "#00F0FF")
                        showNewVaultDialog = false
                    },
                    enabled = nameInput.isNotBlank() && target > 0.0 && deposit <= bankBalance,
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessMint)
                ) {
                    Text("Create", color = Color.Black, fontWeight = FontWeight.Bold)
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
            subtitle = "Bank balance: $${"%,.2f".format(bankBalance)}",
            confirmLabel = "Move to Vault",
            confirmColor = SuccessMint,
            onDismiss = { activeDepositVault = null },
            onConfirm = { amount ->
                onDepositToVault(vault, amount)
                activeDepositVault = null
            }
        )
    }

    activeWithdrawVault?.let { vault ->
        AmountPromptDialog(
            title = "Withdraw from ${vault.name}",
            subtitle = "Vault balance: $${"%,.2f".format(vault.savedAmount)}",
            confirmLabel = "Move to Bank",
            confirmColor = NeonCyan,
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
    onApplyForLoan: (String, Double, Int) -> Unit,
    onRepayLoan: (LoanRecord, Double) -> Unit
) {
    var showApplyDialog by remember { mutableStateOf(false) }
    var activeRepayLoan by remember { mutableStateOf<LoanRecord?>(null) }

    val activeTotalDebt = loans.filter { it.status == "ACTIVE" }.sumOf { it.remainingAmount }
    val creditLimitRemaining = (5000.0 - activeTotalDebt).coerceAtLeast(0.0)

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
                    .border(1.dp, WarningAmber.copy(alpha = 0.5f), RoundedCornerShape(18.dp))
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
                                text = "Pre-Approved Elijah Credit",
                                style = MaterialTheme.typography.labelMedium,
                                color = WarningAmber
                            )
                            Text(
                                text = "$${"%,.2f".format(creditLimitRemaining)} Available",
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
                    Text(
                        text = "Instant disbursement to Elijah Checking • Flexible 3, 6, or 12 month terms",
                        style = MaterialTheme.typography.bodySmall,
                        color = MistGray
                    )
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
                                    text = "${loan.termMonths} mo @ ${loan.aprPercent}% APR • $${"%.2f".format(loan.monthlyPayment)}/mo",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MistGray
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (isPaid) SuccessMint.copy(alpha = 0.2f) else WarningAmber.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = if (isPaid) "PAID" else "$${"%,.2f".format(loan.remainingAmount)} left",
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
                                    Text("Pay $${"%.0f".format(loan.monthlyPayment.coerceAtMost(loan.remainingAmount))}")
                                }
                                OutlinedButton(
                                    onClick = { activeRepayLoan = loan },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Custom Pay", color = Color.White)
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
                    OutlinedTextField(
                        value = amountInput,
                        onValueChange = { amountInput = it },
                        label = { Text("Amount ($50 - $${"%.0f".format(maxBorrow)})") },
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
                }
            },
            confirmButton = {
                val parsed = amountInput.toDoubleOrNull() ?: 0.0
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
        AmountPromptDialog(
            title = "Repay ${loan.purpose}",
            subtitle = "Remaining: $${"%,.2f".format(loan.remainingAmount)} • Bank: $${"%,.2f".format(bankBalance)}",
            confirmLabel = "Repay Loan",
            confirmColor = PulseCoral,
            onDismiss = { activeRepayLoan = null },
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
private fun TransactionRowCard(tx: BankTransaction) {
    val (icon, tint) = when (tx.category) {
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
                    text = tx.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MistGray,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "${if (tx.isCredit) "+" else "-"}$${"%,.2f".format(tx.amount)}",
                style = MaterialTheme.typography.titleSmall,
                color = if (tx.isCredit) SuccessMint else Color.White,
                fontWeight = FontWeight.Bold
            )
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
    onDismiss: () -> Unit,
    onConfirm: (Double) -> Unit
) {
    var amountInput by remember { mutableStateOf("50") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        titleContentColor = Color.White,
        textContentColor = Color.White,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(subtitle, style = MaterialTheme.typography.labelMedium, color = NeonCyan)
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
                onClick = { onConfirm(parsed) },
                enabled = parsed > 0.0,
                colors = ButtonDefaults.buttonColors(containerColor = confirmColor)
            ) {
                Text(confirmLabel, color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = MistGray)
            }
        }
    )
}
