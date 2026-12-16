package com.example.ui.components

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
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
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapHoriz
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.BankAccount
import com.example.data.model.BankTransaction
import com.example.data.model.LoanRecord
import com.example.data.model.SavingsVault
import com.example.payments.ObPayClient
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
        val checking = bankAccount?.balance ?: 0.0
        val totalSaved = vaults.sumOf { it.savedAmount }
        val activeDebt = loans.filter { it.status == "ACTIVE" }.sumOf { it.remainingAmount }
        val netWorth = checking + totalSaved - activeDebt
        val dateStr = SimpleDateFormat("MMM d, yyyy HH:mm", Locale.getDefault()).format(Date())
        return buildString {
            appendLine("Elijah Account Statement")
            appendLine("Generated: $dateStr")
            appendLine("Account Holder: ${bankAccount?.accountHolder ?: "Member"}")
            appendLine("Account ID: ${bankAccount?.accountNumber?.ifBlank { "Pending" } ?: "Pending"}")
            appendLine("------------------------------")
            appendLine("Net Worth: $${"%,.2f".format(netWorth)}")
            appendLine("Checking Balance: $${"%,.2f".format(checking)}")
            appendLine("Savings Vaults (${vaults.size}): $${"%,.2f".format(totalSaved)}")
            appendLine("Active Credit Debt: $${"%,.2f".format(activeDebt)}")
            if (transactions.isNotEmpty()) {
                appendLine("------------------------------")
                appendLine("Recent Activity:")
                transactions.take(15).forEach { tx ->
                    val sign = if (tx.isCredit) "+" else "-"
                    appendLine("• ${tx.title}: $sign$${"%,.2f".format(tx.amount)} (${tx.category.name})")
                }
            }
        }
    }

    fun buildReceiptText(tx: BankTransaction): String = buildString {
        appendLine("Elijah Transaction Receipt")
        appendLine("------------------------------")
        appendLine("Status: Completed")
        appendLine("Title: ${tx.title}")
        appendLine("Amount: ${if (tx.isCredit) "+" else "-"}$${"%,.2f".format(tx.amount)} USD")
        appendLine("Category: ${tx.category.name}")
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
        appendLine("Ref ID: ${tx.id}")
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
                text = "Cash Flow ($txCount txns)",
                style = MaterialTheme.typography.labelMedium,
                color = MistGray
            )
            Surface(
                shape = RoundedCornerShape(8.dp),
                color = (if (net >= 0.0) SuccessMint else PulseCoral).copy(alpha = 0.16f)
            ) {
                Text(
                    text = "Net ${if (net >= 0.0) "+" else "-"}$${"%,.2f".format(kotlin.math.abs(net))}",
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
                    text = "In +$${"%,.2f".format(totalIn)}",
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
                    text = "Out -$${"%,.2f".format(totalOut)}",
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
    onShare: () -> Unit,
    onDismiss: () -> Unit
) {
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
                Text("Transaction Receipt", fontWeight = FontWeight.Bold)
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
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = SuccessMint,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "SETTLED",
                                style = MaterialTheme.typography.labelSmall,
                                color = SuccessMint,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        Text(
                            text = "${if (tx.isCredit) "+" else "-"}$${"%,.2f".format(tx.amount)}",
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

                ReceiptDetailRow("Category", tx.category.name.replace('_', ' '))
                if (tx.fromName.isNotBlank() || tx.fromAccountNumber.isNotBlank()) {
                    ReceiptDetailRow(
                        "From",
                        listOfNotNull(
                            tx.fromName.takeIf { it.isNotBlank() },
                            tx.fromAccountNumber.takeIf { it.isNotBlank() }?.let { "ID $it" }
                        ).joinToString(" • ")
                    )
                }
                if (tx.toName.isNotBlank() || tx.toAccountNumber.isNotBlank()) {
                    ReceiptDetailRow(
                        "To",
                        listOfNotNull(
                            tx.toName.takeIf { it.isNotBlank() },
                            tx.toAccountNumber.takeIf { it.isNotBlank() }?.let { "ID $it" }
                        ).joinToString(" • ")
                    )
                }
                if (tx.subtitle.isNotBlank()) {
                    ReceiptDetailRow("Note", tx.subtitle)
                }
                ReceiptDetailRow("Date", formatTxTimestamp(tx.createdAt))
                ReceiptDetailRow("Reference", tx.id.take(18))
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
fun TopUpDepositDialog(
    walletName: String,
    accountNumber: String,
    onConfirm: (amount: Double, reason: String) -> Unit,
    onOpenObPay: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var amountInput by remember { mutableStateOf("100") }
    var selectedSource by remember { mutableStateOf("Card Top-Up") }
    val sources = listOf("Card Top-Up", "Bank Deposit", "OBPay Mobile Money", "Creator Advance")
    val presets = listOf(25, 50, 100, 250, 500, 1000)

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
                    text = "Credit $walletName${if (accountNumber.isNotBlank()) " • ID $accountNumber" else ""}",
                    style = MaterialTheme.typography.labelMedium,
                    color = NeonCyan
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(presets) { preset ->
                        FilterChip(
                            selected = amountInput == preset.toString(),
                            onClick = { amountInput = preset.toString() },
                            label = { Text("$$preset") }
                        )
                    }
                }
                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it },
                    label = { Text("Amount ($1 - $10,000 USD)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("topup_amount_input")
                )
                Text("Funding Source", style = MaterialTheme.typography.labelSmall, color = MistGray)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(sources) { src ->
                        FilterChip(
                            selected = selectedSource == src,
                            onClick = { selectedSource = src },
                            label = { Text(src) }
                        )
                    }
                }
                if (selectedSource == "OBPay Mobile Money" && onOpenObPay != null) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = SuccessMint.copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, SuccessMint.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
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
                                    text = "Fetch real UGX Mobile Money via OBPay",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = "Opens OBPay prompt with phone & reference",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MistGray
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Button(
                                onClick = {
                                    onDismiss()
                                    onOpenObPay()
                                },
                                colors = ButtonDefaults.buttonColors(containerColor = SuccessMint),
                                modifier = Modifier.testTag("topup_switch_obpay_button")
                            ) {
                                Text("OBPay", color = Color.Black, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            val parsed = amountInput.toDoubleOrNull() ?: 0.0
            Button(
                onClick = { onConfirm(parsed, selectedSource) },
                enabled = parsed in 1.0..10000.0,
                colors = ButtonDefaults.buttonColors(containerColor = SuccessMint),
                modifier = Modifier.testTag("confirm_topup_button")
            ) {
                Text("Add $${if (parsed > 0) "%,.0f".format(parsed) else "0"}", color = Color.Black, fontWeight = FontWeight.Bold)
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
    val holderName = bankAccount?.accountHolder?.ifBlank { "ELIJAH MEMBER" }?.uppercase() ?: "ELIJAH MEMBER"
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
                            text = "ELIJAH",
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
    hideBalance: Boolean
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
                text = if (hideBalance) "••••••" else "$${"%,.2f".format(totalSaved)}",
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
                    text = "Est. +$${"%,.2f".format(annualYield)}/yr",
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
    onOpenCollectDialog: () -> Unit,
    modifier: Modifier = Modifier
) {
    val latest = obPayState.history.firstOrNull()
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = ObsidianSurface,
        modifier = modifier
            .fillMaxWidth()
            .border(1.dp, SuccessMint.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(SuccessMint.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhoneAndroid,
                            contentDescription = "OBPay Mobile Money",
                            tint = SuccessMint,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "OBPay Mobile Money (UGX)",
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (latest != null) {
                                "Last: ${latest.gatewayStatus} • UGX ${"%,.0f".format(latest.amount)} (${latest.reference})"
                            } else {
                                "Fetch live UGX payments from MTN / Airtel Money"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MistGray,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Button(
                    onClick = onOpenCollectDialog,
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessMint),
                    modifier = Modifier.testTag("obpay_collect_card_button")
                ) {
                    Text("Collect", color = Color.Black, fontWeight = FontWeight.Bold, maxLines = 1)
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
    onCollect: (phone: String, amount: Double, customerName: String, customerEmail: String, reference: String) -> Unit,
    onClearResult: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var phoneInput by remember { mutableStateOf(defaultPhone.ifBlank { "0732884216" }) }
    var amountInput by remember { mutableStateOf("5000") }
    var nameInput by remember { mutableStateOf(defaultCustomerName.ifBlank { "Elijah Member" }) }
    var emailInput by remember { mutableStateOf(defaultCustomerEmail.ifBlank { "elijahnabimanya80@gmail.com" }) }
    var referenceInput by remember { mutableStateOf(ObPayClient.generateReference()) }

    val parsedAmount = amountInput.toDoubleOrNull() ?: 0.0
    val validationError = ObPayClient.validateInputs(
        phone = phoneInput,
        amount = parsedAmount,
        customerName = nameInput,
        customerEmail = emailInput,
        reference = referenceInput
    )
    val ugxPresets = listOf(1000, 5000, 10000, 25000, 50000, 100000)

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
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.PhoneAndroid, contentDescription = null, tint = SuccessMint)
                Text("OBPay Payment Collection", fontWeight = FontWeight.Bold)
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Collect mobile money in UGX via OBPay",
                    style = MaterialTheme.typography.labelMedium,
                    color = NeonCyan
                )

                OutlinedTextField(
                    value = phoneInput,
                    onValueChange = {
                        phoneInput = it.filter { ch -> ch.isDigit() || ch == '+' || ch == ' ' }.take(20)
                    },
                    label = { Text("Customer Phone (e.g. 0732884216)") },
                    placeholder = { Text("0732884216 or +256732884216") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    singleLine = true,
                    enabled = !obPayState.isProcessing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("obpay_phone_input")
                )

                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ugxPresets) { preset ->
                        FilterChip(
                            selected = amountInput == preset.toString(),
                            onClick = { if (!obPayState.isProcessing) amountInput = preset.toString() },
                            label = { Text("UGX ${"%,d".format(preset)}") }
                        )
                    }
                }

                OutlinedTextField(
                    value = amountInput,
                    onValueChange = { amountInput = it.filter { ch -> ch.isDigit() || ch == '.' }.take(14) },
                    label = { Text("Amount (UGX)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    enabled = !obPayState.isProcessing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("obpay_amount_input")
                )

                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it.take(80) },
                    label = { Text("Customer Name") },
                    singleLine = true,
                    enabled = !obPayState.isProcessing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("obpay_name_input")
                )

                OutlinedTextField(
                    value = emailInput,
                    onValueChange = { emailInput = it.take(120) },
                    label = { Text("Customer Email") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    singleLine = true,
                    enabled = !obPayState.isProcessing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("obpay_email_input")
                )

                OutlinedTextField(
                    value = referenceInput,
                    onValueChange = { referenceInput = it.take(64) },
                    label = { Text("Reference") },
                    trailingIcon = {
                        IconButton(
                            onClick = {
                                if (!obPayState.isProcessing) {
                                    referenceInput = ObPayClient.generateReference()
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Generate new reference",
                                tint = NeonCyan
                            )
                        }
                    },
                    singleLine = true,
                    enabled = !obPayState.isProcessing,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("obpay_reference_input")
                )

                if (validationError != null && (phoneInput.isNotBlank() || amountInput.isNotBlank())) {
                    Text(
                        text = validationError,
                        style = MaterialTheme.typography.labelSmall,
                        color = WarningAmber
                    )
                }

                obPayState.lastResult?.let { result ->
                    val accent = when {
                        result.isConfirmedSettled -> SuccessMint
                        result.isHttpSuccess -> NeonCyan
                        else -> ErrorRed
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = accent.copy(alpha = 0.12f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                            .testTag("obpay_result_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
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
                                    Icon(
                                        imageVector = if (result.isHttpSuccess) Icons.Rounded.CheckCircle else Icons.Rounded.ErrorOutline,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = if (result.httpStatus > 0) {
                                            "HTTP ${result.httpStatus} • ${result.gatewayStatus}"
                                        } else {
                                            result.gatewayStatus
                                        },
                                        style = MaterialTheme.typography.labelLarge,
                                        color = accent,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                        cb?.setPrimaryClip(ClipData.newPlainText("OBPay Response", result.formattedJson))
                                        Toast.makeText(context, "Copied OBPay response", Toast.LENGTH_SHORT).show()
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.ContentCopy,
                                        contentDescription = "Copy OBPay JSON response",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                text = result.gatewayMessage,
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White
                            )
                            Text(
                                text = result.formattedJson,
                                style = MaterialTheme.typography.labelSmall,
                                fontFamily = FontFamily.Monospace,
                                color = MistGray
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onCollect(
                        ObPayClient.sanitizePhoneInput(phoneInput),
                        parsedAmount,
                        nameInput.trim(),
                        emailInput.trim(),
                        referenceInput.trim()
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
                    Text("Fetching…", color = Color.Black, fontWeight = FontWeight.Bold)
                } else {
                    Text(
                        text = if (parsedAmount > 0.0) "Fetch UGX ${"%,.0f".format(parsedAmount)}" else "Fetch Payment",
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

