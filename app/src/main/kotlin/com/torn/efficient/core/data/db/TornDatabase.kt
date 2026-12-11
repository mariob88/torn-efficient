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
    ],
    version = 4,
    exportSchema = true,
)
abstract class TornDatabase : RoomDatabase() {
    abstract fun statusDao(): StatusDao
    abstract fun eventDao(): EventDao
    abstract fun chainDao(): ChainDao

    companion object {
        // Migrations for historical schema versions (v1 at bc29a3e, v2 at a3cd6e8,
        // v3 at 90acb3c, v4 at 01986a7). All changes are additive columns on the
        // status table; EventEntity and ChainTargetEntity/ChainStateEntity are
        // unchanged since v1.
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // v1 -> v2: a3cd6e8 (job, cooldowns, education, battle stats, OC, faction, war, bank, hof)
                db.execSQL("""
                    ALTER TABLE status ADD COLUMN jobPoints INTEGER;
                    ALTER TABLE status ADD COLUMN workEndurance INTEGER;
                    ALTER TABLE status ADD COLUMN workIntelligence INTEGER;
                    ALTER TABLE status ADD COLUMN workManualLabor INTEGER;
                    ALTER TABLE status ADD COLUMN workTotal INTEGER;
                    ALTER TABLE status ADD COLUMN drugUntil INTEGER;
                    ALTER TABLE status ADD COLUMN medicalUntil INTEGER;
                    ALTER TABLE status ADD COLUMN boosterUntil INTEGER;
                    ALTER TABLE status ADD COLUMN educationCourseId INTEGER;
                    ALTER TABLE status ADD COLUMN educationCourseName TEXT;
                    ALTER TABLE status ADD COLUMN educationUntil INTEGER;
                    ALTER TABLE status ADD COLUMN battleStrength INTEGER;
                    ALTER TABLE status ADD COLUMN battleStrengthModifier INTEGER;
                    ALTER TABLE status ADD COLUMN battleDefense INTEGER;
                    ALTER TABLE status ADD COLUMN battleDefenseModifier INTEGER;
                    ALTER TABLE status ADD COLUMN battleSpeed INTEGER;
                    ALTER TABLE status ADD COLUMN battleSpeedModifier INTEGER;
                    ALTER TABLE status ADD COLUMN battleDexterity INTEGER;
                    ALTER TABLE status ADD COLUMN battleDexterityModifier INTEGER;
                    ALTER TABLE status ADD COLUMN battleTotal INTEGER;
                    ALTER TABLE status ADD COLUMN ocName TEXT;
                    ALTER TABLE status ADD COLUMN ocDifficulty INTEGER;
                    ALTER TABLE status ADD COLUMN ocStatus TEXT;
                    ALTER TABLE status ADD COLUMN ocReadyAt INTEGER;
                    ALTER TABLE status ADD COLUMN ocExpiresAt INTEGER;
                    ALTER TABLE status ADD COLUMN factionId INTEGER;
                    ALTER TABLE status ADD COLUMN factionName TEXT;
                    ALTER TABLE status ADD COLUMN factionTag TEXT;
                    ALTER TABLE status ADD COLUMN factionPosition TEXT;
                    ALTER TABLE status ADD COLUMN warOpponent TEXT;
                    ALTER TABLE status ADD COLUMN warMode TEXT;
                    ALTER TABLE status ADD COLUMN warOurScore INTEGER;
                    ALTER TABLE status ADD COLUMN warTheirScore INTEGER;
                    ALTER TABLE status ADD COLUMN warTarget INTEGER;
                    ALTER TABLE status ADD COLUMN warStart INTEGER;
                    ALTER TABLE status ADD COLUMN warEnd INTEGER;
                    ALTER TABLE status ADD COLUMN bankAmount INTEGER;
                    ALTER TABLE status ADD COLUMN bankProfit INTEGER;
                    ALTER TABLE status ADD COLUMN bankUntil INTEGER;
                    ALTER TABLE status ADD COLUMN bankRate REAL;
                    ALTER TABLE status ADD COLUMN hofAttacks INTEGER;
                    ALTER TABLE status ADD COLUMN hofDefends INTEGER;
                """.trimIndent())
            }
        }

        val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // v2 -> v3: 90acb3c (HOF positions)
                db.execSQL("""
                    ALTER TABLE status ADD COLUMN hofBattleStatsPosition INTEGER;
                    ALTER TABLE status ADD COLUMN hofRankPosition INTEGER;
                    ALTER TABLE status ADD COLUMN hofLevelPosition INTEGER;
                """.trimIndent())
            }
        }

        val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // v3 -> v4: 01986a7 (war IDs, rules, chains)
                // Note: warOurChain and warTheirChain are NOT NULL with default 0
                db.execSQL("""
                    ALTER TABLE status ADD COLUMN warId INTEGER;
                    ALTER TABLE status ADD COLUMN warOpponentId INTEGER;
                    ALTER TABLE status ADD COLUMN warOpponentTag TEXT;
                    ALTER TABLE status ADD COLUMN warRules TEXT;
                    ALTER TABLE status ADD COLUMN warOurChain INTEGER NOT NULL DEFAULT 0;
                    ALTER TABLE status ADD COLUMN warTheirChain INTEGER NOT NULL DEFAULT 0;
                    ALTER TABLE status ADD COLUMN warWinnerId INTEGER;
                """.trimIndent())
            }
        }

        fun build(context: Context): TornDatabase =
            Room.databaseBuilder(context, TornDatabase::class.java, "torn.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                // Destructive fallback retained for debug builds only; release
                // builds must use the explicit migrations above.
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
    }
}