package com.example.ui.components

import android.content.Context
import android.content.Intent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Contactless
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CurrencyExchange
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BankAccount
import com.example.data.model.BankTransaction
import com.example.data.model.CountryCurrencyHelper
import com.example.data.model.LoanRecord
import com.example.data.model.SavingsVault
import com.example.payments.ObPayClient
import com.example.payments.ObPayPurpose
import com.example.payments.ObPayUiState
import com.example.ui.theme.ElectricViolet
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.MistGray
import com.example.ui.theme.NeonCyan
import com.example.ui.theme.ObsidianBlack
import com.example.ui.theme.ObsidianElevated
import com.example.ui.theme.ObsidianOutline
import com.example.ui.theme.ObsidianSurface
import com.example.ui.theme.PulseCoral
import com.example.ui.theme.SuccessMint
import com.example.ui.theme.WarningAmber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.pow

fun formatTxTimestamp(millis: Long): String {
    if (millis <= 0L) return "Recent"
    val fmt = SimpleDateFormat("MMM d, yyyy • HH:mm", Locale.getDefault())
    return fmt.format(Date(millis))
}

fun formatWalletAmount(amount: Double, currency: String = "USD", compact: Boolean = false): String {
    return com.example.data.model.CountryCurrencyHelper.formatAmount(
        amount = amount,
        currencyCode = currency,
        compact = compact
    )
}

data class EmiBreakdown(
    val monthlyPayment: Double,
    val totalRepayment: Double,
    val totalInterest: Double
)

fun calculateLoanEmi(principal: Double, aprPercent: Double, termMonths: Int): EmiBreakdown {
    val safePrincipal = principal.coerceAtLeast(0.0)
    val safeMonths = termMonths.coerceAtLeast(1)
    val monthlyRate = (aprPercent.coerceAtLeast(0.0) / 100.0) / 12.0
    val monthly = if (monthlyRate == 0.0) {
        safePrincipal / safeMonths
    } else {
        val factor = (1.0 + monthlyRate).pow(safeMonths)
        safePrincipal * (monthlyRate * factor) / (factor - 1.0)
    }
    val total = monthly * safeMonths
    return EmiBreakdown(
        monthlyPayment = monthly,
        totalRepayment = total,
        totalInterest = (total - safePrincipal).coerceAtLeast(0.0)
    )
}

data class SavingsProjection(
    val finalBalance: Double,
    val totalContributed: Double,
    val interestEarned: Double
)

fun calculateSavingsProjection(
    initialDeposit: Double,
    monthlyContribution: Double,
    apyPercent: Double,
    months: Int
): SavingsProjection {
    val safeMonths = months.coerceAtLeast(1)
    val monthlyRate = (apyPercent.coerceAtLeast(0.0) / 100.0) / 12.0
    var balance = initialDeposit.coerceAtLeast(0.0)
    var contributed = balance
    repeat(safeMonths) {
        balance = (balance + monthlyContribution.coerceAtLeast(0.0)) * (1.0 + monthlyRate)
        contributed += monthlyContribution.coerceAtLeast(0.0)
    }
    return SavingsProjection(
        finalBalance = balance,
        totalContributed = contributed,
        interestEarned = (balance - contributed).coerceAtLeast(0.0)
    )
}

object StatementShareHelper {
    fun buildStatementText(
        bankAccount: BankAccount?,
        vaults: List<SavingsVault>,
        loans: List<LoanRecord>,
        transactions: List<BankTransaction>
    ): String {
        val currency = bankAccount?.currency?.ifBlank { "USD" } ?: "USD"
        val checking = bankAccount?.balance ?: 0.0
        val totalSaved = vaults.sumOf { it.savedAmount }
        val activeDebt = loans.filter { it.status == "ACTIVE" }.sumOf { it.remainingAmount }
        val netWorth = checking + totalSaved - activeDebt
        val dateStr = SimpleDateFormat("MMM d, yyyy HH:mm", Locale.getDefault()).format(Date())
        return buildString {
            appendLine("ZR Account Statement")
            appendLine("Generated: $dateStr")
            appendLine("Account Holder: ${bankAccount?.accountHolder ?: "Member"}")
            appendLine("Account ID: ${bankAccount?.accountNumber?.ifBlank { "Pending" } ?: "Pending"}")
            appendLine("------------------------------")
            appendLine("Net Worth: ${formatWalletAmount(netWorth, currency)}")
            appendLine("Checking Balance: ${formatWalletAmount(checking, currency)}")
            appendLine("Savings Vaults (${vaults.size}): ${formatWalletAmount(totalSaved, currency)}")
            appendLine("Active Credit Debt: ${formatWalletAmount(activeDebt, currency)}")
            if (transactions.isNotEmpty()) {
                appendLine("------------------------------")
                appendLine("Recent Activity:")
                transactions.take(15).forEach { tx ->
                    val sign = if (tx.isCredit) "+" else "-"
                    appendLine("• ${tx.title}: $sign${formatWalletAmount(tx.amount, currency)}")
                }
            }
        }
    }

    fun buildReceiptText(tx: BankTransaction, currency: String = "USD"): String = buildString {
        appendLine("ZR Payment Receipt")
        appendLine("------------------------------")
        appendLine("Status: Completed")
        appendLine("Activity: ${tx.title}")
        appendLine("Amount: ${if (tx.isCredit) "+" else "-"}${formatWalletAmount(tx.amount, currency)}")
        if (tx.fromName.isNotBlank() || tx.fromAccountNumber.isNotBlank()) {
            appendLine("From: ${tx.fromName.ifBlank { "Account" }} (${tx.fromAccountNumber.ifBlank { "—" }})")
        }
        if (tx.toName.isNotBlank() || tx.toAccountNumber.isNotBlank()) {
            appendLine("To: ${tx.toName.ifBlank { "Account" }} (${tx.toAccountNumber.ifBlank { "—" }})")
        }
        if (tx.subtitle.isNotBlank()) {
            appendLine("Details: ${tx.subtitle}")
        }
        appendLine("Date: ${formatTxTimestamp(tx.createdAt)}")
    }

