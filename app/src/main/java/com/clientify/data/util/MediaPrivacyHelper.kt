package com.clientify.data.util

import android.content.Context
import java.io.File

object MediaPrivacyHelper {

    fun ensureNoMedia(context: Context) {
        val dirs = buildList {
            add(context.filesDir)
            add(File(context.filesDir, "tdlib_db"))
            add(File(context.filesDir, "tdlib_files"))
            add(File(context.filesDir, "backend_cache"))
            add(context.cacheDir)
            add(File(context.cacheDir, "image_cache"))
            runCatching { context.getExternalFilesDir(null) }.getOrNull()?.let { add(it) }
            runCatching { context.externalCacheDir }.getOrNull()?.let { add(it) }
        }
        dirs.forEach { ensureDirNoMedia(it) }
    }

    fun ensureDirNoMedia(dir: File?) {
        if (dir == null) return
        runCatching {
            if (!dir.exists()) dir.mkdirs()
            val nomedia = File(dir, ".nomedia")
            if (!nomedia.exists()) {
                nomedia.createNewFile()
            }
        }
    }
}
