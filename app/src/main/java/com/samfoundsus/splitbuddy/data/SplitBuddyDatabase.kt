package com.samfoundsus.splitbuddy.data

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        GroupEntity::class,
        MemberEntity::class,
        ExpenseEntity::class,
        ExpenseSplitEntity::class,
        SettlementEntity::class,
        ExchangeRateEntity::class
    ],
    version = 4,
    exportSchema = false
)
abstract class SplitBuddyDatabase : RoomDatabase() {
    abstract fun splitBuddyDao(): SplitBuddyDao

    companion object {
        @Volatile
        private var instance: SplitBuddyDatabase? = null

        val MIGRATION_1_2: Migration = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `expenses` ADD COLUMN `splitMode` TEXT NOT NULL DEFAULT 'EQUAL'")
                db.execSQL("ALTER TABLE `expense_splits` ADD COLUMN `inputValue` REAL NOT NULL DEFAULT 0.0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `settlements` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `groupId` INTEGER NOT NULL,
                        `fromMemberId` INTEGER NOT NULL,
                        `toMemberId` INTEGER NOT NULL,
                        `amountMinor` INTEGER NOT NULL,
                        `dateMillis` INTEGER NOT NULL,
                        `note` TEXT NOT NULL DEFAULT '',
                        `createdAt` INTEGER NOT NULL,
                        FOREIGN KEY(`groupId`) REFERENCES `groups`(`id`) ON UPDATE NO ACTION ON DELETE CASCADE,
                        FOREIGN KEY(`fromMemberId`) REFERENCES `members`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT,
                        FOREIGN KEY(`toMemberId`) REFERENCES `members`(`id`) ON UPDATE NO ACTION ON DELETE RESTRICT
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_settlements_groupId` ON `settlements` (`groupId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_settlements_fromMemberId` ON `settlements` (`fromMemberId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_settlements_toMemberId` ON `settlements` (`toMemberId`)")
            }
        }

        val MIGRATION_2_3: Migration = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `expenses` ADD COLUMN `originalAmountMinor` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE `expenses` SET `originalAmountMinor` = `amountMinor`")
                db.execSQL("ALTER TABLE `expenses` ADD COLUMN `currencyCode` TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    "UPDATE `expenses` SET `currencyCode` = COALESCE((SELECT `currencyCode` FROM `groups` WHERE `groups`.`id` = `expenses`.`groupId`), 'INR')"
                )
                db.execSQL("ALTER TABLE `expenses` ADD COLUMN `exchangeRate` REAL NOT NULL DEFAULT 1.0")

                db.execSQL("ALTER TABLE `settlements` ADD COLUMN `originalAmountMinor` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("UPDATE `settlements` SET `originalAmountMinor` = `amountMinor`")
                db.execSQL("ALTER TABLE `settlements` ADD COLUMN `currencyCode` TEXT NOT NULL DEFAULT ''")
                db.execSQL(
                    "UPDATE `settlements` SET `currencyCode` = COALESCE((SELECT `currencyCode` FROM `groups` WHERE `groups`.`id` = `settlements`.`groupId`), 'INR')"
                )
                db.execSQL("ALTER TABLE `settlements` ADD COLUMN `exchangeRate` REAL NOT NULL DEFAULT 1.0")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `exchange_rates` (
                        `baseCode` TEXT NOT NULL,
                        `quoteCode` TEXT NOT NULL,
                        `rate` REAL NOT NULL,
                        `rateDate` TEXT NOT NULL,
                        `fetchedAtMillis` INTEGER NOT NULL,
                        PRIMARY KEY(`baseCode`, `quoteCode`)
                    )
                    """.trimIndent()
                )
            }
        }

        val MIGRATION_3_4: Migration = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `expenses` ADD COLUMN `categoryKey` TEXT NOT NULL DEFAULT 'other'")
                db.execSQL("ALTER TABLE `expenses` ADD COLUMN `receiptPath` TEXT")
                db.execSQL("ALTER TABLE `members` ADD COLUMN `upiId` TEXT NOT NULL DEFAULT ''")
            }
        }

        fun getInstance(context: Context): SplitBuddyDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    SplitBuddyDatabase::class.java,
                    "split_buddy.db"
                )
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
