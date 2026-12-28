package com.samfoundsus.splitbuddy.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

data class ResolvedRate(
    val rate: Double,
    val rateDate: String,
    val isLive: Boolean,
    val isCustom: Boolean = false
)

sealed class FetchRatesResult {
    data class Success(val rates: List<ExchangeRateEntity>, val date: String) : FetchRatesResult()
    data class Error(val message: String) : FetchRatesResult()
}

/**
 * Fetches latest exchange rates from https://api.frankfurter.dev/v2/rates (no API key required).
 * Returns a flat JSON array of { date, base, quote, rate }.
 */
object ExchangeRateService {

    private const val BASE_URL = "https://api.frankfurter.dev/v2/rates"
    private const val CONNECT_TIMEOUT_MS = 8_000
    private const val READ_TIMEOUT_MS = 8_000

    suspend fun fetchRates(baseCurrency: String): FetchRatesResult = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val base = baseCurrency.uppercase()
            val url = URL("$BASE_URL?base=$base")
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/json")
            }

            val code = connection.responseCode
            if (code !in 200..299) {
                return@withContext FetchRatesResult.Error("Rate service unavailable (HTTP $code)")
            }

            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val parsed = parseFrankfurterV2Rates(body)
            if (parsed.isEmpty()) {
                return@withContext FetchRatesResult.Error("No exchange rates returned for $base")
            }
            FetchRatesResult.Success(parsed, parsed.first().rateDate)
        } catch (_: Exception) {
            FetchRatesResult.Error("Could not reach exchange rate service")
        } finally {
            connection?.disconnect()
        }
    }

    fun parseFrankfurterV2Rates(rawJson: String, fetchedAt: Long = System.currentTimeMillis()): List<ExchangeRateEntity> {
        return try {
            val array = JSONArray(rawJson)
            val result = mutableListOf<ExchangeRateEntity>()
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                val base = obj.optString("base", "").uppercase()
                val quote = obj.optString("quote", "").uppercase()
                val date = obj.optString("date", "")
                val rate = obj.optDouble("rate", Double.NaN)
                if (base.isNotEmpty() && quote.isNotEmpty() && rate > 0.0 && !rate.isNaN() && !rate.isInfinite()) {
                    result.add(
                        ExchangeRateEntity(
                            baseCode = base,
                            quoteCode = quote,
                            rate = rate,
                            rateDate = date,
                            fetchedAtMillis = fetchedAt
                        )
                    )
                }
            }
            result
        } catch (_: Exception) {
            emptyList()
        }
    }

    /**
     * Resolves rate for `1 fromCode = X toCode` using cached entries.
     * Supports direct pair, inverse pair, and cross-rate via any shared base currency (e.g. EUR/USD/INR).
     */
    fun lookupCachedRate(
        fromCode: String,
        toCode: String,
        cachedRates: List<ExchangeRateEntity>
    ): ResolvedRate? {
        val from = fromCode.uppercase()
        val to = toCode.uppercase()
        if (from == to) return ResolvedRate(1.0, "", isLive = false)

        // 1. Direct match
        cachedRates.firstOrNull { it.baseCode == from && it.quoteCode == to }?.let {
            return ResolvedRate(it.rate, it.rateDate, isLive = false)
        }

        // 2. Inverse match
        cachedRates.firstOrNull { it.baseCode == to && it.quoteCode == from }?.let {
            if (it.rate > 0.0) {
                return ResolvedRate(1.0 / it.rate, it.rateDate, isLive = false)
            }
        }

        // 3. Cross rate via common base (pick freshest fetchedAt)
        val byBase = cachedRates.groupBy { it.baseCode }
        val candidates = byBase.entries.mapNotNull { (_, list) ->
            val rFrom = list.firstOrNull { it.quoteCode == from }
            val rTo = list.firstOrNull { it.quoteCode == to }
            if (rFrom != null && rTo != null && rFrom.rate > 0.0) {
                Triple(rTo.rate / rFrom.rate, rTo.rateDate, maxOf(rFrom.fetchedAtMillis, rTo.fetchedAtMillis))
            } else {
                null
            }
        }
        val best = candidates.maxByOrNull { it.third }
        return best?.let { ResolvedRate(it.first, it.second, isLive = false) }
    }
}
