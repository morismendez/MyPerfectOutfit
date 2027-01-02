package com.myperfectoutfit.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.myperfectoutfit.data.local.dao.BatchImportDao
import com.myperfectoutfit.data.local.entities.BatchDraftItemEntity
import com.myperfectoutfit.data.local.entities.ShirtEntity
import com.myperfectoutfit.data.local.entities.PantEntity
import com.myperfectoutfit.data.local.entities.ShoeEntity
import com.myperfectoutfit.data.local.entities.JacketEntity
import com.myperfectoutfit.data.local.entities.DressEntity
import com.myperfectoutfit.data.local.entities.SkirtEntity
import com.myperfectoutfit.data.local.entities.TieEntity
import com.myperfectoutfit.data.local.entities.WatchEntity
import com.myperfectoutfit.data.local.entities.FragranceEntity
import com.myperfectoutfit.data.local.entities.BagEntity
import com.myperfectoutfit.data.local.enums.LaundryState
import com.myperfectoutfit.data.repository.WardrobeRepository
import com.myperfectoutfit.util.BatchFileCacheManager
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import java.io.File
import javax.inject.Inject

data class BatchReviewUiState(
    val batchId: Long = 0L,
    val category: String = "",
    val drafts: List<BatchDraftItemEntity> = emptyList(),
    val isLoading: Boolean = false
)

