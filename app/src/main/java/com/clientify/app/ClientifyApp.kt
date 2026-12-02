package com.clientify.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import com.clientify.data.backend.LocalBackendServer
import com.clientify.data.db.TemplateDao
import com.clientify.data.prefs.PreferencesManager
import com.clientify.data.util.MediaPrivacyHelper
import com.clientify.domain.model.MessageTemplate
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

@HiltAndroidApp
class ClientifyApp : Application(), ImageLoaderFactory {

    @Inject
    lateinit var localBackendServer: LocalBackendServer

    @Inject
    lateinit var templateDao: TemplateDao

    @Inject
    lateinit var prefs: PreferencesManager

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        MediaPrivacyHelper.ensureNoMedia(this)
        runCatching { localBackendServer.ensureStarted() }
        seedStarterTemplatesOnce()
    }

    private fun seedStarterTemplatesOnce() {
        appScope.launch {
            runCatching {
                val seeded = prefs.defaultTemplatesSeeded.first()
                if (!seeded && templateDao.getAllOnce().isEmpty()) {
                    templateDao.insertAll(
                        listOf(
                            MessageTemplate(
                                name = "Сотрудничество",
                                body = "Привет! Увидел ваш YouTube-канал «{title}» — отличный контент. Подскажите, открыты ли вы к интеграции или рекламе?"
                            ),
                            MessageTemplate(
                                name = "Короткое знакомство",
                                body = "Здравствуйте! Нашёл ваш канал «{title}» ({url}). Есть деловое предложение по сотрудничеству — удобно обсудить здесь?"
                            )
                        )
                    )
                    prefs.markDefaultTemplatesSeeded()
                } else if (!seeded) {
                    prefs.markDefaultTemplatesSeeded()
                }
            }
        }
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
