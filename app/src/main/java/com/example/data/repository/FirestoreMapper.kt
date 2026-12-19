package com.example.data.repository

import com.example.data.model.AdCampaign
import com.example.data.model.AppNotification
import com.example.data.model.BankAccount
import com.example.data.model.BankTransaction
import com.example.data.model.ChatConversation
import com.example.data.model.ChatMessage
import com.example.data.model.LibraryVideoClip
import com.example.data.model.LoanRecord
import com.example.data.model.NotificationType
import com.example.data.model.PersonAccount
import com.example.data.model.Reel
import com.example.data.model.ReelComment
import com.example.data.model.SavedMoleculeRecord
import com.example.data.model.SavingsVault
import com.example.data.model.SoundTrack
import com.example.data.model.StudioCatalogConfig
import com.example.data.model.TechProjectRecord
import com.example.data.model.TechProjectType
import com.example.data.model.TransactionCategory
import com.example.data.model.UserProfile
import com.example.data.model.VibeReelCatalog
import com.example.science.ChemElementSpec
import com.example.science.MoleculeAtom
import com.example.science.MoleculeBond
import com.example.science.MoleculeGraph
import com.example.studio.ArchitectureRoom
import com.example.studio.CreativeStudioCatalog
import com.example.studio.StudioExportRecord
import com.example.studio.StudioToolId
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.DocumentSnapshot.ServerTimestampBehavior

internal object FirestoreMapper {

    private fun DocumentSnapshot.millis(field: String): Long {
        val ts: Timestamp? = getTimestamp(field, ServerTimestampBehavior.ESTIMATE)
        if (ts != null) return ts.toDate().time
        val raw = get(field)
        return (raw as? Number)?.toLong() ?: System.currentTimeMillis()
    }

    private fun DocumentSnapshot.doubleVal(field: String, default: Double = 0.0): Double {
        return (get(field) as? Number)?.toDouble() ?: default
    }

    private fun DocumentSnapshot.longVal(field: String, default: Long = 0L): Long {
        return (get(field) as? Number)?.toLong() ?: default
    }

    private fun DocumentSnapshot.intVal(field: String, default: Int = 0): Int {
        return (get(field) as? Number)?.toInt() ?: default
    }

    private fun sanitizeBrand(raw: String): String {
        if (!raw.contains("elijah", ignoreCase = true) &&
            !raw.contains("nabimanya", ignoreCase = true) &&
            !raw.contains("robert", ignoreCase = true) &&
            !raw.contains("treasury", ignoreCase = true) &&
            !raw.contains("0700000001")
        ) return raw
        return raw
            .replace(Regex("VIP Founder\\s*•\\s*Elijah\\s+Nabimanya\\s+Robert", RegexOption.IGNORE_CASE), "VIP Founder")
            .replace(Regex("Elijah\\s+Nabimanya\\s+Robert", RegexOption.IGNORE_CASE), "VIP Member")
            .replace(Regex("Exclusive VIP allocation from (?:Elijah\\s+)?Central Treasury(?:\\s+ID\\s*0700000001)?", RegexOption.IGNORE_CASE), "Exclusive VIP starting balance")
            .replace(Regex("Elijah\\s+Central\\s+Treasury", RegexOption.IGNORE_CASE), "Platform Settlement")
            .replace(Regex("Central\\s+Treasury", RegexOption.IGNORE_CASE), "Platform Settlement")
            .replace(Regex("Platform\\s+Treasury", RegexOption.IGNORE_CASE), "Platform Settlement")
            .replace(Regex("Treasury\\s+Welcome\\s+Disbursement", RegexOption.IGNORE_CASE), "Welcome Credit")
            .replace(Regex("Treasury\\s+Disbursement", RegexOption.IGNORE_CASE), "Account Credit")
            .replace(Regex("\\s*\\(Treasury\\)", RegexOption.IGNORE_CASE), "")
            .replace(Regex("Disbursed from Treasury[^\\n]*", RegexOption.IGNORE_CASE), "Account credit settled")
            .replace(Regex("Funded (?:by|from) (?:Elijah\\s+)?(?:Central\\s+)?Treasury[^\\n]*", RegexOption.IGNORE_CASE), "Platform funded")
            .replace(Regex("Settled to Treasury", RegexOption.IGNORE_CASE), "Service settlement")
            .replace(Regex("Treasury", RegexOption.IGNORE_CASE), "Settlement")
            .replace(Regex("0700000001"), "SYSTEM")
            .replace(Regex("Elijah\\s+Studio\\s+Pro\\s+Suite", RegexOption.IGNORE_CASE), "Studio Pro Suite")
            .replace(Regex("Elijah\\s+Studio\\s+Loft", RegexOption.IGNORE_CASE), "Studio Loft")
            .replace(Regex("Elijah\\s+Films", RegexOption.IGNORE_CASE), "Studio Films")
            .replace(Regex("Elijah\\s+Creator\\s+Fund", RegexOption.IGNORE_CASE), "Creator Fund")
            .replace(Regex("Elijah\\s+Creator", RegexOption.IGNORE_CASE), "Creator")
            .replace(Regex("Elijah\\s+Checking", RegexOption.IGNORE_CASE), "Checking")
            .replace(Regex("Elijah\\s+Credit", RegexOption.IGNORE_CASE), "Elijah Credit")
            .replace(Regex("Elijah\\s+Ads", RegexOption.IGNORE_CASE), "Elijah Ads")
            .replace(Regex("Elijah\\s+ID", RegexOption.IGNORE_CASE), "Account ID")
            .replace(Regex("Elijah\\s+Account\\s+ID", RegexOption.IGNORE_CASE), "Account ID")
            .replace(Regex("@elijah_treasury", RegexOption.IGNORE_CASE), "@platform")
            .replace(Regex("@elijah_studio", RegexOption.IGNORE_CASE), "@studio_films")
            .replace(Regex("@elijah_creator", RegexOption.IGNORE_CASE), "@elijah_creator")
            .replace(Regex("@elijah", RegexOption.IGNORE_CASE), "@elijah")
            .replace(Regex("#elijah", RegexOption.IGNORE_CASE), "#elijah")
            .replace(Regex("Elijah", RegexOption.IGNORE_CASE), "Elijah")
    }

