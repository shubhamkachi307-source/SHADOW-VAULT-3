package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface VaultItemDao {
    @Query("SELECT * FROM vault_items ORDER BY createdAt DESC")
    fun observeAllItems(): Flow<List<VaultItemEntity>>

    @Query("SELECT * FROM vault_items WHERE mediaType = :mediaType ORDER BY createdAt DESC")
    fun observeByType(mediaType: MediaType): Flow<List<VaultItemEntity>>

    @Query("SELECT * FROM vault_items WHERE albumId = :albumId ORDER BY createdAt DESC")
    fun observeByAlbum(albumId: String): Flow<List<VaultItemEntity>>

    @Query("SELECT * FROM vault_items WHERE id = :id")
    fun observeById(id: String): Flow<VaultItemEntity?>

    @Query("SELECT * FROM vault_items WHERE id = :id")
    suspend fun getById(id: String): VaultItemEntity?

    @Query("SELECT * FROM vault_items WHERE id IN (:ids)")
    suspend fun getByIds(ids: List<String>): List<VaultItemEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: VaultItemEntity)

    @Query("UPDATE vault_items SET displayName = :newName WHERE id = :id")
    suspend fun renameItem(id: String, newName: String)

    @Query("UPDATE vault_items SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean)

    @Query("UPDATE vault_items SET albumId = :albumId WHERE id IN (:ids)")
    suspend fun assignToAlbum(ids: List<String>, albumId: String?)

    @Query("DELETE FROM vault_items WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM vault_items WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<String>)
}

@Dao
interface AlbumDao {
    @Query(
        """
        SELECT a.id, a.name, a.coverItemId, a.createdAt,
               COUNT(v.id) AS itemCount,
               (SELECT v2.id FROM vault_items v2 WHERE v2.albumId = a.id ORDER BY v2.createdAt DESC LIMIT 1) AS latestItemId
        FROM albums a
        LEFT JOIN vault_items v ON v.albumId = a.id
        GROUP BY a.id
        ORDER BY a.createdAt DESC
        """
    )
    fun observeAlbumsWithCounts(): Flow<List<AlbumSummary>>

    @Query("SELECT * FROM albums WHERE id = :id")
    fun observeAlbumById(id: String): Flow<AlbumEntity?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(album: AlbumEntity)

    @Query("UPDATE albums SET name = :newName WHERE id = :id")
    suspend fun renameAlbum(id: String, newName: String)

    @Query("DELETE FROM albums WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface VaultNoteDao {
    @Query("SELECT * FROM vault_notes ORDER BY isPinned DESC, updatedAt DESC")
    fun observeAllNotes(): Flow<List<VaultNoteEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(note: VaultNoteEntity)

    @Query("DELETE FROM vault_notes WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface SecurityLogDao {
    @Query("SELECT * FROM security_logs ORDER BY timestamp DESC LIMIT 100")
    fun observeRecentLogs(): Flow<List<SecurityLogEntity>>

    @Query("SELECT COUNT(*) FROM security_logs WHERE isAlert = 1 AND acknowledged = 0")
    fun observeUnreadAlertCount(): Flow<Int>

    @Insert
    suspend fun insert(log: SecurityLogEntity)

    @Query("UPDATE security_logs SET acknowledged = 1 WHERE acknowledged = 0")
    suspend fun acknowledgeAllAlerts()

    @Query("DELETE FROM security_logs")
    suspend fun clearAll()
}
