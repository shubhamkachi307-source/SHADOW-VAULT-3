package com.example

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.example.data.VaultRepository
import com.example.data.local.ShadowVaultDatabase
import com.example.media.VaultCoilFetcherFactory
import com.example.media.VaultCoilKeyer
import com.example.security.AuthManager
import com.example.security.CryptoVaultManager
import com.example.security.VaultSessionManager

class ShadowVaultApp : Application(), ImageLoaderFactory {

    lateinit var cryptoVaultManager: CryptoVaultManager
        private set
    lateinit var authManager: AuthManager
        private set
    lateinit var sessionManager: VaultSessionManager
        private set
    lateinit var database: ShadowVaultDatabase
        private set
    lateinit var vaultRepository: VaultRepository
        private set

    override fun onCreate() {
        super.onCreate()
        cryptoVaultManager = CryptoVaultManager()
        authManager = AuthManager(this, cryptoVaultManager)
        sessionManager = VaultSessionManager(authManager).apply { initialize() }
        database = ShadowVaultDatabase.create(this)
        vaultRepository = VaultRepository(
            context = this,
            vaultItemDao = database.vaultItemDao(),
            albumDao = database.albumDao(),
            vaultNoteDao = database.vaultNoteDao(),
            securityLogDao = database.securityLogDao(),
            cryptoVaultManager = cryptoVaultManager
        )
    }

    override fun newImageLoader(): ImageLoader {
        // Disk cache explicitly disabled so decrypted vault photos never hit unencrypted storage.
        return ImageLoader.Builder(this)
            .components {
                add(VaultCoilKeyer())
                add(VaultCoilFetcherFactory(vaultRepository))
            }
            .diskCache(null)
            .crossfade(true)
            .build()
    }
}
