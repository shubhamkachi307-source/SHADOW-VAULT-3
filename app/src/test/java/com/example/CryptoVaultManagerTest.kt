package com.example

import com.example.security.CryptoVaultManager
import com.example.security.MasterKeyProvider
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.RandomAccessFile
import javax.crypto.AEADBadTagException
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

private class InMemoryAesKeyProvider : MasterKeyProvider {
    private val key: SecretKey by lazy {
        KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    }

    override fun getOrCreateSecretKey(): SecretKey = key
    override fun isHardwareBacked(): Boolean = false
}

class CryptoVaultManagerTest {

    @get:Rule
    val tempFolder = TemporaryFolder()

    private val crypto = CryptoVaultManager(InMemoryAesKeyProvider())

    @Test
    fun `encryptBytes and decryptBytes round trip succeeds`() {
        val secret = "ShadowVault-PIN-Salt-Check".toByteArray(Charsets.UTF_8)
        val encrypted = crypto.encryptBytes(secret)
        val decrypted = crypto.decryptBytes(encrypted)
        assertArrayEquals(secret, decrypted)
    }

    @Test
    fun `chunked stream encryption supports multi-chunk decrypt and random access seek`() {
        // 150 KB spans 3 chunks (64 KB + 64 KB + 22 KB)
        val payloadSize = 150 * 1024 + 137
        val plainBytes = ByteArray(payloadSize) { idx -> ((idx * 31 + 7) and 0xFF).toByte() }
        val encFile = File(tempFolder.root, "video_test.svlt")

        val written = crypto.encryptStreamToFile(ByteArrayInputStream(plainBytes), encFile)
        assertEquals(payloadSize.toLong(), written)

        val fullOut = ByteArrayOutputStream()
        crypto.decryptFileToStream(encFile, fullOut)
        assertArrayEquals(plainBytes, fullOut.toByteArray())

        // Random-access seek crossing chunk 0 -> chunk 1 boundary
        crypto.openRandomAccessReader(encFile).use { reader ->
            assertEquals(payloadSize.toLong(), reader.originalSize)
            val seekOffset = 65500L
            val sliceLen = 250
            val slice = ByteArray(sliceLen)
            val read = reader.readAt(seekOffset, slice, 0, sliceLen)
            assertEquals(sliceLen, read)
            assertArrayEquals(
                plainBytes.copyOfRange(seekOffset.toInt(), seekOffset.toInt() + sliceLen),
                slice
            )
        }
    }

    @Test
    fun `tampered ciphertext fails GCM authentication`() {
        val plainBytes = ByteArray(4096) { it.toByte() }
        val encFile = File(tempFolder.root, "tamper.svlt")
        crypto.encryptStreamToFile(ByteArrayInputStream(plainBytes), encFile)

        // Flip a byte inside the encrypted chunk payload
        RandomAccessFile(encFile, "rw").use { raf ->
            raf.seek(36L)
            val original = raf.readByte()
            raf.seek(36L)
            raf.writeByte(original.toInt() xor 0xFF)
        }

        assertThrows(AEADBadTagException::class.java) {
            crypto.decryptFileToBytes(encFile)
        }
    }
}