    fun toUserProfile(doc: DocumentSnapshot): UserProfile? {
        if (!doc.exists()) return null
        return UserProfile(
            id = doc.id,
            userId = doc.getString("userId") ?: doc.id,
            handle = sanitizeBrand(doc.getString("handle") ?: "@elijah_creator"),
            displayName = sanitizeBrand(doc.getString("displayName") ?: "Creator"),
            bio = sanitizeBrand(doc.getString("bio") ?: ""),
            avatarUrl = doc.getString("avatarUrl"),
            followersCount = doc.longVal("followersCount", 0L),
            followingCount = doc.longVal("followingCount", 0L),
            totalLikesCount = doc.longVal("totalLikesCount", 0L),
            labAccessTier = doc.getString("labAccessTier") ?: "NONE",
            labAccessExpiresAt = doc.longVal("labAccessExpiresAt", 0L),
            createdAt = doc.millis("createdAt"),
            updatedAt = doc.millis("updatedAt")
        )
    }

    fun toReel(doc: DocumentSnapshot): Reel? {
        if (!doc.exists()) return null
        val tags = (doc.get("hashtags") as? List<*>)
            ?.mapNotNull { it as? String }
            ?.map { sanitizeBrand(it) }
            ?: emptyList()
        val rawMediaType = doc.getString("mediaType")?.uppercase().orEmpty()
        val rawImageData = doc.getString("imageDataBase64").orEmpty()
        val rawVideoUrl = doc.getString("videoUrl").orEmpty()
        val isImage = rawMediaType == "IMAGE" || rawImageData.isNotBlank() || rawVideoUrl.startsWith("data:image/", ignoreCase = true)
        return Reel(
            id = doc.id,
            userId = doc.getString("userId") ?: "",
            creatorHandle = sanitizeBrand(doc.getString("creatorHandle") ?: "@creator"),
            creatorName = sanitizeBrand(doc.getString("creatorName") ?: "Creator"),
            creatorAvatarUrl = doc.getString("creatorAvatarUrl"),
            videoUrl = if (isImage) "" else VibeReelCatalog.resolvePlayableVideoUrl(rawVideoUrl),
            mediaType = if (isImage) "IMAGE" else "VIDEO",
            imageDataBase64 = rawImageData.ifBlank { if (rawVideoUrl.startsWith("data:image/", ignoreCase = true)) rawVideoUrl else "" },
            caption = sanitizeBrand(doc.getString("caption") ?: ""),
            soundTitle = sanitizeBrand(doc.getString("soundTitle") ?: "Original Sound"),
            hashtags = tags,
            accentColorHex = doc.getString("accentColorHex") ?: "#FF2D55",
            visibility = doc.getString("visibility") ?: "public",
            likesCount = doc.longVal("likesCount", 0L),
            commentsCount = doc.longVal("commentsCount", 0L),
            bookmarksCount = doc.longVal("bookmarksCount", 0L),
            sharesCount = doc.longVal("sharesCount", 0L),
            createdAt = doc.millis("createdAt"),
            updatedAt = doc.millis("updatedAt")
        )
    }

