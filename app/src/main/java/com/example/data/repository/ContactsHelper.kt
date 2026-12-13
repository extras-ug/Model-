package com.example.data.repository

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.ContactsContract
import com.example.data.model.PersonAccount
import com.example.data.model.SavedContact
import com.example.data.model.UserLookupEntry
import com.example.data.model.UserLookupStatus

data class DeviceContactEntry(
    val displayName: String,
    val phoneNumber: String,
    val normalizedDigits: String
)

object ContactsHelper {

    fun normalizePhoneDigits(raw: String): String =
        raw.filter { it.isDigit() }

    fun cleanHandle(raw: String): String {
        val t = raw.trim()
        if (t.isEmpty()) return ""
        return if (t.startsWith("@")) t else "@$t"
    }

    /**
     * Zero-permission Android Contacts app picker targeting phone number entries directly.
     */
    fun buildPickContactIntent(): Intent = Intent(Intent.ACTION_PICK).apply {
        setDataAndType(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            ContactsContract.CommonDataKinds.Phone.CONTENT_TYPE
        )
    }

    /**
     * Zero-permission Intent to open the Android Contacts app's "Create contact" form pre-filled.
     */
    fun openSaveToDeviceContacts(
        context: Context,
        displayName: String,
        phoneNumber: String,
        note: String = ""
    ): Result<Unit> = runCatching {
        val intent = Intent(Intent.ACTION_INSERT).apply {
            type = ContactsContract.Contacts.CONTENT_TYPE
            if (displayName.isNotBlank()) {
                putExtra(ContactsContract.Intents.Insert.NAME, displayName.trim())
            }
            if (phoneNumber.isNotBlank()) {
                putExtra(ContactsContract.Intents.Insert.PHONE, phoneNumber.trim())
            }
            if (note.isNotBlank()) {
                putExtra(ContactsContract.Intents.Insert.NOTES, note.trim())
            }
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    /**
     * Reads the single contact returned by the Android Contacts app picker URI.
     * No READ_CONTACTS runtime permission is required for Phone.CONTENT_URI picker results.
     */
    fun readPickedContact(context: Context, contactUri: Uri): Result<DeviceContactEntry> = runCatching {
        val resolver = context.contentResolver
        val phoneProjection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        resolver.query(contactUri, phoneProjection, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val name = if (nameIdx >= 0 && !cursor.isNull(nameIdx)) cursor.getString(nameIdx).trim() else ""
                val number = if (numIdx >= 0 && !cursor.isNull(numIdx)) cursor.getString(numIdx).trim() else ""
                if (name.isNotEmpty() || number.isNotEmpty()) {
                    val digits = normalizePhoneDigits(number)
                    return@runCatching DeviceContactEntry(
                        displayName = name.ifBlank { number }.take(60),
                        phoneNumber = number.take(32),
                        normalizedDigits = digits
                    )
                }
            }
        }

        // Fallback if a custom Contacts app returns a generic Contacts URI instead of a Phone URI.
        val contactProjection = arrayOf(
            ContactsContract.Contacts._ID,
            ContactsContract.Contacts.DISPLAY_NAME,
            ContactsContract.Contacts.HAS_PHONE_NUMBER
        )
        resolver.query(contactUri, contactProjection, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idIdx = cursor.getColumnIndex(ContactsContract.Contacts._ID)
                val nameIdx = cursor.getColumnIndex(ContactsContract.Contacts.DISPLAY_NAME)
                val hasPhoneIdx = cursor.getColumnIndex(ContactsContract.Contacts.HAS_PHONE_NUMBER)
                val contactId = if (idIdx >= 0 && !cursor.isNull(idIdx)) cursor.getString(idIdx) else ""
                val name = if (nameIdx >= 0 && !cursor.isNull(nameIdx)) cursor.getString(nameIdx).trim() else ""
                val hasPhone = if (hasPhoneIdx >= 0 && !cursor.isNull(hasPhoneIdx)) cursor.getInt(hasPhoneIdx) > 0 else false

                var phoneNumber = ""
                if (hasPhone && contactId.isNotBlank()) {
                    runCatching {
                        resolver.query(
                            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                            arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                            "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?",
                            arrayOf(contactId),
                            null
                        )?.use { phoneCursor ->
                            if (phoneCursor.moveToFirst()) {
                                val pIdx = phoneCursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                                if (pIdx >= 0 && !phoneCursor.isNull(pIdx)) {
                                    phoneNumber = phoneCursor.getString(pIdx).trim()
                                }
                            }
                        }
                    }
                }
                if (name.isNotEmpty() || phoneNumber.isNotEmpty()) {
                    return@runCatching DeviceContactEntry(
                        displayName = name.ifBlank { phoneNumber }.take(60),
                        phoneNumber = phoneNumber.take(32),
                        normalizedDigits = normalizePhoneDigits(phoneNumber)
                    )
                }
            }
        }
        error("Selected contact did not include a readable name or phone number.")
    }

