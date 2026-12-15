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
        // v3 at 90acb3c, v4 at 01986a7). All changes are additive columns;
        // no table is dropped or recreated.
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

        fun build(context: Context): TornDatabase =
            Room.databaseBuilder(context, TornDatabase::class.java, "torn.db")
                .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4)
                // Destructive fallback retained for debug builds only; release
                // builds must use the explicit migrations above.
                .fallbackToDestructiveMigration(dropAllTables = true)
                .build()
    }
}