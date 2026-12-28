package com.samfoundsus.splitbuddy.data

import org.json.JSONArray
import org.json.JSONObject

data class BackupPayload(
    val version: Int = CURRENT_BACKUP_VERSION,
    val exportedAt: Long = System.currentTimeMillis(),
    val groups: List<GroupEntity>,
    val members: List<MemberEntity>,
    val expenses: List<ExpenseEntity>,
    val expenseSplits: List<ExpenseSplitEntity>,
    val settlements: List<SettlementEntity>,
    val exchangeRates: List<ExchangeRateEntity> = emptyList(),
    val receiptFiles: Map<String, String> = emptyMap()
) {
    val summaryText: String
        get() {
            val gLabel = if (groups.size == 1) "group" else "groups"
            val mLabel = if (members.size == 1) "member" else "members"
            val eLabel = if (expenses.size == 1) "expense" else "expenses"
            val sLabel = if (settlements.size == 1) "payment" else "payments"
            val rPart = if (receiptFiles.isNotEmpty()) {
                val rLabel = if (receiptFiles.size == 1) "receipt" else "receipts"
                ", ${receiptFiles.size} $rLabel"
            } else ""
            return "${groups.size} $gLabel, ${members.size} $mLabel, ${expenses.size} $eLabel, and ${settlements.size} $sLabel$rPart"
        }

    companion object {
        const val CURRENT_BACKUP_VERSION = 4
    }
}

sealed class BackupParseResult {
    data class Success(val payload: BackupPayload) : BackupParseResult()
    data class Error(val message: String) : BackupParseResult()
}

object BackupSerializer {

    fun toJson(payload: BackupPayload): String {
        val root = JSONObject()
        root.put("app", "split_buddy")
        root.put("version", payload.version)
        root.put("exportedAt", payload.exportedAt)

        root.put("groups", JSONArray().apply {
            payload.groups.forEach { g ->
                put(JSONObject().apply {
                    put("id", g.id)
                    put("name", g.name)
                    put("currencyCode", g.currencyCode)
                    put("categoryIcon", g.categoryIcon)
                    put("createdAt", g.createdAt)
                })
            }
        })

        root.put("members", JSONArray().apply {
            payload.members.forEach { m ->
                put(JSONObject().apply {
                    put("id", m.id)
                    put("groupId", m.groupId)
                    put("name", m.name)
                    put("colorIndex", m.colorIndex)
                    put("createdAt", m.createdAt)
                    put("upiId", m.upiId)
                })
            }
        })

        root.put("expenses", JSONArray().apply {
            payload.expenses.forEach { e ->
                put(JSONObject().apply {
                    put("id", e.id)
                    put("groupId", e.groupId)
                    put("title", e.title)
                    put("amountMinor", e.amountMinor)
                    put("paidByMemberId", e.paidByMemberId)
                    put("dateMillis", e.dateMillis)
                    put("createdAt", e.createdAt)
                    put("splitMode", e.splitMode)
                    put("originalAmountMinor", e.originalAmountMinor)
                    put("currencyCode", e.currencyCode)
                    put("exchangeRate", e.exchangeRate)
                    put("categoryKey", e.categoryKey)
                    if (!e.receiptPath.isNullOrBlank()) {
                        put("receiptPath", e.receiptPath)
                    }
                })
            }
        })

        root.put("expenseSplits", JSONArray().apply {
            payload.expenseSplits.forEach { s ->
                put(JSONObject().apply {
                    put("expenseId", s.expenseId)
                    put("memberId", s.memberId)
                    put("shareMinor", s.shareMinor)
                    put("inputValue", s.inputValue)
                })
            }
        })

        root.put("settlements", JSONArray().apply {
            payload.settlements.forEach { s ->
                put(JSONObject().apply {
                    put("id", s.id)
                    put("groupId", s.groupId)
                    put("fromMemberId", s.fromMemberId)
                    put("toMemberId", s.toMemberId)
                    put("amountMinor", s.amountMinor)
                    put("dateMillis", s.dateMillis)
                    put("note", s.note)
                    put("createdAt", s.createdAt)
                    put("originalAmountMinor", s.originalAmountMinor)
                    put("currencyCode", s.currencyCode)
                    put("exchangeRate", s.exchangeRate)
                })
            }
        })

        root.put("exchangeRates", JSONArray().apply {
            payload.exchangeRates.forEach { r ->
                put(JSONObject().apply {
                    put("baseCode", r.baseCode)
                    put("quoteCode", r.quoteCode)
                    put("rate", r.rate)
                    put("rateDate", r.rateDate)
                    put("fetchedAtMillis", r.fetchedAtMillis)
                })
            }
        })

        if (payload.receiptFiles.isNotEmpty()) {
            root.put("receiptFiles", JSONArray().apply {
                payload.receiptFiles.forEach { (name, base64) ->
                    put(JSONObject().apply {
                        put("name", name)
                        put("base64", base64)
                    })
                }
            })
        }

        return root.toString(2)
    }

