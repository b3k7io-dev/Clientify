package com.clientify.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import com.clientify.data.backend.LocalBackendServer
import com.clientify.data.util.MediaPrivacyHelper
import dagger.hilt.android.HiltAndroidApp
import java.io.File
import javax.inject.Inject

@HiltAndroidApp
class ClientifyApp : Application(), ImageLoaderFactory {

    @Inject
    lateinit var localBackendServer: LocalBackendServer

    override fun onCreate() {
        super.onCreate()
        MediaPrivacyHelper.ensureNoMedia(this)
        runCatching { localBackendServer.ensureStarted() }
    }

    override fun newImageLoader(): ImageLoader {
        val imgCache = File(cacheDir, "image_cache")
        MediaPrivacyHelper.ensureDirNoMedia(imgCache)
        return ImageLoader.Builder(this)
            .diskCache {
                DiskCache.Builder()
                    .directory(imgCache)
                    .maxSizeBytes(32L * 1024L * 1024L)
                    .build()
            }
            .crossfade(true)
            .build()
    }
}
