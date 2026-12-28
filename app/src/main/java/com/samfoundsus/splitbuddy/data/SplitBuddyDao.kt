package com.samfoundsus.splitbuddy.data

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface SplitBuddyDao {

    @Query("SELECT * FROM groups ORDER BY createdAt DESC")
    fun observeGroups(): Flow<List<GroupEntity>>

    @Query("SELECT * FROM groups ORDER BY createdAt ASC")
    suspend fun getAllGroupsSnapshot(): List<GroupEntity>

    @Query("SELECT * FROM groups WHERE id = :groupId")
    fun observeGroup(groupId: Long): Flow<GroupEntity?>

    @Query("SELECT * FROM groups WHERE id = :groupId")
    suspend fun getGroupById(groupId: Long): GroupEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroup(group: GroupEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGroups(groups: List<GroupEntity>)

    @Update
    suspend fun updateGroup(group: GroupEntity)

    @Delete
    suspend fun deleteGroup(group: GroupEntity)

    @Query("DELETE FROM groups WHERE id IN (:groupIds)")
    suspend fun deleteGroupsByIds(groupIds: List<Long>)

    @Query("SELECT * FROM members ORDER BY createdAt ASC, id ASC")
    fun observeAllMembers(): Flow<List<MemberEntity>>

    @Query("SELECT * FROM members ORDER BY createdAt ASC, id ASC")
    suspend fun getAllMembersSnapshot(): List<MemberEntity>

    @Query("SELECT * FROM members WHERE groupId = :groupId ORDER BY createdAt ASC, id ASC")
    fun observeMembersForGroup(groupId: Long): Flow<List<MemberEntity>>

    @Query("SELECT * FROM members WHERE groupId = :groupId ORDER BY createdAt ASC, id ASC")
    suspend fun getMembersForGroupSnapshot(groupId: Long): List<MemberEntity>

    @Query("SELECT COUNT(*) FROM members WHERE groupId = :groupId")
    suspend fun countMembersInGroup(groupId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMember(member: MemberEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertMembers(members: List<MemberEntity>)

    @Update
    suspend fun updateMember(member: MemberEntity)

    @Delete
    suspend fun deleteMember(member: MemberEntity)

    @Query("DELETE FROM members WHERE id IN (:memberIds)")
    suspend fun deleteMembersByIds(memberIds: List<Long>)

    @Query("SELECT * FROM expenses ORDER BY dateMillis DESC, id DESC")
    fun observeAllExpenses(): Flow<List<ExpenseEntity>>

    @Query("SELECT * FROM expenses ORDER BY createdAt ASC, id ASC")
    suspend fun getAllExpensesSnapshot(): List<ExpenseEntity>

    @Transaction
    @Query("SELECT * FROM expenses WHERE groupId = :groupId ORDER BY dateMillis DESC, id DESC")
    fun observeExpensesWithSplits(groupId: Long): Flow<List<ExpenseWithSplits>>

    @Transaction
    @Query("SELECT * FROM expenses WHERE groupId = :groupId")
    suspend fun getExpensesWithSplitsSnapshot(groupId: Long): List<ExpenseWithSplits>

    @Transaction
    @Query("SELECT * FROM expenses WHERE id IN (:expenseIds)")
    suspend fun getExpensesWithSplitsByIds(expenseIds: List<Long>): List<ExpenseWithSplits>

    @Transaction
    @Query("SELECT * FROM expenses WHERE id = :expenseId")
    suspend fun getExpenseWithSplits(expenseId: Long): ExpenseWithSplits?

    @Query("SELECT COUNT(*) FROM expenses WHERE paidByMemberId = :memberId")
    suspend fun countExpensesPaidBy(memberId: Long): Int

    @Query("SELECT COUNT(*) FROM expense_splits WHERE memberId = :memberId")
    suspend fun countSplitsForMember(memberId: Long): Int

    @Query("SELECT * FROM expense_splits")
    suspend fun getAllSplitsSnapshot(): List<ExpenseSplitEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpense(expense: ExpenseEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertExpenses(expenses: List<ExpenseEntity>)

    @Update
    suspend fun updateExpense(expense: ExpenseEntity)

    @Query("DELETE FROM expenses WHERE id = :expenseId")
    suspend fun deleteExpenseById(expenseId: Long)

    @Query("DELETE FROM expenses WHERE id IN (:expenseIds)")
    suspend fun deleteExpensesByIds(expenseIds: List<Long>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSplits(splits: List<ExpenseSplitEntity>)

    @Query("DELETE FROM expense_splits WHERE expenseId = :expenseId")
    suspend fun deleteSplitsForExpense(expenseId: Long)

    @Query("SELECT * FROM settlements WHERE groupId = :groupId ORDER BY dateMillis DESC, id DESC")
    fun observeSettlementsForGroup(groupId: Long): Flow<List<SettlementEntity>>

    @Query("SELECT * FROM settlements WHERE groupId = :groupId")
    suspend fun getSettlementsForGroupSnapshot(groupId: Long): List<SettlementEntity>

    @Query("SELECT * FROM settlements WHERE id IN (:settlementIds)")
    suspend fun getSettlementsByIds(settlementIds: List<Long>): List<SettlementEntity>

    @Query("SELECT * FROM settlements ORDER BY createdAt ASC, id ASC")
    suspend fun getAllSettlementsSnapshot(): List<SettlementEntity>

    @Query("SELECT COUNT(*) FROM settlements WHERE fromMemberId = :memberId OR toMemberId = :memberId")
    suspend fun countSettlementsForMember(memberId: Long): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSettlement(settlement: SettlementEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSettlements(settlements: List<SettlementEntity>)

    @Update
    suspend fun updateSettlement(settlement: SettlementEntity)

    @Query("DELETE FROM settlements WHERE id = :settlementId")
    suspend fun deleteSettlementById(settlementId: Long)

    @Query("DELETE FROM settlements WHERE id IN (:settlementIds)")
    suspend fun deleteSettlementsByIds(settlementIds: List<Long>)

    // Exchange rates cache
    @Query("SELECT * FROM exchange_rates")
    suspend fun getAllExchangeRatesSnapshot(): List<ExchangeRateEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertExchangeRates(rates: List<ExchangeRateEntity>)

    @Query("DELETE FROM expense_splits")
    suspend fun clearSplits()

    @Query("DELETE FROM settlements")
    suspend fun clearSettlements()

    @Query("DELETE FROM expenses")
    suspend fun clearExpenses()

    @Query("DELETE FROM members")
    suspend fun clearMembers()

    @Query("DELETE FROM groups")
    suspend fun clearGroups()

    @Query("DELETE FROM exchange_rates")
    suspend fun clearExchangeRates()

    @Transaction
    suspend fun insertExpenseWithSplits(
        expense: ExpenseEntity,
        splits: List<ExpenseSplitEntity>
    ): Long {
        val id = insertExpense(expense)
        val keyedSplits = splits.map { it.copy(expenseId = id) }
        insertSplits(keyedSplits)
        return id
    }

    @Transaction
    suspend fun restoreExpensesWithSplits(entries: List<ExpenseWithSplits>) {
        if (entries.isEmpty()) return
        insertExpenses(entries.map { it.expense })
        val allSplits = entries.flatMap { it.splits }
        if (allSplits.isNotEmpty()) insertSplits(allSplits)
    }

    @Transaction
    suspend fun restoreGroupSnapshots(snapshots: List<GroupSnapshot>) {
        if (snapshots.isEmpty()) return
        insertGroups(snapshots.map { it.group })
        val members = snapshots.flatMap { it.members }
        if (members.isNotEmpty()) insertMembers(members)
        val expenses = snapshots.flatMap { snap -> snap.expensesWithSplits.map { it.expense } }
        if (expenses.isNotEmpty()) insertExpenses(expenses)
        val splits = snapshots.flatMap { snap -> snap.expensesWithSplits.flatMap { it.splits } }
        if (splits.isNotEmpty()) insertSplits(splits)
        val settlements = snapshots.flatMap { it.settlements }
        if (settlements.isNotEmpty()) insertSettlements(settlements)
    }

    @Transaction
    suspend fun updateExpenseWithSplits(
        expense: ExpenseEntity,
        splits: List<ExpenseSplitEntity>
    ) {
        updateExpense(expense)
        deleteSplitsForExpense(expense.id)
        val keyedSplits = splits.map { it.copy(expenseId = expense.id) }
        insertSplits(keyedSplits)
    }

    @Transaction
    suspend fun recalculateGroupCurrency(
        updatedGroup: GroupEntity,
        updatedExpenses: List<Pair<ExpenseEntity, List<ExpenseSplitEntity>>>,
        updatedSettlements: List<SettlementEntity>
    ) {
        updateGroup(updatedGroup)
        updatedExpenses.forEach { (expense, splits) ->
            updateExpense(expense)
            deleteSplitsForExpense(expense.id)
            insertSplits(splits)
        }
        updatedSettlements.forEach { settlement ->
            updateSettlement(settlement)
        }
    }

    @Transaction
    suspend fun replaceAllData(payload: BackupPayload) {
        clearSplits()
        clearSettlements()
        clearExpenses()
        clearMembers()
        clearGroups()
        if (payload.groups.isNotEmpty()) insertGroups(payload.groups)
        if (payload.members.isNotEmpty()) insertMembers(payload.members)
        if (payload.expenses.isNotEmpty()) insertExpenses(payload.expenses)
        if (payload.expenseSplits.isNotEmpty()) insertSplits(payload.expenseSplits)
        if (payload.settlements.isNotEmpty()) insertSettlements(payload.settlements)
        if (payload.exchangeRates.isNotEmpty()) {
            clearExchangeRates()
            upsertExchangeRates(payload.exchangeRates)
        }
    }
}
