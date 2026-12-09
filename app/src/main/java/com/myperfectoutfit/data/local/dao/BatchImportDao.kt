package com.myperfectoutfit.data.local.dao

import androidx.room.*
import com.myperfectoutfit.data.local.entities.BatchDraftItemEntity
import com.myperfectoutfit.data.local.entities.ImportBatchEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BatchImportDao {

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBatch(batch: ImportBatchEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertDraftItems(items: List<BatchDraftItemEntity>)

    @Query("SELECT * FROM import_batches WHERE userId = :userId ORDER BY createdAt DESC")
    fun getBatchesForUser(userId: Long): Flow<List<ImportBatchEntity>>

    @Query("SELECT * FROM import_batches WHERE batchId = :batchId")
    suspend fun getBatchById(batchId: Long): ImportBatchEntity?

    @Query("SELECT * FROM batch_draft_items WHERE batchId = :batchId")
    fun getDraftItemsForBatch(batchId: Long): Flow<List<BatchDraftItemEntity>>

    @Query("SELECT * FROM batch_draft_items WHERE batchId = :batchId")
    suspend fun getDraftItemsList(batchId: Long): List<BatchDraftItemEntity>

    @Update
    suspend fun updateDraftItem(item: BatchDraftItemEntity)

    @Update
    suspend fun updateBatch(batch: ImportBatchEntity)

    @Query("DELETE FROM batch_draft_items WHERE batchId = :batchId")
    suspend fun deleteDraftItemsForBatch(batchId: Long)

    @Query("DELETE FROM import_batches WHERE batchId = :batchId")
    suspend fun deleteBatch(batchId: Long)
}
