package com.torn.efficient.core.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        StatusEntity::class,
        EventEntity::class,
        ChainTargetEntity::class,
        ChainStateEntity::class,
    ],
    version = 4,
    exportSchema = false,
)
abstract class TornDatabase : RoomDatabase() {
    abstract fun statusDao(): StatusDao
    abstract fun eventDao(): EventDao
    abstract fun chainDao(): ChainDao

    companion object {
        fun build(context: Context): TornDatabase =
            Room.databaseBuilder(context, TornDatabase::class.java, "torn.db")
                .fallbackToDestructiveMigration()
                .build()
    }
}