    fun shareText(context: Context, subject: String, body: String) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
        }
        context.startActivity(Intent.createChooser(intent, subject))
    }
}

@Composable
fun CashFlowBarCard(
    totalIn: Double,
    totalOut: Double,
    txCount: Int,
    currency: String = "USD",
    modifier: Modifier = Modifier
) {
    val combined = (totalIn + totalOut).coerceAtLeast(0.01)
    val inFraction = if (totalIn + totalOut <= 0.0) 0.5f else (totalIn / combined).toFloat().coerceIn(0.04f, 0.96f)
    val net = totalIn - totalOut

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(ObsidianElevated)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Cash Flow ($txCount)",
                style = MaterialTheme.typography.labelMedium,
                color = MistGray
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = (if (net >= 0.0) SuccessMint else PulseCoral).copy(alpha = 0.16f)
            ) {
                Text(
                    text = "Net ${if (net >= 0.0) "+" else "-"}${formatWalletAmount(kotlin.math.abs(net), currency)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (net >= 0.0) SuccessMint else PulseCoral,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                )
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(CircleShape)
                .background(ObsidianBlack),
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Box(
                modifier = Modifier
                    .weight(inFraction)
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(SuccessMint)
            )
            Box(
                modifier = Modifier
                    .weight((1f - inFraction).coerceAtLeast(0.04f))
                    .height(8.dp)
                    .clip(CircleShape)
                    .background(PulseCoral)
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(SuccessMint)
                )
                Text(
                    text = "In +${formatWalletAmount(totalIn, currency)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = SuccessMint,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(8.dp)
                        .clip(CircleShape)
                        .background(PulseCoral)
                )
                Text(
                    text = "Out -${formatWalletAmount(totalOut, currency)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = PulseCoral,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun TransactionReceiptDialog(
    tx: BankTransaction,
    currency: String = "USD",
    onShare: () -> Unit,
    onDismiss: () -> Unit
) {
    val isAwaitingApproval = tx.subtitle.contains("Waiting for PIN", ignoreCase = true) ||
        tx.title.contains("Request", ignoreCase = true)
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        titleContentColor = Color.White,
        textContentColor = Color.White,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.AutoMirrored.Rounded.ReceiptLong, contentDescription = null, tint = NeonCyan)
                Text("Payment Receipt", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ObsidianElevated,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = if (isAwaitingApproval) Icons.Rounded.PhoneAndroid else Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = if (isAwaitingApproval) NeonCyan else SuccessMint,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = if (isAwaitingApproval) "AWAITING APPROVAL" else "COMPLETED",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isAwaitingApproval) NeonCyan else SuccessMint,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "${if (tx.isCredit) "+" else "-"}${formatWalletAmount(tx.amount, currency)}",
                            style = MaterialTheme.typography.headlineMedium,
                            color = if (tx.isCredit) SuccessMint else Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = tx.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White
                        )
                    }
                }

                HorizontalDivider(color = ObsidianOutline)

                ReceiptDetailRow("Category", tx.category.name.replace('_', ' ').lowercase().replaceFirstChar { it.uppercase() })
                if (tx.fromName.isNotBlank() || tx.fromAccountNumber.isNotBlank()) {
                    ReceiptDetailRow(
                        "From",
                        listOfNotNull(
                            tx.fromName.takeIf { it.isNotBlank() },
                            tx.fromAccountNumber.takeIf { it.isNotBlank() }
                        ).joinToString(" • ")
                    )
                }
                if (tx.toName.isNotBlank() || tx.toAccountNumber.isNotBlank()) {
                    ReceiptDetailRow(
                        "To",
                        listOfNotNull(
                            tx.toName.takeIf { it.isNotBlank() },
                            tx.toAccountNumber.takeIf { it.isNotBlank() }
                        ).joinToString(" • ")
                    )
                }
                if (tx.subtitle.isNotBlank()) {
                    ReceiptDetailRow("Note", tx.subtitle)
                }
                ReceiptDetailRow("Date", formatTxTimestamp(tx.createdAt))
            }
        },
        confirmButton = {
            Button(
                onClick = onShare,
                colors = ButtonDefaults.buttonColors(containerColor = NeonCyan),
                modifier = Modifier.testTag("share_receipt_button")
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null, tint = Color.Black, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Share", color = Color.Black, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = MistGray)
            }
        }
    )
}

@Composable
private fun ReceiptDetailRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MistGray)
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun CurrencySelectorRow(
    selectedCurrency: String,
    onSelectCurrency: (String) -> Unit,
    enabled: Boolean = true,
    testTagPrefix: String = "currency_chip"
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(CountryCurrencyHelper.selectableCurrencies, key = { it.currencyCode }) { spec ->
            val selected = spec.currencyCode.equals(selectedCurrency, ignoreCase = true)
            FilterChip(
                selected = selected,
                enabled = enabled,
                onClick = { onSelectCurrency(spec.currencyCode) },
                label = {
                    Text(
                        text = "${spec.flagEmoji} ${spec.currencyCode}",
                        maxLines = 1
                    )
                },
                modifier = Modifier.testTag("${testTagPrefix}_${spec.currencyCode.lowercase()}")
            )
        }
    }
}

