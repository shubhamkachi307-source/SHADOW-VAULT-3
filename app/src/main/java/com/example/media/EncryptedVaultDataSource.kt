package com.example.media

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import com.example.security.CryptoVaultManager
import java.io.EOFException
import java.io.File
import java.io.IOException

/**
 * Custom Media3 DataSource that decrypts chunked AES-256-GCM .svlt video files on the fly
 * in memory with O(1) random-access seeking. Never writes plaintext video to disk.
 */
@OptIn(UnstableApi::class)
class EncryptedVaultDataSource(
    private val cryptoVaultManager: CryptoVaultManager
) : BaseDataSource(/* isNetwork = */ false) {

    private var uri: Uri? = null
    private var reader: CryptoVaultManager.VaultRandomAccessReader? = null
    private var position: Long = 0L
    private var bytesRemaining: Long = 0L
    private var opened = false

    override fun open(dataSpec: DataSpec): Long {
        uri = dataSpec.uri
        transferInitializing(dataSpec)

        val path = dataSpec.uri.path ?: throw IOException("Missing encrypted vault file path")
        val file = File(path)
        if (!file.exists()) throw IOException("Encrypted vault file not found: $path")

        val randomAccess = try {
            cryptoVaultManager.openRandomAccessReader(file)
        } catch (t: Throwable) {
            throw IOException("Failed to open encrypted vault stream", t)
        }
        reader = randomAccess

        val totalSize = randomAccess.originalSize
        if (dataSpec.position > totalSize) {
            randomAccess.close()
            reader = null
            throw EOFException("Requested position beyond encrypted payload size")
        }

        position = dataSpec.position
        bytesRemaining = if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
            minOf(dataSpec.length, totalSize - position)
        } else {
            totalSize - position
        }

        opened = true
        transferStarted(dataSpec)
        return bytesRemaining
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (length == 0) return 0
        if (bytesRemaining == 0L) return C.RESULT_END_OF_INPUT

        val activeReader = reader ?: return C.RESULT_END_OF_INPUT
        val maxToRead = minOf(length.toLong(), bytesRemaining).toInt()
        val bytesRead = try {
            activeReader.readAt(position, buffer, offset, maxToRead)
        } catch (t: Throwable) {
            throw IOException("AES-256-GCM chunk decryption failed", t)
        }

        if (bytesRead <= 0) return C.RESULT_END_OF_INPUT

        position += bytesRead
        bytesRemaining -= bytesRead
        bytesTransferred(bytesRead)
        return bytesRead
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        uri = null
        try {
            reader?.close()
        } finally {
            reader = null
            if (opened) {
                opened = false
                transferEnded()
            }
        }
    }

    class Factory(
        private val cryptoVaultManager: CryptoVaultManager
    ) : DataSource.Factory {
        override fun createDataSource(): DataSource {
            return EncryptedVaultDataSource(cryptoVaultManager)
        }
    }
}