@HiltViewModel
class BatchReviewViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val batchImportDao: BatchImportDao,
    private val wardrobeRepository: WardrobeRepository
) : ViewModel() {

    private val gson = Gson()
    private val _uiState = MutableStateFlow(BatchReviewUiState())
    val uiState: StateFlow<BatchReviewUiState> = _uiState.asStateFlow()

    fun loadBatch(batchId: Long) {
        if (_uiState.value.batchId == batchId) return
        _uiState.update { it.copy(batchId = batchId, isLoading = true) }
        viewModelScope.launch {
            val batch = batchImportDao.getBatchById(batchId)
            if (batch != null) {
                _uiState.update { it.copy(category = batch.category) }
            }
            batchImportDao.getDraftItemsForBatch(batchId).collect { drafts ->
                val sorted = drafts.sortedBy {
                    when (it.status) {
                        "NEEDS_REVIEW" -> 0
                        "FAILED" -> 1
                        "READY" -> 2
                        "SAVED" -> 3
                        else -> 4
                    }
                }
                _uiState.update { it.copy(drafts = sorted, isLoading = false) }
            }
        }
    }

    fun updateDraftFields(draftId: Long, newFieldsMap: Map<String, String>) {
        viewModelScope.launch {
            val draft = _uiState.value.drafts.find { it.draftId == draftId } ?: return@launch
            val newJson = gson.toJson(newFieldsMap)
            val updated = draft.copy(
                analysisJson = newJson,
                status = "READY",
                uncertainFieldsJson = null // Clears doubts once reviewed/modified
            )
            batchImportDao.updateDraftItem(updated)
        }
    }

    fun saveDraft(draft: BatchDraftItemEntity, userId: Long) {
        viewModelScope.launch {
            if (draft.analysisJson.isNullOrBlank()) return@launch
            val typeToken = object : TypeToken<Map<String, String>>() {}.type
            val fieldsMap: Map<String, String> = gson.fromJson(draft.analysisJson, typeToken) ?: emptyMap()

            persistDraftItem(userId, _uiState.value.category, fieldsMap, draft.localImagePath)
            batchImportDao.updateDraftItem(draft.copy(status = "SAVED"))
            checkIfBatchComplete()
        }
    }

    fun saveAllPending(userId: Long) {
        viewModelScope.launch {
            val category = _uiState.value.category
            val pending = _uiState.value.drafts.filter { it.status == "READY" || it.status == "NEEDS_REVIEW" }

            pending.forEach { draft ->
                if (!draft.analysisJson.isNullOrBlank()) {
                    val typeToken = object : TypeToken<Map<String, String>>() {}.type
                    val fieldsMap: Map<String, String> = gson.fromJson(draft.analysisJson, typeToken) ?: emptyMap()
                    persistDraftItem(userId, category, fieldsMap, draft.localImagePath)
                    batchImportDao.updateDraftItem(draft.copy(status = "SAVED"))
                }
            }
            checkIfBatchComplete()
        }
    }

    private suspend fun persistDraftItem(userId: Long, category: String, fields: Map<String, String>, imagePath: String) {
        // Copiar imagen a context.filesDir para que sea permanente e incluida en respaldos
        val sourceFile = File(imagePath)
        val permFile = File(context.filesDir, "prenda_${System.currentTimeMillis()}_${sourceFile.name}")
        try {
            if (sourceFile.exists()) {
                sourceFile.copyTo(permFile, overwrite = true)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
        val imageUrl = if (permFile.exists()) permFile.absolutePath else imagePath

        val normalized = category.lowercase().trim()
        val timeCode = System.currentTimeMillis()
        when {
            normalized.contains("camisa") || normalized.contains("top") -> {
                wardrobeRepository.insertShirts(listOf(ShirtEntity(
                    userId = userId,
                    code = "S-$timeCode",
                    subType = fields["subType"] ?: "Camisa",
                    brand = fields["brand"] ?: "",
                    primaryColor = fields["primary_color"] ?: "Blanco",
                    secondaryColor = fields["secondary_color"],
                    pattern = fields["pattern"] ?: "Liso",
                    sleeveLength = fields["sleeve_or_cut"] ?: "Manga larga",
                    necklineStyle = fields["necklineStyle"] ?: "Camisero",
                    material = fields["material_or_texture"] ?: "Algodón",
                    fit = fields["fit"] ?: "Regular",
                    formalityLevel = fields["formality"] ?: "Casual",
                    imageUrl = imageUrl,
                    laundryState = LaundryState.CLEAN
                )))
            }
            normalized.contains("pantalón") || normalized.contains("pantalon") || normalized.contains("inferior") -> {
                wardrobeRepository.insertPants(listOf(PantEntity(
                    userId = userId,
                    code = "P-$timeCode",
                    subType = fields["subType"] ?: "Pantalón",
                    brand = fields["brand"],
                    primaryColor = fields["primary_color"] ?: "Negro",
                    material = fields["material_or_texture"] ?: "Algodón",
                    lengthStyle = fields["lengthStyle"] ?: "Largo",
                    waistRise = fields["waistRise"] ?: "Medio",
                    fitStyle = fields["fitStyle"] ?: "Regular",
                    formalityLevel = fields["formality"] ?: "Casual",
                    imageUrl = imageUrl,
                    laundryState = LaundryState.CLEAN
                )))
            }
            normalized.contains("calzado") || normalized.contains("zapato") || normalized.contains("tenis") -> {
                wardrobeRepository.insertShoes(listOf(ShoeEntity(
                    userId = userId,
                    code = "SH-$timeCode",
                    subType = fields["subType"] ?: "Zapatos",
                    style = fields["style"] ?: "Casual",
                    brand = fields["brand"] ?: "",
                    color = fields["primary_color"] ?: "Negro",
                    material = fields["material_or_texture"] ?: "Cuero",
                    heelHeightStyle = fields["heelHeightStyle"] ?: "Plano",
                    toeStyle = fields["toeStyle"] ?: "Redonda",
                    closureType = fields["closureType"] ?: "Cordones",
                    formalityLevel = fields["formality"] ?: "Casual",
                    imageUrl = imageUrl,
                    isAvailable = true
                )))
            }
            normalized.contains("chaqueta") || normalized.contains("abrigo") -> {
                wardrobeRepository.insertJackets(listOf(JacketEntity(
                    userId = userId,
                    code = "J-$timeCode",
                    type = fields["type"] ?: fields["subType"] ?: "Chaqueta",
                    brand = fields["brand"],
                    color = fields["primary_color"] ?: "Negro",
                    closureType = fields["closureType"] ?: "Cremallera",
                    imageUrl = imageUrl,
                    laundryState = LaundryState.CLEAN
                )))
            }
            normalized.contains("reloj") -> {
                wardrobeRepository.insertWatches(listOf(WatchEntity(
                    userId = userId,
                    code = "W-$timeCode",
                    brand = fields["brand"] ?: "Reloj",
                    model = fields["model"] ?: "",
                    dialColor = fields["dialColor"] ?: "Negro",
                    strapColor = fields["strapColor"] ?: "Negro",
                    strapMaterial = fields["strapMaterial"] ?: "Cuero",
                    imageUrl = imageUrl,
                    isAvailable = true
                )))
            }
            normalized.contains("bolso") || normalized.contains("cartera") -> {
                wardrobeRepository.insertBags(listOf(BagEntity(
                    userId = userId,
                    code = "B-$timeCode",
                    brand = fields["brand"],
                    color = fields["primary_color"] ?: "Negro",
                    style = fields["style"] ?: "Tote",
                    material = fields["material_or_texture"] ?: "Cuero",
                    size = fields["size"] ?: "Mediano",
                    imageUrl = imageUrl,
                    isAvailable = true
                )))
            }
            normalized.contains("corbata") -> {
                wardrobeRepository.insertTies(listOf(TieEntity(
                    userId = userId,
                    code = "T-$timeCode",
                    colorRange = fields["colorRange"] ?: fields["primary_color"] ?: "Azul",
                    pattern = fields["pattern"] ?: "Liso",
                    material = fields["material_or_texture"] ?: "Seda",
                    widthCms = fields["widthCms"]?.toDoubleOrNull() ?: 7.5,
                    imageUrl = imageUrl,
                    laundryState = LaundryState.CLEAN
                )))
            }
            normalized.contains("fragancia") || normalized.contains("perfume") -> {
                wardrobeRepository.insertFragrances(listOf(FragranceEntity(
                    userId = userId,
                    code = "F-$timeCode",
                    brand = fields["brand"] ?: "Perfume",
                    name = fields["name"] ?: "",
                    profile = fields["profile"] ?: "Fresco",
                    occasionTag = fields["occasionTag"] ?: "Diario",
                    imageUrl = imageUrl,
                    isAvailable = true
                )))
            }
            normalized.contains("vestido") -> {
                wardrobeRepository.insertDresses(listOf(DressEntity(
                    userId = userId,
                    code = "D-$timeCode",
                    brand = fields["brand"],
                    color = fields["primary_color"] ?: "Negro",
                    pattern = fields["pattern"] ?: "Liso",
                    length = fields["length"] ?: "Midi",
                    sleeveStyle = fields["sleeveStyle"] ?: "Sin mangas",
                    material = fields["material_or_texture"] ?: "Algodón",
                    imageUrl = imageUrl,
                    laundryState = LaundryState.CLEAN
                )))
            }
            normalized.contains("falda") -> {
                wardrobeRepository.insertSkirts(listOf(SkirtEntity(
                    userId = userId,
                    code = "SK-$timeCode",
                    brand = fields["brand"],
                    color = fields["primary_color"] ?: "Negro",
                    pattern = fields["pattern"] ?: "Liso",
                    length = fields["length"] ?: "Midi",
                    style = fields["style"] ?: "Lápiz",
                    material = fields["material_or_texture"] ?: "Algodón",
                    imageUrl = imageUrl,
                    laundryState = LaundryState.CLEAN
                )))
            }
        }
    }

    private suspend fun checkIfBatchComplete() {
        val drafts = batchImportDao.getDraftItemsList(_uiState.value.batchId)
        if (drafts.all { it.status == "SAVED" || it.status == "FAILED" }) {
            BatchFileCacheManager.cleanBatchCache(context, _uiState.value.batchId)
            batchImportDao.deleteBatch(_uiState.value.batchId)
            batchImportDao.deleteDraftItemsForBatch(_uiState.value.batchId)
        }
    }
}
