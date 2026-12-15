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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CardGiftcard
import androidx.compose.material.icons.rounded.Diamond
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MonetizationOn
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.TabRowDefaults.tabIndicatorOffset
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.model.CoinTopUpPack
import com.example.data.model.GiftCatalog
import com.example.data.model.GiftLeaderboardEntry
import com.example.data.model.GiftTarget
import com.example.data.model.GiftTier
import com.example.data.model.GiftTransaction
import com.example.data.model.GiftWallet
import com.example.data.model.LiveGiftOption
import com.example.ui.components.formatCompactCount
import com.example.ui.components.parseHexColor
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UniversalGiftBottomSheet(
    target: GiftTarget,
    giftWallet: GiftWallet,
    walletBalanceUsd: Double,
    leaderboard: List<GiftLeaderboardEntry> = emptyList(),
    initialTab: Int = 0,
    isProcessing: Boolean = false,
    onSendGift: (gift: LiveGiftOption, quantity: Int, note: String) -> Unit,
    onOpenTopUp: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var activeTab by remember(initialTab) { mutableIntStateOf(initialTab) }
    var selectedTier by remember { mutableStateOf(GiftTier.ALL) }
    var selectedGift by remember { mutableStateOf(GiftCatalog.allGifts.first()) }
    var quantity by remember { mutableIntStateOf(1) }
    var note by remember { mutableStateOf("") }

    val filteredGifts = remember(selectedTier) {
        if (selectedTier == GiftTier.ALL) GiftCatalog.allGifts
        else GiftCatalog.allGifts.filter { it.tier == selectedTier.name }
    }
    val totalCost = selectedGift.coins * quantity
    val canAfford = giftWallet.coinBalance >= totalCost
    val showLeaderboardTab = target.sourceType == "LIVE"

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header: Recipient + Live Coin Balance Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CardGiftcard,
                            contentDescription = null,
                            tint = WarningAmber,
                            modifier = Modifier.size(19.dp)
                        )
                        Text(
                            text = "Gift ${target.recipientName.ifBlank { "Creator" }}",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (target.contextLabel.isNotBlank()) {
                        Text(
                            text = target.contextLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MistGray,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = ObsidianElevated,
                    modifier = Modifier
                        .border(1.dp, WarningAmber.copy(alpha = 0.65f), RoundedCornerShape(999.dp))
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onOpenTopUp)
                        .testTag("gift_coin_balance_chip")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MonetizationOn,
                            contentDescription = "Coins",
                            tint = WarningAmber,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = formatCompactCount(giftWallet.coinBalance),
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .clip(CircleShape)
                                .background(WarningAmber),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Top up coins",
                                tint = Color.Black,
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }
                }
            }

            if (showLeaderboardTab) {
                TabRow(
                    selectedTabIndex = activeTab,
                    containerColor = Color.Transparent,
                    contentColor = Color.White,
                    indicator = { positions ->
                        TabRowDefaults.SecondaryIndicator(
                            modifier = Modifier.tabIndicatorOffset(positions[activeTab]),
                            color = WarningAmber
                        )
                    }
                ) {
                    Tab(
                        selected = activeTab == 0,
                        onClick = { activeTab = 0 },
                        text = { Text("Send Gift") }
                    )
                    Tab(
                        selected = activeTab == 1,
                        onClick = { activeTab = 1 },
                        text = { Text("Top Gifters (${leaderboard.size})") }
                    )
                }
            }

            if (showLeaderboardTab && activeTab == 1) {
                if (leaderboard.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = null,
                                tint = WarningAmber.copy(alpha = 0.6f),
                                modifier = Modifier.size(40.dp)
                            )
                            Text(
                                text = "Be the first top gifter in this LIVE!",
                                color = MistGray,
                                style = MaterialTheme.typography.bodyMedium
                            )
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 310.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        itemsIndexed(leaderboard, key = { _, entry -> entry.senderUid }) { idx, entry ->
                            val rankColor = when (idx) {
                                0 -> WarningAmber
                                1 -> Color(0xFFCBD5E1)
                                2 -> Color(0xFFD97706)
                                else -> MistGray
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = ObsidianElevated,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(
                                        1.dp,
                                        if (idx == 0) WarningAmber.copy(alpha = 0.55f) else ObsidianOutline,
                                        RoundedCornerShape(14.dp)
                                    )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "#${idx + 1}",
                                        color = rankColor,
                                        fontWeight = FontWeight.ExtraBold,
                                        style = MaterialTheme.typography.titleSmall,
                                        modifier = Modifier.width(28.dp)
                                    )
                                    Text(text = entry.topEmoji, fontSize = 22.sp)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.senderName,
                                            color = Color.White,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${entry.giftsCount} gift${if (entry.giftsCount == 1) "" else "s"} • ${entry.senderHandle}",
                                            color = MistGray,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(999.dp),
                                        color = WarningAmber.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            text = "${formatCompactCount(entry.totalCoins)} coins",
                                            color = WarningAmber,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Tier Filter Chips
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(GiftTier.entries) { tier ->
                        val active = selectedTier == tier
                        FilterChip(
                            selected = active,
                            onClick = { selectedTier = tier },
                            label = { Text(tier.label, maxLines = 1) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = WarningAmber.copy(alpha = 0.24f),
                                selectedLabelColor = WarningAmber,
                                containerColor = ObsidianElevated,
                                labelColor = MistGray
                            )
                        )
                    }
                }

                // 3-Column Gift Grid
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(220.dp)
                ) {
                    items(filteredGifts, key = { it.id }) { gift ->
                        val isSelected = gift.id == selectedGift.id
                        val tint = parseHexColor(gift.accentHex, WarningAmber)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isSelected) tint.copy(alpha = 0.18f) else ObsidianElevated,
                            modifier = Modifier
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) tint else tint.copy(alpha = 0.28f),
                                    shape = RoundedCornerShape(16.dp)
                                )
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { selectedGift = gift }
                                .testTag("gift_item_${gift.id}")
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(text = gift.emoji, fontSize = 26.sp)
                                Text(
                                    text = gift.name,
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    Text(
                                        text = "${gift.coins}",
                                        color = tint,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "coins",
                                        color = MistGray,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                        }
                    }
                }

                // Combo Quantity Selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Combo",
                        color = MistGray,
                        style = MaterialTheme.typography.labelMedium
                    )
                    GiftCatalog.comboQuantities.forEach { qty ->
                        val active = quantity == qty
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (active) PulseCoral else ObsidianElevated,
                            modifier = Modifier
                                .clip(RoundedCornerShape(999.dp))
                                .border(
                                    1.dp,
                                    if (active) PulseCoral else ObsidianOutline,
                                    RoundedCornerShape(999.dp)
                                )
                                .clickable { quantity = qty }
                                .testTag("gift_qty_$qty")
                        ) {
                            Text(
                                text = "×$qty",
                                color = Color.White,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = note,
                    onValueChange = { if (it.length <= 140) note = it },
                    placeholder = { Text("Add a short note (optional)…", color = MistGray) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = ObsidianElevated,
                        unfocusedContainerColor = ObsidianElevated,
                        focusedBorderColor = WarningAmber,
                        unfocusedBorderColor = ObsidianOutline,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("gift_note_input")
                )

                // Send / Top Up CTA
                Button(
                    onClick = {
                        if (canAfford) {
                            onSendGift(selectedGift, quantity, note.trim())
                            note = ""
                        } else {
                            onOpenTopUp()
                        }
                    },
                    enabled = !isProcessing,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (canAfford) WarningAmber else PulseCoral,
                        contentColor = if (canAfford) Color.Black else Color.White
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("gift_send_confirm_button")
                ) {
                    Text(
                        text = if (isProcessing) {
                            "Sending…"
                        } else if (canAfford) {
                            "Send ${if (quantity > 1) "${quantity}× " else ""}${selectedGift.emoji} ${selectedGift.name} • $totalCost coins"
                        } else {
                            "Top up coins (need $totalCost • have ${giftWallet.coinBalance})"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }

                if (!canAfford) {
                    Text(
                        text = "In-app wallet available: $${"%.2f".format(walletBalanceUsd)}",
                        color = MistGray,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.align(Alignment.CenterHorizontally)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CoinTopUpBottomSheet(
    giftWallet: GiftWallet,
    walletBalanceUsd: Double,
    isProcessing: Boolean,
    onSelectPack: (CoinTopUpPack) -> Unit,
    onOpenWalletServices: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Top Up Gift Coins",
                        style = MaterialTheme.typography.titleLarge,
                        color = Color.White,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Converts from your in-app VibeReel Wallet",
                        style = MaterialTheme.typography.bodySmall,
                        color = MistGray
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.MonetizationOn,
                    contentDescription = null,
                    tint = WarningAmber,
                    modifier = Modifier.size(30.dp)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianElevated,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Gift Coins", color = MistGray, style = MaterialTheme.typography.labelSmall)
                        Text(
                            text = formatCompactCount(giftWallet.coinBalance),
                            color = WarningAmber,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianElevated,
                    modifier = Modifier.weight(1f)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text("Wallet Balance", color = MistGray, style = MaterialTheme.typography.labelSmall)
                        Text(
                            text = "$${"%.2f".format(walletBalanceUsd)}",
                            color = SuccessMint,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            GiftCatalog.topUpPacks.forEach { pack ->
                val accent = parseHexColor(pack.accentHex, WarningAmber)
                val affordable = walletBalanceUsd >= pack.priceUsd
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ObsidianElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, accent.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                        .clip(RoundedCornerShape(16.dp))
                        .clickable(enabled = !isProcessing && affordable) { onSelectPack(pack) }
                        .testTag("coin_pack_${pack.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(accent.copy(alpha = 0.2f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null, tint = accent)
                            }
                            Column {
                                Text(
                                    text = "${pack.coins} Coins",
                                    color = Color.White,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                if (pack.bonusLabel.isNotBlank()) {
                                    Text(
                                        text = pack.bonusLabel,
                                        color = accent,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (affordable) accent else ObsidianOutline
                        ) {
                            Text(
                                text = "$${"%.2f".format(pack.priceUsd)}",
                                color = if (affordable) Color.Black else MistGray,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                            )
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onOpenWalletServices,
                shape = RoundedCornerShape(999.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = NeonCyan)
                Spacer(modifier = Modifier.width(8.dp))
                Text("Open VibeReel Wallet", color = Color.White)
            }
            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreatorGiftsHubSheet(
    currentUserId: String,
    giftWallet: GiftWallet,
    walletBalanceUsd: Double,
    transactions: List<GiftTransaction>,
    isProcessing: Boolean,
    onOpenTopUp: () -> Unit,
    onConvertDiamondsToCoins: (Long) -> Unit,
    onCashOutDiamonds: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var historyFilter by remember { mutableIntStateOf(0) } // 0 = All, 1 = Received, 2 = Sent

    val displayed = remember(transactions, historyFilter, currentUserId) {
        when (historyFilter) {
            1 -> transactions.filter { it.recipientUid == currentUserId }
            2 -> transactions.filter { it.senderUid == currentUserId }
            else -> transactions
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = ObsidianSurface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Gifts, Coins & Diamonds",
                style = MaterialTheme.typography.titleLarge,
                color = Color.White,
                fontWeight = FontWeight.Bold
            )

            // Coins & Diamonds summary row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ObsidianElevated,
                    modifier = Modifier
                        .weight(1f)
                        .border(1.dp, WarningAmber.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.MonetizationOn, contentDescription = null, tint = WarningAmber, modifier = Modifier.size(18.dp))
                            Text("Coins", color = MistGray, style = MaterialTheme.typography.labelMedium)
                        }
                        Text(
                            text = formatCompactCount(giftWallet.coinBalance),
                            color = WarningAmber,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "${giftWallet.totalGiftsSent} sent",
                            color = MistGray,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = ObsidianElevated,
                    modifier = Modifier
                        .weight(1f)
                        .border(1.dp, NeonCyan.copy(alpha = 0.45f), RoundedCornerShape(16.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Rounded.Diamond, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(18.dp))
                            Text("Diamonds", color = MistGray, style = MaterialTheme.typography.labelMedium)
                        }
                        Text(
                            text = formatCompactCount(giftWallet.diamondsEarned),
                            color = NeonCyan,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "≈ $${"%.2f".format(giftWallet.estimatedDiamondUsd)} • ${giftWallet.totalGiftsReceived} recv",
                            color = MistGray,
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenTopUp,
                    colors = ButtonDefaults.buttonColors(containerColor = WarningAmber, contentColor = Color.Black),
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("hub_top_up_button")
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Top Up", fontWeight = FontWeight.Bold, maxLines = 1)
                }
                OutlinedButton(
                    onClick = { onConvertDiamondsToCoins(giftWallet.diamondsEarned.coerceAtMost(10000L)) },
                    enabled = !isProcessing && giftWallet.diamondsEarned > 0L,
                    shape = RoundedCornerShape(999.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("hub_convert_diamonds_button")
                ) {
                    Icon(Icons.Rounded.SwapHoriz, contentDescription = null, tint = NeonCyan, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("To Coins", color = Color.White, maxLines = 1)
                }
            }

            if (giftWallet.diamondsEarned >= 10L) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = ObsidianElevated,
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, SuccessMint.copy(alpha = 0.55f), RoundedCornerShape(14.dp))
                        .clip(RoundedCornerShape(14.dp))
                        .clickable(enabled = !isProcessing) { onCashOutDiamonds(giftWallet.diamondsEarned) }
                        .testTag("hub_cash_out_diamonds_button")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(
                                text = "Cash Out to VibeReel Wallet",
                                color = SuccessMint,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Wallet balance: $${"%.2f".format(walletBalanceUsd)}",
                                color = MistGray,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        Text(
                            text = "+$${"%.2f".format(giftWallet.estimatedDiamondUsd)}",
                            color = SuccessMint,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }
                }
            }

            HorizontalDivider(thickness = 0.5.dp, color = ObsidianOutline)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Rounded.History, contentDescription = null, tint = MistGray, modifier = Modifier.size(18.dp))
                Text(
                    text = "Gift Activity",
                    color = Color.White,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("All", "Received", "Sent").forEachIndexed { idx, label ->
                    FilterChip(
                        selected = historyFilter == idx,
                        onClick = { historyFilter = idx },
                        label = { Text(label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = ElectricViolet.copy(alpha = 0.28f),
                            selectedLabelColor = Color.White,
                            containerColor = ObsidianElevated,
                            labelColor = MistGray
                        )
                    )
                }
            }

            if (displayed.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No gifts yet. Support creators on LIVE, Reels, Stories, or Chat!",
                        color = MistGray,
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 260.dp),
                    contentPadding = PaddingValues(bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(displayed, key = { it.id }) { tx ->
                        val isReceived = tx.recipientUid == currentUserId && tx.senderUid != currentUserId
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ObsidianElevated,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(parseHexColor(tx.accentHex, WarningAmber).copy(alpha = 0.2f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(text = tx.giftEmoji, fontSize = 20.sp)
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isReceived) {
                                            "${tx.senderName} sent ${if (tx.quantity > 1) "${tx.quantity}× " else ""}${tx.giftName}"
                                        } else {
                                            "Sent ${if (tx.quantity > 1) "${tx.quantity}× " else ""}${tx.giftName} to ${tx.recipientName}"
                                        },
                                        color = Color.White,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${tx.sourceType}${if (tx.note.isNotBlank()) " • \"${tx.note}\"" else ""}",
                                        color = MistGray,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = if (isReceived) "+${tx.totalCoins}💎" else "-${tx.totalCoins}🪙",
                                    color = if (isReceived) NeonCyan else WarningAmber,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(6.dp))
        }
    }
}
