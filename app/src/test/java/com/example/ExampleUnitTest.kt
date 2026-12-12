package com.example

import com.example.data.model.AdCampaign
import com.example.data.model.Reel
import com.example.data.repository.GuestLocalStore
import com.example.data.repository.VibeReelRepository
import com.example.ui.screens.FEED_CYCLE_SIZE
import com.example.ui.screens.FeedSlot
import com.example.ui.screens.REELS_PER_AD
import com.example.ui.screens.buildAdNarrationScript
import com.example.ui.screens.resolveFeedSlot
import com.example.ui.screens.resolveInfiniteStartPage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun regularWelcomeGrantIsZero() {
        assertEquals(0.0, VibeReelRepository.WELCOME_GRANT_USD, 0.0001)
    }

    @Test
    fun onlyVipElijahNabimanyaRobertMatchesVip() {
        assertTrue(VibeReelRepository.isVipElijah("elijahnabimanya80@gmail.com", "Elijah"))
        assertTrue(VibeReelRepository.isVipElijah(" ELIJAHNABIMANYA80@GMAIL.COM ", "Other Name"))
        assertTrue(VibeReelRepository.isVipElijah(null, "Elijah Nabimanya Robert"))
        assertFalse(VibeReelRepository.isVipElijah("other@gmail.com", "Elijah Nabimanya Robert"))
        assertFalse(VibeReelRepository.isVipElijah("other@gmail.com", "Guest Creator"))
        assertFalse(VibeReelRepository.isVipElijah(null, "Elijah Creator"))
    }

    @Test
    fun guestWalletStartsAtZeroWithFullTreasury() = runBlocking {
        val store = GuestLocalStore()
        val guestAccount = store.observeBankAccount().first()
        val wallets = store.observePeople().first()
        val treasury = wallets.firstOrNull { it.isTreasury }
        val transactions = store.observeTransactions().first()

        assertNotNull(guestAccount)
        assertEquals(0.0, guestAccount!!.balance, 0.0001)
        assertNotNull(treasury)
        assertEquals(VibeReelRepository.TREASURY_INITIAL_RESERVE, treasury!!.balance, 0.0001)
        assertTrue(transactions.isEmpty())
    }

    @Test
    fun infiniteFeedShowsAdStrictlyAfterEvery10Videos() {
        val twelveReels = (1..12).map { i ->
            Reel(id = "r$i", caption = "Reel $i caption", creatorHandle = "@c$i", videoUrl = "https://example.com/$i.mp4")
        }
        val reelsById = twelveReels.associateBy { it.id }
        val campaigns = listOf(
            AdCampaign(id = "ad1", reelId = "r2", campaignTitle = "Offer One", status = "ACTIVE"),
            AdCampaign(id = "ad2", reelId = "r5", campaignTitle = "Offer Two", status = "ACTIVE")
        )

        val start = resolveInfiniteStartPage(twelveReels.size, initialReelIndex = 0)
        // Verify 5 full infinite cycles (55 consecutive pages)
        for (offset in 0 until FEED_CYCLE_SIZE * 5) {
            val slot = resolveFeedSlot(start + offset, twelveReels, reelsById, campaigns)
            val isAdExpected = (offset % FEED_CYCLE_SIZE) == REELS_PER_AD
            assertEquals("offset=$offset", isAdExpected, slot is FeedSlot.AdBreak)
        }

        // Verify exact ad rotation across cycles
        val firstAd = resolveFeedSlot(start + 10, twelveReels, reelsById, campaigns) as FeedSlot.AdBreak
        val secondAd = resolveFeedSlot(start + 21, twelveReels, reelsById, campaigns) as FeedSlot.AdBreak
        assertTrue(firstAd.campaign.id != secondAd.campaign.id)

        // Verify fewer than 10 reels and empty campaigns still produce an ad after every 10 videos
        val threeReels = twelveReels.take(3)
        val startSmall = resolveInfiniteStartPage(threeReels.size, initialReelIndex = 0)
        val slotAt10 = resolveFeedSlot(startSmall + 10, threeReels, threeReels.associateBy { it.id }, emptyList())
        assertTrue(slotAt10 is FeedSlot.AdBreak)
        val adScript = buildAdNarrationScript((slotAt10 as FeedSlot.AdBreak).campaign, slotAt10.linkedReel)
        assertTrue(adScript.contains("Sponsored message"))
        assertTrue(adScript.contains("Explore Offer"))
    }
}
