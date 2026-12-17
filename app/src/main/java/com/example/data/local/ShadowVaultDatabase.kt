package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters

@Database(
    entities = [VaultItemEntity::class, AlbumEntity::class],
    version = 1,
    exportSchema = false
)
@TypeConverters(VaultTypeConverters::class)
abstract class ShadowVaultDatabase : RoomDatabase() {
    abstract fun vaultItemDao(): VaultItemDao
    abstract fun albumDao(): AlbumDao

    companion object {
        fun create(context: Context): ShadowVaultDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                ShadowVaultDatabase::class.java,
                "shadow_vault.db"
            ).build()
        }
    }
}
