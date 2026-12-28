package com.samfoundsus.splitbuddy.data

import java.math.BigDecimal
import java.math.RoundingMode
import java.text.NumberFormat
import java.util.Currency
import java.util.Locale
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.roundToLong

data class CurrencyOption(
    val code: String,
    val name: String,
    val symbol: String,
    val decimals: Int = 2
)

object SupportedCurrencies {
    val all: List<CurrencyOption> = listOf(
        CurrencyOption("INR", "Indian Rupee", "₹", 2),
        CurrencyOption("USD", "US Dollar", "$", 2),
        CurrencyOption("EUR", "Euro", "€", 2),
        CurrencyOption("GBP", "British Pound", "£", 2),
        CurrencyOption("JPY", "Japanese Yen", "¥", 0),
        CurrencyOption("CAD", "Canadian Dollar", "CA$", 2),
        CurrencyOption("AUD", "Australian Dollar", "A$", 2),
        CurrencyOption("SGD", "Singapore Dollar", "S$", 2),
        CurrencyOption("CHF", "Swiss Franc", "CHF", 2),
        CurrencyOption("CNY", "Chinese Yuan", "¥", 2),
        CurrencyOption("HKD", "Hong Kong Dollar", "HK$", 2),
        CurrencyOption("NZD", "New Zealand Dollar", "NZ$", 2),
        CurrencyOption("KRW", "South Korean Won", "₩", 0),
        CurrencyOption("THB", "Thai Baht", "฿", 2),
        CurrencyOption("MYR", "Malaysian Ringgit", "RM", 2),
        CurrencyOption("IDR", "Indonesian Rupiah", "Rp", 0),
        CurrencyOption("PHP", "Philippine Peso", "₱", 2),
        CurrencyOption("AED", "UAE Dirham", "AED", 2),
        CurrencyOption("SAR", "Saudi Riyal", "SAR", 2),
        CurrencyOption("MXN", "Mexican Peso", "MX$", 2),
        CurrencyOption("BRL", "Brazilian Real", "R$", 2),
        CurrencyOption("ZAR", "South African Rand", "R", 2),
        CurrencyOption("TRY", "Turkish Lira", "₺", 2),
        CurrencyOption("SEK", "Swedish Krona", "kr", 2),
        CurrencyOption("NOK", "Norwegian Krone", "kr", 2),
        CurrencyOption("DKK", "Danish Krone", "kr", 2),
        CurrencyOption("PLN", "Polish Zloty", "zł", 2),
        CurrencyOption("CZK", "Czech Koruna", "Kč", 2),
        CurrencyOption("HUF", "Hungarian Forint", "Ft", 0),
        CurrencyOption("RON", "Romanian Leu", "lei", 2),
        CurrencyOption("ISK", "Icelandic Krona", "kr", 0),
        CurrencyOption("ILS", "Israeli Shekel", "₪", 2),
        CurrencyOption("CLP", "Chilean Peso", "CLP$", 0),
        CurrencyOption("VND", "Vietnamese Dong", "₫", 0),
        CurrencyOption("TWD", "Taiwan Dollar", "NT$", 2)
    )

    fun byCode(code: String): CurrencyOption {
        return all.firstOrNull { it.code.equals(code, ignoreCase = true) }
            ?: CurrencyOption(code.uppercase(), code.uppercase(), code.uppercase(), 2)
    }

    fun filter(query: String): List<CurrencyOption> {
        val q = query.trim()
        if (q.isEmpty()) return all
        return all.filter { option ->
            option.code.contains(q, ignoreCase = true) ||
                option.name.contains(q, ignoreCase = true) ||
                option.symbol.contains(q, ignoreCase = true)
        }
    }
}

object CurrencyFormatter {

    fun formatMinor(
        amountMinor: Long,
        currencyCode: String,
        includePlusSign: Boolean = false
    ): String {
        val option = SupportedCurrencies.byCode(currencyCode)
        val factor = 10.0.pow(option.decimals)
        val absMajor = abs(amountMinor) / factor

        val numberFormat = NumberFormat.getNumberInstance(Locale.getDefault()).apply {
            minimumFractionDigits = option.decimals
            maximumFractionDigits = option.decimals
        }
        val formattedNumber = numberFormat.format(absMajor)

        val prefix = when {
            amountMinor < 0 -> "-"
            amountMinor > 0 && includePlusSign -> "+"
            else -> ""
        }

        val symbol = try {
            option.symbol.ifBlank { Currency.getInstance(option.code).symbol }
        } catch (_: IllegalArgumentException) {
            option.code
        }

        val spacer = if (symbol.length > 2) " " else ""
        return "$prefix$symbol$spacer$formattedNumber"
    }

    fun formatRate(rate: Double): String {
        if (rate <= 0.0 || rate.isNaN() || rate.isInfinite()) return ""
        val bd = BigDecimal.valueOf(rate).setScale(6, RoundingMode.HALF_UP).stripTrailingZeros()
        return bd.toPlainString()
    }

    fun minorToEditableString(amountMinor: Long, currencyCode: String): String {
        if (amountMinor <= 0L) return ""
        val option = SupportedCurrencies.byCode(currencyCode)
        if (option.decimals == 0) return amountMinor.toString()
        val factor = 10.0.pow(option.decimals).toLong()
        val whole = amountMinor / factor
        val frac = abs(amountMinor % factor)
        val fracStr = frac.toString().padStart(option.decimals, '0')
        return "$whole.$fracStr"
    }

    fun parseToMinor(input: String, currencyCode: String): Long? {
        val cleaned = input.trim().replace(",", "")
        if (cleaned.isEmpty()) return null
        val parsed = cleaned.toDoubleOrNull() ?: return null
        if (parsed <= 0.0 || parsed > 999_999_999.0) return null
        val option = SupportedCurrencies.byCode(currencyCode)
        val factor = 10.0.pow(option.decimals)
        return (parsed * factor).roundToLong()
    }

    /**
     * Converts an integer minor-unit amount from [fromCurrency] to [toCurrency] using [rate]
     * where 1 major unit of [fromCurrency] = [rate] major units of [toCurrency].
     */
    fun convertMinor(
        originalMinor: Long,
        fromCurrency: String,
        toCurrency: String,
        rate: Double
    ): Long {
        if (originalMinor == 0L) return 0L
        if (fromCurrency.equals(toCurrency, ignoreCase = true)) return originalMinor
        if (rate <= 0.0 || rate.isNaN() || rate.isInfinite()) return 0L

        val fromDec = SupportedCurrencies.byCode(fromCurrency).decimals
        val toDec = SupportedCurrencies.byCode(toCurrency).decimals

        val fromFactor = BigDecimal.TEN.pow(fromDec)
        val toFactor = BigDecimal.TEN.pow(toDec)
        val majorAmount = BigDecimal.valueOf(originalMinor).divide(fromFactor, 12, RoundingMode.HALF_UP)
        val convertedMajor = majorAmount.multiply(BigDecimal.valueOf(rate))
        return convertedMajor.multiply(toFactor).setScale(0, RoundingMode.HALF_UP).toLong()
    }
}