    fun toReelComment(doc: DocumentSnapshot): ReelComment? {
        if (!doc.exists()) return null
        return ReelComment(
            id = doc.id,
            userId = doc.getString("userId") ?: "",
            authorHandle = doc.getString("authorHandle") ?: "@user",
            authorAvatarUrl = doc.getString("authorAvatarUrl"),
            reelVisibility = doc.getString("reelVisibility") ?: "public",
            text = doc.getString("text") ?: "",
            createdAt = doc.millis("createdAt")
        )
    }

    fun toBankAccountFromWallet(doc: DocumentSnapshot): BankAccount? {
        if (!doc.exists()) return null
        return BankAccount(
            accountId = doc.id,
            accountNumber = doc.getString("accountNumber") ?: "",
            accountHolder = sanitizeBrand(doc.getString("name") ?: "Creator"),
            tierLabel = sanitizeBrand(doc.getString("tierLabel") ?: "Checking • Zero Fee"),
            balance = doc.doubleVal("balance", 0.0),
            currency = doc.getString("currency") ?: "USD",
            isTreasury = doc.getBoolean("isTreasury") ?: false,
            cardFrozen = doc.getBoolean("cardFrozen") ?: false,
            virtualCardLast4 = doc.getString("virtualCardLast4") ?: "8419",
            monthlySpendLimit = doc.doubleVal("monthlySpendLimit", 5000.0),
            updatedAt = doc.millis("updatedAt")
        )
    }

    fun toWalletPersonAccount(
        doc: DocumentSnapshot,
        currentUid: String,
        currentPhoneE164: String? = null,
        currentEmail: String? = null
    ): PersonAccount? {
        if (!doc.exists()) return null
        val ownerUid = doc.getString("ownerUid") ?: doc.id
        val isTreasury = doc.getBoolean("isTreasury") ?: false
        val isVipUgxAccount = doc.id == VibeReelRepository.VIP_UGX_ACCOUNT_ID ||
            ownerUid == VibeReelRepository.VIP_UGX_OWNER_UID ||
            doc.getString("accountNumber") == VibeReelRepository.VIP_UGX_ACCOUNT_NUMBER
        val tierLabel = doc.getString("tierLabel").orEmpty()
        val isVipFounderAccount = tierLabel == VibeReelRepository.VIP_TIER_LABEL ||
            tierLabel == VibeReelRepository.VIP_UGX_TIER_LABEL
        val isVerifiedVipOwner = VibeReelRepository.isVipUgxOwner(currentPhoneE164, currentEmail)
        val ownsVipUgx = isVipUgxAccount && isVerifiedVipOwner
        // Never expose VIP wallet accounts to anyone other than the verified owner
        if (isVipUgxAccount && !ownsVipUgx) return null
        if (isVipFounderAccount && ownerUid != currentUid && !isVerifiedVipOwner) return null
        val currency = doc.getString("currency") ?: "USD"
        return PersonAccount(
            id = doc.id,
            ownerUid = ownerUid,
            name = sanitizeBrand(doc.getString("name") ?: "Elijah Wallet"),
            handle = sanitizeBrand(doc.getString("handle") ?: "@user"),
            accountNumber = doc.getString("accountNumber") ?: "",
            balance = doc.doubleVal("balance", 0.0),
            currency = currency,
            accentColorHex = doc.getString("accentColorHex") ?: if (isTreasury || isVipUgxAccount) "#F59E0B" else "#00F0FF",
            isOwner = !isTreasury && (ownerUid == currentUid || ownsVipUgx),
            isTreasury = isTreasury,
            cardFrozen = doc.getBoolean("cardFrozen") ?: false,
            virtualCardLast4 = doc.getString("virtualCardLast4") ?: "8419",
            monthlySpendLimit = doc.doubleVal("monthlySpendLimit", 5000.0),
            createdAt = doc.millis("createdAt"),
            updatedAt = doc.millis("updatedAt")
        )
    }

