package com.example.data.repository

import com.example.data.model.AdCampaign
import com.example.data.model.BankAccount
import com.example.data.model.BankTransaction
import com.example.data.model.LoanRecord
import com.example.data.model.PersonAccount
import com.example.data.model.Reel
import com.example.data.model.ReelComment
import com.example.data.model.SavedMoleculeRecord
import com.example.data.model.SavingsVault
import com.example.data.model.TechProjectRecord
import com.example.data.model.TechProjectType
import com.example.data.model.TransactionCategory
import com.example.data.model.UserProfile
import com.example.data.model.VibeReelCatalog
import com.example.science.MoleculeAtom
import com.example.science.MoleculeBond
import com.example.studio.ArchitectureRoom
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

    fun toUserProfile(doc: DocumentSnapshot): UserProfile? {
        if (!doc.exists()) return null
        return UserProfile(
            id = doc.id,
            userId = doc.getString("userId") ?: doc.id,
            handle = doc.getString("handle") ?: "@elijah_creator",
            displayName = doc.getString("displayName") ?: "Elijah Creator",
            bio = doc.getString("bio") ?: "",
            avatarUrl = doc.getString("avatarUrl"),
            followersCount = doc.longVal("followersCount", 0L),
            followingCount = doc.longVal("followingCount", 0L),
            totalLikesCount = doc.longVal("totalLikesCount", 0L),
            createdAt = doc.millis("createdAt"),
            updatedAt = doc.millis("updatedAt")
        )
    }

    fun toReel(doc: DocumentSnapshot): Reel? {
        if (!doc.exists()) return null
        val tags = (doc.get("hashtags") as? List<*>)
            ?.mapNotNull { it as? String }
            ?: emptyList()
        return Reel(
            id = doc.id,
            userId = doc.getString("userId") ?: "",
            creatorHandle = doc.getString("creatorHandle") ?: "@creator",
            creatorName = doc.getString("creatorName") ?: "Creator",
            creatorAvatarUrl = doc.getString("creatorAvatarUrl"),
            videoUrl = VibeReelCatalog.resolvePlayableVideoUrl(doc.getString("videoUrl").orEmpty()),
            caption = doc.getString("caption") ?: "",
            soundTitle = doc.getString("soundTitle") ?: "Original Sound",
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

    fun toBankAccount(doc: DocumentSnapshot): BankAccount? {
        if (!doc.exists()) return null
        return BankAccount(
            accountId = doc.id,
            accountNumber = doc.getString("accountNumber") ?: "0710482914",
            accountHolder = doc.getString("accountHolder") ?: "Elijah Creator",
            tierLabel = doc.getString("tierLabel") ?: "Elijah Checking • Zero Fee",
            balance = doc.doubleVal("balance", 0.0),
            currency = doc.getString("currency") ?: "USD",
            cardFrozen = doc.getBoolean("cardFrozen") ?: false,
            virtualCardLast4 = doc.getString("virtualCardLast4") ?: "8419",
            monthlySpendLimit = doc.doubleVal("monthlySpendLimit", 5000.0),
            updatedAt = doc.millis("updatedAt")
        )
    }

    fun toPersonAccount(doc: DocumentSnapshot): PersonAccount? {
        if (!doc.exists()) return null
        return PersonAccount(
            id = doc.id,
            name = doc.getString("name") ?: "",
            handle = doc.getString("handle") ?: "@user",
            accountNumber = doc.getString("accountNumber") ?: "",
            balance = doc.doubleVal("balance", 0.0),
            accentColorHex = doc.getString("accentColorHex") ?: "#00F0FF",
            isOwner = doc.getBoolean("isOwner") ?: false,
            createdAt = doc.millis("createdAt"),
            updatedAt = doc.millis("updatedAt")
        )
    }

    fun toBankTransaction(doc: DocumentSnapshot): BankTransaction? {
        if (!doc.exists()) return null
        val catStr = doc.getString("category") ?: TransactionCategory.TRANSFER.name
        val cat = runCatching { TransactionCategory.valueOf(catStr) }.getOrDefault(TransactionCategory.TRANSFER)
        return BankTransaction(
            id = doc.id,
            personId = doc.getString("personId") ?: VibeReelRepository.OWNER_PERSON_ID,
            counterpartyId = doc.getString("counterpartyId") ?: "",
            counterpartyName = doc.getString("counterpartyName") ?: "",
            title = doc.getString("title") ?: "",
            subtitle = doc.getString("subtitle") ?: "",
            category = cat,
            amount = doc.doubleVal("amount", 0.0),
            isCredit = doc.getBoolean("isCredit") ?: false,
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
            campaignTitle = doc.getString("campaignTitle") ?: "",
            goal = doc.getString("goal") ?: "Views",
            targetAudience = doc.getString("targetAudience") ?: "#elijah",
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
        val rooms = rawRooms.mapIndexedNotNull { idx, item ->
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
        return Triple(
            doc.getString("projectName") ?: "Elijah Studio Loft",
            doc.doubleVal("ceilingHeightMeters", 3.2).toFloat(),
            doc.doubleVal("costPerSqMeterUsd", 850.0).toFloat() to rooms
        )
    }

    fun toSavedMolecule(doc: DocumentSnapshot): SavedMoleculeRecord? {
        if (!doc.exists()) return null
        val rawAtoms = (doc.get("atoms") as? List<*>) ?: emptyList<Any>()
        val atoms = rawAtoms.mapIndexedNotNull { idx, item ->
            val m = item as? Map<*, *> ?: return@mapIndexedNotNull null
            MoleculeAtom(
                id = (m["id"] as? String) ?: "a_$idx",
                element = (m["element"] as? String) ?: "C",
                x = (m["x"] as? Number)?.toFloat() ?: 0.5f,
                y = (m["y"] as? Number)?.toFloat() ?: 0.5f
            )
        }
        val rawBonds = (doc.get("bonds") as? List<*>) ?: emptyList<Any>()
        val bonds = rawBonds.mapIndexedNotNull { idx, item ->
            val m = item as? Map<*, *> ?: return@mapIndexedNotNull null
            MoleculeBond(
                id = (m["id"] as? String) ?: "b_$idx",
                fromId = (m["fromId"] as? String) ?: "",
                toId = (m["toId"] as? String) ?: "",
                order = (m["order"] as? Number)?.toInt() ?: 1
            )
        }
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
}
