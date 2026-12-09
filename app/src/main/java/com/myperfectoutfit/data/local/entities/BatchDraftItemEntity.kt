package com.myperfectoutfit.data.local.entities

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "batch_draft_items")
data class BatchDraftItemEntity(
    @PrimaryKey(autoGenerate = true) val draftId: Long = 0L,
    val batchId: Long,
    val localImagePath: String,
    val analysisJson: String?,
    val uncertainFieldsJson: String?,
    val doubtNote: String?,
    val status: String // "PENDING", "READY", "NEEDS_REVIEW", "SAVED", "FAILED"
)
