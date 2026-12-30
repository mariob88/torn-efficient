package com.torn.efficient.core.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        StatusEntity::class,
        EventEntity::class,
        ChainTargetEntity::class,
        ChainStateEntity::class,
        StockEntity::class,
        UserStockEntity::class,
        StockTransactionEntity::class,
        StockChartCacheEntity::class,
        StockWatchlistEntity::class,
        PriceAlertEntity::class,
    ],
    version = 9,
    exportSchema = true,
)
abstract class TornDatabase : RoomDatabase() {
    abstract fun statusDao(): StatusDao
    abstract fun eventDao(): EventDao
    abstract fun chainDao(): ChainDao
    abstract fun stockDao(): StockDao

    companion object {
        // Migrations for historical schema versions (v1 at bc29a3e, v2 at a3cd6e8,
        // v3 at 90acb3c, v4 at 01986a7, v5 = chain watcher, v6 = avatar URL,
        // v7 = drug-addiction percentage on the status main card,
        // v8 = points balance on the status main card).
        // All changes are additive columns; no table is dropped or recreated.
        //
        // IMPORTANT: every statement is its own execSQL call. Android's
        // SQLiteDatabase.execSQL() executes only the FIRST statement of a
        // multi-statement string and silently drops the rest ("Multiple
        // statements separated by semicolons are not supported" — official
        // docs), which leaves the schema half-migrated and fails Room's
        // post-migration validation.
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // v1 -> v2: a3cd6e8 (job, cooldowns, education, battle stats, OC, faction, war, bank, hof)
                db.execSQL("ALTER TABLE status ADD COLUMN jobPoints INTEGER")
                db.execSQL("ALTER TABLE status ADD COLUMN workEndurance INTEGER")
                db.execSQL("ALTER TABLE status ADD COLUMN workIntelligence INTEGER")
                db.execSQL("ALTER TABLE status ADD COLUMN workManualLabor INTEGER")
                db.execSQL("ALTER TABLE status ADD COLUMN workTotal INTEGER")
                db.execSQL("ALTER TABLE status ADD COLUMN drugUntil INTEGER")
                db.execSQL("ALTER TABLE status ADD COLUMN medicalUntil INTEGER")
                db.execSQL("ALTER TABLE status ADD COLUMN boosterUntil INTEGER")
                db.execSQL("ALTER TABLE status ADD COLUMN educationCourseId INTEGER")
                db.execSQL("ALTER TABLE status ADD COLUMN educationCourseName TEXT")
                db.execSQL("ALTER TABLE status ADD COLUMN educationUntil INTEGER")
                db.execSQL("ALTER TABLE status ADD COLUMN battleStrength INTEGER")
                db.execSQL("ALTER TABLE status ADD COLUMN battleStrengthModifier INTEGER")
                db.execSQL("ALTER TABLE status ADD COLUMN battleDefense INTEGER")
                db.execSQL("ALTER TABLE status ADD COLUMN battleDefenseModifier INTEGER")
                db.execSQL("ALTER TABLE status ADD COLUMN battleSpeed INTEGER")
                db.execSQL("ALTER TABLE status ADD COLUMN battleSpeedModifier INTEGER")
                db.execSQL("ALTER TABLE status ADD COLUMN battleDexterity INTEGER")
                db.execSQL("ALTER TABLE status ADD COLUMN battleDexterityModifier INTEGER")
                db.execSQL("ALTER TABLE status ADD COLUMN battleTotal INTEGER")
                db.execSQL("ALTER TABLE status ADD COLUMN ocName TEXT")
                db.execSQL("ALTER TABLE status ADD COLUMN ocDifficulty INTEGER")
                db.execSQL("ALTER TABLE status ADD COLUMN ocStatus TEXT")
                db.execSQL("ALTER TABLE status ADD COLUMN ocReadyAt INTEGER")
                db.execSQL("ALTER TABLE status ADD COLUMN ocExpiresAt INTEGER")
                db.execSQL("ALTER TABLE status ADD COLUMN factionId INTEGER")
                db.execSQL("ALTER TABLE status ADD COLUMN factionName TEXT")
                db.execSQL("ALTER TABLE status ADD COLUMN factionTag TEXT")
                db.execSQL("ALTER TABLE status ADD COLUMN factionPosition TEXT")
                db.execSQL("ALTER TABLE status ADD COLUMN warOpponent TEXT")
                db.execSQL("ALTER TABLE status ADD COLUMN warMode TEXT")
                db.execSQL("ALTER TABLE status ADD COLUMN warOurScore INTEGER")
                db.execSQL("ALTER TABLE status ADD COLUMN warTheirScore INTEGER")
                db.execSQL("ALTER TABLE status ADD COLUMN warTarget INTEGER")
                db.execSQL("ALTER TABLE status ADD COLUMN warStart INTEGER")
                db.execSQL("ALTER TABLE status ADD COLUMN warEnd INTEGER")
                db.execSQL("ALTER TABLE status ADD COLUMN bankAmount INTEGER")
                db.execSQL("ALTER TABLE status ADD COLUMN bankProfit INTEGER")
                db.execSQL("ALTER TABLE status ADD COLUMN bankUntil INTEGER")
                db.execSQL("ALTER TABLE status ADD COLUMN bankRate REAL")
                db.execSQL("ALTER TABLE status ADD COLUMN hofAttacks INTEGER")
                db.execSQL("ALTER TABLE status ADD COLUMN hofDefends INTEGER")
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // v2 -> v3: 90acb3c (HOF positions)
                db.execSQL("ALTER TABLE status ADD COLUMN hofBattleStatsPosition INTEGER")
                db.execSQL("ALTER TABLE status ADD COLUMN hofRankPosition INTEGER")
                db.execSQL("ALTER TABLE status ADD COLUMN hofLevelPosition INTEGER")
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // v3 -> v4: 01986a7 (war IDs, rules, chains)
                // Note: warOurChain and warTheirChain are NOT NULL with default 0
                db.execSQL("ALTER TABLE status ADD COLUMN warId INTEGER")
                db.execSQL("ALTER TABLE status ADD COLUMN warOpponentId INTEGER")
                db.execSQL("ALTER TABLE status ADD COLUMN warOpponentTag TEXT")
                db.execSQL("ALTER TABLE status ADD COLUMN warRules TEXT")
                db.execSQL("ALTER TABLE status ADD COLUMN warOurChain INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE status ADD COLUMN warTheirChain INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE status ADD COLUMN warWinnerId INTEGER")
            }
        }

        val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // v4 -> v5: chain watcher (chain-redesign plan §5.1). Additive
                // ALTERs only — no table recreation, no data loss. New columns on
                // chain_targets are nullable; `origin` gets a 'MANUAL' default so
                // legacy rows keep a valid provenance.
                db.execSQL("ALTER TABLE chain_targets ADD COLUMN playerId INTEGER")
                db.execSQL("ALTER TABLE chain_targets ADD COLUMN level INTEGER")
                db.execSQL("ALTER TABLE chain_targets ADD COLUMN factionId INTEGER")
                db.execSQL("ALTER TABLE chain_targets ADD COLUMN state TEXT")
                db.execSQL("ALTER TABLE chain_targets ADD COLUMN statusDescription TEXT")
                db.execSQL("ALTER TABLE chain_targets ADD COLUMN statusDetails TEXT")
                db.execSQL("ALTER TABLE chain_targets ADD COLUMN statusUntil INTEGER")
                db.execSQL("ALTER TABLE chain_targets ADD COLUMN lastActionStatus TEXT")
                db.execSQL("ALTER TABLE chain_targets ADD COLUMN lastActionAt INTEGER")
                db.execSQL("ALTER TABLE chain_targets ADD COLUMN origin TEXT NOT NULL DEFAULT 'MANUAL'")
                db.execSQL("ALTER TABLE chain_targets ADD COLUMN originRef INTEGER")
                db.execSQL("ALTER TABLE chain_targets ADD COLUMN lastCheckedAt INTEGER")
                db.execSQL("ALTER TABLE chain_state ADD COLUMN factionId INTEGER")
                db.execSQL("ALTER TABLE chain_state ADD COLUMN chainId INTEGER")
                db.execSQL("ALTER TABLE chain_state ADD COLUMN current INTEGER")
                db.execSQL("ALTER TABLE chain_state ADD COLUMN max INTEGER")
                db.execSQL("ALTER TABLE chain_state ADD COLUMN timeout INTEGER")
                db.execSQL("ALTER TABLE chain_state ADD COLUMN modifier REAL")
                db.execSQL("ALTER TABLE chain_state ADD COLUMN cooldown INTEGER")
                db.execSQL("ALTER TABLE chain_state ADD COLUMN start INTEGER")
                db.execSQL("ALTER TABLE chain_state ADD COLUMN end INTEGER")
                db.execSQL("ALTER TABLE chain_state ADD COLUMN fetchedAtElapsed INTEGER")
                db.execSQL("ALTER TABLE chain_state ADD COLUMN lastChainId INTEGER")
                db.execSQL("ALTER TABLE chain_state ADD COLUMN lastDroppedChainId INTEGER")
            }
        }

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // v5 -> v6: avatar URL from Torn's image CDN.
                db.execSQL("ALTER TABLE status ADD COLUMN profileImageUrl TEXT")
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // v6 -> v7: drug-addiction percentage on the status main card (#107).
                // Nullable: no addiction icon means no value, and legacy rows get null.
                db.execSQL("ALTER TABLE status ADD COLUMN addictionPercent INTEGER")
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // v7 -> v8: Torn points balance on the status main card (#104).
                // Renumbered from 6->7 when #107 (#118) landed first on develop.
                db.execSQL("ALTER TABLE status ADD COLUMN points INTEGER NOT NULL DEFAULT 0")
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // v8 -> v9: stock market tab. Purely additive — new tables only,
                // no existing table or column is touched.
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `stocks` (" +
                        "`id` INTEGER NOT NULL, `name` TEXT NOT NULL, `acronym` TEXT NOT NULL, " +
                        "`logoUrl` TEXT, `portfolioLogoUrl` TEXT, `price` REAL NOT NULL, " +
                        "`marketCap` INTEGER NOT NULL, `shares` INTEGER NOT NULL, " +
                        "`investors` INTEGER NOT NULL, `bonusPassive` INTEGER NOT NULL, " +
                        "`bonusFrequency` INTEGER NOT NULL, `bonusRequirement` INTEGER NOT NULL, " +
                        "`bonusDescription` TEXT, `updatedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `user_stocks` (" +
                        "`stockId` INTEGER NOT NULL, `shares` INTEGER NOT NULL, " +
                        "`bonusAvailable` INTEGER NOT NULL, `bonusIncrement` INTEGER NOT NULL, " +
                        "`bonusProgress` INTEGER NOT NULL, `bonusFrequency` INTEGER NOT NULL, " +
                        "`updatedAt` INTEGER NOT NULL, PRIMARY KEY(`stockId`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `stock_transactions` (" +
                        "`stockId` INTEGER NOT NULL, `transactionId` INTEGER NOT NULL, " +
                        "`shares` INTEGER NOT NULL, `price` REAL NOT NULL, " +
                        "`timestamp` INTEGER NOT NULL, PRIMARY KEY(`stockId`, `transactionId`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `stock_chart_cache` (" +
                        "`stockId` INTEGER NOT NULL, `range` TEXT NOT NULL, " +
                        "`fetchedAt` INTEGER NOT NULL, `payload` TEXT NOT NULL, " +
                        "PRIMARY KEY(`stockId`, `range`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `stock_watchlist` (" +
                        "`stockId` INTEGER NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`stockId`))",
                )
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `stock_alerts` (" +
                        "`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `stockId` INTEGER NOT NULL, " +
                        "`direction` TEXT NOT NULL, `threshold` REAL NOT NULL, " +
                        "`enabled` INTEGER NOT NULL, `conditionMet` INTEGER NOT NULL, " +
                        "`lastTriggeredAt` INTEGER, `lastTriggeredPrice` REAL, " +
                        "`createdAt` INTEGER NOT NULL)",
                )
                db.execSQL(
                    "CREATE INDEX IF NOT EXISTS `index_stock_alerts_stockId` ON `stock_alerts` (`stockId`)",
                )
            }
        }

        fun build(context: Context): TornDatabase =
            Room.databaseBuilder(context, TornDatabase::class.java, "torn.db")
                .addMigrations(
                    MIGRATION_1_2,
                    MIGRATION_2_3,
                    MIGRATION_3_4,
                    MIGRATION_4_5,
                    MIGRATION_5_6,
                    MIGRATION_6_7,
                    MIGRATION_7_8,
                    MIGRATION_8_9,
                )
                // Destructive fallback retained for debug builds only; release
                // builds must use the explicit migrations above.
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
    }
}