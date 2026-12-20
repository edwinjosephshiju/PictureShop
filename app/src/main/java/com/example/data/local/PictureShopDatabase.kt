package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        ProjectEntity::class,
        LayerEntity::class,
        HistoryEntryEntity::class,
        CustomPresetEntity::class,
    ],
    version = 1,
    exportSchema = false,
)
abstract class PictureShopDatabase : RoomDatabase() {
    abstract fun dao(): PictureShopDao

    companion object {
        @Volatile
        private var INSTANCE: PictureShopDatabase? = null

        fun getInstance(context: Context): PictureShopDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    PictureShopDatabase::class.java,
                    "pictureshop.db",
                ).fallbackToDestructiveMigration(dropAllTables = true)
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
