package com.myperfectoutfit.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.myperfectoutfit.R
import com.myperfectoutfit.data.local.entities.BatchDraftItemEntity
import com.myperfectoutfit.ui.viewmodel.BatchReviewViewModel
import com.myperfectoutfit.ui.viewmodel.WardrobeViewModel
import androidx.hilt.navigation.compose.hiltViewModel
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchReviewScreen(
    batchId: Long,
    batchCategoryName: String = "",
    onBack: (String) -> Unit,
    viewModel: BatchReviewViewModel = hiltViewModel(),
    wardrobeViewModel: WardrobeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val wardrobeState by wardrobeViewModel.uiState.collectAsState()
    val userId = wardrobeState.user?.id ?: 1L
    val gson = Gson()

    var editingDraft by remember { mutableStateOf<BatchDraftItemEntity?>(null) }

    LaunchedEffect(batchId) {
        viewModel.loadBatch(batchId)
    }

    LaunchedEffect(uiState.drafts) {
        if (uiState.drafts.isNotEmpty() && uiState.drafts.all { it.status == "SAVED" || it.status == "FAILED" }) {
            onBack(uiState.category.ifBlank { batchCategoryName })
        }
    }

    if (editingDraft != null) {
        EditDraftDialog(
            draft = editingDraft!!,
            onDismiss = { editingDraft = null },
            onSave = { updatedFields ->
                viewModel.updateDraftFields(editingDraft!!.draftId, updatedFields)
                editingDraft = null
            }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.batch_review_title, uiState.category.ifBlank { batchCategoryName })) },
                navigationIcon = {
                    IconButton(onClick = { onBack(uiState.category.ifBlank { batchCategoryName }) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = stringResource(R.string.btn_back))
                    }
                }
            )
        },
        bottomBar = {
            if (uiState.drafts.any { it.status == "READY" || it.status == "NEEDS_REVIEW" }) {
                Surface(
                    tonalElevation = 8.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.padding(16.dp)) {
                        Button(
                            onClick = { viewModel.saveAllPending(userId) },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.DoneAll, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(stringResource(R.string.save_all_pending, uiState.drafts.count { it.status == "READY" || it.status == "NEEDS_REVIEW" }))
                        }
                    }
                }
            }
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Text(
                    text = stringResource(
                        R.string.total_items_summary,
                        uiState.drafts.size,
                        uiState.drafts.count { it.status == "READY" },
                        uiState.drafts.count { it.status == "NEEDS_REVIEW" }
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            items(uiState.drafts, key = { it.draftId }) { draft ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = when (draft.status) {
                            "NEEDS_REVIEW" -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.25f)
                            "SAVED" -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                            else -> MaterialTheme.colorScheme.surfaceVariant
                        }
                    )
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AsyncImage(
                                model = draft.localImagePath,
                                contentDescription = null,
                                modifier = Modifier.size(90.dp),
                                contentScale = ContentScale.Crop
                            )

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Estado: ${getStatusDisplayName(draft.status)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = when (draft.status) {
                                        "NEEDS_REVIEW" -> MaterialTheme.colorScheme.error
                                        "SAVED" -> MaterialTheme.colorScheme.primary
                                        else -> MaterialTheme.colorScheme.onSurface
                                    }
                                )
                                if (!draft.doubtNote.isNullOrBlank()) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = stringResource(R.string.doubt_prefix, cleanDoubtNote(draft.doubtNote)),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }

                        if (!draft.analysisJson.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(12.dp))
                            val typeToken = object : TypeToken<Map<String, String>>() {}.type
                            val fields: Map<String, String> = gson.fromJson(draft.analysisJson, typeToken) ?: emptyMap()
                            val uncertainType = object : TypeToken<List<String>>() {}.type
                            val uncertain: List<String> = if (!draft.uncertainFieldsJson.isNullOrBlank()) {
                                gson.fromJson(draft.uncertainFieldsJson, uncertainType) ?: emptyList()
                            } else emptyList()

                            fields.forEach { (key, value) ->
                                val isUncertain = uncertain.contains(key)
                                val label = getFieldLabel(key)
                                Text(
                                    text = "$label: $value ${if (isUncertain) "⚠️ (Dudoso)" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isUncertain) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            if (draft.status != "SAVED") {
                                OutlinedButton(
                                    onClick = { editingDraft = draft },
                                    modifier = Modifier.padding(end = 8.dp)
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(stringResource(R.string.modify_btn))
                                }

                                Button(
                                    onClick = { viewModel.saveDraft(draft, userId) },
                                    enabled = draft.status == "READY" || draft.status == "NEEDS_REVIEW"
                                ) {
                                    Text("Guardar")
                                }
                            } else {
                                Text(
                                    text = stringResource(R.string.saved_in_wardrobe),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun getStatusDisplayName(status: String): String = when(status) {
    "READY" -> stringResource(R.string.status_ready)
    "NEEDS_REVIEW" -> stringResource(R.string.status_needs_review)
    "SAVED" -> stringResource(R.string.status_saved)
    "FAILED" -> stringResource(R.string.status_failed)
    "PROCESSING" -> stringResource(R.string.status_processing)
    "PARTIAL_ERROR" -> stringResource(R.string.status_partial_error)
    else -> status
}

@Composable
fun cleanDoubtNote(note: String?): String {
    if (note.isNullOrBlank()) return ""
    var cleaned: String = note
    val keyMap = mapOf(
        "brand" to stringResource(R.string.label_brand),
        "name" to stringResource(R.string.label_name),
        "subType" to stringResource(R.string.label_subtype),
        "primary_color" to stringResource(R.string.label_primary_color),
        "secondary_color" to stringResource(R.string.label_secondary_color),
        "pattern" to stringResource(R.string.label_pattern),
        "material_or_texture" to stringResource(R.string.label_material),
        "formality" to stringResource(R.string.label_formality),
        "profile" to stringResource(R.string.label_profile),
        "occasionTag" to stringResource(R.string.label_occasion)
    )
    keyMap.forEach { (tech, human) ->
        cleaned = cleaned.replace("'$tech'", "'$human'", ignoreCase = true)
        cleaned = cleaned.replace(tech, human, ignoreCase = true)
    }
    return cleaned
}

@Composable
fun EditDraftDialog(
    draft: BatchDraftItemEntity,
    onDismiss: () -> Unit,
    onSave: (Map<String, String>) -> Unit
) {
    val gson = Gson()
    val typeToken = object : TypeToken<Map<String, String>>() {}.type
    val initialFields: Map<String, String> = if (!draft.analysisJson.isNullOrBlank()) {
        gson.fromJson(draft.analysisJson, typeToken) ?: emptyMap()
    } else emptyMap()

    var fieldsState by remember { mutableStateOf(initialFields) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Modificar Atributos") },
        text = {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(380.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(fieldsState.entries.toList()) { entry ->
                    OutlinedTextField(
                        value = entry.value,
                        onValueChange = { newValue ->
                            fieldsState = fieldsState.toMutableMap().apply { put(entry.key, newValue) }
                        },
                        label = { Text(getFieldLabel(entry.key)) },
                        modifier = Modifier.fillMaxWidth(),
                        maxLines = 2
                    )
                }
            }
        },
        confirmButton = {
            Button(onClick = { onSave(fieldsState) }) {
                Text("Actualizar")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
fun getFieldLabel(key: String): String = when(key) {
    "brand" -> stringResource(R.string.label_brand)
    "name" -> stringResource(R.string.label_name)
    "subType" -> stringResource(R.string.label_subtype)
    "primary_color" -> stringResource(R.string.label_primary_color)
    "secondary_color" -> stringResource(R.string.label_secondary_color)
    "pattern" -> stringResource(R.string.label_pattern)
    "material_or_texture" -> stringResource(R.string.label_material)
    "formality" -> stringResource(R.string.label_formality)
    "profile" -> stringResource(R.string.label_profile)
    "occasionTag" -> stringResource(R.string.label_occasion)
    "model" -> stringResource(R.string.label_model)
    "dialColor" -> stringResource(R.string.label_dial_color)
    "strapColor" -> stringResource(R.string.label_strap_color)
    "strapMaterial" -> stringResource(R.string.label_strap_material)
    "style" -> stringResource(R.string.label_style)
    "size" -> stringResource(R.string.label_size)
    "colorRange" -> stringResource(R.string.label_color_range)
    "widthCms" -> stringResource(R.string.label_width)
    "length" -> stringResource(R.string.label_length)
    "sleeveStyle" -> stringResource(R.string.label_sleeve_style)
    "sleeve_or_cut" -> stringResource(R.string.label_sleeve_style)
    "necklineStyle" -> stringResource(R.string.label_neckline)
    "lengthStyle" -> stringResource(R.string.label_length)
    "waistRise" -> stringResource(R.string.label_waist_rise)
    "fitStyle" -> stringResource(R.string.label_fit)
    "fit" -> stringResource(R.string.label_fit)
    "heelHeightStyle" -> stringResource(R.string.label_heel_height)
    "toeStyle" -> stringResource(R.string.label_toe_style)
    "closureType" -> stringResource(R.string.label_closure)
    "type" -> stringResource(R.string.label_type)
    else -> key
}
