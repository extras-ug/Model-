package com.example.data.repository

import com.example.data.model.PersonAccount
import com.example.data.model.SavedContact
import com.example.data.model.UserLookupEntry
import com.example.data.model.UserLookupResult
import com.example.data.model.UserLookupStatus

/**
 * Normalizes and matches registered VibeReel users against the `/user_lookup`
 * directory table (with wallet directory fallback) for instant green/red ticks.
 */
object UserLookupHelper {

    fun normalizeHandleSlug(raw: String): String =
        raw.trim().removePrefix("@").lowercase().replace(Regex("[^a-z0-9]"), "").take(32)

    fun normalizeAccountSlug(raw: String): String =
        raw.trim().lowercase().replace(Regex("[^a-z0-9]"), "").take(24)

    fun normalizePhoneTail(raw: String): String {
        val digits = ContactsHelper.normalizePhoneDigits(raw)
        return if (digits.length >= 6) digits.takeLast(9) else ""
    }

    fun handleKey(rawHandle: String): String {
        val slug = normalizeHandleSlug(rawHandle)
        return if (slug.length >= 2) "h_$slug" else ""
    }

    fun accountKey(rawAccount: String): String {
        val slug = normalizeAccountSlug(rawAccount)
        return if (slug.length >= 4) "a_$slug" else ""
    }

    fun phoneKey(rawPhone: String): String {
        val tail = normalizePhoneTail(rawPhone)
        return if (tail.length >= 6) "p_$tail" else ""
    }

    fun extractLookupKeys(rawQuery: String): List<String> {
        val q = rawQuery.trim()
        if (q.isEmpty()) return emptyList()
        val keys = linkedSetOf<String>()
        if (q.startsWith("@") || q.any { it.isLetter() }) {
            handleKey(q).takeIf { it.isNotEmpty() }?.let { keys.add(it) }
        }
        accountKey(q).takeIf { it.isNotEmpty() }?.let { keys.add(it) }
        phoneKey(q).takeIf { it.isNotEmpty() }?.let { keys.add(it) }
        return keys.toList()
    }

    fun buildEntriesForUser(
        uid: String,
        displayName: String,
        handle: String,
        accountNumber: String,
        phoneNumber: String = "",
        updatedAt: Long = System.currentTimeMillis()
    ): List<UserLookupEntry> {
        if (uid.isBlank()) return emptyList()
        val cleanName = displayName.trim().ifBlank { "Member" }.take(80)
        val cleanHandle = handle.trim().let {
            if (it.isBlank()) "" else if (it.startsWith("@")) it else "@$it"
        }.take(40)
        val cleanAccount = accountNumber.trim().take(40)

        val entries = linkedMapOf<String, UserLookupEntry>()
        handleKey(cleanHandle).takeIf { it.isNotEmpty() }?.let { key ->
            entries[key] = UserLookupEntry(
                lookupKey = key,
                kind = "HANDLE",
                ownerUid = uid,
                displayName = cleanName,
                handle = cleanHandle,
                accountNumber = cleanAccount,
                verified = true,
                updatedAt = updatedAt
            )
        }
        accountKey(cleanAccount).takeIf { it.isNotEmpty() }?.let { key ->
            entries[key] = UserLookupEntry(
                lookupKey = key,
                kind = "ACCOUNT_ID",
                ownerUid = uid,
                displayName = cleanName,
                handle = cleanHandle,
                accountNumber = cleanAccount,
                verified = true,
                updatedAt = updatedAt
            )
        }
        // Index explicit phone number, or a numeric Account ID >= 6 digits (common mobile-style IDs)
        val phoneSource = phoneNumber.trim().ifBlank {
            if (cleanAccount.count { it.isDigit() } >= 6 && cleanAccount.all { it.isDigit() || it == '+' || it == ' ' || it == '-' }) {
                cleanAccount
            } else ""
        }
        phoneKey(phoneSource).takeIf { it.isNotEmpty() }?.let { key ->
            entries[key] = UserLookupEntry(
                lookupKey = key,
                kind = "PHONE",
                ownerUid = uid,
                displayName = cleanName,
                handle = cleanHandle,
                accountNumber = cleanAccount,
                verified = true,
                updatedAt = updatedAt
            )
        }
        return entries.values.toList()
    }