    fun parseJson(raw: String): BackupParseResult {
        return try {
            val root = JSONObject(raw)
            val app = root.optString("app", "")
            if (app != "split_buddy") {
                return BackupParseResult.Error("This file is not a valid Split Buddy backup.")
            }
            val version = root.optInt("version", 0)
            if (version < 1 || version > BackupPayload.CURRENT_BACKUP_VERSION) {
                return BackupParseResult.Error("Unsupported backup version ($version).")
            }

            val groups = root.optJSONArray("groups").toList { obj ->
                GroupEntity(
                    id = obj.getLong("id"),
                    name = obj.getString("name"),
                    currencyCode = obj.getString("currencyCode"),
                    categoryIcon = obj.optString("categoryIcon", "trip"),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis())
                )
            }
            val groupCurrencyById = groups.associate { it.id to it.currencyCode }

            val members = root.optJSONArray("members").toList { obj ->
                MemberEntity(
                    id = obj.getLong("id"),
                    groupId = obj.getLong("groupId"),
                    name = obj.getString("name"),
                    colorIndex = obj.optInt("colorIndex", 0),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    upiId = obj.optString("upiId", "")
                )
            }

            val expenses = root.optJSONArray("expenses").toList { obj ->
                val groupId = obj.getLong("groupId")
                val amountMinor = obj.getLong("amountMinor")
                val fallbackCurrency = groupCurrencyById[groupId] ?: "INR"
                val parsedCurrency = obj.optString("currencyCode", "").ifBlank { fallbackCurrency }
                val parsedOriginal = if (obj.has("originalAmountMinor")) {
                    obj.getLong("originalAmountMinor")
                } else {
                    amountMinor
                }
                val parsedRate = obj.optDouble("exchangeRate", 1.0).takeIf { it > 0.0 && !it.isNaN() } ?: 1.0
                val parsedReceipt = obj.optString("receiptPath", "").takeIf { it.isNotBlank() && it != "null" }
                ExpenseEntity(
                    id = obj.getLong("id"),
                    groupId = groupId,
                    title = obj.getString("title"),
                    amountMinor = amountMinor,
                    paidByMemberId = obj.getLong("paidByMemberId"),
                    dateMillis = obj.optLong("dateMillis", System.currentTimeMillis()),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    splitMode = obj.optString("splitMode", SplitMode.EQUAL.key),
                    originalAmountMinor = parsedOriginal,
                    currencyCode = parsedCurrency,
                    exchangeRate = parsedRate,
                    categoryKey = obj.optString("categoryKey", ExpenseCategory.OTHER.key).ifBlank {
                        ExpenseCategory.OTHER.key
                    },
                    receiptPath = parsedReceipt
                )
            }

            val splits = root.optJSONArray("expenseSplits").toList { obj ->
                ExpenseSplitEntity(
                    expenseId = obj.getLong("expenseId"),
                    memberId = obj.getLong("memberId"),
                    shareMinor = obj.getLong("shareMinor"),
                    inputValue = obj.optDouble("inputValue", 0.0)
                )
            }

            val settlements = root.optJSONArray("settlements").toList { obj ->
                val groupId = obj.getLong("groupId")
                val amountMinor = obj.getLong("amountMinor")
                val fallbackCurrency = groupCurrencyById[groupId] ?: "INR"
                val parsedCurrency = obj.optString("currencyCode", "").ifBlank { fallbackCurrency }
                val parsedOriginal = if (obj.has("originalAmountMinor")) {
                    obj.getLong("originalAmountMinor")
                } else {
                    amountMinor
                }
                val parsedRate = obj.optDouble("exchangeRate", 1.0).takeIf { it > 0.0 && !it.isNaN() } ?: 1.0
                SettlementEntity(
                    id = obj.getLong("id"),
                    groupId = groupId,
                    fromMemberId = obj.getLong("fromMemberId"),
                    toMemberId = obj.getLong("toMemberId"),
                    amountMinor = amountMinor,
                    dateMillis = obj.optLong("dateMillis", System.currentTimeMillis()),
                    note = obj.optString("note", ""),
                    createdAt = obj.optLong("createdAt", System.currentTimeMillis()),
                    originalAmountMinor = parsedOriginal,
                    currencyCode = parsedCurrency,
                    exchangeRate = parsedRate
                )
            }

            val exchangeRates = root.optJSONArray("exchangeRates").toList { obj ->
                ExchangeRateEntity(
                    baseCode = obj.getString("baseCode").uppercase(),
                    quoteCode = obj.getString("quoteCode").uppercase(),
                    rate = obj.getDouble("rate"),
                    rateDate = obj.optString("rateDate", ""),
                    fetchedAtMillis = obj.optLong("fetchedAtMillis", System.currentTimeMillis())
                )
            }

            val receiptFiles = mutableMapOf<String, String>()
            root.optJSONArray("receiptFiles")?.let { arr ->
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val name = obj.optString("name", "")
                    val b64 = obj.optString("base64", "")
                    if (name.isNotBlank() && b64.isNotBlank()) {
                        receiptFiles[name] = b64
                    }
                }
            }

            val groupIds = groups.map { it.id }.toSet()
            val memberIds = members.map { it.id }.toSet()
            val expenseIds = expenses.map { it.id }.toSet()

            if (members.any { it.groupId !in groupIds } ||
                expenses.any { it.groupId !in groupIds || it.paidByMemberId !in memberIds } ||
                splits.any { it.expenseId !in expenseIds || it.memberId !in memberIds } ||
                settlements.any {
                    it.groupId !in groupIds ||
                        it.fromMemberId !in memberIds ||
                        it.toMemberId !in memberIds
                }
            ) {
                return BackupParseResult.Error("Backup data is incomplete or corrupted.")
            }

            BackupParseResult.Success(
                BackupPayload(
                    version = version,
                    exportedAt = root.optLong("exportedAt", System.currentTimeMillis()),
                    groups = groups,
                    members = members,
                    expenses = expenses,
                    expenseSplits = splits,
                    settlements = settlements,
                    exchangeRates = exchangeRates,
                    receiptFiles = receiptFiles
                )
            )
        } catch (_: Exception) {
            BackupParseResult.Error("Could not read backup file. Make sure it is a valid Split Buddy JSON backup.")
        }
    }

    private inline fun <T> JSONArray?.toList(mapper: (JSONObject) -> T): List<T> {
        if (this == null) return emptyList()
        return List(length()) { index -> mapper(getJSONObject(index)) }
    }
}
