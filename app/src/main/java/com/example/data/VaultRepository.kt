package com.example.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Base64
import com.example.data.local.AlbumDao
import com.example.data.local.AlbumEntity
import com.example.data.local.AlbumSummary
import com.example.data.local.MediaType
import com.example.data.local.SecurityLogDao
import com.example.data.local.SecurityLogEntity
import com.example.data.local.VaultItemDao
import com.example.data.local.VaultItemEntity
import com.example.data.local.VaultNoteDao
import com.example.data.local.VaultNoteEntity
import com.example.security.CryptoVaultManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.util.UUID

data class ImportSummary(
    val importedCount: Int,
    val failedCount: Int
)

data class DecryptedVaultNote(
    val id: String,
    val title: String,
    val body: String,
    val isPinned: Boolean,
    val updatedAt: Long
)

class VaultRepository(
    private val context: Context,
    private val vaultItemDao: VaultItemDao,
    private val albumDao: AlbumDao,
    private val vaultNoteDao: VaultNoteDao,
    private val securityLogDao: SecurityLogDao,
    private val cryptoVaultManager: CryptoVaultManager
) {
    private val blobsDir: File by lazy {
        File(context.filesDir, "vault_blobs").apply { mkdirs() }
    }
    private val thumbsDir: File by lazy {
        File(context.filesDir, "vault_thumbs").apply { mkdirs() }
    }

    val allItems: Flow<List<VaultItemEntity>> = vaultItemDao.observeAllItems()
    val photos: Flow<List<VaultItemEntity>> = vaultItemDao.observeByType(MediaType.PHOTO)
    val videos: Flow<List<VaultItemEntity>> = vaultItemDao.observeByType(MediaType.VIDEO)
    val albums: Flow<List<AlbumSummary>> = albumDao.observeAlbumsWithCounts()
    val securityLogs: Flow<List<SecurityLogEntity>> = securityLogDao.observeRecentLogs()
    val unreadSecurityAlerts: Flow<Int> = securityLogDao.observeUnreadAlertCount()
    val notes: Flow<List<DecryptedVaultNote>> = vaultNoteDao.observeAllNotes().map { list ->
        list.map { entity ->
            val title = runCatching {
                String(
                    cryptoVaultManager.decryptBytes(Base64.decode(entity.encryptedTitleB64, Base64.NO_WRAP)),
                    Charsets.UTF_8
                )
            }.getOrDefault("Encrypted Note")
            val body = runCatching {
                String(
                    cryptoVaultManager.decryptBytes(Base64.decode(entity.encryptedBodyB64, Base64.NO_WRAP)),
                    Charsets.UTF_8
                )
            }.getOrDefault("")
            DecryptedVaultNote(
                id = entity.id,
                title = title,
                body = body,
                isPinned = entity.isPinned,
                updatedAt = entity.updatedAt
            )
        }
    }

    fun observeAlbum(albumId: String): Flow<AlbumEntity?> = albumDao.observeAlbumById(albumId)
    fun observeAlbumItems(albumId: String): Flow<List<VaultItemEntity>> = vaultItemDao.observeByAlbum(albumId)
    fun observeItem(itemId: String): Flow<VaultItemEntity?> = vaultItemDao.observeById(itemId)

    suspend fun getItem(itemId: String): VaultItemEntity? = vaultItemDao.getById(itemId)

    /**
     * Copies selected photos/videos from Android Photo Picker into encrypted app-private storage.
     * Original gallery files are NEVER modified or deleted.
     */
    suspend fun importMediaUris(
        uris: List<Uri>,
        targetAlbumId: String? = null,
        onProgress: (completed: Int, total: Int) -> Unit = { _, _ -> }
    ): ImportSummary = withContext(Dispatchers.IO) {
        var imported = 0
        var failed = 0
        val total = uris.size

        uris.forEachIndexed { index, uri ->
            runCatching {
                importSingleUri(uri, targetAlbumId)
            }.onSuccess {
                imported++
            }.onFailure {
                failed++
            }
            onProgress(index + 1, total)
        }
        ImportSummary(importedCount = imported, failedCount = failed)
    }

    private suspend fun importSingleUri(uri: Uri, targetAlbumId: String?) {
        val resolver = context.contentResolver
        val rawMime = resolver.getType(uri) ?: "application/octet-stream"
        val isVideo = rawMime.startsWith("video/")
        val mediaType = if (isVideo) MediaType.VIDEO else MediaType.PHOTO
        val fallbackExt = if (isVideo) "mp4" else "jpg"
        val displayName = queryDisplayName(uri) ?: "Vault_${System.currentTimeMillis()}.$fallbackExt"

        val id = UUID.randomUUID().toString()
        val blobFile = File(blobsDir, "$id.svlt")
        val thumbFile = File(thumbsDir, "$id.svlt")

        try {
            val originalSize = resolver.openInputStream(uri)?.use { input ->
                cryptoVaultManager.encryptStreamToFile(input, blobFile)
            } ?: error("Unable to open selected media stream")

            var durationMs = 0L
            val thumbBytes = if (isVideo) {
                val (bytes, dur) = extractVideoThumbnailAndDuration(uri)
                durationMs = dur
                bytes
            } else {
                extractImageThumbnail(uri)
            }

            if (thumbBytes != null && thumbBytes.isNotEmpty()) {
                cryptoVaultManager.encryptStreamToFile(ByteArrayInputStream(thumbBytes), thumbFile)
            }

            val entity = VaultItemEntity(
                id = id,
                displayName = displayName,
                mediaType = mediaType,
                mimeType = rawMime,
                encryptedBlobPath = blobFile.absolutePath,
                encryptedThumbPath = if (thumbFile.exists()) thumbFile.absolutePath else "",
                originalSizeBytes = originalSize,
                durationMs = durationMs,
                albumId = targetAlbumId,
                createdAt = System.currentTimeMillis()
            )
            vaultItemDao.insert(entity)
        } catch (t: Throwable) {
            blobFile.delete()
            thumbFile.delete()
            throw t
        }
    }

    suspend fun decryptThumbnailBytes(itemId: String): ByteArray? = withContext(Dispatchers.IO) {
        val item = vaultItemDao.getById(itemId) ?: return@withContext null
        val thumbPath = item.encryptedThumbPath
        if (thumbPath.isNotBlank()) {
            val thumbFile = File(thumbPath)
            if (thumbFile.exists()) {
                return@withContext runCatching {
                    cryptoVaultManager.decryptFileToBytes(thumbFile)
                }.getOrNull()
            }
        }
        if (item.mediaType == MediaType.PHOTO) {
            val blobFile = File(item.encryptedBlobPath)
            if (blobFile.exists()) {
                return@withContext runCatching {
                    cryptoVaultManager.decryptFileToBytes(blobFile)
                }.getOrNull()
            }
        }
        null
    }

    suspend fun decryptFullPhotoBytes(itemId: String): ByteArray? = withContext(Dispatchers.IO) {
        val item = vaultItemDao.getById(itemId) ?: return@withContext null
        val blobFile = File(item.encryptedBlobPath)
        if (!blobFile.exists()) return@withContext null
        runCatching { cryptoVaultManager.decryptFileToBytes(blobFile) }.getOrNull()
    }

    suspend fun renameItem(itemId: String, newName: String) {
        val sanitized = newName.trim()
        if (sanitized.isNotEmpty()) {
            vaultItemDao.renameItem(itemId, sanitized)
        }
    }

    suspend fun toggleFavorite(itemId: String, isFavorite: Boolean) {
        vaultItemDao.setFavorite(itemId, isFavorite)
    }

    suspend fun saveEncryptedNote(
        noteId: String?,
        title: String,
        body: String,
        isPinned: Boolean
    ) = withContext(Dispatchers.IO) {
        val id = noteId ?: UUID.randomUUID().toString()
        val encTitle = Base64.encodeToString(
            cryptoVaultManager.encryptBytes(title.trim().toByteArray(Charsets.UTF_8)),
            Base64.NO_WRAP
        )
        val encBody = Base64.encodeToString(
            cryptoVaultManager.encryptBytes(body.toByteArray(Charsets.UTF_8)),
            Base64.NO_WRAP
        )
        vaultNoteDao.upsert(
            VaultNoteEntity(
                id = id,
                encryptedTitleB64 = encTitle,
                encryptedBodyB64 = encBody,
                isPinned = isPinned,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteNote(noteId: String) = withContext(Dispatchers.IO) {
        vaultNoteDao.deleteById(noteId)
    }

    suspend fun logSecurityEvent(eventType: String, detail: String, isAlert: Boolean) =
        withContext(Dispatchers.IO) {
            securityLogDao.insert(
                SecurityLogEntity(
                    eventType = eventType,
                    detail = detail,
                    isAlert = isAlert,
                    acknowledged = !isAlert,
                    timestamp = System.currentTimeMillis()
                )
            )
        }

    suspend fun acknowledgeSecurityAlerts() = withContext(Dispatchers.IO) {
        securityLogDao.acknowledgeAllAlerts()
    }

    suspend fun clearSecurityLogs() = withContext(Dispatchers.IO) {
        securityLogDao.clearAll()
    }

    suspend fun moveItemsToAlbum(itemIds: List<String>, albumId: String?) {
        if (itemIds.isNotEmpty()) {
            vaultItemDao.assignToAlbum(itemIds, albumId)
        }
    }

    suspend fun deleteItems(itemIds: List<String>) = withContext(Dispatchers.IO) {
        if (itemIds.isEmpty()) return@withContext
        val items = vaultItemDao.getByIds(itemIds)
        items.forEach { item ->
            File(item.encryptedBlobPath).delete()
            if (item.encryptedThumbPath.isNotBlank()) {
                File(item.encryptedThumbPath).delete()
            }
        }
        vaultItemDao.deleteByIds(itemIds)
    }

    suspend fun createAlbum(name: String): String {
        val id = UUID.randomUUID().toString()
        albumDao.insert(AlbumEntity(id = id, name = name.trim()))
        return id
    }

    suspend fun renameAlbum(albumId: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isNotEmpty()) {
            albumDao.renameAlbum(albumId, trimmed)
        }
    }

    suspend fun deleteAlbum(albumId: String) {
        albumDao.deleteById(albumId)
    }

    /**
     * Restores an encrypted vault item into the device Gallery via MediaStore (API 29+)
     * or returns false if SAF URI export is required on API < 29.
     */
    suspend fun restoreItemToGallery(
        itemId: String,
        deleteFromVaultAfterRestore: Boolean
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val item = vaultItemDao.getById(itemId) ?: error("Vault item not found")
            val blobFile = File(item.encryptedBlobPath)
            check(blobFile.exists()) { "Encrypted vault file missing" }

            val resolver = context.contentResolver
            val isVideo = item.mediaType == MediaType.VIDEO
            val collection = if (isVideo) {
                MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            } else {
                MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
            }

            val relativeDir = if (isVideo) {
                "${Environment.DIRECTORY_MOVIES}/ShadowVault"
            } else {
                "${Environment.DIRECTORY_PICTURES}/ShadowVault"
            }

            val values = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, item.displayName)
                put(MediaStore.MediaColumns.MIME_TYPE, item.mimeType)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.MediaColumns.RELATIVE_PATH, relativeDir)
                    put(MediaStore.MediaColumns.IS_PENDING, 1)
                }
            }

            val insertedUri = resolver.insert(collection, values)
                ?: error("Could not create MediaStore gallery entry")

            try {
                resolver.openOutputStream(insertedUri)?.use { out ->
                    cryptoVaultManager.decryptFileToStream(blobFile, out)
                } ?: error("Failed to open gallery output stream")

                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    val readyValues = ContentValues().apply {
                        put(MediaStore.MediaColumns.IS_PENDING, 0)
                    }
                    resolver.update(insertedUri, readyValues, null, null)
                }
            } catch (t: Throwable) {
                resolver.delete(insertedUri, null, null)
                throw t
            }

            if (deleteFromVaultAfterRestore) {
                deleteItems(listOf(itemId))
            }

            relativeDir
        }
    }

    /**
     * Restores an encrypted vault item to a user-chosen SAF destination URI (supports API 24-28 fallback too).
     */
    suspend fun restoreItemToUri(
        itemId: String,
        destinationUri: Uri,
        deleteFromVaultAfterRestore: Boolean
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val item = vaultItemDao.getById(itemId) ?: error("Vault item not found")
            val blobFile = File(item.encryptedBlobPath)
            check(blobFile.exists()) { "Encrypted vault file missing" }

            context.contentResolver.openOutputStream(destinationUri)?.use { out ->
                cryptoVaultManager.decryptFileToStream(blobFile, out)
            } ?: error("Unable to open target output stream")

            if (deleteFromVaultAfterRestore) {
                deleteItems(listOf(itemId))
            }
        }
    }

    private fun queryDisplayName(uri: Uri): String? {
        return context.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) cursor.getString(idx) else null
            } else {
                null
            }
        }
    }

    private fun extractImageThumbnail(uri: Uri): ByteArray? {
        return runCatching {
            val bitmap = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    val maxDim = maxOf(info.size.width, info.size.height)
                    if (maxDim > 420) {
                        val scale = 420f / maxDim
                        decoder.setTargetSize(
                            (info.size.width * scale).toInt().coerceAtLeast(1),
                            (info.size.height * scale).toInt().coerceAtLeast(1)
                        )
                    }
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            } else {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, bounds)
                }
                val sample = calculateInSampleSize(bounds.outWidth, bounds.outHeight, 420, 420)
                val opts = BitmapFactory.Options().apply { inSampleSize = sample }
                context.contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, opts)
                }
            } ?: return null

            val baos = ByteArrayOutputStream()
            bitmap.compress(Bitmap.CompressFormat.JPEG, 82, baos)
            bitmap.recycle()
            baos.toByteArray()
        }.getOrNull()
    }

    private fun extractVideoThumbnailAndDuration(uri: Uri): Pair<ByteArray?, Long> {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, uri)
            val durationMs = retriever
                .extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                ?.toLongOrNull() ?: 0L
            val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: return Pair(null, durationMs)
            val scaled = scaleBitmapDown(frame, 420)
            val baos = ByteArrayOutputStream()
            scaled.compress(Bitmap.CompressFormat.JPEG, 82, baos)
            if (scaled !== frame) frame.recycle()
            scaled.recycle()
            Pair(baos.toByteArray(), durationMs)
        } catch (_: Exception) {
            Pair(null, 0L)
        } finally {
            runCatching { retriever.release() }
        }
    }

    private fun scaleBitmapDown(src: Bitmap, maxEdge: Int): Bitmap {
        val maxDim = maxOf(src.width, src.height)
        if (maxDim <= maxEdge) return src
        val ratio = maxEdge.toFloat() / maxDim.toFloat()
        return Bitmap.createScaledBitmap(
            src,
            (src.width * ratio).toInt().coerceAtLeast(1),
            (src.height * ratio).toInt().coerceAtLeast(1),
            true
        )
    }

    private fun calculateInSampleSize(width: Int, height: Int, reqW: Int, reqH: Int): Int {
        var inSampleSize = 1
        if (height > reqH || width > reqW) {
            val halfH = height / 2
            val halfW = width / 2
            while (halfH / inSampleSize >= reqH && halfW / inSampleSize >= reqW) {
                inSampleSize *= 2
            }
        }
        return inSampleSize
    }
}