    /**
     * Resolves a picked or synced device contact against the normalized user_lookup
     * table first, falling back to registered wallet members.
     */
    fun resolveDeviceContact(
        entry: DeviceContactEntry,
        people: List<PersonAccount>,
        currentUserId: String,
        source: String = "CONTACTS_APP_PICK",
        lookupEntries: List<UserLookupEntry> = emptyList()
    ): SavedContact {
        val lookupMatch = if (lookupEntries.isNotEmpty() || entry.phoneNumber.isNotBlank()) {
            UserLookupHelper.lookupQuery(
                query = entry.phoneNumber,
                entries = lookupEntries,
                people = people,
                myUid = currentUserId
            )
        } else null
        val matchedEntry = lookupMatch?.takeIf { it.status == UserLookupStatus.REGISTERED }?.entry
        val matchedPerson = if (matchedEntry == null) {
            matchPerson(
                people = people,
                currentUserId = currentUserId,
                phoneOrId = entry.phoneNumber
            )
        } else null
        val linkedUid = matchedEntry?.ownerUid ?: matchedPerson?.ownerUid.orEmpty()
        val matchedHandle = matchedEntry?.handle ?: matchedPerson?.handle.orEmpty()
        val matchedAcct = matchedEntry?.accountNumber ?: matchedPerson?.accountNumber.orEmpty()
        val isRegistered = linkedUid.isNotBlank()
        return SavedContact(
            id = contactDocId(
                linkedUid = linkedUid,
                phoneDigits = entry.normalizedDigits,
                fallbackName = entry.displayName
            ),
            displayName = entry.displayName,
            phoneNumber = entry.phoneNumber,
            handle = matchedHandle,
            accountNumber = matchedAcct,
            linkedUid = linkedUid,
            about = if (isRegistered) {
                "On VibeReel • ${matchedHandle.ifBlank { "Verified" }}"
            } else {
                "Hey there! I am using VibeReel"
            },
            source = source
        )
    }

    /**
     * Matches a manual entry or imported device contact against registered members
     * using exact @handle, Account ID, or trailing phone digits.
     */
    fun matchPerson(
        people: List<PersonAccount>,
        currentUserId: String,
        phoneOrId: String,
        handle: String = ""
    ): PersonAccount? {
        val candidates = people.filter {
            !it.isTreasury && it.ownerUid.isNotBlank() && it.ownerUid != currentUserId
        }
        val normalizedInput = normalizePhoneDigits(phoneOrId)
        val rawTrim = phoneOrId.trim()
        val handleClean = handle.trim().removePrefix("@").lowercase()
        val rawHandle = rawTrim.removePrefix("@").lowercase()

        if (handleClean.isNotEmpty()) {
            candidates.firstOrNull {
                it.handle.removePrefix("@").equals(handleClean, ignoreCase = true)
            }?.let { return it }
        }
        if (rawTrim.isNotEmpty()) {
            candidates.firstOrNull {
                it.accountNumber.equals(rawTrim, ignoreCase = true) ||
                    it.handle.removePrefix("@").equals(rawHandle, ignoreCase = true)
            }?.let { return it }
        }
        if (normalizedInput.length >= 6) {
            val tail = normalizedInput.takeLast(9)
            candidates.firstOrNull { person ->
                val acctDigits = normalizePhoneDigits(person.accountNumber)
                acctDigits.isNotEmpty() && (acctDigits == normalizedInput || acctDigits.endsWith(tail) || tail.endsWith(acctDigits.takeLast(9)))
            }?.let { return it }
        }
        return null
    }

    /**
     * Reads real contacts from the Android address book (requires READ_CONTACTS permission).
     */
    fun readDeviceContacts(context: Context, limit: Int = 250): Result<List<DeviceContactEntry>> = runCatching {
        val results = LinkedHashMap<String, DeviceContactEntry>()
        val projection = arrayOf(
            ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME,
            ContactsContract.CommonDataKinds.Phone.NUMBER
        )
        context.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
            projection,
            null,
            null,
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
        )?.use { cursor ->
            val nameIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val numIdx = cursor.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            while (cursor.moveToNext() && results.size < limit) {
                val name = if (nameIdx >= 0 && !cursor.isNull(nameIdx)) cursor.getString(nameIdx).trim() else ""
                val number = if (numIdx >= 0 && !cursor.isNull(numIdx)) cursor.getString(numIdx).trim() else ""
                if (name.isEmpty() || number.isEmpty()) continue
                val digits = normalizePhoneDigits(number)
                if (digits.length < 4) continue
                val dedupeKey = "${name.lowercase()}_${digits.takeLast(9)}"
                if (!results.containsKey(dedupeKey)) {
                    results[dedupeKey] = DeviceContactEntry(
                        displayName = name.take(60),
                        phoneNumber = number.take(32),
                        normalizedDigits = digits
                    )
                }
            }
        }
        results.values.sortedBy { it.displayName.lowercase() }
    }

    fun shareInvite(context: Context, contactName: String) {
        val cleanName = contactName.trim().ifBlank { "there" }
        val shareText = "Hey $cleanName! Join me on VibeReel to chat, share videos, send audio tones, and make audio/video calls in real time."
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        val chooser = Intent.createChooser(intent, "Invite $cleanName to VibeReel").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }

    fun contactDocId(linkedUid: String, phoneDigits: String, fallbackName: String): String {
        val raw = when {
            linkedUid.isNotBlank() -> "u_${linkedUid}"
            phoneDigits.isNotBlank() -> "p_${phoneDigits.takeLast(14)}"
            else -> "m_${fallbackName.lowercase().replace(Regex("[^a-z0-9]"), "_").take(24)}_${System.currentTimeMillis()}"
        }
        return raw.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
    }
}
