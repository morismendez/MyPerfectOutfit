package com.myperfectoutfit.workers

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.hilt.work.HiltWorker
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.gson.Gson
import com.myperfectoutfit.MainActivity
import com.myperfectoutfit.data.local.dao.BatchImportDao
import com.myperfectoutfit.data.remote.AzureOutfitService
import dagger.assisted.Assisted
import dagger.assisted.AssistedInject
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

@HiltWorker
class BatchAnalysisWorker @AssistedInject constructor(
    @Assisted appContext: Context,
    @Assisted workerParams: WorkerParameters,
    private val batchImportDao: BatchImportDao,
    private val azureOutfitService: AzureOutfitService
) : CoroutineWorker(appContext, workerParams) {

    private val gson = Gson()
    private val semaphore = Semaphore(3)

    override suspend fun doWork(): Result {
        val batchId = inputData.getLong("batchId", -1L)
        if (batchId == -1L) return Result.failure()

        val batch = batchImportDao.getBatchById(batchId) ?: return Result.failure()
        val drafts = batchImportDao.getDraftItemsList(batchId)

        var processed = 0
        var hasErrors = false

        drafts.forEach { draft ->
            semaphore.withPermit {
                try {
                    val bitmap = BitmapFactory.decodeFile(draft.localImagePath)
                    if (bitmap != null) {
                        val result = azureOutfitService.analyzeGarmentStructured(bitmap, batch.category)
                        bitmap.recycle()

                        if (result != null) {
                            val analysisJson = gson.toJson(result.fieldsMap)
                            val uncertainJson = gson.toJson(result.uncertainFields)
                            val status = if (result.uncertainFields.isNotEmpty()) "NEEDS_REVIEW" else "READY"

                            val updatedDraft = draft.copy(
                                analysisJson = analysisJson,
                                uncertainFieldsJson = uncertainJson,
                                doubtNote = result.doubtNote,
                                status = status
                            )
                            batchImportDao.updateDraftItem(updatedDraft)
                        } else {
                            hasErrors = true
                            Log.e("BatchAnalysisWorker", "AI result null for draft ${draft.draftId}")
                            batchImportDao.updateDraftItem(draft.copy(status = "FAILED"))
                        }
                    } else {
                        hasErrors = true
                        Log.e("BatchAnalysisWorker", "Failed to decode bitmap from ${draft.localImagePath}")
                        batchImportDao.updateDraftItem(draft.copy(status = "FAILED"))
                    }
                } catch (e: Exception) {
                    hasErrors = true
                    Log.e("BatchAnalysisWorker", "Exception processing draft ${draft.draftId}: ${e.message}", e)
                    batchImportDao.updateDraftItem(draft.copy(status = "FAILED"))
                } finally {
                    processed++
                    val updatedBatch = batch.copy(
                        processedCount = processed,
                        status = if (processed == drafts.size) {
                            if (hasErrors) "PARTIAL_ERROR" else "COMPLETED"
                        } else "PROCESSING"
                    )
                    batchImportDao.updateBatch(updatedBatch)
                }
            }
        }

        showCompletionNotification(batch.category, drafts.size, batchId)
        return Result.success()
    }

    private fun showCompletionNotification(category: String, total: Int, batchId: Long) {
        val notificationManager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "batch_import_channel"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Importación por Lotes",
                NotificationManager.IMPORTANCE_DEFAULT
            )
            notificationManager.createNotificationChannel(channel)
        }

        val intent = Intent(applicationContext, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("open_batch_id", batchId)
        }

        val pendingIntent = PendingIntent.getActivity(
            applicationContext,
            batchId.toInt(),
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(android.R.drawable.ic_menu_upload)
            .setContentTitle("¡Importación de $category finalizada!")
            .setContentText("Se han analizado $total prendas. Toca para revisar y guardar.")
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        notificationManager.notify(batchId.toInt(), notification)
    }
}
