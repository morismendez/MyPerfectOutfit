package com.myperfectoutfit.util

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileOutputStream
import java.io.InputStream

object BatchFileCacheManager {

    fun saveUrisToPrivateCache(context: Context, batchId: Long, uris: List<Uri>): List<String> {
        val batchDir = File(context.cacheDir, "batch_imports/$batchId")
        if (!batchDir.exists()) {
            batchDir.mkdirs()
        }

        val savedPaths = mutableListOf<String>()
        uris.forEachIndexed { index, uri ->
            try {
                val inputStream: InputStream? = context.contentResolver.openInputStream(uri)
                val destinationFile = File(batchDir, "item_${index}_${System.currentTimeMillis()}.jpg")
                inputStream?.use { input ->
                    FileOutputStream(destinationFile).use { output ->
                        input.copyTo(output)
                    }
                }
                if (destinationFile.exists() && destinationFile.length() > 0) {
                    savedPaths.add(destinationFile.absolutePath)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
        return savedPaths
    }

    fun cleanBatchCache(context: Context, batchId: Long) {
        val batchDir = File(context.cacheDir, "batch_imports/$batchId")
        if (batchDir.exists()) {
            batchDir.deleteRecursively()
        }
    }
}