    /**
     * Looks up a raw query (phone number, Account ID, or @handle) against the live
     * `user_lookup` table first, falling back to non-treasury `people`.
     */
    fun lookupQuery(
        query: String,
        entries: List<UserLookupEntry>,
        people: List<PersonAccount>,
        myUid: String
    ): UserLookupResult {
        val cleanQuery = query.trim()
        if (cleanQuery.isEmpty()) {
            return UserLookupResult(query = "", status = UserLookupStatus.NOT_REGISTERED)
        }

        val activePeople = people.filterNot { it.isTreasury }
        val peopleByUid = activePeople.associateBy { it.ownerUid.ifBlank { it.id } }

        val candidateKeys = extractLookupKeys(cleanQuery)
        val entryByKey = entries.associateBy { it.lookupKey }

        // 1. Authoritative lookup table match (exact normalized key)
        for (key in candidateKeys) {
            val hit = entryByKey[key]
            if (hit != null && hit.ownerUid != VibeReelRepository.TREASURY_UID) {
                val status = if (myUid.isNotBlank() && hit.ownerUid == myUid) {
                    UserLookupStatus.SELF
                } else {
                    UserLookupStatus.REGISTERED
                }
                val person = peopleByUid[hit.ownerUid]
                return UserLookupResult(
                    query = cleanQuery,
                    status = status,
                    matchedBy = hit.kind,
                    entry = hit,
                    matchedPerson = person
                )
            }
        }

        // 2. Fallback match against wallet directory (backward-compatible for older accounts)
        val qHandle = normalizeHandleSlug(cleanQuery)
        val qAcct = normalizeAccountSlug(cleanQuery)
        val qTail = normalizePhoneTail(cleanQuery)
        val personHit = activePeople.firstOrNull { p ->
            val pHandle = normalizeHandleSlug(p.handle)
            val pAcct = normalizeAccountSlug(p.accountNumber)
            val pTail = normalizePhoneTail(p.accountNumber)
            (qHandle.length >= 2 && pHandle == qHandle) ||
                (qAcct.length >= 4 && pAcct == qAcct) ||
                (qTail.length >= 6 && pTail == qTail)
        }
        if (personHit != null) {
            val ownerUid = personHit.ownerUid.ifBlank { personHit.id }
            val matchedBy = when {
                qHandle.length >= 2 && normalizeHandleSlug(personHit.handle) == qHandle -> "HANDLE"
                qTail.length >= 6 && normalizePhoneTail(personHit.accountNumber) == qTail -> "PHONE"
                else -> "ACCOUNT_ID"
            }
            val status = if (myUid.isNotBlank() && ownerUid == myUid) {
                UserLookupStatus.SELF
            } else {
                UserLookupStatus.REGISTERED
            }
            return UserLookupResult(
                query = cleanQuery,
                status = status,
                matchedBy = matchedBy,
                entry = UserLookupEntry(
                    lookupKey = when (matchedBy) {
                        "HANDLE" -> handleKey(personHit.handle)
                        "PHONE" -> phoneKey(personHit.accountNumber)
                        else -> accountKey(personHit.accountNumber)
                    },
                    kind = matchedBy,
                    ownerUid = ownerUid,
                    displayName = personHit.name,
                    handle = personHit.handle,
                    accountNumber = personHit.accountNumber,
                    verified = true
                ),
                matchedPerson = personHit
            )
        }

        return UserLookupResult(
            query = cleanQuery,
            status = UserLookupStatus.NOT_REGISTERED
        )
    }

    /**
     * Checks whether a candidate contact (phone, handle, or Account ID) is registered.
     */
    fun verifyContactCandidate(
        phone: String,
        handle: String,
        accountNumber: String,
        entries: List<UserLookupEntry>,
        people: List<PersonAccount>,
        myUid: String
    ): UserLookupResult {
        val candidates = listOf(
            handle.trim(),
            accountNumber.trim(),
            phone.trim()
        ).filter { it.isNotEmpty() }

        for (candidate in candidates) {
            val result = lookupQuery(candidate, entries, people, myUid)
            if (result.status == UserLookupStatus.REGISTERED || result.status == UserLookupStatus.SELF) {
                return result
            }
        }
        return UserLookupResult(
            query = candidates.firstOrNull().orEmpty(),
            status = UserLookupStatus.NOT_REGISTERED
        )
    }

    /**
     * Determines if a search query looks like a lookup identifier (phone, ID, or @handle)
     * rather than a casual display-name filter.
     */
    fun isLookupStyleQuery(rawQuery: String): Boolean {
        val q = rawQuery.trim()
        if (q.isEmpty()) return false
        if (q.startsWith("@") && q.length >= 3) return true
        val digits = q.count { it.isDigit() }
        if (digits >= 4) return true
        return false
    }

    /**
     * Re-checks a saved contact against the latest lookup table and wallet directory,
     * returning an upgraded contact if the user has since registered on VibeReel.
     */
    fun upgradeContactIfRegistered(
        contact: SavedContact,
        entries: List<UserLookupEntry>,
        people: List<PersonAccount>,
        myUid: String
    ): SavedContact? {
        if (contact.isOnVibeReel) return null
        val match = verifyContactCandidate(
            phone = contact.phoneNumber,
            handle = contact.handle,
            accountNumber = contact.accountNumber,
            entries = entries,
            people = people,
            myUid = myUid
        )
        if (match.status != UserLookupStatus.REGISTERED) return null
        val entry = match.entry ?: return null
        if (entry.ownerUid.isBlank()) return null
        return contact.copy(
            linkedUid = entry.ownerUid,
            handle = contact.handle.ifBlank { entry.handle },
            accountNumber = contact.accountNumber.ifBlank { entry.accountNumber },
            about = if (contact.about.startsWith("Invite to")) "Hey there! I am using VibeReel" else contact.about
        )
    }
}