    fun toLedgerTransaction(doc: DocumentSnapshot, viewedWalletId: String): BankTransaction? {
        if (!doc.exists()) return null
        val fromId = doc.getString("fromAccountId") ?: ""
        val toId = doc.getString("toAccountId") ?: ""
        val fromNum = doc.getString("fromAccountNumber") ?: ""
        val toNum = doc.getString("toAccountNumber") ?: ""
        val fromName = sanitizeBrand(doc.getString("fromName") ?: "")
        val toName = sanitizeBrand(doc.getString("toName") ?: "")
        val isCredit = toId == viewedWalletId
        val catStr = doc.getString("category") ?: TransactionCategory.TRANSFER.name
        val cat = runCatching { TransactionCategory.valueOf(catStr) }.getOrDefault(TransactionCategory.TRANSFER)
        val participants = (doc.get("participantUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()

        return BankTransaction(
            id = doc.id,
            personId = viewedWalletId,
            counterpartyId = if (isCredit) fromId else toId,
            counterpartyName = if (isCredit) fromName else toName,
            fromAccountId = fromId,
            toAccountId = toId,
            fromAccountNumber = fromNum,
            toAccountNumber = toNum,
            fromName = fromName,
            toName = toName,
            participantUids = participants,
            title = sanitizeBrand(doc.getString("title") ?: ""),
            subtitle = sanitizeBrand(doc.getString("subtitle") ?: ""),
            category = cat,
            amount = doc.doubleVal("amount", 0.0),
            isCredit = isCredit,
            createdAt = doc.millis("createdAt")
        )
    }

    fun toSavingsVault(doc: DocumentSnapshot): SavingsVault? {
        if (!doc.exists()) return null
        return SavingsVault(
            id = doc.id,
            name = doc.getString("name") ?: "",
            targetAmount = doc.doubleVal("targetAmount", 0.0),
            savedAmount = doc.doubleVal("savedAmount", 0.0),
            apyPercent = doc.doubleVal("apyPercent", 6.5),
            accentColorHex = doc.getString("accentColorHex") ?: "#00F0FF",
            updatedAt = doc.millis("updatedAt")
        )
    }

    fun toLoanRecord(doc: DocumentSnapshot): LoanRecord? {
        if (!doc.exists()) return null
        return LoanRecord(
            id = doc.id,
            purpose = doc.getString("purpose") ?: "",
            principalAmount = doc.doubleVal("principalAmount", 0.0),
            remainingAmount = doc.doubleVal("remainingAmount", 0.0),
            aprPercent = doc.doubleVal("aprPercent", 8.5),
            termMonths = doc.intVal("termMonths", 6),
            monthlyPayment = doc.doubleVal("monthlyPayment", 0.0),
            status = doc.getString("status") ?: "ACTIVE",
            createdAt = doc.millis("createdAt"),
            updatedAt = doc.millis("updatedAt")
        )
    }

    fun toAdCampaign(doc: DocumentSnapshot): AdCampaign? {
        if (!doc.exists()) return null
        return AdCampaign(
            id = doc.id,
            reelId = doc.getString("reelId") ?: "",
            campaignTitle = sanitizeBrand(doc.getString("campaignTitle") ?: ""),
            goal = doc.getString("goal") ?: "Views",
            targetAudience = sanitizeBrand(doc.getString("targetAudience") ?: "#elijah"),
            dailyBudget = doc.doubleVal("dailyBudget", 25.0),
            totalBudget = doc.doubleVal("totalBudget", 100.0),
            impressions = doc.longVal("impressions", 0L),
            clicks = doc.longVal("clicks", 0L),
            status = doc.getString("status") ?: "ACTIVE",
            createdAt = doc.millis("createdAt"),
            updatedAt = doc.millis("updatedAt")
        )
    }

    fun toStudioExport(doc: DocumentSnapshot): StudioExportRecord? {
        if (!doc.exists()) return null
        val toolIdStr = doc.getString("toolId") ?: "pdf"
        val tool = StudioToolId.entries.firstOrNull { it.id == toolIdStr } ?: StudioToolId.PDF
        return StudioExportRecord(
            id = doc.id,
            toolId = tool,
            fileName = doc.getString("fileName") ?: "",
            filePath = doc.getString("filePath") ?: "",
            summary = doc.getString("summary") ?: "",
            executedOnServer = doc.getBoolean("executedOnServer") ?: false,
            createdAt = doc.millis("createdAt")
        )
    }

    fun toArchitectureProject(doc: DocumentSnapshot): Triple<String, Float, Pair<Float, List<ArchitectureRoom>>>? {
        if (!doc.exists()) return null
        val rawRooms = (doc.get("rooms") as? List<*>) ?: emptyList<Any>()
        val rooms = parseArchitectureRooms(rawRooms)
        return Triple(
            doc.getString("projectName") ?: "Studio Loft",
            doc.doubleVal("ceilingHeightMeters", 3.2).toFloat(),
            doc.doubleVal("costPerSqMeterUsd", 850.0).toFloat() to rooms
        )
    }

    private fun parseArchitectureRooms(rawRooms: List<*>): List<ArchitectureRoom> =
        rawRooms.mapIndexedNotNull { idx, item ->
            val m = item as? Map<*, *> ?: return@mapIndexedNotNull null
            ArchitectureRoom(
                id = (m["id"] as? String) ?: "room_${idx + 1}",
                name = (m["name"] as? String) ?: "Room ${idx + 1}",
                widthMeters = (m["widthMeters"] as? Number)?.toFloat() ?: 4.0f,
                lengthMeters = (m["lengthMeters"] as? Number)?.toFloat() ?: 3.5f,
                doors = (m["doors"] as? Number)?.toInt() ?: 1,
                windows = (m["windows"] as? Number)?.toInt() ?: 1,
                accentHex = (m["accentHex"] as? String) ?: "#00F0FF"
            )
        }

    fun toSavedMolecule(doc: DocumentSnapshot): SavedMoleculeRecord? {
        if (!doc.exists()) return null
        val atoms = parseAtoms((doc.get("atoms") as? List<*>) ?: emptyList<Any>())
        val bonds = parseBonds((doc.get("bonds") as? List<*>) ?: emptyList<Any>())
        return SavedMoleculeRecord(
            id = doc.id,
            name = doc.getString("name") ?: "Custom Molecule",
            iupac = doc.getString("iupac") ?: "",
            description = doc.getString("description") ?: "",
            formula = doc.getString("formula") ?: "Empty",
            molarMass = doc.doubleVal("molarMass", 0.0),
            atoms = atoms,
            bonds = bonds,
            createdAt = doc.millis("createdAt"),
            updatedAt = doc.millis("updatedAt")
        )
    }

    private fun parseAtoms(rawAtoms: List<*>): List<MoleculeAtom> =
        rawAtoms.mapIndexedNotNull { idx, item ->
            val m = item as? Map<*, *> ?: return@mapIndexedNotNull null
            MoleculeAtom(
                id = (m["id"] as? String) ?: "a_$idx",
                element = (m["element"] as? String) ?: "C",
                x = (m["x"] as? Number)?.toFloat() ?: 0.5f,
                y = (m["y"] as? Number)?.toFloat() ?: 0.5f
            )
        }

    private fun parseBonds(rawBonds: List<*>): List<MoleculeBond> =
        rawBonds.mapIndexedNotNull { idx, item ->
            val m = item as? Map<*, *> ?: return@mapIndexedNotNull null
            MoleculeBond(
                id = (m["id"] as? String) ?: "b_$idx",
                fromId = (m["fromId"] as? String) ?: "",
                toId = (m["toId"] as? String) ?: "",
                order = (m["order"] as? Number)?.toInt() ?: 1
            )
        }

    fun toTechProject(doc: DocumentSnapshot): TechProjectRecord? {
        if (!doc.exists()) return null
        val typeStr = doc.getString("toolType") ?: TechProjectType.LOGIC_CIRCUIT.name
        val toolType = runCatching { TechProjectType.valueOf(typeStr) }.getOrDefault(TechProjectType.LOGIC_CIRCUIT)
        val rawCfg = (doc.get("configData") as? Map<*, *>) ?: emptyMap<Any, Any>()
        val configMap = rawCfg.entries.mapNotNull { (k, v) ->
            val key = k as? String ?: return@mapNotNull null
            key to (v?.toString() ?: "")
        }.toMap()
        return TechProjectRecord(
            id = doc.id,
            name = doc.getString("name") ?: "Tech Prototype",
            toolType = toolType,
            summary = doc.getString("summary") ?: "",
            configData = configMap,
            generatedArtifact = doc.getString("generatedArtifact") ?: "",
            createdAt = doc.millis("createdAt"),
            updatedAt = doc.millis("updatedAt")
        )
    }

    fun toSoundTrack(doc: DocumentSnapshot): Pair<Int, SoundTrack>? {
        if (!doc.exists()) return null
        return doc.intVal("order", 0) to SoundTrack(
            title = doc.getString("title") ?: return null,
            artist = doc.getString("artist") ?: "Creator Audio",
            bpm = doc.intVal("bpm", 110),
            accentHex = doc.getString("accentHex") ?: "#FF2D55"
        )
    }

    fun toLibraryVideoClip(doc: DocumentSnapshot): Pair<Int, LibraryVideoClip>? {
        if (!doc.exists()) return null
        val tags = (doc.get("defaultHashtags") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        return doc.intVal("order", 0) to LibraryVideoClip(
            id = doc.id,
            label = doc.getString("label") ?: return null,
            videoUrl = VibeReelCatalog.resolvePlayableVideoUrl(doc.getString("videoUrl").orEmpty()),
            defaultSound = doc.getString("defaultSound") ?: "Original Sound",
            defaultCaption = doc.getString("defaultCaption") ?: "",
            defaultHashtags = tags,
            accentHex = doc.getString("accentHex") ?: "#FF2D55"
        )
    }

    fun toHashtag(doc: DocumentSnapshot): Pair<Int, String>? {
        if (!doc.exists()) return null
        val tag = doc.getString("tag") ?: return null
        return doc.intVal("order", 0) to tag
    }

    fun toChemElement(doc: DocumentSnapshot): Pair<Int, ChemElementSpec>? {
        if (!doc.exists()) return null
        val symbol = doc.getString("symbol") ?: doc.id
        return doc.intVal("order", 0) to ChemElementSpec(
            symbol = symbol,
            name = doc.getString("name") ?: symbol,
            atomicNumber = doc.intVal("atomicNumber", 6),
            atomicMass = doc.doubleVal("atomicMass", 12.011),
            maxValence = doc.intVal("maxValence", 4),
            electronegativity = doc.doubleVal("electronegativity", 2.55),
            colorHex = doc.getString("colorHex") ?: "#64748B",
            category = doc.getString("category") ?: "Nonmetal"
        )
    }

    fun toMoleculePreset(doc: DocumentSnapshot): Pair<Int, MoleculeGraph>? {
        if (!doc.exists()) return null
        val atoms = parseAtoms((doc.get("atoms") as? List<*>) ?: emptyList<Any>())
        val bonds = parseBonds((doc.get("bonds") as? List<*>) ?: emptyList<Any>())
        return doc.intVal("order", 0) to MoleculeGraph(
            id = doc.id,
            name = doc.getString("name") ?: return null,
            iupac = doc.getString("iupac") ?: "",
            description = doc.getString("description") ?: "",
            atoms = atoms,
            bonds = bonds
        )
    }

    fun toStudioCatalogConfig(doc: DocumentSnapshot): StudioCatalogConfig? {
        if (!doc.exists()) return null
        val ps = (doc.get("psPresets") as? List<*>)?.mapNotNull { it as? String }
            ?.ifEmpty { CreativeStudioCatalog.psPresets } ?: CreativeStudioCatalog.psPresets
        val ratios = (doc.get("premiereAspectRatios") as? List<*>)?.mapNotNull { it as? String }
            ?.ifEmpty { CreativeStudioCatalog.premiereAspectRatios } ?: CreativeStudioCatalog.premiereAspectRatios
        val luts = (doc.get("premiereLuts") as? List<*>)?.mapNotNull { it as? String }
            ?.ifEmpty { CreativeStudioCatalog.premiereLuts } ?: CreativeStudioCatalog.premiereLuts
        val eqs = (doc.get("auditionEqPresets") as? List<*>)?.mapNotNull { it as? String }
            ?.ifEmpty { CreativeStudioCatalog.auditionEqPresets } ?: CreativeStudioCatalog.auditionEqPresets
        val rooms = parseArchitectureRooms((doc.get("defaultArchitectureRooms") as? List<*>) ?: emptyList<Any>())
            .ifEmpty { CreativeStudioCatalog.defaultArchitectureRooms }
        return StudioCatalogConfig(
            psPresets = ps,
            premiereAspectRatios = ratios,
            premiereLuts = luts,
            auditionEqPresets = eqs,
            defaultArchitectureRooms = rooms
        )
    }

    fun toAppNotification(doc: DocumentSnapshot): AppNotification? {
        if (!doc.exists()) return null
        val typeName = doc.getString("type") ?: NotificationType.SYSTEM.name
        val type = runCatching { NotificationType.valueOf(typeName) }.getOrDefault(NotificationType.SYSTEM)
        return AppNotification(
            id = doc.id,
            userId = doc.getString("userId") ?: "",
            senderId = doc.getString("senderId") ?: "",
            senderName = sanitizeBrand(doc.getString("senderName") ?: "Elijah"),
            senderHandle = sanitizeBrand(doc.getString("senderHandle") ?: "@elijah"),
            type = type,
            title = sanitizeBrand(doc.getString("title") ?: "Notification"),
            body = sanitizeBrand(doc.getString("body") ?: ""),
            targetId = doc.getString("targetId") ?: "",
            isRead = doc.getBoolean("isRead") ?: false,
            createdAt = doc.millis("createdAt")
        )
    }

    fun toChatConversation(doc: DocumentSnapshot): ChatConversation? {
        if (!doc.exists()) return null
        val participants = (doc.get("participantUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        if (participants.isEmpty()) return null
        val namesRaw = doc.get("participantNames") as? Map<*, *>
        val names = namesRaw?.entries?.mapNotNull { (k, v) ->
            val ks = k as? String ?: return@mapNotNull null
            val vs = v as? String ?: return@mapNotNull null
            ks to sanitizeBrand(vs)
        }?.toMap() ?: emptyMap()
        val handlesRaw = doc.get("participantHandles") as? Map<*, *>
        val handles = handlesRaw?.entries?.mapNotNull { (k, v) ->
            val ks = k as? String ?: return@mapNotNull null
            val vs = v as? String ?: return@mapNotNull null
            ks to sanitizeBrand(vs)
        }?.toMap() ?: emptyMap()
        val unreadRaw = doc.get("unreadCounts") as? Map<*, *>
        val unread = unreadRaw?.entries?.mapNotNull { (k, v) ->
            val ks = k as? String ?: return@mapNotNull null
            val vl = (v as? Number)?.toLong() ?: return@mapNotNull null
            ks to vl
        }?.toMap() ?: emptyMap()
        val convType = (doc.getString("conversationType") ?: "DIRECT").uppercase()
            .let { if (it in listOf("DIRECT", "GROUP", "CHANNEL")) it else "DIRECT" }
        val admins = (doc.get("adminUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        return ChatConversation(
            id = doc.id,
            conversationType = convType,
            title = sanitizeBrand(doc.getString("title") ?: ""),
            description = sanitizeBrand(doc.getString("description") ?: ""),
            adminUids = admins,
            isPublic = doc.getBoolean("isPublic") ?: false,
            participantUids = participants,
            participantNames = names,
            participantHandles = handles,
            lastMessage = sanitizeBrand(doc.getString("lastMessage") ?: ""),
            lastMessageSenderId = doc.getString("lastMessageSenderId") ?: "",
            lastMessageAt = doc.millis("lastMessageAt"),
            unreadCounts = unread,
            createdAt = doc.millis("createdAt"),
            updatedAt = doc.millis("updatedAt")
        )
    }

    fun toChatMessage(doc: DocumentSnapshot): ChatMessage? {
        if (!doc.exists()) return null
        val participants = (doc.get("participantUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        val readBy = (doc.get("readBy") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        return ChatMessage(
            id = doc.id,
            conversationId = doc.getString("conversationId") ?: "",
            participantUids = participants,
            senderId = doc.getString("senderId") ?: "",
            senderName = sanitizeBrand(doc.getString("senderName") ?: "Member"),
            text = doc.getString("text") ?: "",
            messageType = doc.getString("messageType") ?: "TEXT",
            mediaName = doc.getString("mediaName") ?: "",
            mediaMimeType = doc.getString("mediaMimeType") ?: "",
            mediaSizeBytes = (doc.get("mediaSizeBytes") as? Number)?.toLong() ?: 0L,
            mediaDurationMs = (doc.get("mediaDurationMs") as? Number)?.toLong() ?: 0L,
            mediaUrl = doc.getString("mediaUrl") ?: "",
            mediaChunkCount = (doc.get("mediaChunkCount") as? Number)?.toInt() ?: 0,
            replyToText = doc.getString("replyToText") ?: "",
            readBy = readBy,
            createdAt = doc.millis("createdAt")
        )
    }

    fun toCallSession(doc: DocumentSnapshot): com.example.data.model.CallSession? {
        if (!doc.exists()) return null
        val participants = (doc.get("participantUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        if (participants.isEmpty()) return null
        return com.example.data.model.CallSession(
            id = doc.id,
            conversationId = doc.getString("conversationId") ?: "",
            callType = doc.getString("callType") ?: "AUDIO",
            status = doc.getString("status") ?: "RINGING",
            callerUid = doc.getString("callerUid") ?: "",
            callerName = sanitizeBrand(doc.getString("callerName") ?: "Member"),
            callerHandle = sanitizeBrand(doc.getString("callerHandle") ?: "@elijah"),
            calleeUid = doc.getString("calleeUid") ?: "",
            calleeName = sanitizeBrand(doc.getString("calleeName") ?: "Member"),
            calleeHandle = sanitizeBrand(doc.getString("calleeHandle") ?: "@elijah"),
            participantUids = participants,
            callerMuted = doc.getBoolean("callerMuted") ?: false,
            calleeMuted = doc.getBoolean("calleeMuted") ?: false,
            callerVideoOn = doc.getBoolean("callerVideoOn") ?: true,
            calleeVideoOn = doc.getBoolean("calleeVideoOn") ?: true,
            createdAt = doc.millis("createdAt"),
            answeredAt = doc.millis("answeredAt"),
            endedAt = doc.millis("endedAt"),
            updatedAt = doc.millis("updatedAt")
        )
    }

    fun toCallAudioClip(doc: DocumentSnapshot): com.example.data.model.CallAudioClip? {
        if (!doc.exists()) return null
        val participants = (doc.get("participantUids") as? List<*>)?.mapNotNull { it as? String } ?: emptyList()
        return com.example.data.model.CallAudioClip(
            id = doc.id,
            callId = doc.getString("callId") ?: "",
            senderId = doc.getString("senderId") ?: "",
            participantUids = participants,
            mimeType = doc.getString("mimeType") ?: "audio/mp4",
            durationMs = (doc.get("durationMs") as? Number)?.toLong() ?: 0L,
            label = doc.getString("label") ?: "",
            audioBase64 = doc.getString("audioBase64") ?: "",
            createdAt = doc.millis("createdAt")
        )
    }

    fun toSavedContact(doc: DocumentSnapshot): com.example.data.model.SavedContact? {
        if (!doc.exists()) return null
        val displayName = sanitizeBrand(doc.getString("displayName") ?: "").trim()
        if (displayName.isEmpty()) return null
        return com.example.data.model.SavedContact(
            id = doc.id,
            userId = doc.getString("userId") ?: "",
            displayName = displayName,
            phoneNumber = doc.getString("phoneNumber") ?: "",
            handle = sanitizeBrand(doc.getString("handle") ?: ""),
            accountNumber = doc.getString("accountNumber") ?: "",
            linkedUid = doc.getString("linkedUid") ?: "",
            about = doc.getString("about") ?: "",
            isFavorite = doc.getBoolean("isFavorite") ?: false,
            source = doc.getString("source") ?: "MANUAL",
            createdAt = doc.millis("createdAt"),
            updatedAt = doc.millis("updatedAt")
        )
    }

    fun toUserLookupEntry(doc: DocumentSnapshot): com.example.data.model.UserLookupEntry? {
        if (!doc.exists()) return null
        val ownerUid = doc.getString("ownerUid") ?: return null
        if (ownerUid.isBlank()) return null
        return com.example.data.model.UserLookupEntry(
            lookupKey = doc.getString("lookupKey") ?: doc.id,
            kind = doc.getString("kind") ?: "HANDLE",
            ownerUid = ownerUid,
            displayName = sanitizeBrand(doc.getString("displayName") ?: "Member"),
            handle = sanitizeBrand(doc.getString("handle") ?: ""),
            accountNumber = doc.getString("accountNumber") ?: "",
            verified = doc.getBoolean("verified") ?: true,
            updatedAt = doc.millis("updatedAt")
        )
    }
}
