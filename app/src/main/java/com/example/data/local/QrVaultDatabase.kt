package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [QrRecordEntity::class],
    version = 1,
    exportSchema = false
)
abstract class QrVaultDatabase : RoomDatabase() {
    abstract fun qrRecordDao(): QrRecordDao

    companion object {
        @Volatile
        private var INSTANCE: QrVaultDatabase? = null

        fun getInstance(context: Context): QrVaultDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    QrVaultDatabase::class.java,
                    "qrvault_local.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
