package com.example.media

import coil.ImageLoader
import coil.decode.DataSource
import coil.decode.ImageSource
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.key.Keyer
import coil.request.Options
import com.example.data.VaultRepository
import okio.Buffer

data class VaultImageRequest(
    val itemId: String,
    val thumbnailOnly: Boolean
)

class VaultCoilKeyer : Keyer<VaultImageRequest> {
    override fun key(data: VaultImageRequest, options: Options): String {
        return "vault_${data.itemId}_${if (data.thumbnailOnly) "thumb" else "full"}"
    }
}

class VaultCoilFetcherFactory(
    private val vaultRepository: VaultRepository
) : Fetcher.Factory<VaultImageRequest> {

    override fun create(
        data: VaultImageRequest,
        options: Options,
        imageLoader: ImageLoader
    ): Fetcher {
        return Fetcher {
            val decryptedBytes = if (data.thumbnailOnly) {
                vaultRepository.decryptThumbnailBytes(data.itemId)
            } else {
                vaultRepository.decryptFullPhotoBytes(data.itemId)
            } ?: error("Failed to decrypt vault image: ${data.itemId}")

            val buffer = Buffer().write(decryptedBytes)
            val result: FetchResult = SourceResult(
                source = ImageSource(buffer, options.context),
                mimeType = null,
                dataSource = DataSource.DISK
            )
            result
        }
    }
}
