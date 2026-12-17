package com.example

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.AlbumEntity
import com.example.data.local.MediaType
import com.example.data.local.ShadowVaultDatabase
import com.example.data.local.VaultItemEntity
import com.example.security.AuthManager
import com.example.security.CryptoVaultManager
import com.example.security.MasterKeyProvider
import com.example.security.PinVerifyResult
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

private class RobolectricAesKeyProvider : MasterKeyProvider {
    private val key: SecretKey by lazy {
        KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
    }
    override fun getOrCreateSecretKey(): SecretKey = key
    override fun isHardwareBacked(): Boolean = false
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var context: Context
    private lateinit var db: ShadowVaultDatabase

    @Before
    fun setup() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, ShadowVaultDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun teardown() {
        db.close()
    }

    @Test
    fun `app name is Shadow Vault`() {
        assertEquals("Shadow Vault", context.getString(R.string.app_name))
    }

    @Test
    fun `auth manager hashes PIN and verifies recovery key and security question`() = runBlocking {
        val crypto = CryptoVaultManager(RobolectricAesKeyProvider())
        val auth = AuthManager(context, crypto)
        val recoveryKey = auth.generateRecoveryKey()

        auth.configurePinAndRecovery(
            pin = "482910",
            recoveryKey = recoveryKey,
            securityQuestion = "Favorite city?",
            securityAnswer = "Kyoto"
        )

        assertTrue(auth.isPinConfigured())
        assertEquals(PinVerifyResult.Success, auth.verifyPin("482910"))
        assertTrue(auth.verifyPin("000000") is PinVerifyResult.Invalid)
        assertTrue(auth.verifyRecoveryKey(recoveryKey))
        assertFalse(auth.verifyRecoveryKey("AAAA-BBBB-CCCC-DDDD-EEEE-FFFF"))
        assertTrue(auth.verifySecurityAnswer("  kyoto "))
        assertFalse(auth.verifySecurityAnswer("Osaka"))

        auth.updatePin("918273")
        assertEquals(PinVerifyResult.Success, auth.verifyPin("918273"))
    }

    @Test
    fun `room database manages vault items and private albums`() = runBlocking {
        val albumDao = db.albumDao()
        val itemDao = db.vaultItemDao()

        albumDao.insert(AlbumEntity(id = "alb-1", name = "Passports"))
        itemDao.insert(
            VaultItemEntity(
                id = "item-1",
                displayName = "passport_front.jpg",
                mediaType = MediaType.PHOTO,
                mimeType = "image/jpeg",
                encryptedBlobPath = "/tmp/item-1.svlt",
                encryptedThumbPath = "/tmp/thumb-1.svlt",
                originalSizeBytes = 2048L,
                albumId = "alb-1"
            )
        )

        val albums = albumDao.observeAlbumsWithCounts().first()
        assertEquals(1, albums.size)
        assertEquals(1, albums.first().itemCount)

        itemDao.renameItem("item-1", "passport_scan.jpg")
        assertEquals("passport_scan.jpg", itemDao.getById("item-1")?.displayName)

        itemDao.deleteByIds(listOf("item-1"))
        assertEquals(0, itemDao.observeAllItems().first().size)
    }
}
