package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverters
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        VaultItemEntity::class,
        AlbumEntity::class,
        VaultNoteEntity::class,
        SecurityLogEntity::class
    ],
    version = 2,
    exportSchema = false
)
@TypeConverters(VaultTypeConverters::class)
abstract class ShadowVaultDatabase : RoomDatabase() {
    abstract fun vaultItemDao(): VaultItemDao
    abstract fun albumDao(): AlbumDao
    abstract fun vaultNoteDao(): VaultNoteDao
    abstract fun securityLogDao(): SecurityLogDao

    companion object {
        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE vault_items ADD COLUMN isFavorite INTEGER NOT NULL DEFAULT 0")
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `vault_notes` (
                        `id` TEXT NOT NULL,
                        `encryptedTitleB64` TEXT NOT NULL,
                        `encryptedBodyB64` TEXT NOT NULL,
                        `isPinned` INTEGER NOT NULL DEFAULT 0,
                        `updatedAt` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `security_logs` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `eventType` TEXT NOT NULL,
                        `detail` TEXT NOT NULL,
                        `isAlert` INTEGER NOT NULL DEFAULT 0,
                        `acknowledged` INTEGER NOT NULL DEFAULT 0,
                        `timestamp` INTEGER NOT NULL
                    )
                    """.trimIndent()
                )
            }
        }

        fun create(context: Context): ShadowVaultDatabase {
            return Room.databaseBuilder(
                context.applicationContext,
                ShadowVaultDatabase::class.java,
                "shadow_vault.db"
            )
                .addMigrations(MIGRATION_1_2)
                .build()
        }
    }
}
