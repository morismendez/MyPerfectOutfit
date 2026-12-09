package com.myperfectoutfit.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "import_batches")
data class ImportBatchEntity(
    @PrimaryKey(autoGenerate = true) val batchId: Long = 0L,
    val userId: Long,
    val category: String,
    val status: String, // "PROCESSING", "COMPLETED", "PARTIAL_ERROR"
    val totalCount: Int,
    val processedCount: Int,
    val createdAt: Long = System.currentTimeMillis()
)
