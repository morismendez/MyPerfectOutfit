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
import com.myperfectoutfit.ui.viewmodel.BatchReviewViewModel
import com.myperfectoutfit.ui.viewmodel.WardrobeViewModel
import androidx.hilt.navigation.compose.hiltViewModel
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchReviewScreen(
    onBack: () -> Unit,
    viewModel: BatchReviewViewModel = hiltViewModel(),
    wardrobeViewModel: WardrobeViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()
    val wardrobeState by wardrobeViewModel.uiState.collectAsState()
    val userId = wardrobeState.user?.id ?: 1L
    val gson = Gson()

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Revisión de Lote (${uiState.category})") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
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
                            Text("Guardar todas (${uiState.drafts.count { it.status == "READY" || it.status == "NEEDS_REVIEW" }} pendientes)")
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
                    text = "Total ítems: ${uiState.drafts.size} · Listos: ${uiState.drafts.count { it.status == "READY" }} · Con dudas: ${uiState.drafts.count { it.status == "NEEDS_REVIEW" }}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            items(uiState.drafts, key = { it.draftId }) { draft ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(
                        containerColor = when (draft.status) {
                            "NEEDS_REVIEW" -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.3f)
                            "SAVED" -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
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
                                modifier = Modifier
                                    .size(80.dp),
                                contentScale = ContentScale.Crop
                            )

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Estado: ${draft.status}",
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
                                        text = "⚠️ Nota: ${draft.doubtNote}",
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
                                Text(
                                    text = "$key: $value ${if (isUncertain) "⚠️ (Dudoso)" else ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isUncertain) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            if (draft.status != "SAVED") {
                                Button(
                                    onClick = { viewModel.saveDraft(draft, userId) },
                                    enabled = draft.status == "READY" || draft.status == "NEEDS_REVIEW"
                                ) {
                                    Text("Guardar")
                                }
                            } else {
                                Text(
                                    text = "Guardado en armario ✓",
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
