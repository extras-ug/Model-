package com.example.data.model

import android.content.Context
import android.telephony.TelephonyManager
import java.util.Locale

data class CountryCurrency(
    val isoCode: String,
    val countryName: String,
    val dialCode: String,
    val currencyCode: String,
    val currencySymbol: String,
    val decimals: Int,
    val flagEmoji: String
)

object CountryCurrencyHelper {
    val supportedCountries: List<CountryCurrency> = listOf(
        CountryCurrency("UG", "Uganda", "+256", "UGX", "UGX", 0, "🇺🇬"),
        CountryCurrency("KE", "Kenya", "+254", "KES", "KSh", 0, "🇰🇪"),
        CountryCurrency("TZ", "Tanzania", "+255", "TZS", "TSh", 0, "🇹🇿"),
        CountryCurrency("RW", "Rwanda", "+250", "RWF", "RWF", 0, "🇷🇼"),
        CountryCurrency("BI", "Burundi", "+257", "BIF", "BIF", 0, "🇧🇮"),
        CountryCurrency("SS", "South Sudan", "+211", "SSP", "SSP", 0, "🇸🇸"),
        CountryCurrency("CD", "DR Congo", "+243", "CDF", "CDF", 0, "🇨🇩"),
        CountryCurrency("NG", "Nigeria", "+234", "NGN", "₦", 0, "🇳🇬"),
        CountryCurrency("GH", "Ghana", "+233", "GHS", "GH₵", 2, "🇬🇭"),
        CountryCurrency("ZA", "South Africa", "+27", "ZAR", "R", 2, "🇿🇦"),
        CountryCurrency("EG", "Egypt", "+20", "EGP", "E£", 2, "🇪🇬"),
        CountryCurrency("ET", "Ethiopia", "+251", "ETB", "Br", 2, "🇪🇹"),
        CountryCurrency("US", "United States", "+1", "USD", "$", 2, "🇺🇸"),
        CountryCurrency("GB", "United Kingdom", "+44", "GBP", "£", 2, "🇬🇧"),
        CountryCurrency("DE", "Germany", "+49", "EUR", "€", 2, "🇩🇪"),
        CountryCurrency("FR", "France", "+33", "EUR", "€", 2, "🇫🇷"),
        CountryCurrency("IT", "Italy", "+39", "EUR", "€", 2, "🇮🇹"),
        CountryCurrency("ES", "Spain", "+34", "EUR", "€", 2, "🇪🇸"),
        CountryCurrency("NL", "Netherlands", "+31", "EUR", "€", 2, "🇳🇱"),
        CountryCurrency("IE", "Ireland", "+353", "EUR", "€", 2, "🇮🇪"),
        CountryCurrency("BE", "Belgium", "+32", "EUR", "€", 2, "🇧🇪"),
        CountryCurrency("PT", "Portugal", "+351", "EUR", "€", 2, "🇵🇹"),
        CountryCurrency("IN", "India", "+91", "INR", "₹", 2, "🇮🇳"),
        CountryCurrency("AE", "UAE", "+971", "AED", "AED", 2, "🇦🇪"),
        CountryCurrency("SA", "Saudi Arabia", "+966", "SAR", "SAR", 2, "🇸🇦"),
        CountryCurrency("CN", "China", "+86", "CNY", "¥", 2, "🇨🇳"),
        CountryCurrency("JP", "Japan", "+81", "JPY", "¥", 0, "🇯🇵"),
        CountryCurrency("AU", "Australia", "+61", "AUD", "A$", 2, "🇦🇺"),
        CountryCurrency("BR", "Brazil", "+55", "BRL", "R$", 2, "🇧🇷"),
        CountryCurrency("MX", "Mexico", "+52", "MXN", "MX$", 2, "🇲🇽")
    )

    private val countriesByLongestDialCode: List<CountryCurrency> =
        supportedCountries.sortedByDescending { it.dialCode.length }

    private val currencyByCode: Map<String, CountryCurrency> =
        supportedCountries.distinctBy { it.currencyCode }.associateBy { it.currencyCode }

    val defaultUganda: CountryCurrency = supportedCountries.first { it.isoCode == "UG" }

    fun findByIso(isoCode: String?): CountryCurrency? {
        val clean = isoCode?.trim()?.uppercase(Locale.US).orEmpty()
        if (clean.isEmpty()) return null
        return supportedCountries.firstOrNull { it.isoCode == clean }
    }

    fun findByCurrency(currencyCode: String?): CountryCurrency? {
        val clean = currencyCode?.trim()?.uppercase(Locale.US).orEmpty()
        if (clean.isEmpty()) return null
        return currencyByCode[clean]
    }

    fun detectDeviceCountry(context: Context): CountryCurrency {
        val tm = runCatching {
            context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        }.getOrNull()
        val simIso = tm?.simCountryIso?.takeIf { it.isNotBlank() }
        val networkIso = tm?.networkCountryIso?.takeIf { it.isNotBlank() }
        val localeIso = Locale.getDefault().country.takeIf { it.isNotBlank() }
        return findByIso(simIso)
            ?: findByIso(networkIso)
            ?: findByIso(localeIso)
            ?: defaultUganda
    }

    fun resolveFromPhone(rawPhoneOrE164: String, fallbackCountry: CountryCurrency = defaultUganda): CountryCurrency {
        val trimmed = rawPhoneOrE164.trim()
        val digits = trimmed.filter { it.isDigit() }
        if (digits.isEmpty()) return fallbackCountry

        val e164Candidate = when {
            trimmed.startsWith("+") -> "+$digits"
            digits.startsWith("00") && digits.length > 4 -> "+${digits.drop(2)}"
            digits.startsWith("0") && digits.length in 9..11 -> "${fallbackCountry.dialCode}${digits.drop(1)}"
            else -> "+$digits"
        }
        return countriesByLongestDialCode.firstOrNull { e164Candidate.startsWith(it.dialCode) }
            ?: fallbackCountry
    }

    fun formatAmount(amount: Double, currencyCode: String = "USD", compact: Boolean = false): String {
        val code = currencyCode.trim().uppercase(Locale.US).ifBlank { "USD" }
        val spec = findByCurrency(code)
        val useZeroDecimals = compact || (spec != null && spec.decimals == 0)
        val formattedNumber = if (useZeroDecimals) {
            "%,.0f".format(Locale.US, amount)
        } else {
            "%,.2f".format(Locale.US, amount)
        }
        val symbol = spec?.currencySymbol ?: "$code "
        return when {
            symbol.all { it.isLetter() } -> "$symbol $formattedNumber"
            else -> "$symbol$formattedNumber"
        }
    }
}
