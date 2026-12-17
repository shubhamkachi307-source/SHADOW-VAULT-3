package com.example.data.local

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import androidx.room.TypeConverter

enum class MediaType {
    PHOTO,
    VIDEO
}

class VaultTypeConverters {
    @TypeConverter
    fun fromMediaType(value: MediaType): String = value.name

    @TypeConverter
    fun toMediaType(value: String): MediaType = MediaType.valueOf(value)
}

@Entity(tableName = "albums")
data class AlbumEntity(
    @PrimaryKey val id: String,
    val name: String,
    val coverItemId: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(
    tableName = "vault_items",
    foreignKeys = [
        ForeignKey(
            entity = AlbumEntity::class,
            parentColumns = ["id"],
            childColumns = ["albumId"],
            onDelete = ForeignKey.SET_NULL
        )
    ],
    indices = [
        Index(value = ["albumId"]),
        Index(value = ["mediaType"])
    ]
)
data class VaultItemEntity(
    @PrimaryKey val id: String,
    val displayName: String,
    val mediaType: MediaType,
    val mimeType: String,
    val encryptedBlobPath: String,
    val encryptedThumbPath: String,
    val originalSizeBytes: Long,
    val durationMs: Long = 0L,
    val albumId: String? = null,
    val isFavorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "vault_notes")
data class VaultNoteEntity(
    @PrimaryKey val id: String,
    val encryptedTitleB64: String,
    val encryptedBodyB64: String,
    val isPinned: Boolean = false,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "security_logs")
data class SecurityLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val eventType: String, // UNLOCK_SUCCESS, PIN_FAILED, LOCKOUT_TRIGGERED, PIN_RECOVERED
    val detail: String,
    val isAlert: Boolean = false,
    val acknowledged: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

data class AlbumSummary(
    val id: String,
    val name: String,
    val coverItemId: String?,
    val createdAt: Long,
    val itemCount: Int,
    val latestItemId: String?
)
