package com.example

import com.example.data.model.AdCampaign
import com.example.data.model.CallSession
import com.example.data.model.MarketItem
import com.example.data.model.MarketOrder
import com.example.data.model.MarketPricingHelper
import com.example.data.model.PersonAccount
import com.example.data.model.Reel
import com.example.data.model.SavedContact
import com.example.data.model.UserLookupStatus
import com.example.data.repository.AudioToneSynthesizer
import com.example.data.repository.ChatMediaHelper
import com.example.data.repository.ContactsHelper
import com.example.data.repository.GuestLocalStore
import com.example.data.repository.MarketplaceRepository
import com.example.data.repository.UserLookupHelper
import com.example.data.repository.VibeReelRepository
import com.example.science.BiochemTools
import com.example.science.ElijahScienceClient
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
    fun guestWalletStartsAtZeroAndHidesTreasury() = runBlocking {
        val store = GuestLocalStore()
        val guestAccount = store.observeBankAccount().first()
        val wallets = store.observePeople().first()
        val transactions = store.observeTransactions().first()

        assertNotNull(guestAccount)
        assertEquals(0.0, guestAccount!!.balance, 0.0001)
        assertTrue(wallets.none { it.isTreasury })
        assertTrue(wallets.none { it.name.contains("Treasury", ignoreCase = true) })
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

    @Test
    fun biochemToolsClassifiesGlycineAndComputesPhCharge() {
        val glycine = BiochemTools.biochemPresets.first { it.name.contains("Glycine", ignoreCase = true) }
        val elements = ElijahScienceClient.defaultElements
        val analysis = ElijahScienceClient.analyzeLocally(glycine, elements)
        val profile = BiochemTools.analyzeBiochemistry(glycine, analysis)

        assertEquals("Amino Acid", profile.bioClass)
        assertTrue(profile.lipinskiPassed)

        val chargeAcidic = BiochemTools.estimateNetChargeAtPh(profile, 1.5f)
        val chargeNeutral = BiochemTools.estimateNetChargeAtPh(profile, 6.0f)
        val chargeBasic = BiochemTools.estimateNetChargeAtPh(profile, 12.0f)
        assertTrue("Expected positive charge at pH 1.5, got $chargeAcidic", chargeAcidic > 0.5)
        assertTrue("Expected near-neutral charge at pH 6.0, got $chargeNeutral", kotlin.math.abs(chargeNeutral) < 0.25)
        assertTrue("Expected negative charge at pH 12.0, got $chargeBasic", chargeBasic < -0.5)
    }

    @Test
    fun chatMediaHelperHandlesTypesFormattingAndChunkSlicing() {
        assertEquals("IMAGE", ChatMediaHelper.inferMessageType("image/jpeg", "pic.jpg"))
        assertEquals("VIDEO", ChatMediaHelper.inferMessageType("video/mp4", "clip.mp4"))
        assertEquals("AUDIO", ChatMediaHelper.inferMessageType("audio/mp4", "voice.m4a"))
        assertEquals("FILE", ChatMediaHelper.inferMessageType("application/pdf", "notes.pdf"))
        assertEquals("VIDEO", ChatMediaHelper.inferMessageType("application/octet-stream", "demo.mov"))

        assertEquals("512 B", ChatMediaHelper.formatFileSize(512L))
        assertEquals("10 KB", ChatMediaHelper.formatFileSize(10L * 1024L))
        assertEquals("2.5 MB", ChatMediaHelper.formatFileSize((2.5 * 1024 * 1024).toLong()))

        assertEquals("0:09", ChatMediaHelper.formatDuration(9_000L))
        assertEquals("1:24", ChatMediaHelper.formatDuration(84_000L))

        assertEquals("Voice note (0:12)", ChatMediaHelper.previewLabelFor("AUDIO", "voice.m4a", 12_000L, ""))
        assertEquals("Video (0:45)", ChatMediaHelper.previewLabelFor("VIDEO", "clip.mp4", 45_000L, ""))
        assertEquals("Check this out", ChatMediaHelper.previewLabelFor("FILE", "report.pdf", 0L, "Check this out"))

        val original = ByteArray(1000) { (it % 127).toByte() }
        val slices = ChatMediaHelper.sliceBytes(original, chunkSize = 350)
        assertEquals(3, slices.size)
        val rebuilt = slices.fold(ByteArray(0)) { acc, part -> acc + part }
        assertTrue(original.contentEquals(rebuilt))
    }

    @Test
    fun audioToneSynthesizerProducesValidWavAndDtmf() {
        val preset = AudioToneSynthesizer.presets.first()
        val wav = AudioToneSynthesizer.synthesizePreset(preset)
        assertTrue("WAV must contain 44-byte header + PCM", wav.size > 44)
        assertEquals("RIFF", String(wav.copyOfRange(0, 4), Charsets.US_ASCII))
        assertEquals("WAVE", String(wav.copyOfRange(8, 12), Charsets.US_ASCII))
        assertEquals("fmt ", String(wav.copyOfRange(12, 16), Charsets.US_ASCII))
        assertEquals("data", String(wav.copyOfRange(36, 40), Charsets.US_ASCII))

        val dtmf = AudioToneSynthesizer.synthesizeDtmfSequence("123#")
        assertTrue(dtmf.size > 44)
        assertEquals("RIFF", String(dtmf.copyOfRange(0, 4), Charsets.US_ASCII))

        assertEquals("Tone • Classic Chime", ChatMediaHelper.previewLabelFor("TONE", "Classic Chime", 790L, ""))
        assertEquals("Audio call • 1:05", ChatMediaHelper.previewLabelFor("CALL", "Audio call • 1:05", 65_000L, ""))
    }

    @Test
    fun callSessionHelpersResolveIncomingAndPeerIdentity() {
        val call = CallSession(
            id = "call_1",
            conversationId = "a_b",
            callType = "VIDEO",
            status = "RINGING",
            callerUid = "alice",
            callerName = "Alice",
            callerHandle = "@alice",
            calleeUid = "bob",
            calleeName = "Bob",
            calleeHandle = "@bob",
            participantUids = listOf("alice", "bob")
        )
        assertTrue(call.isIncomingFor("bob"))
        assertFalse(call.isIncomingFor("alice"))
        assertEquals("alice", call.otherUid("bob"))
        assertEquals("Alice", call.otherName("bob"))
        assertEquals("@bob", call.otherHandle("alice"))
        assertFalse(call.copy(status = "ACTIVE").isIncomingFor("bob"))
    }

    @Test
    fun contactsHelperMatchesMembersAndGuestStoreManagesContacts() = runBlocking {
        val people = listOf(
            PersonAccount(
                id = "uid_maya",
                ownerUid = "uid_maya",
                name = "Maya Lin",
                handle = "@maya_design",
                accountNumber = "0732884216",
                isTreasury = false
            )
        )
        assertEquals("uid_maya", ContactsHelper.matchPerson(people, "me", "+256 732 884 216")?.ownerUid)
        assertEquals("uid_maya", ContactsHelper.matchPerson(people, "me", "", "@maya_design")?.ownerUid)
        assertEquals("uid_maya", ContactsHelper.matchPerson(people, "me", "0732884216")?.ownerUid)
        assertEquals(null, ContactsHelper.matchPerson(people, "uid_maya", "0732884216"))

        val store = GuestLocalStore()
        val added = store.upsertContact(
            SavedContact(
                displayName = "Maya Lin",
                phoneNumber = "+256 732 884 216",
                handle = "@maya_design",
                accountNumber = "0732884216",
                linkedUid = "uid_maya"
            )
        ).getOrThrow()
        assertTrue(added.isOnVibeReel)
        assertEquals(1, store.observeContacts().first().size)

        store.toggleContactFavorite(added.id, true).getOrThrow()
        assertTrue(store.observeContacts().first().first().isFavorite)

        store.deleteContact(added.id).getOrThrow()
        assertTrue(store.observeContacts().first().isEmpty())

        val pickedMatched = ContactsHelper.resolveDeviceContact(
            entry = com.example.data.repository.DeviceContactEntry(
                displayName = "Maya Phone",
                phoneNumber = "+256 732 884 216",
                normalizedDigits = "256732884216"
            ),
            people = people,
            currentUserId = "me"
        )
        assertTrue(pickedMatched.isOnVibeReel)
        assertEquals("uid_maya", pickedMatched.linkedUid)
        assertEquals("CONTACTS_APP_PICK", pickedMatched.source)

        val pickedUnregistered = ContactsHelper.resolveDeviceContact(
            entry = com.example.data.repository.DeviceContactEntry(
                displayName = "Sam Friend",
                phoneNumber = "+1 555 010 9999",
                normalizedDigits = "15550109999"
            ),
            people = people,
            currentUserId = "me"
        )
        assertFalse(pickedUnregistered.isOnVibeReel)
        assertEquals("CONTACTS_APP_PICK", pickedUnregistered.source)
        assertEquals("p_15550109999", pickedUnregistered.id)
    }

    @Test
    fun userLookupHelperVerifiesRegisteredUnregisteredAndSelf() = runBlocking {
        assertEquals("h_mayadesign", UserLookupHelper.handleKey("@Maya_Design"))
        assertEquals("a_0732884216", UserLookupHelper.accountKey("0732-884-216"))
        assertEquals("p_732884216", UserLookupHelper.phoneKey("+256 732 884 216"))

        val mayaEntries = UserLookupHelper.buildEntriesForUser(
            uid = "uid_maya",
            displayName = "Maya Lin",
            handle = "@maya_design",
            accountNumber = "0732884216",
            phoneNumber = "+256 732 884 216"
        )
        assertTrue(mayaEntries.any { it.lookupKey == "h_mayadesign" && it.kind == "HANDLE" })
        assertTrue(mayaEntries.any { it.lookupKey == "a_0732884216" && it.kind == "ACCOUNT_ID" })
        assertTrue(mayaEntries.any { it.lookupKey == "p_732884216" && it.kind == "PHONE" })

        val byPhone = UserLookupHelper.lookupQuery("+256 732 884 216", mayaEntries, emptyList(), "me")
        assertEquals(UserLookupStatus.REGISTERED, byPhone.status)
        assertTrue(byPhone.isRegistered)
        assertEquals("uid_maya", byPhone.entry?.ownerUid)

        val byHandle = UserLookupHelper.lookupQuery("@MAYA_DESIGN", mayaEntries, emptyList(), "me")
        assertEquals(UserLookupStatus.REGISTERED, byHandle.status)
        assertEquals("HANDLE", byHandle.matchedBy)

        val selfHit = UserLookupHelper.lookupQuery("@maya_design", mayaEntries, emptyList(), "uid_maya")
        assertEquals(UserLookupStatus.SELF, selfHit.status)
        assertTrue(selfHit.isRegistered)

        val unregistered = UserLookupHelper.lookupQuery("+1 555 010 9999", mayaEntries, emptyList(), "me")
        assertEquals(UserLookupStatus.NOT_REGISTERED, unregistered.status)
        assertFalse(unregistered.isRegistered)

        // Saved unregistered contact upgrades automatically once lookup table includes them
        val oldContact = SavedContact(
            id = "p_256732884216",
            displayName = "Maya Phone",
            phoneNumber = "+256 732 884 216",
            linkedUid = ""
        )
        val upgraded = UserLookupHelper.upgradeContactIfRegistered(oldContact, mayaEntries, emptyList(), "me")
        assertNotNull(upgraded)
        assertTrue(upgraded!!.isOnVibeReel)
        assertEquals("uid_maya", upgraded.linkedUid)
        assertEquals("@maya_design", upgraded.handle)

        // GuestLocalStore registers phone number into lookup directory immediately
        val store = GuestLocalStore()
        store.registerMyLookupPhone("+1 555 222 3344").getOrThrow()
        assertEquals("+15552223344", store.observeMyLookupPhone().first())
        val entries = store.observeUserLookup().first()
        val guestHit = UserLookupHelper.lookupQuery("+1 555 222 3344", entries, emptyList(), "other_user")
        assertEquals(UserLookupStatus.REGISTERED, guestHit.status)
        assertEquals(GuestLocalStore.GUEST_USER_ID, guestHit.entry?.ownerUid)
    }

    @Test
    fun phoneLoginHelperValidatesAndAssignsAccountId() = runBlocking {
        assertFalse(com.example.auth.PhoneLoginHelper.isValidLoginPhone("123"))
        assertTrue(com.example.auth.PhoneLoginHelper.isValidLoginPhone("+256 732 884 216"))
        assertEquals(
            "256732884216",
            com.example.auth.PhoneLoginHelper.normalizePhoneAsAccountId("+256 732 884 216")
        )

        // Regular Kenya login gets KES currency and starts at 0
        val regularStore = GuestLocalStore()
        val kenyaId = regularStore.applyLoginPhone("+254 712 345 678")
        assertEquals("254712345678", kenyaId)
        assertEquals("+254712345678", regularStore.observeMyLookupPhone().first())
        val kenyaWallet = regularStore.observeBankAccount().first()
        assertEquals("254712345678", kenyaWallet?.accountNumber)
        assertEquals("KES", kenyaWallet?.currency)
        assertEquals(0.0, kenyaWallet?.balance ?: -1.0, 0.001)

        val entries = regularStore.observeUserLookup().first()
        val lookupById = UserLookupHelper.lookupQuery("254712345678", entries, emptyList(), "other_user")
        assertEquals(UserLookupStatus.REGISTERED, lookupById.status)
        assertEquals(GuestLocalStore.GUEST_USER_ID, lookupById.entry?.ownerUid)

        // VIP login 0732884216 gets preserved account 0732884216 with UGX 500,000,000
        val vipStore = GuestLocalStore()
        val vipId = vipStore.applyLoginPhone("+256 732 884 216")
        assertEquals("0732884216", vipId)
        val vipWallet = vipStore.observeBankAccount().first()
        assertEquals("0732884216", vipWallet?.accountNumber)
        assertEquals("UGX", vipWallet?.currency)
        assertEquals(500_000_000.0, vipWallet?.balance ?: -1.0, 0.001)
    }

    @Test
    fun obPayClientValidatesSanitizesPhonesAndHidesTechnicalDetails() {
        assertEquals("+256732884216", com.example.payments.ObPayClient.sanitizePhoneInput(" +256 732-884-216 "))
        assertEquals("0732884216", com.example.payments.ObPayClient.sanitizePhoneInput("0732 884 216"))
        assertEquals("+256732884216", com.example.payments.ObPayClient.toInternationalPhone("0732884216"))
        assertEquals("+256 732 884 216", com.example.payments.ObPayClient.formatPhoneForDisplay("0732884216"))
        assertEquals("", com.example.payments.ObPayClient.sanitizePhoneInput("abc"))

        // Sanitized errors never expose raw JSON, HTTP status numbers, worker URLs, or exceptions
        val rawException = "java.net.SocketTimeoutException: failed to connect to https://floral-smoke-e09a.elijahnabimanya80.workers.dev (HTTP 502) {\"error\":\"bad\"}"
        val clean = com.example.payments.ObPayClient.sanitizeErrorMessage(rawException)
        assertFalse(clean.contains("{"))
        assertFalse(clean.contains("HTTP", ignoreCase = true))
        assertFalse(clean.contains("workers.dev", ignoreCase = true))
        assertFalse(clean.contains("Exception", ignoreCase = true))

        // Currency conversion works accurately across UGX, USD, and KES
        val usdFromUgx = com.example.data.model.CountryCurrencyHelper.convertAmount(37200.0, "UGX", "USD")
        assertEquals(10.0, usdFromUgx, 0.01)
        assertEquals(37200.0, com.example.data.model.CountryCurrencyHelper.convertAmount(10.0, "USD", "UGX"), 1.0)

        // Valid input passes
        val validErr = com.example.payments.ObPayClient.validateInputs(
            phone = "0732884216",
            amount = 5000.0,
            customerName = "Elijah",
            customerEmail = "elijah@example.com",
            reference = "OBP-123456"
        )
        assertEquals(null, validErr)

        // Invalid phone
        assertNotNull(
            com.example.payments.ObPayClient.validateInputs(
                phone = "12345",
                amount = 5000.0,
                customerName = "Elijah",
                customerEmail = "elijah@example.com",
                reference = "OBP-123456"
            )
        )

        // Zero / negative / NaN / over-limit amount
        assertNotNull(
            com.example.payments.ObPayClient.validateInputs(
                phone = "0732884216",
                amount = 0.0,
                customerName = "Elijah",
                customerEmail = "elijah@example.com",
                reference = "OBP-123456"
            )
        )
        assertNotNull(
            com.example.payments.ObPayClient.validateInputs(
                phone = "0732884216",
                amount = Double.NaN,
                customerName = "Elijah",
                customerEmail = "elijah@example.com",
                reference = "OBP-123456"
            )
        )
        assertNotNull(
            com.example.payments.ObPayClient.validateInputs(
                phone = "0732884216",
                amount = 500_000_001.0,
                customerName = "Elijah",
                customerEmail = "elijah@example.com",
                reference = "OBP-123456"
            )
        )

        // Blank or overlong reference
        assertNotNull(
            com.example.payments.ObPayClient.validateInputs(
                phone = "0732884216",
                amount = 5000.0,
                customerName = "Elijah",
                customerEmail = "elijah@example.com",
                reference = "   "
            )
        )
        assertNotNull(
            com.example.payments.ObPayClient.validateInputs(
                phone = "0732884216",
                amount = 5000.0,
                customerName = "Elijah",
                customerEmail = "elijah@example.com",
                reference = "R".repeat(81)
            )
        )
    }

    @Test
    fun obPayCollectionConnectsToWalletSavingsLoansBillsAndAdsCleanly() = runBlocking {
        // Pending status on UGX VIP wallet logs request without crediting balance yet
        val vipStore = GuestLocalStore()
        vipStore.applyLoginPhone("+256732884216")
        val initialUgx = vipStore.observeBankAccount().first()!!.balance
        vipStore.recordObPayCollection(
            phone = "0732884216",
            amount = 25000.0,
            reference = "OBP-PENDING-1",
            gatewayStatus = "PENDING",
            gatewayMessage = "Approve prompt on phone",
            isConfirmedSettled = false
        ).getOrThrow()
        assertEquals(initialUgx, vipStore.observeBankAccount().first()!!.balance, 0.001)
        assertEquals(1, vipStore.observeTransactions().first().size)
        val pendingTx = vipStore.observeTransactions().first().first()
        assertFalse(pendingTx.subtitle.contains("OBP-"))
        assertFalse(pendingTx.subtitle.contains("HTTP"))

        // Confirmed settled status on UGX wallet credits UGX balance
        vipStore.recordObPayCollection(
            phone = "0732884216",
            amount = 25000.0,
            reference = "OBP-PAID-1",
            gatewayStatus = "SUCCESSFUL",
            gatewayMessage = "Payment completed",
            isConfirmedSettled = true
        ).getOrThrow()
        assertEquals(initialUgx + 25000.0, vipStore.observeBankAccount().first()!!.balance, 0.001)

        // Settled Savings Deposit directly credits the target SavingsVault
        vipStore.createSavingsVault("Studio Mic", targetAmount = 100_000.0, initialDeposit = 0.0, apyPercent = 6.5, accentColorHex = "#00F0FF").getOrThrow()
        val vault = vipStore.observeSavingsVaults().first().first { it.name == "Studio Mic" }
        vipStore.recordObPayCollection(
            phone = "0732884216",
            amount = 40_000.0,
            reference = "OBP-SAV-1",
            gatewayStatus = "SUCCESSFUL",
            gatewayMessage = "Paid",
            isConfirmedSettled = true,
            purpose = com.example.payments.ObPayPurpose.SAVINGS_DEPOSIT,
            targetId = vault.id,
            targetLabel = vault.name
        ).getOrThrow()
        val updatedVault = vipStore.observeSavingsVaults().first().first { it.id == vault.id }
        assertEquals(40_000.0, updatedVault.savedAmount, 0.001)

        // Settled Loan Repayment reduces matching active LoanRecord and marks PAID when cleared
        vipStore.applyForLoan("Gear", amount = 100.0, termMonths = 3).getOrThrow()
        val loan = vipStore.observeLoans().first().first()
        val ugxToClear = com.example.data.model.CountryCurrencyHelper.convertAmount(loan.remainingAmount, "UGX", "UGX")
        vipStore.recordObPayCollection(
            phone = "0732884216",
            amount = ugxToClear,
            reference = "OBP-LOAN-1",
            gatewayStatus = "SUCCESSFUL",
            gatewayMessage = "Paid",
            isConfirmedSettled = true,
            purpose = com.example.payments.ObPayPurpose.LOAN_REPAYMENT,
            targetId = loan.id,
            targetLabel = loan.purpose
        ).getOrThrow()
        val paidLoan = vipStore.observeLoans().first().first { it.id == loan.id }
        assertEquals("PAID", paidLoan.status)
        assertEquals(0.0, paidLoan.remainingAmount, 0.01)

        // Settled Bill & Ad Boost log clean UTILITY and AD_SPEND entries
        vipStore.recordObPayCollection(
            phone = "0732884216",
            amount = 15_000.0,
            reference = "OBP-BILL-1",
            gatewayStatus = "SUCCESSFUL",
            gatewayMessage = "Paid",
            isConfirmedSettled = true,
            purpose = com.example.payments.ObPayPurpose.BILL_PAYMENT,
            targetLabel = "Electric Grid"
        ).getOrThrow()
        vipStore.recordObPayCollection(
            phone = "0732884216",
            amount = 30_000.0,
            reference = "OBP-AD-1",
            gatewayStatus = "SUCCESSFUL",
            gatewayMessage = "Paid",
            isConfirmedSettled = true,
            purpose = com.example.payments.ObPayPurpose.AD_BOOST,
            targetLabel = "Creator Promo"
        ).getOrThrow()
        val allTxs = vipStore.observeTransactions().first()
        assertTrue(allTxs.any { it.category == com.example.data.model.TransactionCategory.UTILITY && it.title.contains("Electric Grid") })
        assertTrue(allTxs.any { it.category == com.example.data.model.TransactionCategory.AD_SPEND && it.title.contains("Creator Promo") })

        // Settled UGX on a USD wallet converts UGX to USD accurately
        val usdStore = GuestLocalStore()
        val initialUsd = usdStore.observeBankAccount().first()!!.balance
        usdStore.recordObPayCollection(
            phone = "0732884216",
            amount = 37_200.0,
            reference = "OBP-PAID-USD",
            gatewayStatus = "SUCCESSFUL",
            gatewayMessage = "Payment completed",
            isConfirmedSettled = true
        ).getOrThrow()
        assertEquals(initialUsd + 10.0, usdStore.observeBankAccount().first()!!.balance, 0.01)
        assertEquals(1, usdStore.observeTransactions().first().size)
    }

    @Test
    fun marketplacePayFirstEnforcesPaymentBeforeDelivery() = runBlocking {
        val store = GuestLocalStore()
        store.applyLoginPhone("+256732884216")
        val initialUgx = store.observeBankAccount().first()!!.balance
        assertEquals(500_000_000.0, initialUgx, 0.01)

        val repo = com.example.data.repository.MarketplaceRepository(
            db = null,
            userId = GuestLocalStore.GUEST_USER_ID,
            isGuestMode = true,
            guestStore = store
        )

        val items = repo.observeMarketItems().first()
        assertTrue(items.isNotEmpty())
        val phoneListing = items.first()
        val startStock = phoneListing.stock

        // Blank delivery address is rejected before any debit
        val missingAddressResult = repo.placePayFirstOrderWithWallet(
            item = phoneListing,
            quantity = 1,
            buyerName = "Elijah",
            buyerPhone = "+256732884216",
            deliveryAddress = "  ",
            deliveryNote = "",
            buyerWalletDocId = GuestLocalStore.GUEST_USER_ID
        )
        assertTrue(missingAddressResult.isFailure)
        assertEquals(initialUgx, store.observeBankAccount().first()!!.balance, 0.01)

        // Insufficient balance cannot place a wallet order
        val brokeStore = GuestLocalStore()
        val brokeRepo = com.example.data.repository.MarketplaceRepository(
            db = null,
            userId = GuestLocalStore.GUEST_USER_ID,
            isGuestMode = true,
            guestStore = brokeStore
        )
        val brokeResult = brokeRepo.placePayFirstOrderWithWallet(
            item = phoneListing,
            quantity = 1,
            buyerName = "Guest",
            buyerPhone = "+256700000000",
            deliveryAddress = "Acacia Avenue Plot 8",
            deliveryNote = "",
            buyerWalletDocId = GuestLocalStore.GUEST_USER_ID
        )
        assertTrue(brokeResult.isFailure)

        // Pay-first with funded VIP wallet succeeds, debits UGX, decrements stock, and unlocks delivery
        val paidOrder = repo.placePayFirstOrderWithWallet(
            item = phoneListing,
            quantity = 2,
            buyerName = "Elijah",
            buyerPhone = "+256732884216",
            deliveryAddress = "Kololo Terrace 14, Kampala",
            deliveryNote = "Ring bell",
            buyerWalletDocId = GuestLocalStore.GUEST_USER_ID
        ).getOrThrow()

        assertEquals("PAID", paidOrder.paymentStatus)
        assertEquals("PAID_CONFIRMED", paidOrder.deliveryStatus)
        val expectedTotalUgx = (phoneListing.priceUgx * 2) + phoneListing.deliveryFeeUgx
        assertEquals(expectedTotalUgx, paidOrder.totalUgx, 0.01)
        assertEquals(initialUgx - expectedTotalUgx, store.observeBankAccount().first()!!.balance, 0.01)
        assertEquals(startStock - 2, repo.observeMarketItems().first().first { it.id == phoneListing.id }.stock)

        // Unpaid order strictly blocked from advancing delivery
        val unpaidOrder = paidOrder.copy(
            id = "mord_unpaid",
            paymentStatus = "AWAITING_PIN",
            deliveryStatus = "AWAITING_PAYMENT"
        )
        assertTrue(repo.advanceOrderDelivery(unpaidOrder, "PACKED").isFailure)

        // Paid Express order advances cleanly through PACKED -> IN_TRANSIT -> DELIVERED
        assertTrue(repo.advanceOrderDelivery(paidOrder, "PACKED").isSuccess)
        val packed = repo.observeMyMarketOrders().first().first { it.id == paidOrder.id }
        assertEquals("PACKED", packed.deliveryStatus)
        assertTrue(repo.advanceOrderDelivery(packed, "DELIVERED").isSuccess)
        val delivered = repo.observeMyMarketOrders().first().first { it.id == paidOrder.id }
        assertEquals("DELIVERED", delivered.deliveryStatus)
    }

    @Test
    fun paidLabServiceUnlocksOnlyAfterPaymentAndUsesElijahBranding() = runBlocking {
        // Default profile has no active Lab access
        val defaultProfile = com.example.data.model.UserProfile(userId = "u1")
        assertFalse(defaultProfile.hasActiveLabAccess())

        val expiredProfile = defaultProfile.copy(
            labAccessTier = com.example.data.model.LabServiceTier.DAY_PASS.name,
            labAccessExpiresAt = 1_000L
        )
        assertFalse(expiredProfile.hasActiveLabAccess(nowMs = 2_000L))

        val lifetimeProfile = defaultProfile.copy(
            labAccessTier = com.example.data.model.LabServiceTier.UNLIMITED.name,
            labAccessExpiresAt = 0L
        )
        assertTrue(lifetimeProfile.hasActiveLabAccess(nowMs = 9_999_999L))

        // VIP UGX wallet (0732884216) starts locked, debits exact UGX tier fee & unlocks Lab
        val vipStore = GuestLocalStore()
        vipStore.applyLoginPhone("0732884216")
        assertFalse(vipStore.observeUserProfile().first()!!.hasActiveLabAccess())
        val initialUgx = vipStore.observeBankAccount().first()!!.balance
        assertEquals(500_000_000.0, initialUgx, 0.01)

        val unlockedProfile = vipStore.purchaseLabPassWithWallet(
            tier = com.example.data.model.LabServiceTier.MONTHLY_PRO
        ).getOrThrow()
        assertEquals(com.example.data.model.LabServiceTier.MONTHLY_PRO.name, unlockedProfile.labAccessTier)
        assertTrue(unlockedProfile.hasActiveLabAccess())
        assertEquals(
            initialUgx - com.example.data.model.LabServiceTier.MONTHLY_PRO.priceUgx,
            vipStore.observeBankAccount().first()!!.balance,
            0.01
        )
        val labTx = vipStore.observeTransactions().first().first()
        assertTrue(labTx.title.contains("Lab Pass", ignoreCase = true))

        // Fresh guest store: pending ELIJAH Mobile Money request does NOT unlock Lab until settled
        val freshStore = GuestLocalStore()
        freshStore.recordObPayCollection(
            phone = "0732884216",
            amount = com.example.data.model.LabServiceTier.DAY_PASS.priceUgx,
            reference = "ELJ-LAB-PENDING",
            gatewayStatus = "PENDING",
            gatewayMessage = "Approve ELIJAH PIN prompt",
            isConfirmedSettled = false,
            purpose = com.example.payments.ObPayPurpose.LAB_SERVICE,
            targetId = com.example.data.model.LabServiceTier.DAY_PASS.name,
            targetLabel = com.example.data.model.LabServiceTier.DAY_PASS.label
        ).getOrThrow()
        assertFalse(freshStore.observeUserProfile().first()!!.hasActiveLabAccess())

        // Once settled via ST Mobile Money, Lab Pass unlocks & ledger uses ST branding (never OBPay/Mobile Money)
        freshStore.recordObPayCollection(
            phone = "0732884216",
            amount = com.example.data.model.LabServiceTier.DAY_PASS.priceUgx,
            reference = "ELJ-LAB-PAID",
            gatewayStatus = "SUCCESSFUL",
            gatewayMessage = "Payment confirmed",
            isConfirmedSettled = true,
            purpose = com.example.payments.ObPayPurpose.LAB_SERVICE,
            targetId = com.example.data.model.LabServiceTier.DAY_PASS.name,
            targetLabel = com.example.data.model.LabServiceTier.DAY_PASS.label
        ).getOrThrow()
        assertTrue(freshStore.observeUserProfile().first()!!.hasActiveLabAccess())
        val elijahTxs = freshStore.observeTransactions().first()
        assertTrue(elijahTxs.all { it.fromName == "ST" })
        assertTrue(elijahTxs.none {
            it.title.contains("OBPay", ignoreCase = true) ||
                it.subtitle.contains("OBPay", ignoreCase = true) ||
                it.title.contains("Mobile Money", ignoreCase = true) ||
                it.subtitle.contains("Mobile Money", ignoreCase = true)
        })
    }

    @Test
    fun cloudflareR2Iphone13IntegratesWithMarketAndPresignsCleanly() = runBlocking {
        // Starter catalog features Apple iPhone 13 with Cloudflare R2 bucket elijah/IPHONE13.jpg
        val store = GuestLocalStore()
        store.applyLoginPhone("0732884216")
        val repo = com.example.data.repository.MarketplaceRepository(
            db = null,
            userId = GuestLocalStore.GUEST_USER_ID,
            isGuestMode = true,
            guestStore = store
        )

        val items = repo.observeMarketItems().first()
        val iphone13 = items.firstOrNull { it.id == "mkt_express_iphone_13" }
        assertNotNull(iphone13)
        assertEquals(
            "https://c5ff48ab1c7a60aa83c7e1ed3e9d12d8.r2.cloudflarestorage.com/elijah/IPHONE13.jpg",
            iphone13!!.imageUrl
        )

        val iphone12 = items.firstOrNull { it.id == "mkt_express_iphone_12" }
        assertNotNull(iphone12)
        assertEquals(
            "https://c5ff48ab1c7a60aa83c7e1ed3e9d12d8.r2.cloudflarestorage.com/elijah/iphone12.webp",
            iphone12!!.imageUrl
        )

        // Presigned S3 GET URL signing works cleanly even if R2_PUBLIC_BASE_URL was set to the S3 API endpoint,
        // and legacy /Elijah/iphone13.jpg references normalize cleanly to /elijah/IPHONE13.jpg
        val presigned = com.example.storage.CloudflareR2Client.resolveProductImageUrl(
            raw = "https://c5ff48ab1c7a60aa83c7e1ed3e9d12d8.r2.cloudflarestorage.com/Elijah/iphone13.jpg",
            accessKeyId = "AKIAEXAMPLEKEY123",
            secretAccessKey = "secretExampleKeyValue456",
            publicBaseUrl = "https://c5ff48ab1c7a60aa83c7e1ed3e9d12d8.r2.cloudflarestorage.com",
            nowMillis = 1_765_958_400_000L
        )
        assertTrue(presigned.startsWith("https://c5ff48ab1c7a60aa83c7e1ed3e9d12d8.r2.cloudflarestorage.com/elijah/IPHONE13.jpg?"))
        assertTrue(presigned.contains("X-Amz-Algorithm=AWS4-HMAC-SHA256"))
        assertTrue(presigned.contains("auto%2Fs3%2Faws4_request"))
        assertTrue(presigned.contains("X-Amz-Signature="))

        // Presigned S3 GET URL for iphone12.webp normalizes uppercase/mixed input back to lowercase iphone12.webp
        val presigned12 = com.example.storage.CloudflareR2Client.resolveProductImageUrl(
            raw = "IPHONE12.WEBP",
            accessKeyId = "AKIAEXAMPLEKEY123",
            secretAccessKey = "secretExampleKeyValue456",
            publicBaseUrl = "",
            nowMillis = 1_765_958_400_000L
        )
        assertTrue(presigned12.startsWith("https://c5ff48ab1c7a60aa83c7e1ed3e9d12d8.r2.cloudflarestorage.com/elijah/iphone12.webp?"))
        assertTrue(presigned12.contains("X-Amz-Signature="))

        // Public r2.dev base URL overrides S3 signing cleanly when set (and normalizes case to IPHONE13.jpg / iphone12.webp)
        val publicUrl = com.example.storage.CloudflareR2Client.resolveProductImageUrl(
            raw = "iphone13.jpg",
            accessKeyId = "",
            secretAccessKey = "",
            publicBaseUrl = "https://pub-elijah-demo.r2.dev"
        )
        assertEquals("https://pub-elijah-demo.r2.dev/IPHONE13.jpg", publicUrl)
        val publicUrl12 = com.example.storage.CloudflareR2Client.resolveProductImageUrl(
            raw = "iphone12.webp",
            accessKeyId = "",
            secretAccessKey = "",
            publicBaseUrl = "https://pub-elijah-demo.r2.dev"
        )
        assertEquals("https://pub-elijah-demo.r2.dev/iphone12.webp", publicUrl12)

        // Seller creating a new item with bare keys normalizes to canonical R2 bucket HTTPS URLs
        val customListing = repo.createMarketListing(
            title = "iPhone 13 256GB Starlight",
            description = "Clean unit with box",
            category = "Phones",
            condition = "Like New",
            location = "Kampala",
            priceUgx = 1_950_000.0,
            deliveryFeeUgx = 0.0,
            estimatedDays = "Same-day",
            stock = 2,
            emoji = "📱",
            sellerName = "Elijah",
            sellerHandle = "@elijah",
            sellerPhone = "+256732884216",
            sellerWalletId = GuestLocalStore.GUEST_USER_ID,
            imageUrl = "IPHONE13.jpg"
        ).getOrThrow()
        assertEquals(com.example.storage.CloudflareR2Client.IPHONE_13_S3_URL, customListing.imageUrl)

        val customListing12 = repo.createMarketListing(
            title = "iPhone 12 64GB Blue",
            description = "Clean unit",
            category = "Phones",
            condition = "Like New",
            location = "Kampala",
            priceUgx = 1_350_000.0,
            deliveryFeeUgx = 0.0,
            estimatedDays = "Same-day",
            stock = 3,
            emoji = "📱",
            sellerName = "Elijah",
            sellerHandle = "@elijah",
            sellerPhone = "+256732884216",
            sellerWalletId = GuestLocalStore.GUEST_USER_ID,
            imageUrl = "iphone12.webp"
        ).getOrThrow()
        assertEquals(com.example.storage.CloudflareR2Client.IPHONE_12_S3_URL, customListing12.imageUrl)

        // Pay-first order propagates itemImageUrl into buyer's order receipt
        val order = repo.placePayFirstOrderWithWallet(
            item = iphone12,
            quantity = 1,
            buyerName = "Elijah",
            buyerPhone = "+256732884216",
            deliveryAddress = "Acacia Avenue 22, Kampala",
            deliveryNote = "Call at gate",
            buyerWalletDocId = GuestLocalStore.GUEST_USER_ID
        ).getOrThrow()
        assertEquals(iphone12.imageUrl, order.itemImageUrl)
    }

    @Test
    fun countryDependentFairPricingAndListingGuardrailsWorkAccurately() = runBlocking {
        val uganda = com.example.data.model.CountryCurrencyHelper.findByIso("UG")!!
        val kenya = com.example.data.model.CountryCurrencyHelper.findByIso("KE")!!
        val usa = com.example.data.model.CountryCurrencyHelper.findByIso("US")!!
        val india = com.example.data.model.CountryCurrencyHelper.findByIso("IN")!!

        // Country resolution respects phone dial code and falls back cleanly
        assertEquals(
            "KE",
            com.example.data.model.MarketPricingHelper.resolveUserCountry(
                phoneNumber = "+254712345678",
                deviceCountry = uganda
            ).isoCode
        )
        assertEquals(
            "GB",
            com.example.data.model.MarketPricingHelper.resolveUserCountry(
                savedIsoCode = "GB",
                phoneNumber = "+256732884216",
                deviceCountry = uganda
            ).isoCode
        )

        val store = GuestLocalStore()
        store.applyLoginPhone("0732884216")
        val repo = com.example.data.repository.MarketplaceRepository(
            db = null,
            userId = GuestLocalStore.GUEST_USER_ID,
            isGuestMode = true,
            guestStore = store
        )
        val iphone13 = repo.observeMarketItems().first().first { it.id == "mkt_express_iphone_13" }

        // Country-dependent prices adapt across countries fairly
        val ugPrice = com.example.data.model.MarketPricingHelper.displayUnitPrice(iphone13, uganda)
        val kePrice = com.example.data.model.MarketPricingHelper.displayUnitPrice(iphone13, kenya)
        val usPrice = com.example.data.model.MarketPricingHelper.displayUnitPrice(iphone13, usa)
        val inPrice = com.example.data.model.MarketPricingHelper.displayUnitPrice(iphone13, india)
        assertEquals(iphone13.priceUgx, ugPrice, 0.01)
        assertTrue(kePrice > 10_000.0)
        assertTrue(usPrice in 350.0..500.0)
        assertTrue(inPrice > 25_000.0)

        // Same-country seller listing preserves entered KES amount when viewed in Kenya
        val kenyaPriceUgx = com.example.data.model.CountryCurrencyHelper.convertAmount(45_000.0, "KES", "UGX")
        val kenyaListing = repo.createMarketListing(
            title = "Samsung Galaxy A55 128GB",
            description = "Sealed East Africa warranty",
            category = "Phones",
            condition = "Brand New",
            location = "Nairobi • Westlands",
            priceUgx = kenyaPriceUgx,
            deliveryFeeUgx = 0.0,
            estimatedDays = "Same-day",
            stock = 4,
            emoji = "📱",
            sellerName = "Nairobi Hub",
            sellerHandle = "@nairobi_hub",
            sellerPhone = "+254712345678",
            sellerWalletId = GuestLocalStore.GUEST_USER_ID,
            imageUrl = "IPHONE13.jpg",
            originCountryIso = "KE"
        ).getOrThrow()
        assertEquals("KE", kenyaListing.originCountryIso)
        assertEquals("KES", kenyaListing.originCurrency)
        assertEquals(
            45_000.0,
            com.example.data.model.MarketPricingHelper.displayUnitPrice(kenyaListing, kenya),
            50.0
        )

        // Absurdly overpriced listing is blocked by fair price guardrails
        val overpricedUsd = 9_500.0 // Way above fair Phones cap in US
        val unfairAssessment = com.example.data.model.MarketPricingHelper.assessListingPrice(
            enteredLocalPrice = overpricedUsd,
            enteredLocalDeliveryFee = 0.0,
            category = "Phones",
            condition = "Brand New",
            country = usa
        )
        assertEquals(com.example.data.model.FairPriceVerdict.OVERPRICED_BLOCKED, unfairAssessment.verdict)
        assertFalse(unfairAssessment.isAllowedToPublish)

        val blockedListing = repo.createMarketListing(
            title = "Overpriced Sneakers",
            description = "Way too expensive",
            category = "Fashion",
            condition = "Brand New",
            location = "Kampala",
            priceUgx = 5_000_000.0,
            deliveryFeeUgx = 0.0,
            estimatedDays = "1-2 days",
            stock = 2,
            emoji = "👟",
            sellerName = "Seller",
            sellerHandle = "@seller",
            sellerPhone = "+256700000000",
            sellerWalletId = GuestLocalStore.GUEST_USER_ID,
            originCountryIso = "UG"
        )
        assertTrue(blockedListing.isFailure)

        // Buying iPhone 13 from Kenya charges exact Kenya country-adjusted UGX equivalent
        val expectedKeOrderUgx = com.example.data.model.MarketPricingHelper.countryAdjustedUgx(
            baseUgx = iphone13.priceUgx,
            originCountryIso = iphone13.originCountryIso,
            viewerCountry = kenya
        )
        val keOrder = repo.placePayFirstOrderWithWallet(
            item = iphone13,
            quantity = 1,
            buyerName = "Elijah",
            buyerPhone = "+254712345678",
            deliveryAddress = "Kilimani Rd 10, Nairobi",
            deliveryNote = "",
            buyerWalletDocId = GuestLocalStore.GUEST_USER_ID,
            viewerCountryIso = "KE"
        ).getOrThrow()
        assertEquals(expectedKeOrderUgx, keOrder.unitPriceUgx, 0.01)
    }

    @Test
    fun allCategoriesHaveStarterItemsAndEditListingEnforcesOwnershipAndFairPrice() = runBlocking {
        val store = GuestLocalStore()
        store.applyLoginPhone("0732884216")
        val repo = com.example.data.repository.MarketplaceRepository(
            db = null,
            userId = GuestLocalStore.GUEST_USER_ID,
            isGuestMode = true,
            guestStore = store
        )

        val starterItems = repo.observeMarketItems().first()
        val expectedCategories = com.example.data.model.ElijahMarketCatalog.categories.filter { it != "All" }
        expectedCategories.forEach { cat ->
            assertTrue(
                "Expected starter item in category $cat",
                starterItems.any { it.category.equals(cat, ignoreCase = true) && it.isAvailable }
            )
        }

        val created = repo.createMarketListing(
            title = "Shea & Vitamin C Bundle",
            description = "Fresh batch",
            category = "Beauty",
            condition = "Brand New",
            location = "Kampala • Ntinda",
            priceUgx = 58_000.0,
            deliveryFeeUgx = 0.0,
            estimatedDays = "Same-day",
            stock = 4,
            emoji = "✨",
            sellerName = "Elijah",
            sellerHandle = "@elijah",
            sellerPhone = "+256732884216",
            sellerWalletId = GuestLocalStore.GUEST_USER_ID,
            imageUrl = "IPHONE13.jpg",
            originCountryIso = "UG"
        ).getOrThrow()

        // Valid owner edit updates title, price, and stock cleanly
        val edited = repo.editMarketListing(
            item = created,
            title = "Shea & Vitamin C Glow Pack",
            description = "Updated fresh batch",
            category = "Beauty",
            condition = "Brand New",
            location = "Kampala • Kololo",
            priceUgx = 64_000.0,
            deliveryFeeUgx = 0.0,
            estimatedDays = "1-2 days",
            stock = 9,
            emoji = "✨",
            keepExistingBase64 = false,
            imageUrl = "iphone12.webp",
            originCountryIso = "UG"
        ).getOrThrow()
        assertEquals("Shea & Vitamin C Glow Pack", edited.title)
        assertEquals(64_000.0, edited.priceUgx, 0.01)
        assertEquals(9, edited.stock)
        assertEquals(com.example.storage.CloudflareR2Client.IPHONE_12_S3_URL, edited.imageUrl)

        // Overpriced Beauty edit (> hardCeiling) is rejected
        val overpricedEdit = repo.editMarketListing(
            item = edited,
            title = edited.title,
            description = edited.description,
            category = "Beauty",
            condition = "Brand New",
            location = edited.location,
            priceUgx = 4_500_000.0,
            deliveryFeeUgx = 0.0,
            estimatedDays = "1-2 days",
            stock = 5,
            emoji = "✨"
        )
        assertTrue(overpricedEdit.isFailure)

        // Non-owner edit is strictly rejected
        val nonOwnerEdit = repo.editMarketListing(
            item = edited.copy(sellerUid = "someone_else"),
            title = "Hijacked",
            description = "No",
            category = "Beauty",
            condition = "Brand New",
            location = "Kampala",
            priceUgx = 60_000.0,
            deliveryFeeUgx = 0.0,
            estimatedDays = "1-2 days",
            stock = 3,
            emoji = "✨"
        )
        assertTrue(nonOwnerEdit.isFailure)
    }

    @Test
    fun registeredPhoneMatchesCanonicalFormatsAndBlocksMismatchedMarketPayments() = runBlocking {
        // Equivalent local/E.164/spaced formats match
        assertTrue(com.example.auth.PhoneLoginHelper.matchesRegisteredPhone("+256732884216", "0732884216"))
        assertTrue(com.example.auth.PhoneLoginHelper.matchesRegisteredPhone("0732884216", "+256 732 884 216"))
        assertTrue(com.example.auth.PhoneLoginHelper.matchesRegisteredPhone("+254712345678", "0712345678"))

        // Different or missing numbers are rejected
        assertFalse(com.example.auth.PhoneLoginHelper.matchesRegisteredPhone("+256732884216", "+256700112233"))
        assertFalse(com.example.auth.PhoneLoginHelper.matchesRegisteredPhone("", "0732884216"))
        assertFalse(com.example.auth.PhoneLoginHelper.matchesRegisteredPhone("+256732884216", ""))

        val store = GuestLocalStore()
        store.applyLoginPhone("+256732884216")
        val repo = com.example.data.repository.MarketplaceRepository(
            db = null,
            userId = GuestLocalStore.GUEST_USER_ID,
            isGuestMode = true,
            guestStore = store
        )
        val item = repo.observeMarketItems().first().first()

        // Blank registered phone fails before any network call
        val missingReg = repo.placePayFirstOrderWithMobileMoney(
            item = item,
            quantity = 1,
            buyerName = "Elijah",
            buyerEmail = "elijah@example.com",
            paymentPhone = "+256732884216",
            deliveryAddress = "Plot 10 Acacia Ave",
            deliveryNote = "",
            registeredPhone = ""
        )
        assertTrue(missingReg.isFailure)
        assertTrue(missingReg.exceptionOrNull()?.message.orEmpty().contains("Profile", ignoreCase = true))

        // Different payment phone fails before any network call
        val mismatch = repo.placePayFirstOrderWithMobileMoney(
            item = item,
            quantity = 1,
            buyerName = "Elijah",
            buyerEmail = "elijah@example.com",
            paymentPhone = "+256700999888",
            deliveryAddress = "Plot 10 Acacia Ave",
            deliveryNote = "",
            registeredPhone = "+256732884216"
        )
        assertTrue(mismatch.isFailure)
        assertTrue(mismatch.exceptionOrNull()?.message.orEmpty().contains("registered phone", ignoreCase = true))
    }

    @Test
    fun phoneFormattingAndFormattedPhoneTransfersWorkEndToEnd() = runBlocking {
        // Canonical E.164 normalization handles every common input form
        assertEquals("+256732884216", com.example.auth.PhoneLoginHelper.toE164Phone("732884216", "256"))
        assertEquals("+256732884216", com.example.auth.PhoneLoginHelper.toE164Phone("0732884216", "256"))
        assertEquals("+256732884216", com.example.auth.PhoneLoginHelper.toE164Phone("+2560732884216", "256"))
        assertEquals("+256732884216", com.example.auth.PhoneLoginHelper.toE164Phone("256732884216", "256"))
        assertEquals("+256732884216", com.example.auth.PhoneLoginHelper.toE164Phone("00256732884216", "256"))
        assertEquals("+256732884216", com.example.auth.PhoneLoginHelper.toE164Phone("+256 732 884 216", "256"))
        assertEquals("+254712345678", com.example.auth.PhoneLoginHelper.toE164Phone("0712345678", "254"))
        assertEquals("+256732884216", com.example.auth.PhoneLoginHelper.toE164Phone("+256732884216", "254"))

        // Display formatting produces readable international strings
        assertEquals("+256 732 884 216", com.example.auth.PhoneLoginHelper.formatPhoneDisplay("0732884216", "256"))
        assertEquals("+256 732 884 216", com.example.auth.PhoneLoginHelper.formatPhoneDisplay("732884216", "256"))
        assertEquals("+254 712 345 678", com.example.auth.PhoneLoginHelper.formatPhoneDisplay("0712345678", "254"))

        // OBPay formatter delegates cleanly to PhoneLoginHelper
        assertEquals(
            com.example.auth.PhoneLoginHelper.toE164Phone("0732884216", "256"),
            com.example.payments.ObPayClient.toInternationalPhone("0732884216", "256")
        )
        assertEquals(
            com.example.auth.PhoneLoginHelper.toE164Phone("0712345678", "254"),
            com.example.payments.ObPayClient.toInternationalPhone("0712345678", "254")
        )

        // Login phone stored in GuestLocalStore is canonical E.164
        val store = GuestLocalStore()
        store.applyLoginPhone("0701234567", "UGX")
        assertEquals("+256701234567", store.observeMyLookupPhone().first())
        val myWalletId = GuestLocalStore.GUEST_USER_ID
        store.requestTreasuryDisbursement(myWalletId, 100.0, "Test balance").getOrThrow()

        // Non-owner guest cannot see or probe the VIP UGX wallet
        val nonOwnerPeople = store.observePeople().first()
        assertFalse(
            "Non-owner should not see VIP UGX wallet ID",
            nonOwnerPeople.any { it.id == VibeReelRepository.VIP_UGX_ACCOUNT_ID }
        )
        assertFalse(
            "Non-owner should not see VIP UGX account number",
            nonOwnerPeople.any { it.accountNumber == VibeReelRepository.VIP_UGX_ACCOUNT_NUMBER }
        )
        val formattedTargets = listOf("+256 732 884 216", "+256732884216", "256732884216", "0732884216", "732884216")
        for (target in formattedTargets) {
            assertTrue(
                "Expected formatted phone '$target' to match canonical VIP phone",
                com.example.auth.PhoneLoginHelper.matchesRegisteredPhone(VibeReelRepository.VIP_UGX_ACCOUNT_NUMBER, target)
            )
            val res = store.transferByAccountId(myWalletId, target, 1.0, "Test $target")
            assertTrue("Expected non-owner transfer probe to '$target' to fail", res.isFailure)
        }

        // Verified VIP owner phone login reveals the VIP UGX wallet exclusively to the owner
        store.applyLoginPhone("+256732884216", "UGX")
        val ownerPeople = store.observePeople().first()
        assertTrue(
            "VIP owner should see VIP UGX wallet",
            ownerPeople.any { it.id == VibeReelRepository.VIP_UGX_ACCOUNT_ID && it.isOwner }
        )
    }

    @Test
    fun starterMarketItemsSatisfyFirestoreCreateRules() {
        val idRegex = Regex("^mkt_express_[a-zA-Z0-9_]+$")
        val httpsRegex = Regex("^https://.*")
        val validConditions = setOf("Brand New", "Like New", "Verified Used")
        val items = com.example.data.model.ElijahMarketCatalog.starterItems(1_700_000_000_000L)
        assertTrue(items.isNotEmpty())
        for (item in items) {
            assertTrue("Bad id: ${item.id}", idRegex.matches(item.id))
            assertEquals("ELIJAH_MARKET_HUB", item.sellerUid)
            assertEquals("elijah_treasury", item.sellerWalletId)
            assertTrue("soldCount must be 0 on create for ${item.id}", item.soldCount == 0)
            assertEquals("ACTIVE", item.status)
            assertTrue("title length invalid for ${item.id}", item.title.length in 2..100)
            assertTrue("description length invalid for ${item.id}", item.description.length <= 500)
            assertTrue("category length invalid for ${item.id}", item.category.length in 1..40)
            assertTrue("invalid condition for ${item.id}", item.condition in validConditions)
            assertTrue("location length invalid for ${item.id}", item.location.length in 1..80)
            assertTrue("priceUgx out of range for ${item.id}", item.priceUgx in 1_000.0..500_000_000.0)
            assertTrue("deliveryFeeUgx out of range for ${item.id}", item.deliveryFeeUgx in 0.0..5_000_000.0)
            assertTrue("stock out of range for ${item.id}", item.stock in 1..9999)
            if (item.imageUrl.isNotBlank()) {
                assertTrue("imageUrl too long for ${item.id}", item.imageUrl.length <= 500)
                assertTrue("imageUrl must be https for ${item.id}", httpsRegex.matches(item.imageUrl))
            }
        }
    }

    @Test
    fun missingLocalFileUriHelperDetectsAbsentFilesAndAllowsRemoteOrExistingFiles() {
        val missingFileUri = "file:///data/user/0/com.aistudio.vibereel.xqtvmw/files/reels/reel_nonexistent_test.mp4"
        val missingBarePath = "/data/user/0/com.aistudio.vibereel.xqtvmw/files/reels/reel_nonexistent_test.mp4"
        assertTrue(com.example.ui.components.isMissingLocalFileUri(missingFileUri))
        assertTrue(com.example.ui.components.isMissingLocalFileUri(missingBarePath))
        assertFalse(com.example.ui.components.isMissingLocalFileUri("https://interactive-examples.mdn.mozilla.net/media/cc0-videos/flower.mp4"))
        assertFalse(com.example.ui.components.isMissingLocalFileUri("android.resource://com.aistudio.vibereel.xqtvmw/12345"))

        val temp = java.io.File.createTempFile("reel_exists_test_", ".mp4")
        try {
            // Empty file is treated as missing/unplayable
            assertTrue(com.example.ui.components.isMissingLocalFileUri(temp.toURI().toString()))
            temp.writeBytes(byteArrayOf(0, 1, 2, 3))
            assertFalse(com.example.ui.components.isMissingLocalFileUri(temp.toURI().toString()))
            assertFalse(com.example.ui.components.isMissingLocalFileUri(temp.absolutePath))
        } finally {
            temp.delete()
        }
    }

    @Test
    fun imageUploadHelperAndImagePostsWorkEndToEnd() = runBlocking {
        val sampleDataUrl = "data:image/jpeg;base64,/9j/4AAQSkZJRgABAQ=="
        assertTrue(com.example.data.repository.ImageUploadHelper.isDataImageUrl(sampleDataUrl))
        assertFalse(com.example.data.repository.ImageUploadHelper.isDataImageUrl("https://example.com/a.jpg"))
        assertTrue(com.example.data.repository.ImageUploadHelper.isRemoteHttpsUrl("https://example.com/a.jpg"))
        assertEquals("/9j/4AAQSkZJRgABAQ==", com.example.data.repository.ImageUploadHelper.stripDataUrlPrefix(sampleDataUrl))
        assertEquals(sampleDataUrl, com.example.data.repository.ImageUploadHelper.sanitizeEmbeddedAvatar(sampleDataUrl))

        val hugeDataUrl = "data:image/jpeg;base64," + "A".repeat(com.example.data.repository.ImageUploadHelper.AVATAR_MAX_BASE64_CHARS + 500)
        assertEquals(null, com.example.data.repository.ImageUploadHelper.sanitizeEmbeddedAvatar(hugeDataUrl))

        val store = GuestLocalStore()
        store.updateUserAvatar(sampleDataUrl).getOrThrow()
        assertEquals(sampleDataUrl, store.observeUserProfile().first()?.avatarUrl)

        val imagePostId = store.publishReel(
            videoUrl = "",
            caption = "My uploaded photo",
            soundTitle = "Original Sound",
            hashtags = listOf("#photo"),
            accentColorHex = "#00F0FF",
            visibility = "public",
            profile = store.observeUserProfile().first(),
            mediaType = "IMAGE",
            imageDataBase64 = "/9j/4AAQSkZJRgABAQ=="
        ).getOrThrow()

        val published = store.observePublicReels().first().first { it.id == imagePostId }
        assertTrue(published.isImagePost)
        assertEquals("IMAGE", published.mediaType)
        assertEquals("", published.videoUrl)
        assertEquals("/9j/4AAQSkZJRgABAQ==", published.resolvedImageSource)
        assertEquals(sampleDataUrl, published.creatorAvatarUrl)

        store.updateUserAvatar("").getOrThrow()
        assertEquals(null, store.observeUserProfile().first()?.avatarUrl)
    }

    @Test
    fun sellerShopStatsAndFiltersTrackInventoryAndOrdersAccurately() {
        val activeHealthy = MarketItem(
            id = "p1", sellerUid = "seller_1", title = "Samsung Galaxy A55",
            category = "Phones", location = "Kampala", priceUgx = 1_200_000.0,
            stock = 10, soldCount = 2, status = "ACTIVE"
        )
        val activeLow = MarketItem(
            id = "p2", sellerUid = "seller_1", title = "Studio Condenser Mic",
            category = "Studio", location = "Entebbe", priceUgx = 200_000.0,
            stock = 2, soldCount = 3, status = "ACTIVE"
        )
        val paused = MarketItem(
            id = "p3", sellerUid = "seller_1", title = "Leather Sneakers",
            category = "Fashion", location = "Kampala", priceUgx = 150_000.0,
            stock = 5, soldCount = 1, status = "PAUSED"
        )
        val soldOut = MarketItem(
            id = "p4", sellerUid = "seller_1", title = "Solar Power Bank",
            category = "Home", location = "Mbarara", priceUgx = 100_000.0,
            stock = 0, soldCount = 4, status = "SOLD_OUT"
        )
        val listings = listOf(activeHealthy, activeLow, paused, soldOut)

        val orders = listOf(
            MarketOrder(id = "o1", sellerUid = "seller_1", paymentStatus = "AWAITING_PIN", deliveryStatus = "AWAITING_PAYMENT", totalUgx = 200_000.0),
            MarketOrder(id = "o2", sellerUid = "seller_1", paymentStatus = "PAID", deliveryStatus = "PAID_CONFIRMED", totalUgx = 1_205_000.0),
            MarketOrder(id = "o3", sellerUid = "seller_1", paymentStatus = "PAID", deliveryStatus = "PACKED", totalUgx = 205_000.0),
            MarketOrder(id = "o4", sellerUid = "seller_1", paymentStatus = "PAID", deliveryStatus = "IN_TRANSIT", totalUgx = 155_000.0),
            MarketOrder(id = "o5", sellerUid = "seller_1", paymentStatus = "PAID", deliveryStatus = "DELIVERED", totalUgx = 400_000.0)
        )

        val stats = MarketPricingHelper.computeSellerShopStats(listings, orders)
        assertEquals(4, stats.totalProducts)
        assertEquals(2, stats.activeCount)
        assertEquals(1, stats.lowStockCount)
        assertEquals(1, stats.pausedCount)
        assertEquals(1, stats.soldOutCount)
        assertEquals(17, stats.totalStockUnits)
        assertEquals(10, stats.totalUnitsSold)
        // Catalog revenue = 2*1.2M + 3*200k + 1*150k + 4*100k = 3,550,000 > paid orders 1,965,000
        assertEquals(3_550_000.0, stats.grossRevenueUgx, 0.01)
        assertEquals(5, stats.totalOrders)
        assertEquals(1, stats.awaitingPaymentOrders)
        assertEquals(2, stats.toShipOrders)
        assertEquals(1, stats.inTransitOrders)
        assertEquals(1, stats.deliveredOrders)

        assertEquals(listOf("p1", "p2"), MarketPricingHelper.filterSellerListings(listings, com.example.data.model.SellerProductFilter.ACTIVE).map { it.id })
        assertEquals(listOf("p2"), MarketPricingHelper.filterSellerListings(listings, com.example.data.model.SellerProductFilter.LOW_STOCK).map { it.id })
        assertEquals(listOf("p3"), MarketPricingHelper.filterSellerListings(listings, com.example.data.model.SellerProductFilter.PAUSED).map { it.id })
        assertEquals(listOf("p4"), MarketPricingHelper.filterSellerListings(listings, com.example.data.model.SellerProductFilter.SOLD_OUT).map { it.id })
        assertEquals(listOf("p2"), MarketPricingHelper.filterSellerListings(listings, com.example.data.model.SellerProductFilter.ALL, "entebbe").map { it.id })
    }

    @Test
    fun sellerCanUploadEditRestockPauseAndDeleteProducts() = runBlocking {
        val repo = MarketplaceRepository(
            db = null,
            userId = GuestLocalStore.GUEST_USER_ID,
            isGuestMode = true,
            guestStore = GuestLocalStore()
        )

        val created = repo.createMarketListing(
            title = "Wireless Studio Earbuds",
            description = "Sealed box with charging case",
            category = "Electronics",
            condition = "Brand New",
            location = "Kampala",
            priceUgx = 180_000.0,
            deliveryFeeUgx = 5_000.0,
            estimatedDays = "1-2 days",
            stock = 4,
            emoji = "🎧",
            sellerName = "Client Seller",
            sellerHandle = "@client_seller",
            sellerPhone = "+256732884216",
            sellerWalletId = GuestLocalStore.GUEST_USER_ID,
            imageUrl = "https://example.com/earbuds.jpg",
            originCountryIso = "UG"
        ).getOrThrow()

        assertEquals("ACTIVE", created.status)
        assertEquals(4, created.stock)
        assertEquals(0, created.soldCount)
        assertEquals("https://example.com/earbuds.jpg", created.imageUrl)

        val edited = repo.editMarketListing(
            item = created,
            title = "Wireless Studio Earbuds Pro",
            description = "Updated description",
            category = "Electronics",
            condition = "Brand New",
            location = "Kampala",
            priceUgx = 195_000.0,
            deliveryFeeUgx = 0.0,
            estimatedDays = "Same-day",
            stock = 2,
            emoji = "🎧",
            imageUrl = created.imageUrl,
            originCountryIso = "UG"
        ).getOrThrow()

        assertEquals("Wireless Studio Earbuds Pro", edited.title)
        assertEquals(2, edited.stock)
        assertTrue(MarketPricingHelper.isLowStock(edited))

        // Pause -> Resume -> Stock 0 auto-SOLD_OUT -> Restock back to ACTIVE
        repo.updateListingStockOrStatus(edited, 2, "PAUSED").getOrThrow()
        assertEquals("PAUSED", repo.observeMarketItems().first().first { it.id == created.id }.status)

        repo.updateListingStockOrStatus(edited, 0, "ACTIVE").getOrThrow()
        val soldOutItem = repo.observeMarketItems().first().first { it.id == created.id }
        assertEquals("SOLD_OUT", soldOutItem.status)
        assertEquals(0, soldOutItem.stock)

        repo.updateListingStockOrStatus(soldOutItem, 8, "ACTIVE").getOrThrow()
        val restockedItem = repo.observeMarketItems().first().first { it.id == created.id }
        assertEquals("ACTIVE", restockedItem.status)
        assertEquals(8, restockedItem.stock)

        repo.deleteMarketListing(created.id).getOrThrow()
        assertTrue(repo.observeMarketItems().first().none { it.id == created.id })
    }

    @Test
    fun sellerProductSortingOrdersByNewestTopSellersLowStockAndHighestPrice() {
        val newest = MarketItem(
            id = "p_new",
            title = "New Watch",
            category = "Fashion",
            priceUgx = 90_000.0,
            stock = 10,
            soldCount = 1,
            createdAt = 100L,
            updatedAt = 300L
        )
        val topSeller = MarketItem(
            id = "p_top",
            title = "Best Phone",
            category = "Phones",
            priceUgx = 500_000.0,
            stock = 5,
            soldCount = 12,
            createdAt = 200L,
            updatedAt = 200L
        )
        val lowStock = MarketItem(
            id = "p_low",
            title = "Last Laptop",
            category = "Electronics",
            priceUgx = 1_200_000.0,
            stock = 1,
            soldCount = 4,
            createdAt = 150L,
            updatedAt = 150L
        )
        val all = listOf(newest, topSeller, lowStock)

        assertEquals(
            listOf("p_new", "p_top", "p_low"),
            MarketPricingHelper.filterSellerListings(
                all,
                com.example.data.model.SellerProductFilter.ALL,
                "",
                com.example.data.model.SellerProductSort.NEWEST
            ).map { it.id }
        )
        assertEquals(
            listOf("p_top", "p_low", "p_new"),
            MarketPricingHelper.filterSellerListings(
                all,
                com.example.data.model.SellerProductFilter.ALL,
                "",
                com.example.data.model.SellerProductSort.TOP_SELLERS
            ).map { it.id }
        )
        assertEquals(
            listOf("p_low", "p_top", "p_new"),
            MarketPricingHelper.filterSellerListings(
                all,
                com.example.data.model.SellerProductFilter.ALL,
                "",
                com.example.data.model.SellerProductSort.LOW_STOCK
            ).map { it.id }
        )
        assertEquals(
            listOf("p_low", "p_top", "p_new"),
            MarketPricingHelper.filterSellerListings(
                all,
                com.example.data.model.SellerProductFilter.ALL,
                "",
                com.example.data.model.SellerProductSort.HIGHEST_PRICE
            ).map { it.id }
        )
    }

    @Test
    fun marketplaceHidesSellerIdentityAndSendsChangeNotifications() = runBlocking {
        val store = GuestLocalStore()
        store.applyLoginPhone("+256732884216")
        val repo = MarketplaceRepository(
            db = null,
            userId = GuestLocalStore.GUEST_USER_ID,
            isGuestMode = true,
            guestStore = store
        )

        val initialNotifIds = store.observeNotifications().first().map { it.id }.toSet()
        val secretSellerName = "PrivateHostPerson"
        val created = repo.createMarketListing(
            title = "Studio Condenser Mic",
            description = "Crystal clear audio",
            category = "Electronics",
            condition = "Brand New",
            location = "Kampala",
            priceUgx = 180_000.0,
            deliveryFeeUgx = 0.0,
            estimatedDays = "Same-day",
            stock = 5,
            emoji = "🎙️",
            sellerName = secretSellerName,
            sellerHandle = "@secret_host",
            sellerPhone = "+256700112233",
            sellerWalletId = GuestLocalStore.GUEST_USER_ID,
            originCountryIso = "UG"
        ).getOrThrow()

        val edited = repo.editMarketListing(
            item = created,
            title = "Studio Condenser Mic Pro",
            description = "Includes pop filter",
            category = "Electronics",
            condition = "Brand New",
            location = "Kampala",
            priceUgx = 190_000.0,
            deliveryFeeUgx = 0.0,
            estimatedDays = "Same-day",
            stock = 3,
            emoji = "🎙️",
            imageUrl = created.imageUrl,
            originCountryIso = "UG"
        ).getOrThrow()

        repo.updateListingStockOrStatus(edited, 2, "PAUSED").getOrThrow()
        repo.deleteMarketListing(created.id).getOrThrow()

        val starterItem = repo.observeMarketItems().first().first()
        repo.placePayFirstOrderWithWallet(
            item = starterItem,
            quantity = 1,
            buyerName = "Buyer One",
            buyerPhone = "+256732884216",
            deliveryAddress = "Plot 12 Acacia Ave",
            deliveryNote = "",
            buyerWalletDocId = GuestLocalStore.GUEST_USER_ID
        ).getOrThrow()

        val marketNotifs = store.observeNotifications().first().filterNot { it.id in initialNotifIds }
        val titles = marketNotifs.map { it.title }
        assertTrue(titles.contains("Product Listed"))
        assertTrue(titles.contains("Product Updated"))
        assertTrue(titles.contains("Inventory Updated"))
        assertTrue(titles.contains("Product Removed"))
        assertTrue(titles.contains("Order Confirmed"))

        // Buyer-facing notifications always use neutral sender identity
        assertTrue(marketNotifs.all { it.senderName == "ZR AH Market" })
        assertTrue(marketNotifs.none { it.senderName.contains(secretSellerName, ignoreCase = true) })
        assertTrue(marketNotifs.none { it.body.contains(secretSellerName, ignoreCase = true) })

        // Guest ledger receipt hides seller personal name
        val orderTx = store.observeTransactions().first().first()
        assertEquals("Verified Seller", orderTx.toName)
    }

    @Test
    fun guestDefaultsCleanedAndObPayTracksUsdExplicitly() = runBlocking {
        val store = GuestLocalStore()
        val profile = store.observeUserProfile().first()!!
        val wallets = store.observePeople().first()
        val lookup = store.observeUserLookup().first()

        assertFalse(profile.handle.contains("elijah_guest", ignoreCase = true))
        assertTrue(wallets.none { it.handle.contains("elijah_guest", ignoreCase = true) })
        assertTrue(wallets.none { it.accountNumber == "0710884216" || it.accountNumber == "0710884215" })
        assertTrue(lookup.none { it.handle.contains("elijah_guest", ignoreCase = true) })
        assertTrue(lookup.none { it.accountNumber == "0710884216" || it.accountNumber == "0710884215" })

        org.junit.Assert.assertNull(
            com.example.payments.ObPayClient.validateInputs(
                phone = "15551234567",
                amount = 50.0,
                customerName = "Test Sender",
                customerEmail = "sender@elijah.app",
                reference = "ELJ-USD-OK",
                currency = "USD"
            )
        )
        val usdOverCap = com.example.payments.ObPayClient.validateInputs(
            phone = "15551234567",
            amount = 500_000.0,
            customerName = "Test Sender",
            customerEmail = "sender@elijah.app",
            reference = "ELJ-USD-HIGH",
            currency = "USD"
        )
        assertNotNull(usdOverCap)
        assertTrue(usdOverCap!!.contains("USD") || usdOverCap.contains("$"))

        val beforeBalance = store.observeBankAccount().first()!!.balance
        store.recordObPayCollection(
            phone = "+15551234567",
            amount = 10.0,
            reference = "ELJ-USD-CREDIT",
            gatewayStatus = "SUCCESSFUL",
            gatewayMessage = "Confirmed",
            isConfirmedSettled = true,
            purpose = com.example.payments.ObPayPurpose.WALLET_TOPUP,
            targetLabel = "My Wallet",
            currency = "USD"
        ).getOrThrow()
        val afterBalance = store.observeBankAccount().first()!!.balance
        assertEquals(beforeBalance + 10.0, afterBalance, 0.01)
        val usdTx = store.observeTransactions().first().first()
        assertTrue(usdTx.subtitle.contains("USD"))
    }
}




