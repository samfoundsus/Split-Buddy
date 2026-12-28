package com.samfoundsus.splitbuddy.data

import androidx.room.ColumnInfo
import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.Relation

enum class SplitMode(val key: String, val label: String) {
    EQUAL("EQUAL", "Equal"),
    EXACT("EXACT", "Exact"),
    PERCENTAGE("PERCENTAGE", "%"),
    SHARES("SHARES", "Shares");

    companion object {
        fun fromKey(key: String): SplitMode =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: EQUAL
    }
}

enum class ExpenseCategory(val key: String, val label: String, val colorHex: Long) {
    FOOD("food", "Food", 0xFFD96B43),
    TRAVEL("travel", "Travel", 0xFF007B83),
    STAY("stay", "Stay", 0xFF5D538C),
    SHOPPING("shopping", "Shopping", 0xFFC25B84),
    ENTERTAINMENT("entertainment", "Fun", 0xFF3A7B5C),
    UTILITIES("utilities", "Bills", 0xFFB07D2B),
    HEALTH("health", "Health", 0xFF2B6FA1),
    OTHER("other", "Other", 0xFF5B6D6D);

    companion object {
        fun fromKey(key: String?): ExpenseCategory =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: OTHER
    }
}

@Entity(tableName = "groups")
data class GroupEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val name: String,
    val currencyCode: String,
    val categoryIcon: String = "trip",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "members",
    foreignKeys = [
        ForeignKey(
            entity = GroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["groupId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index("groupId")]
)
data class MemberEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val groupId: Long,
    val name: String,
    val colorIndex: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "") val upiId: String = ""
)

@Entity(
    tableName = "expenses",
    foreignKeys = [
        ForeignKey(
            entity = GroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["groupId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = MemberEntity::class,
            parentColumns = ["id"],
            childColumns = ["paidByMemberId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index("groupId"), Index("paidByMemberId")]
)
data class ExpenseEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val groupId: Long,
    val title: String,
    val amountMinor: Long,
    val paidByMemberId: Long,
    val dateMillis: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "EQUAL") val splitMode: String = SplitMode.EQUAL.key,
    @ColumnInfo(defaultValue = "0") val originalAmountMinor: Long = amountMinor,
    @ColumnInfo(defaultValue = "") val currencyCode: String = "",
    @ColumnInfo(defaultValue = "1.0") val exchangeRate: Double = 1.0,
    @ColumnInfo(defaultValue = "other") val categoryKey: String = ExpenseCategory.OTHER.key,
    val receiptPath: String? = null
)

@Entity(
    tableName = "expense_splits",
    primaryKeys = ["expenseId", "memberId"],
    foreignKeys = [
        ForeignKey(
            entity = ExpenseEntity::class,
            parentColumns = ["id"],
            childColumns = ["expenseId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = MemberEntity::class,
            parentColumns = ["id"],
            childColumns = ["memberId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index("expenseId"), Index("memberId")]
)
data class ExpenseSplitEntity(
    val expenseId: Long,
    val memberId: Long,
    val shareMinor: Long,
    @ColumnInfo(defaultValue = "0.0") val inputValue: Double = 0.0
)

@Entity(
    tableName = "settlements",
    foreignKeys = [
        ForeignKey(
            entity = GroupEntity::class,
            parentColumns = ["id"],
            childColumns = ["groupId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = MemberEntity::class,
            parentColumns = ["id"],
            childColumns = ["fromMemberId"],
            onDelete = ForeignKey.RESTRICT
        ),
        ForeignKey(
            entity = MemberEntity::class,
            parentColumns = ["id"],
            childColumns = ["toMemberId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [Index("groupId"), Index("fromMemberId"), Index("toMemberId")]
)
data class SettlementEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val groupId: Long,
    val fromMemberId: Long,
    val toMemberId: Long,
    val amountMinor: Long,
    val dateMillis: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "") val note: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    @ColumnInfo(defaultValue = "0") val originalAmountMinor: Long = amountMinor,
    @ColumnInfo(defaultValue = "") val currencyCode: String = "",
    @ColumnInfo(defaultValue = "1.0") val exchangeRate: Double = 1.0
)

@Entity(
    tableName = "exchange_rates",
    primaryKeys = ["baseCode", "quoteCode"]
)
data class ExchangeRateEntity(
    val baseCode: String,
    val quoteCode: String,
    val rate: Double,
    val rateDate: String,
    val fetchedAtMillis: Long = System.currentTimeMillis()
)

data class ExpenseWithSplits(
    @Embedded val expense: ExpenseEntity,
    @Relation(
        parentColumn = "id",
        entityColumn = "expenseId"
    )
    val splits: List<ExpenseSplitEntity>
)

data class GroupSnapshot(
    val group: GroupEntity,
    val members: List<MemberEntity>,
    val expensesWithSplits: List<ExpenseWithSplits>,
    val settlements: List<SettlementEntity>
)

data class GroupOverview(
    val group: GroupEntity,
    val memberCount: Int,
    val expenseCount: Int,
    val totalSpendMinor: Long
)

data class MemberBalance(
    val member: MemberEntity,
    val totalPaidMinor: Long,
    val totalShareMinor: Long,
    val settledOutMinor: Long = 0L,
    val settledInMinor: Long = 0L,
    val netBalanceMinor: Long
)

data class SuggestedSettlement(
    val fromMember: MemberEntity,
    val toMember: MemberEntity,
    val amountMinor: Long
)

data class SettlementUiItem(
    val settlement: SettlementEntity,
    val fromMember: MemberEntity?,
    val toMember: MemberEntity?
)

data class ExpenseUiItem(
    val expense: ExpenseEntity,
    val paidBy: MemberEntity?,
    val participantCount: Int,
    val perPersonMinor: Long,
    val participantIds: List<Long>,
    val splitMode: SplitMode = SplitMode.fromKey(expense.splitMode),
    val category: ExpenseCategory = ExpenseCategory.fromKey(expense.categoryKey)
)

data class SpendingChartSlice(
    val label: String,
    val amountMinor: Long,
    val colorHex: Long
)

enum class GroupCategory(val key: String, val label: String) {
    TRIP("trip", "Trip"),
    HOME("home", "Home"),
    DINING("dining", "Dining"),
    EVENT("event", "Event"),
    WEEKEND("weekend", "Weekend"),
    OTHER("other", "General");

    companion object {
        fun fromKey(key: String): GroupCategory =
            entries.firstOrNull { it.key == key } ?: TRIP
    }
}
