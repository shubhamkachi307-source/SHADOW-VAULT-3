package com.example.security

import android.os.Build
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyInfo
import android.security.keystore.KeyProperties
import java.io.ByteArrayOutputStream
import java.io.Closeable
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec

interface MasterKeyProvider {
    fun getOrCreateSecretKey(): SecretKey
    fun isHardwareBacked(): Boolean
}

class AndroidKeystoreMasterKeyProvider(
    private val keyAlias: String = DEFAULT_KEY_ALIAS
) : MasterKeyProvider {

    companion object {
        const val DEFAULT_KEY_ALIAS = "shadow_vault_master_aes256_v1"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
    }

    override fun getOrCreateSecretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(keyAlias, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_AES,
            ANDROID_KEYSTORE
        )
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()

        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    @Suppress("DEPRECATION")
    override fun isHardwareBacked(): Boolean {
        return try {
            val key = getOrCreateSecretKey()
            val factory = SecretKeyFactory.getInstance(key.algorithm, ANDROID_KEYSTORE)
            val keyInfo = factory.getKeySpec(key, KeyInfo::class.java) as KeyInfo
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                keyInfo.securityLevel == KeyProperties.SECURITY_LEVEL_TRUSTED_ENVIRONMENT ||
                    keyInfo.securityLevel == KeyProperties.SECURITY_LEVEL_STRONGBOX
            } else {
                keyInfo.isInsideSecureHardware
            }
        } catch (_: Exception) {
            false
        }
    }
}