@Composable
fun TopUpDepositDialog(
    walletName: String,
    accountNumber: String,
    currency: String = "UGX",
    onConfirm: (amount: Double, reason: String) -> Unit,
    onOpenObPay: ((Double?, String) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val walletCurrency = currency.trim().uppercase().ifBlank { "UGX" }
    var selectedCurrency by remember(walletCurrency) { mutableStateOf(walletCurrency) }
    val isZeroDec = (CountryCurrencyHelper.findByCurrency(selectedCurrency)?.decimals ?: 2) == 0
    var amountInput by remember {
        mutableStateOf(if (isZeroDec) "25000" else "25")
    }
    var selectedSource by remember { mutableStateOf("ST") }
    val sources = listOf("ST", "Card Top-Up", "Bank Deposit", "Creator Advance")
    val presets = if (selectedCurrency == "UGX") {
        listOf(5000, 10000, 25000, 50000, 100000)
    } else if (isZeroDec) {
        listOf(500, 1000, 2500, 5000, 10000)
    } else {
        listOf(5, 10, 25, 50, 100, 250)
    }
    val parsed = amountInput.toDoubleOrNull() ?: 0.0
    val amountInWalletCurrency = CountryCurrencyHelper.convertAmount(parsed, selectedCurrency, walletCurrency)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = ObsidianSurface,
        titleContentColor = Color.White,
        textContentColor = Color.White,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.AccountBalance, contentDescription = null, tint = SuccessMint)
                Text("Deposit / Top Up", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Add funds to $walletName${if (accountNumber.isNotBlank()) " • ID $accountNumber" else ""}",
                    style = MaterialTheme.typography.labelMedium,
                    color = NeonCyan
                )
                Text("Choose Currency", style = MaterialTheme.typography.labelSmall, color = MistGray)
                CurrencySelectorRow(
                    selectedCurrency = selectedCurrency,
                    onSelectCurrency = { next ->
                        if (next != selectedCurrency) {
                            val currentVal = amountInput.toDoubleOrNull() ?: 0.0
                            if (currentVal > 0.0) {
                                val converted = CountryCurrencyHelper.convertAmount(currentVal, selectedCurrency, next)
                                val nextZero = (CountryCurrencyHelper.findByCurrency(next)?.decimals ?: 2) == 0
                                amountInput = if (nextZero) kotlin.math.round(converted).toLong().toString()
                                else "%.2f".format(converted)
                            }
                            selectedCurrency = next
                        }
                    },
                    testTagPrefix = "topup_currency"
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(presets) { preset ->
                        FilterChip(
                            selected = amountInput == preset.toString(),
                            onClick = { amountInput = preset.toString() },
                            label = { Text(formatWalletAmount(preset.toDouble(), selectedCurrency, compact = true)) }
                        )
                    }
                }
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it.filter { ch -> ch.isDigit() || ch == '.' }.take(14) },
                    label = { Text("Amount ($selectedCurrency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("topup_amount_input")
                )
                Text("Payment Method", style = MaterialTheme.typography.labelSmall, color = MistGray)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(sources) { src ->
                        FilterChip(
                            selected = selectedSource == src,
                            onClick = { selectedSource = src },
                            label = { Text(src) }
                        )
                    }
                }
                if (selectedSource == "ST" && onOpenObPay != null) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = SuccessMint.copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, SuccessMint.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "ST Mobile Money",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Sends an instant ST PIN prompt to your phone",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MistGray
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Icon(
                                imageVector = Icons.Rounded.PhoneAndroid,
                                contentDescription = null,
                                tint = SuccessMint,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (selectedSource == "ST" && onOpenObPay != null) {
                Button(
                    onClick = {
                        onDismiss()
                        onOpenObPay(parsed.takeIf { it > 0.0 }, selectedCurrency)
                    },
                    enabled = parsed > 0.0,
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessMint),
                    modifier = Modifier.testTag("topup_switch_obpay_button")
                ) {
                    Text(
                        text = if (selectedCurrency == "USD") "Pay in USD via ST" else "Pay with ST",
                        color = Color.Black,
                        fontWeight = FontWeight.Bold
                    )
                }
            } else {
                Button(
                    onClick = { onConfirm(amountInWalletCurrency, selectedSource) },
                    enabled = parsed > 0.0,
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessMint),
                    modifier = Modifier.testTag("confirm_topup_button")
                ) {
                    Text(
                        text = if (parsed > 0.0) "Add ${formatWalletAmount(parsed, selectedCurrency)}" else "Add Funds",
                        color = Color.Black,
                        fontWeight = FontWeight.Bold
                    )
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

@Composable
fun VirtualBankCardView(
    bankAccount: BankAccount?,
    totalSpentThisMonth: Double,
    onToggleFrozen: () -> Unit,
    onEditLimit: () -> Unit,
    onCopyAccountId: () -> Unit
) {
    var revealDigits by remember { mutableStateOf(false) }
    val cardFrozen = bankAccount?.cardFrozen == true
    val last4 = bankAccount?.virtualCardLast4?.takeLast(4)?.ifBlank { "8419" } ?: "8419"
    val limit = (bankAccount?.monthlySpendLimit ?: 5000.0).coerceAtLeast(100.0)
    val usedFraction = (totalSpentThisMonth / limit).toFloat().coerceIn(0f, 1f)
    val holderName = bankAccount?.accountHolder?.ifBlank { "ZR AH MEMBER" }?.uppercase() ?: "ZR AH MEMBER"
    val accountId = bankAccount?.accountNumber?.ifBlank { "PENDING" } ?: "PENDING"

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Metallic Glass Card Surface
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(22.dp))
                .background(
                    Brush.linearGradient(
                        if (cardFrozen) {
                            listOf(Color(0xFF1F222C), Color(0xFF332028), Color(0xFF161820))
                        } else {
                            listOf(Color(0xFF111828), Color(0xFF281A4A), Color(0xFF0E2A38))
                        }
                    )
                )
                .border(
                    width = 1.dp,
                    color = if (cardFrozen) ErrorRed.copy(alpha = 0.65f) else NeonCyan.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(22.dp)
                )
        ) {
            // Subtle geometric diagonal sheen lines
            Canvas(modifier = Modifier.matchParentSize()) {
                val w = size.width
                val h = size.height
                drawCircle(
                    color = (if (cardFrozen) ErrorRed else NeonCyan).copy(alpha = 0.08f),
                    radius = h * 0.9f,
                    center = Offset(w * 0.9f, h * 0.12f)
                )
                drawCircle(
                    color = ElectricViolet.copy(alpha = 0.10f),
                    radius = h * 0.7f,
                    center = Offset(w * 0.15f, h * 0.95f)
                )
                drawRoundRect(
                    color = WarningAmber.copy(alpha = 0.85f),
                    topLeft = Offset(20.dp.toPx(), 56.dp.toPx()),
                    size = Size(38.dp.toPx(), 26.dp.toPx()),
                    cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                )
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "ZR AH",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 1.4.sp
                        )
                        Text(
                            text = "BLACK",
                            style = MaterialTheme.typography.labelSmall,
                            color = NeonCyan,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = (if (cardFrozen) ErrorRed else SuccessMint).copy(alpha = 0.22f)
                        ) {
                            Text(
                                text = if (cardFrozen) "FROZEN" else "ACTIVE",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (cardFrozen) ErrorRed else SuccessMint,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Icon(
                            Icons.Rounded.Contactless,
                            contentDescription = "Contactless payment enabled",
                            tint = Color.White.copy(alpha = 0.8f),
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (revealDigits) "4532  8910  2241  $last4" else "••••  ••••  ••••  $last4",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    )
                    IconButton(
                        onClick = { revealDigits = !revealDigits },
                        modifier = Modifier
                            .size(36.dp)
                            .minimumInteractiveComponentSize()
                            .testTag("toggle_card_number_visibility")
                    ) {
                        Icon(
                            imageVector = if (revealDigits) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = if (revealDigits) "Hide card number" else "Reveal card number",
                            tint = Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    Column {
                        Text(
                            text = "CARD HOLDER",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White.copy(alpha = 0.55f),
                            fontSize = 9.sp
                        )
                        Text(
                            text = holderName,
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                        Column {
                            Text(
                                text = "EXP",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.55f),
                                fontSize = 9.sp
                            )
                            Text(
                                text = "09/29",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                        Column {
                            Text(
                                text = "CVV",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.55f),
                                fontSize = 9.sp
                            )
                            Text(
                                text = if (revealDigits) "742" else "•••",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White,
                                fontFamily = FontFamily.Monospace
                            )
                        }
                    }
                }
            }
        }

        // Card Controls & Monthly Spend Limit Meter
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = ObsidianSurface,
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, ObsidianOutline, RoundedCornerShape(16.dp))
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
                    Text(
                        text = "Monthly Spend Limit",
                        style = MaterialTheme.typography.labelMedium,
                        color = MistGray
                    )
                    Text(
                        text = "$${"%,.0f".format(totalSpentThisMonth)} / $${"%,.0f".format(limit)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                }
                LinearProgressIndicator(
                    progress = { usedFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(7.dp)
                        .clip(CircleShape),
                    color = if (usedFraction > 0.85f) PulseCoral else NeonCyan,
                    trackColor = ObsidianElevated
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = onToggleFrozen,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("toggle_card_freeze_button")
                    ) {
                        Icon(
                            imageVector = if (cardFrozen) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
                            contentDescription = null,
                            tint = if (cardFrozen) SuccessMint else WarningAmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(if (cardFrozen) "Unfreeze" else "Freeze", color = Color.White, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onEditLimit,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("edit_card_limit_button")
                    ) {
                        Text("Set Limit", color = NeonCyan, maxLines = 1)
                    }
                    OutlinedButton(
                        onClick = onCopyAccountId,
                        modifier = Modifier.testTag("copy_card_account_id_button")
                    ) {
                        Icon(
                            Icons.Rounded.ContentCopy,
                            contentDescription = "Copy Account ID $accountId",
                            tint = SuccessMint,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SavingsOverviewCard(
    vaults: List<SavingsVault>,
    hideBalance: Boolean,
    currency: String = "USD"
) {
    val totalSaved = vaults.sumOf { it.savedAmount }
    val totalTarget = vaults.sumOf { it.targetAmount }.coerceAtLeast(1.0)
    val overallProgress = (totalSaved / totalTarget).toFloat().coerceIn(0f, 1f)
    val weightedApy = if (totalSaved > 0.0) {
        vaults.sumOf { it.savedAmount * it.apyPercent } / totalSaved
    } else {
        vaults.map { it.apyPercent }.average().takeIf { !it.isNaN() } ?: 6.5
    }
    val annualYield = totalSaved * (weightedApy / 100.0)
    val completedCount = vaults.count { it.targetAmount > 0.0 && it.savedAmount >= it.targetAmount }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, SuccessMint.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        listOf(
                            ObsidianElevated,
                            SuccessMint.copy(alpha = 0.14f)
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Savings, contentDescription = null, tint = SuccessMint)
                    Text(
                        text = "Total Vault Savings",
                        style = MaterialTheme.typography.labelLarge,
                        color = SuccessMint,
                        fontWeight = FontWeight.SemiBold
                    )
                }
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = SuccessMint.copy(alpha = 0.18f)
                ) {
                    Text(
                        text = "${"%.2f".format(weightedApy)}% APY",
                        style = MaterialTheme.typography.labelSmall,
                        color = SuccessMint,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }

            Text(
                text = if (hideBalance) "••••••" else formatWalletAmount(totalSaved, currency),
                style = MaterialTheme.typography.headlineMedium,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )

            LinearProgressIndicator(
                progress = { overallProgress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(CircleShape),
                color = SuccessMint,
                trackColor = ObsidianBlack.copy(alpha = 0.6f)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Est. +${formatWalletAmount(annualYield, currency)}/yr",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonCyan,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "${(overallProgress * 100).toInt()}% of goal • $completedCount/${vaults.size} done",
                    style = MaterialTheme.typography.labelSmall,
                    color = MistGray
                )
            }
        }
    }
}

private data class CurrencyRate(val code: String, val symbol: String, val perUsd: Double)

private val fxRates = listOf(
    CurrencyRate("USD", "$", 1.0),
    CurrencyRate("UGX", "USh ", 3720.0),
    CurrencyRate("EUR", "€", 0.92),
    CurrencyRate("GBP", "£", 0.79),
    CurrencyRate("KES", "KSh ", 129.0),
    CurrencyRate("NGN", "₦", 1580.0),
    CurrencyRate("ZAR", "R", 18.2)
)

@Composable
fun FinancialCalculatorsCard() {
    var activeTab by remember { mutableIntStateOf(0) }
    val tabs = listOf(
        Triple("FX Swap", Icons.Rounded.CurrencyExchange, NeonCyan),
        Triple("Loan EMI", Icons.Rounded.Calculate, WarningAmber),
        Triple("Growth", Icons.AutoMirrored.Rounded.TrendingUp, SuccessMint)
    )

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = ObsidianSurface,
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, ObsidianOutline, RoundedCornerShape(20.dp))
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
                Text(
                    text = "Financial Toolkit",
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Live Calculators",
                    style = MaterialTheme.typography.labelSmall,
                    color = NeonCyan
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                tabs.forEachIndexed { index, (label, icon, accent) ->
                    val selected = activeTab == index
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (selected) accent.copy(alpha = 0.2f) else ObsidianElevated,
                        modifier = Modifier
                            .weight(1f)
                            .border(
                                1.dp,
                                if (selected) accent else ObsidianOutline,
                                RoundedCornerShape(12.dp)
                            )
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { activeTab = index }
                            .minimumInteractiveComponentSize()
                            .testTag("finance_calc_tab_$index")
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 6.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(icon, contentDescription = label, tint = if (selected) accent else MistGray, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) Color.White else MistGray,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            when (activeTab) {
                0 -> FxConverterBody()
                1 -> LoanEmiCalculatorBody()
                else -> SavingsGrowthCalculatorBody()
            }
        }
    }
}

@Composable
private fun FxConverterBody() {
    var amountInput by remember { mutableStateOf("100") }
    var fromIndex by remember { mutableIntStateOf(0) } // USD
    var toIndex by remember { mutableIntStateOf(1) }   // UGX

    val fromRate = fxRates[fromIndex]
    val toRate = fxRates[toIndex]
    val amount = amountInput.toDoubleOrNull() ?: 0.0
    val converted = if (fromRate.perUsd > 0.0) (amount / fromRate.perUsd) * toRate.perUsd else 0.0
    val unitRate = if (fromRate.perUsd > 0.0) toRate.perUsd / fromRate.perUsd else 0.0

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        OutlinedTextField(
            value = amountInput,
            onValueChange = { amountInput = it },
            label = { Text("Amount (${fromRate.code})") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("fx_amount_input")
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(fxRates.indices.toList()) { idx ->
                val cur = fxRates[idx]
                FilterChip(
                    selected = fromIndex == idx,
                    onClick = { fromIndex = idx },
                    label = { Text("From ${cur.code}") }
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "1 ${fromRate.code} ≈ ${"%,.2f".format(unitRate)} ${toRate.code}",
                style = MaterialTheme.typography.labelSmall,
                color = MistGray
            )
            OutlinedButton(
                onClick = {
                    val temp = fromIndex
                    fromIndex = toIndex
                    toIndex = temp
                },
                modifier = Modifier.testTag("fx_swap_button")
            ) {
                Icon(Icons.Rounded.SwapHoriz, contentDescription = "Swap currencies", tint = NeonCyan, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Swap", color = NeonCyan)
            }
        }

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(fxRates.indices.toList()) { idx ->
                val cur = fxRates[idx]
                FilterChip(
                    selected = toIndex == idx,
                    onClick = { toIndex = idx },
                    label = { Text("To ${cur.code}") }
                )
            }
        }

        Surface(
            shape = RoundedCornerShape(14.dp),
            color = ObsidianElevated,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Text(
                    text = "Estimated Conversion",
                    style = MaterialTheme.typography.labelSmall,
                    color = MistGray
                )
                Text(
                    text = "${toRate.symbol}${"%,.2f".format(converted)} ${toRate.code}",
                    style = MaterialTheme.typography.titleLarge,
                    color = NeonCyan,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun LoanEmiCalculatorBody() {
    var principalInput by remember { mutableStateOf("1000") }
    var aprInput by remember { mutableStateOf("8.9") }
    var termMonths by remember { mutableIntStateOf(6) }

    val principal = principalInput.toDoubleOrNull() ?: 0.0
    val apr = aprInput.toDoubleOrNull() ?: 0.0
    val emi = calculateLoanEmi(principal, apr, termMonths)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = principalInput,
                onValueChange = { principalInput = it },
                label = { Text("Principal ($)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = aprInput,
                onValueChange = { aprInput = it },
                label = { Text("APR %") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(0.7f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(3, 6, 12, 24).forEach { m ->
                FilterChip(
                    selected = termMonths == m,
                    onClick = { termMonths = m },
                    label = { Text("${m}m") }
                )
            }
        }
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = ObsidianElevated,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                CalcMetric("Monthly", "$${"%,.2f".format(emi.monthlyPayment)}", WarningAmber)
                CalcMetric("Interest", "$${"%,.2f".format(emi.totalInterest)}", PulseCoral)
                CalcMetric("Total", "$${"%,.2f".format(emi.totalRepayment)}", Color.White)
            }
        }
    }
}

@Composable
private fun SavingsGrowthCalculatorBody() {
    var startInput by remember { mutableStateOf("200") }
    var monthlyInput by remember { mutableStateOf("50") }
    var months by remember { mutableIntStateOf(12) }
    var apy by remember { mutableStateOf(6.5) }

    val proj = calculateSavingsProjection(
        initialDeposit = startInput.toDoubleOrNull() ?: 0.0,
        monthlyContribution = monthlyInput.toDoubleOrNull() ?: 0.0,
        apyPercent = apy,
        months = months
    )

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = startInput,
                onValueChange = { startInput = it },
                label = { Text("Start ($)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
            OutlinedTextField(
                value = monthlyInput,
                onValueChange = { monthlyInput = it },
                label = { Text("Monthly ($)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                singleLine = true,
                modifier = Modifier.weight(1f)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(6, 12, 24, 36).forEach { m ->
                FilterChip(
                    selected = months == m,
                    onClick = { months = m },
                    label = { Text("${m}m") }
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(5.5, 6.5, 7.5).forEach { rate ->
                FilterChip(
                    selected = apy == rate,
                    onClick = { apy = rate },
                    label = { Text("${rate}% APY") }
                )
            }
        }
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = ObsidianElevated,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                CalcMetric("Projected", "$${"%,.2f".format(proj.finalBalance)}", SuccessMint)
                CalcMetric("Deposits", "$${"%,.0f".format(proj.totalContributed)}", Color.White)
                CalcMetric("Yield", "+$${"%,.2f".format(proj.interestEarned)}", NeonCyan)
            }
        }
    }
}

@Composable
private fun CalcMetric(label: String, value: String, color: Color) {
    Column {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = MistGray)
        Text(text = value, style = MaterialTheme.typography.titleSmall, color = color, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun ObPayCollectionsCard(
    obPayState: ObPayUiState,
    onOpenCollectDialog: (ObPayPurpose) -> Unit,
    modifier: Modifier = Modifier
) {
    val latest = obPayState.history.firstOrNull()
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color.Transparent,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, SuccessMint.copy(alpha = 0.48f), RoundedCornerShape(22.dp))
            .clip(RoundedCornerShape(22.dp))
    ) {
        Column(
            modifier = Modifier
                .background(
                    Brush.linearGradient(
                        listOf(
                            ObsidianElevated,
                            Color(0xFF0D2824),
                            SuccessMint.copy(alpha = 0.16f)
                        )
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(SuccessMint.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhoneAndroid,
                            contentDescription = "ST Mobile Money",
                            tint = SuccessMint,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "ST Mobile Money",
                                style = MaterialTheme.typography.titleSmall,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = SuccessMint.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = "Instant",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = SuccessMint,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                        Text(
                            text = if (latest != null) {
                                "${latest.userTitle} • ${formatWalletAmount(latest.amount, "UGX")} • ${latest.phone}"
                            } else {
                                "Top up wallet, fund savings, repay loans & pay bills"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MistGray,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Button(
                    onClick = { onOpenCollectDialog(ObPayPurpose.WALLET_TOPUP) },
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessMint),
                    modifier = Modifier.testTag("obpay_collect_card_button")
                ) {
                    Text("Pay / Add", color = Color.Black, fontWeight = FontWeight.Bold, maxLines = 1)
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "Top Up" to ObPayPurpose.WALLET_TOPUP,
                    "Save" to ObPayPurpose.SAVINGS_DEPOSIT,
                    "Loan" to ObPayPurpose.LOAN_REPAYMENT,
                    "Bills" to ObPayPurpose.BILL_PAYMENT
                ).forEach { (chipLabel, purpose) ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = ObsidianBlack.copy(alpha = 0.45f),
                        modifier = Modifier
                            .weight(1f)
                            .border(1.dp, SuccessMint.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onOpenCollectDialog(purpose) }
                            .minimumInteractiveComponentSize()
                    ) {
                        Box(
                            modifier = Modifier.padding(vertical = 8.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = chipLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ObPayCollectDialog(
    obPayState: ObPayUiState,
    defaultPhone: String,
    defaultCustomerName: String,
    defaultCustomerEmail: String,
    initialPurpose: ObPayPurpose = ObPayPurpose.WALLET_TOPUP,
    initialTargetId: String = "",
    initialTargetLabel: String = "",
    initialUgxAmount: Double? = null,
    initialCurrency: String = "UGX",
    savingsVaults: List<SavingsVault> = emptyList(),
    loans: List<LoanRecord> = emptyList(),
    onCollect: (
        phone: String,
        amount: Double,
        customerName: String,
        customerEmail: String,
        reference: String,
        purpose: ObPayPurpose,
        targetId: String,
        targetLabel: String,
        currency: String
    ) -> Unit,
    onClearResult: () -> Unit,
    onDismiss: () -> Unit
) {
    val activeLoans = remember(loans) { loans.filter { it.status == "ACTIVE" && it.remainingAmount > 0.0 } }

    var selectedPurpose by remember(initialPurpose) { mutableStateOf(initialPurpose) }
    var selectedCurrency by remember(initialCurrency) {
        mutableStateOf(initialCurrency.trim().uppercase().ifBlank { "UGX" })
    }
    var selectedVaultId by remember(initialTargetId, savingsVaults) {
        mutableStateOf(
            initialTargetId.takeIf { id -> savingsVaults.any { it.id == id } }
                ?: savingsVaults.firstOrNull()?.id.orEmpty()
        )
    }
    var selectedLoanId by remember(initialTargetId, activeLoans) {
        mutableStateOf(
            initialTargetId.takeIf { id -> activeLoans.any { it.id == id } }
                ?: activeLoans.firstOrNull()?.id.orEmpty()
        )
    }
    var billTargetInput by remember(initialTargetLabel, initialPurpose) {
        mutableStateOf(
            if (initialPurpose == ObPayPurpose.BILL_PAYMENT || initialPurpose == ObPayPurpose.AD_BOOST) {
                initialTargetLabel
            } else {
                ""
            }
        )
    }

    val registeredPhone = defaultPhone.trim()
    val hasRegisteredPhone = registeredPhone.count { it.isDigit() } in 9..15
    val phoneInput = registeredPhone
    val displayRegisteredPhone = remember(registeredPhone) {
        if (registeredPhone.isNotBlank()) ObPayClient.formatPhoneForDisplay(registeredPhone) else ""
    }
    var amountInput by remember(initialUgxAmount, initialCurrency) {
        val initCur = initialCurrency.trim().uppercase().ifBlank { "UGX" }
        val baseUgx = initialUgxAmount?.takeIf { it > 0.0 } ?: 10000.0
        val converted = CountryCurrencyHelper.convertAmount(baseUgx, "UGX", initCur)
        val isZero = (CountryCurrencyHelper.findByCurrency(initCur)?.decimals ?: 2) == 0
        val defaultAmt = if (isZero) kotlin.math.round(converted).toLong().toString() else "%.2f".format(converted)
        mutableStateOf(defaultAmt)
    }
    var nameInput by remember(defaultCustomerName) { mutableStateOf(defaultCustomerName.ifBlank { "ZR AH Member" }) }
    var emailInput by remember(defaultCustomerEmail) { mutableStateOf(defaultCustomerEmail.ifBlank { "payments@zr.app" }) }
    var showCustomerDetails by remember { mutableStateOf(false) }

    val internalReference = remember { ObPayClient.generateReference() }
    val parsedAmount = amountInput.toDoubleOrNull() ?: 0.0
    val validationError = if (!hasRegisteredPhone) {
        "Register and verify your phone number in Profile before moving funds."
    } else {
        ObPayClient.validateInputs(
            phone = registeredPhone,
            amount = parsedAmount,
            customerName = nameInput,
            customerEmail = emailInput,
            reference = internalReference,
            currency = selectedCurrency
        )
    }
    val isCurZeroDec = (CountryCurrencyHelper.findByCurrency(selectedCurrency)?.decimals ?: 2) == 0
    val amountPresets = if (selectedCurrency == "UGX") {
        listOf(1000, 5000, 10000, 25000, 50000, 100000)
    } else if (isCurZeroDec) {
        listOf(100, 500, 1000, 2500, 5000, 10000)
    } else {
        listOf(1, 5, 10, 25, 50, 100)
    }

    val resolvedTargetId = when (selectedPurpose) {
        ObPayPurpose.SAVINGS_DEPOSIT -> selectedVaultId
        ObPayPurpose.LOAN_REPAYMENT -> selectedLoanId
        else -> initialTargetId
    }
    val resolvedTargetLabel = when (selectedPurpose) {
        ObPayPurpose.SAVINGS_DEPOSIT -> savingsVaults.firstOrNull { it.id == selectedVaultId }?.name
            ?: initialTargetLabel.ifBlank { "Savings Vault" }
        ObPayPurpose.LOAN_REPAYMENT -> activeLoans.firstOrNull { it.id == selectedLoanId }?.purpose
            ?: initialTargetLabel.ifBlank { "ZR AH Credit" }
        ObPayPurpose.BILL_PAYMENT -> billTargetInput.trim().ifBlank { "Utility Bill" }
        ObPayPurpose.AD_BOOST -> billTargetInput.trim().ifBlank { initialTargetLabel.ifBlank { "Reel Boost" } }
        ObPayPurpose.LAB_SERVICE -> initialTargetLabel.ifBlank { "ZR AH Lab Pass" }
        ObPayPurpose.WALLET_TOPUP -> "ZR AH Wallet"
    }

    AlertDialog(
        onDismissRequest = {
            if (!obPayState.isProcessing) {
                onClearResult()
                onDismiss()
            }
        },
        containerColor = ObsidianSurface,
        titleContentColor = Color.White,
        textContentColor = Color.White,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(SuccessMint.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, tint = SuccessMint, modifier = Modifier.size(20.dp))
                }
                Column {
                    Text("ST Payment", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                    Text("Instant ST Mobile Money", style = MaterialTheme.typography.labelSmall, color = SuccessMint)
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 470.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Pay Towards", style = MaterialTheme.typography.labelSmall, color = MistGray)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ObPayPurpose.entries) { purpose ->
                        FilterChip(
                            selected = selectedPurpose == purpose,
                            onClick = { if (!obPayState.isProcessing) selectedPurpose = purpose },
                            label = { Text(purpose.label) }
                        )
                    }
                }

                when (selectedPurpose) {
                    ObPayPurpose.SAVINGS_DEPOSIT -> {
                        if (savingsVaults.isNotEmpty()) {
                            Text("Select Savings Goal", style = MaterialTheme.typography.labelSmall, color = MistGray)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(savingsVaults, key = { it.id }) { vault ->
                                    FilterChip(
                                        selected = selectedVaultId == vault.id,
                                        onClick = { selectedVaultId = vault.id },
                                        label = { Text(vault.name) }
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = "Deposit will credit your wallet if no savings goal is selected.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MistGray
                            )
                        }
                    }

                    ObPayPurpose.LOAN_REPAYMENT -> {
                        if (activeLoans.isNotEmpty()) {
                            Text("Select Active Loan", style = MaterialTheme.typography.labelSmall, color = MistGray)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(activeLoans, key = { it.id }) { loan ->
                                    FilterChip(
                                        selected = selectedLoanId == loan.id,
                                        onClick = { selectedLoanId = loan.id },
                                        label = { Text(loan.purpose) }
                                    )
                                }
                            }
                        } else {
                            Text(
                                text = "No active loans found — funds will apply to your wallet.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MistGray
                            )
                        }
                    }

                    ObPayPurpose.BILL_PAYMENT -> {
                        OutlinedTextField(
                            value = billTargetInput,
                            onValueChange = { billTargetInput = it.take(60) },
                            label = { Text("Service / Account (e.g. Power Meter)") },
                            singleLine = true,
                            enabled = !obPayState.isProcessing,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    else -> Unit
                }

                OutlinedTextField(
                    value = displayRegisteredPhone,
                    onValueChange = {},
                    readOnly = true,
                    label = { Text("Registered Phone Number") },
                    placeholder = { Text("No registered phone number") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = "Locked to registered phone",
                            tint = if (hasRegisteredPhone) SuccessMint else WarningAmber
                        )
                    },
                    supportingText = {
                        Text(
                            text = if (hasRegisteredPhone) {
                                "Funds move only on the phone number you registered."
                            } else {
                                "Open Profile and verify your phone number first."
                            },
                            color = if (hasRegisteredPhone) MistGray else WarningAmber
                        )
                    },
                    singleLine = true,
                    enabled = !obPayState.isProcessing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("obpay_phone_input")
                )

                Text("Choose Currency", style = MaterialTheme.typography.labelSmall, color = MistGray)
                CurrencySelectorRow(
                    selectedCurrency = selectedCurrency,
                    enabled = !obPayState.isProcessing,
                    onSelectCurrency = { next ->
                        if (next != selectedCurrency) {
                            val currentVal = amountInput.toDoubleOrNull() ?: 0.0
                            if (currentVal > 0.0) {
                                val converted = CountryCurrencyHelper.convertAmount(currentVal, selectedCurrency, next)
                                val nextZero = (CountryCurrencyHelper.findByCurrency(next)?.decimals ?: 2) == 0
                                amountInput = if (nextZero) kotlin.math.round(converted).toLong().toString()
                                else "%.2f".format(converted)
                            }
                            selectedCurrency = next
                        }
                    },
                    testTagPrefix = "obpay_currency"
                )
                if (selectedCurrency == "USD") {
                    Text(
                        text = "OBPay will receive this transfer tagged in US Dollars (USD).",
                        style = MaterialTheme.typography.labelSmall,
                        color = SuccessMint
                    )
                }

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(amountPresets) { preset ->
                        FilterChip(
                            selected = amountInput == preset.toString(),
                            onClick = { if (!obPayState.isProcessing) amountInput = preset.toString() },
                            label = { Text(formatWalletAmount(preset.toDouble(), selectedCurrency)) }
                        )
                    }
                }

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it.filter { ch -> ch.isDigit() || ch == '.' }.take(14) },
                    label = { Text("Amount ($selectedCurrency)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    enabled = !obPayState.isProcessing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("obpay_amount_input")
                )

                TextButton(
                    onClick = { showCustomerDetails = !showCustomerDetails },
                    modifier = Modifier.align(Alignment.Start)
                ) {
                    Text(
                        text = if (showCustomerDetails) "Hide payer details" else "Edit payer name & email",
                        style = MaterialTheme.typography.labelSmall,
                        color = NeonCyan
                    )
                }

                AnimatedVisibility(visible = showCustomerDetails) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = { nameInput = it.take(80) },
                            label = { Text("Full Name") },
                            singleLine = true,
                            enabled = !obPayState.isProcessing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("obpay_name_input")
                        )

                        OutlinedTextField(
                            value = emailInput,
                            onValueChange = { emailInput = it.take(120) },
                            label = { Text("Receipt Email") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                            singleLine = true,
                            enabled = !obPayState.isProcessing,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("obpay_email_input")
                        )
                    }
                }

                if (validationError != null && (phoneInput.isNotBlank() || amountInput.isNotBlank())) {
                    Text(
                        text = validationError,
                        style = MaterialTheme.typography.labelSmall,
                        color = WarningAmber
                    )
                }

                AnimatedVisibility(
                    visible = obPayState.lastResult != null,
                    enter = fadeIn(),
                    exit = fadeOut()
                ) {
                    obPayState.lastResult?.let { result ->
                        val accent = when {
                            result.isConfirmedSettled -> SuccessMint
                            result.isHttpSuccess -> NeonCyan
                            else -> ErrorRed
                        }
                        val statusIcon = when {
                            result.isConfirmedSettled -> Icons.Rounded.VerifiedUser
                            result.isHttpSuccess -> Icons.Rounded.MarkEmailRead
                            else -> Icons.Rounded.Info
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = accent.copy(alpha = 0.13f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .border(1.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(16.dp))
                                .testTag("obpay_result_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = statusIcon,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Text(
                                        text = result.userTitle.ifBlank { "Payment Status" },
                                        style = MaterialTheme.typography.titleSmall,
                                        color = accent,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = result.userMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = ObsidianBlack.copy(alpha = 0.4f)
                                ) {
                                    Text(
                                        text = "${result.purpose.label} • ${formatWalletAmount(result.amount, result.currency)} (${result.currency})",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MistGray,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCollect(
                        ObPayClient.toInternationalPhone(phoneInput),
                        parsedAmount,
                        nameInput.trim(),
                        emailInput.trim(),
                        internalReference,
                        selectedPurpose,
                        resolvedTargetId,
                        resolvedTargetLabel,
                        selectedCurrency
                    )
                },
                enabled = !obPayState.isProcessing && validationError == null,
                colors = ButtonDefaults.buttonColors(containerColor = SuccessMint),
                modifier = Modifier.testTag("confirm_obpay_collect_button")
            ) {
                if (obPayState.isProcessing) {
                    CircularProgressIndicator(
                        color = Color.Black,
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Sending Prompt…", color = Color.Black, fontWeight = FontWeight.Bold)
                } else {
                    Text(
                        text = if (parsedAmount > 0.0) {
                            "Pay ${formatWalletAmount(parsedAmount, selectedCurrency)} ($selectedCurrency)"
                        } else {
                            "Send Payment Prompt"
                        },
                        color = Color.Black,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    onClearResult()
                    onDismiss()
                },
                enabled = !obPayState.isProcessing
            ) {
                Text("Close", color = MistGray)
            }
        }
    )
}

