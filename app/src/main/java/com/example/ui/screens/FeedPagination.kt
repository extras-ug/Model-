package com.example.ui.screens

import com.example.data.model.AdCampaign
import com.example.data.model.LiveStream
import com.example.data.model.Reel

const val REELS_PER_AD = 10
const val FEED_CYCLE_SIZE = REELS_PER_AD + 1

sealed interface FeedSlot {
    data class ReelEntry(
        val reel: Reel,
        val reelNumber: Int
    ) : FeedSlot

    data class AdBreak(
        val slotId: String,
        val campaign: AdCampaign,
        val linkedReel: Reel,
        val afterReelNumber: Int,
        val adCycleNumber: Int
    ) : FeedSlot

    data class LiveEntry(
        val slotId: String,
        val stream: LiveStream
    ) : FeedSlot
}

/**
 * Computes a middle starting page inside Int.MAX_VALUE such that:
 * - Every cycle of 11 pages contains strictly 10 reels (offsets 0..9) followed by 1 ad (offset 10).
 * - If [initialReelIndex] == 0, starts on offset 0 so the user watches 10 reels before the first ad.
 * - If [initialReelIndex] > 0, lands directly on the matching reel while preserving the 10-reel cadence.
 */
fun resolveInfiniteStartPage(reelCount: Int, initialReelIndex: Int): Int {
    if (reelCount <= 0) return 0
    val safeTarget = initialReelIndex.coerceIn(0, reelCount - 1)
    val midBlock = (Int.MAX_VALUE / 2) / FEED_CYCLE_SIZE
    val alignedBaseBlock = midBlock - (midBlock % reelCount)
    val blockOffset = safeTarget / REELS_PER_AD
    val posInBlock = safeTarget % REELS_PER_AD
    return (alignedBaseBlock + blockOffset) * FEED_CYCLE_SIZE + posInBlock
}

/**
 * Maps any virtual pager index onto either a [FeedSlot.ReelEntry] or a [FeedSlot.AdBreak].
 * Guarantees an ad break after every [REELS_PER_AD] (10) videos regardless of reel count.
 */
fun resolveFeedSlot(
    page: Int,
    displayedReels: List<Reel>,
    allReelsById: Map<String, Reel>,
    activeCampaigns: List<AdCampaign>
): FeedSlot {
    require(displayedReels.isNotEmpty()) { "displayedReels must not be empty" }
    val safePage = page.coerceAtLeast(0)
    val blockIdx = safePage / FEED_CYCLE_SIZE
    val posInBlock = safePage % FEED_CYCLE_SIZE

    if (posInBlock < REELS_PER_AD) {
        val globalReelIndex = blockIdx.toLong() * REELS_PER_AD + posInBlock
        val reel = displayedReels[(globalReelIndex % displayedReels.size).toInt()]
        val displayNumber = posInBlock + 1
        return FeedSlot.ReelEntry(reel = reel, reelNumber = displayNumber)
    }

    val cycleNumber = blockIdx + 1
    if (activeCampaigns.isNotEmpty()) {
        val campaign = activeCampaigns[blockIdx % activeCampaigns.size]
        val linkedReel = allReelsById[campaign.reelId]
            ?: displayedReels[blockIdx % displayedReels.size]
        return FeedSlot.AdBreak(
            slotId = "ad_slot_${blockIdx}_${campaign.id}",
            campaign = campaign,
            linkedReel = linkedReel,
            afterReelNumber = REELS_PER_AD,
            adCycleNumber = cycleNumber
        )
    }

    val featuredReel = displayedReels[blockIdx % displayedReels.size]
    val fallbackCampaign = AdCampaign(
        id = "featured_${featuredReel.id}",
        reelId = featuredReel.id,
        campaignTitle = "Featured Spotlight • ${featuredReel.creatorHandle}",
        goal = "Views",
        targetAudience = featuredReel.hashtags.firstOrNull() ?: "#vibereel",
        dailyBudget = 0.0,
        totalBudget = 0.0,
        impressions = featuredReel.likesCount * 12L,
        clicks = featuredReel.sharesCount * 3L,
        status = "ACTIVE"
    )
    return FeedSlot.AdBreak(
        slotId = "ad_slot_${blockIdx}_${fallbackCampaign.id}",
        campaign = fallbackCampaign,
        linkedReel = featuredReel,
        afterReelNumber = REELS_PER_AD,
        adCycleNumber = cycleNumber
    )
}

/**
 * Interleaves active [LiveStream]s into the main vertical scrolling feed so users encounter
 * live people immediately while scrolling (e.g., on the second swipe and every 3rd slot thereafter),
 * while preserving the existing [resolveFeedSlot] contract for ads and unit tests.
 */
fun resolveFeedSlotWithLives(
    page: Int,
    displayedReels: List<Reel>,
    allReelsById: Map<String, Reel>,
    activeCampaigns: List<AdCampaign>,
    activeLiveStreams: List<LiveStream>
): FeedSlot {
    val safePage = page.coerceAtLeast(0)
    if (activeLiveStreams.isNotEmpty() && safePage % 3 == 1) {
        val streamIndex = ((safePage / 3) % activeLiveStreams.size).coerceIn(0, activeLiveStreams.lastIndex)
        val stream = activeLiveStreams[streamIndex]
        return FeedSlot.LiveEntry(
            slotId = "live_slot_${safePage}_${stream.id}",
            stream = stream
        )
    }
    if (displayedReels.isEmpty() && activeLiveStreams.isNotEmpty()) {
        val stream = activeLiveStreams[safePage % activeLiveStreams.size]
        return FeedSlot.LiveEntry(
            slotId = "live_only_${safePage}_${stream.id}",
            stream = stream
        )
    }
    return resolveFeedSlot(
        page = page,
        displayedReels = displayedReels,
        allReelsById = allReelsById,
        activeCampaigns = activeCampaigns
    )
}

/**
 * Builds the clear spoken/displayed ad script combining headline, body text, and call to action.
 */
fun buildAdNarrationScript(campaign: AdCampaign, linkedReel: Reel): String {
    val body = linkedReel.caption.trim().ifBlank {
        "Featured campaign targeting ${campaign.targetAudience} on VibeReel."
    }
    val headline = campaign.campaignTitle.trim().ifBlank { "Featured on VibeReel" }
    return "Sponsored message. $headline. $body. Tap Explore Offer to learn more."
}