class CryptoVaultManager(
    private val keyProvider: MasterKeyProvider = AndroidKeystoreMasterKeyProvider()
) {
    companion object {
        private val MAGIC = byteArrayOf('S'.code.toByte(), 'V'.code.toByte(), 'L'.code.toByte(), 'T'.code.toByte())
        private const val FORMAT_VERSION = 1
        private const val HEADER_SIZE = 16 // 4 magic + 4 version + 8 plaintext size
        const val PLAIN_CHUNK_SIZE = 65536 // 64 KB
        private const val GCM_IV_LENGTH = 12
        private const val GCM_TAG_BITS = 128
        private const val GCM_TAG_BYTES = 16
        private const val RECORD_STRIDE = GCM_IV_LENGTH + PLAIN_CHUNK_SIZE + GCM_TAG_BYTES
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }

    private val secureRandom = SecureRandom()

    fun isHardwareBacked(): Boolean = keyProvider.isHardwareBacked()

    fun generateSalt(length: Int = 16): ByteArray {
        val salt = ByteArray(length)
        secureRandom.nextBytes(salt)
        return salt
    }

    /**
     * Encrypts a small in-memory payload (e.g., encrypted preferences or thumbnail)
     * Format: [12-byte IV][ciphertext + 16-byte GCM tag]
     */
    fun encryptBytes(plainBytes: ByteArray): ByteArray {
        val secretKey = keyProvider.getOrCreateSecretKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        val iv = cipher.iv
        require(iv.size == GCM_IV_LENGTH) { "Unexpected GCM IV length: ${iv.size}" }
        val cipherText = cipher.doFinal(plainBytes)
        return ByteBuffer.allocate(GCM_IV_LENGTH + cipherText.size)
            .put(iv)
            .put(cipherText)
            .array()
    }

    /**
     * Decrypts a payload produced by [encryptBytes].
     */
    fun decryptBytes(encryptedBytes: ByteArray): ByteArray {
        require(encryptedBytes.size > GCM_IV_LENGTH + GCM_TAG_BYTES) { "Corrupted encrypted payload" }
        val iv = encryptedBytes.copyOfRange(0, GCM_IV_LENGTH)
        val cipherText = encryptedBytes.copyOfRange(GCM_IV_LENGTH, encryptedBytes.size)
        val secretKey = keyProvider.getOrCreateSecretKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(cipherText)
    }

    /**
     * Streams plaintext from [input] into an authenticated chunked AES-256-GCM file at [destFile].
     * Returns total plaintext bytes written.
     */
    fun encryptStreamToFile(input: InputStream, destFile: File): Long {
        destFile.parentFile?.mkdirs()
        val tempFile = File(destFile.parentFile, "${destFile.name}.tmp")
        val secretKey = keyProvider.getOrCreateSecretKey()

        var totalPlainBytes = 0L
        try {
            RandomAccessFile(tempFile, "rw").use { raf ->
                raf.setLength(0)
                // Write placeholder header; original size updated once stream finishes
                raf.write(buildHeader(0L))

                val buffer = ByteArray(PLAIN_CHUNK_SIZE)
                var chunkIndex = 0L
                while (true) {
                    val bytesRead = readFullyOrEof(input, buffer)
                    if (bytesRead <= 0) break

                    val cipher = Cipher.getInstance(TRANSFORMATION)
                    cipher.init(Cipher.ENCRYPT_MODE, secretKey)
                    val iv = cipher.iv
                    require(iv.size == GCM_IV_LENGTH) { "Unexpected GCM IV length: ${iv.size}" }
                    cipher.updateAAD(buildChunkAad(chunkIndex, bytesRead))
                    val encryptedChunk = cipher.doFinal(buffer, 0, bytesRead)

                    raf.write(iv)
                    raf.write(encryptedChunk)

                    totalPlainBytes += bytesRead
                    chunkIndex++
                }

                // Patch original plaintext size into header
                raf.seek(0)
                raf.write(buildHeader(totalPlainBytes))
            }

            if (destFile.exists()) destFile.delete()
            check(tempFile.renameTo(destFile)) { "Failed to finalize encrypted vault file" }
            return totalPlainBytes
        } catch (t: Throwable) {
            tempFile.delete()
            throw t
        }
    }

    /**
     * Decrypts a chunked .svlt file directly to [output] without intermediate plaintext files.
     */
    fun decryptFileToStream(sourceFile: File, output: OutputStream) {
        openRandomAccessReader(sourceFile).use { reader ->
            val totalSize = reader.originalSize
            val buffer = ByteArray(PLAIN_CHUNK_SIZE)
            var offset = 0L
            while (offset < totalSize) {
                val read = reader.readAt(offset, buffer, 0, buffer.size)
                if (read <= 0) break
                output.write(buffer, 0, read)
                offset += read
            }
            output.flush()
        }
    }

    /**
     * Decrypts an entire encrypted photo/thumbnail into memory.
     */
    fun decryptFileToBytes(sourceFile: File): ByteArray {
        val baos = ByteArrayOutputStream()
        decryptFileToStream(sourceFile, baos)
        return baos.toByteArray()
    }

    fun openRandomAccessReader(sourceFile: File): VaultRandomAccessReader {
        return VaultRandomAccessReader(sourceFile, keyProvider)
    }

    private fun buildHeader(originalSize: Long): ByteArray {
        return ByteBuffer.allocate(HEADER_SIZE)
            .put(MAGIC)
            .putInt(FORMAT_VERSION)
            .putLong(originalSize)
            .array()
    }

    private fun buildChunkAad(chunkIndex: Long, plainLen: Int): ByteArray {
        return ByteBuffer.allocate(12)
            .putLong(chunkIndex)
            .putInt(plainLen)
            .array()
    }

    private fun readFullyOrEof(input: InputStream, buffer: ByteArray): Int {
        var totalRead = 0
        while (totalRead < buffer.size) {
            val read = input.read(buffer, totalRead, buffer.size - totalRead)
            if (read == -1) break
            totalRead += read
        }
        return totalRead
    }

    class VaultRandomAccessReader(
        sourceFile: File,
        private val keyProvider: MasterKeyProvider
    ) : Closeable {
        private val raf = RandomAccessFile(sourceFile, "r")
        val originalSize: Long

        private var cachedChunkIndex: Long = -1L
        private var cachedPlainChunk: ByteArray = ByteArray(0)

        init {
            val headerBytes = ByteArray(HEADER_SIZE)
            raf.readFully(headerBytes)
            val buf = ByteBuffer.wrap(headerBytes)
            val magic = ByteArray(4)
            buf.get(magic)
            require(magic.contentEquals(MAGIC)) { "Invalid Shadow Vault file header" }
            val version = buf.int
            require(version == FORMAT_VERSION) { "Unsupported Shadow Vault file version: $version" }
            originalSize = buf.long
            require(originalSize >= 0L) { "Invalid Shadow Vault payload size" }
        }

        @Synchronized
        fun readAt(position: Long, dest: ByteArray, destOffset: Int, length: Int): Int {
            if (position >= originalSize || length == 0) return -1
            val remainingInFile = originalSize - position
            val toRead = minOf(length.toLong(), remainingInFile).toInt()

            var copied = 0
            while (copied < toRead) {
                val currentPos = position + copied
                val chunkIndex = currentPos / PLAIN_CHUNK_SIZE
                val offsetInChunk = (currentPos % PLAIN_CHUNK_SIZE).toInt()
                val plainChunk = loadChunk(chunkIndex)
                val availableInChunk = plainChunk.size - offsetInChunk
                val step = minOf(toRead - copied, availableInChunk)
                System.arraycopy(plainChunk, offsetInChunk, dest, destOffset + copied, step)
                copied += step
            }
            return copied
        }

        private fun loadChunk(chunkIndex: Long): ByteArray {
            if (chunkIndex == cachedChunkIndex) return cachedPlainChunk

            val chunkStartPlain = chunkIndex * PLAIN_CHUNK_SIZE
            val expectedPlainLen = minOf(
                PLAIN_CHUNK_SIZE.toLong(),
                originalSize - chunkStartPlain
            ).toInt()
            require(expectedPlainLen > 0) { "Chunk index out of bounds: $chunkIndex" }

            val encOffset = HEADER_SIZE.toLong() + chunkIndex * RECORD_STRIDE.toLong()
            raf.seek(encOffset)

            val iv = ByteArray(GCM_IV_LENGTH)
            raf.readFully(iv)

            val cipherBytes = ByteArray(expectedPlainLen + GCM_TAG_BYTES)
            raf.readFully(cipherBytes)

            val secretKey = keyProvider.getOrCreateSecretKey()
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_BITS, iv))
            val aad = ByteBuffer.allocate(12)
                .putLong(chunkIndex)
                .putInt(expectedPlainLen)
                .array()
            cipher.updateAAD(aad)

            val decrypted = cipher.doFinal(cipherBytes)
            cachedChunkIndex = chunkIndex
            cachedPlainChunk = decrypted
            return decrypted
        }

        override fun close() {
            cachedPlainChunk = ByteArray(0)
            cachedChunkIndex = -1L
            raf.close()
        }
    }
}
