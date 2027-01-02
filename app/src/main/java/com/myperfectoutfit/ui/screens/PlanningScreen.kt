package com.myperfectoutfit.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.myperfectoutfit.R
import androidx.hilt.navigation.compose.hiltViewModel
import coil.compose.AsyncImage
import com.myperfectoutfit.data.local.dao.PlannedOutfitWithDetails
import com.myperfectoutfit.data.local.entities.*
import com.myperfectoutfit.data.local.enums.LaundryState
import com.myperfectoutfit.ui.viewmodel.PlanningViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlanningScreen(
    viewModel: PlanningViewModel = hiltViewModel(),
    onBack: () -> Unit
) {
    val uiState by viewModel.uiState.collectAsState()
    val locale = Locale.getDefault()
    val pattern = if (locale.language == "es") "EEEE, d 'de' MMMM" else "EEEE, MMMM d"
    val sdfDisplay = SimpleDateFormat(pattern, locale)
    val sdfDb = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())

    var showAiPlanningDialog by remember { mutableStateOf(false) }
    var showReviewDialog by remember { mutableStateOf(false) }

    LaunchedEffect(uiState.proposedOutfits) {
        if (uiState.proposedOutfits.isNotEmpty()) {
            showReviewDialog = true
        }
    }

    if (showReviewDialog) {
        AiReviewDialog(
            proposedOutfits = uiState.proposedOutfits,
            weather = uiState.weatherForecast,
            onDismiss = { 
                viewModel.discardProposedOutfits()
                showReviewDialog = false 
            },
            onConfirm = { selectedList ->
                viewModel.confirmSelectedOutfits(selectedList)
                showReviewDialog = false
            }
        )
    }

    if (showAiPlanningDialog) {
        val dateRangePickerState = rememberDateRangePickerState(
            selectableDates = object : SelectableDates {
                override fun isSelectableDate(utcTimeMillis: Long): Boolean {
                    // Solo permitir fechas de hoy en adelante (considerando zona horaria)
                    val calendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
                    calendar.set(Calendar.HOUR_OF_DAY, 0)
                    calendar.set(Calendar.MINUTE, 0)
                    calendar.set(Calendar.SECOND, 0)
                    calendar.set(Calendar.MILLISECOND, 0)
                    return utcTimeMillis >= calendar.timeInMillis
                }
            }
        )
        
        BasicAlertDialog(
            onDismissRequest = { showAiPlanningDialog = false },
            properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
            modifier = Modifier.fillMaxWidth().fillMaxHeight(0.9f).padding(16.dp)
        ) {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                tonalElevation = 6.dp,
                modifier = Modifier.fillMaxSize()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = stringResource(R.string.plan_ai_title),
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.padding(bottom = 16.dp)
                    )
                    
                    DateRangePicker(
                        state = dateRangePickerState,
                        modifier = Modifier.weight(1f),
                        title = { Text(stringResource(R.string.select_period_title)) },
                        headline = { Text(stringResource(R.string.when_use_outfits_prompt)) },
                        showModeToggle = false
                    )
                    
                    Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(onClick = { showAiPlanningDialog = false }) {
                                Text(stringResource(R.string.btn_cancel))
                            }
                            Button(
                                onClick = {
                                    val start = dateRangePickerState.selectedStartDateMillis
                                    val end = dateRangePickerState.selectedEndDateMillis
                                    if (start != null && end != null) {
                                        viewModel.generateAiPlanningForRange(start, end)
                                        showAiPlanningDialog = false
                                    }
                                },
                                enabled = dateRangePickerState.selectedEndDateMillis != null
                            ) {
                                Text(stringResource(R.string.btn_generate))
                            }
                        }
                    }
            }
        }
    }

    val isPastDate = remember(uiState.selectedDate) {
        val today = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        uiState.selectedDate.before(today)
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            // Cabecera integrada / unificada (Back + Título + Acción IA)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.btn_back)
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.planner_title),
                        style = MaterialTheme.typography.titleLarge
                    )
                }

                if (!isPastDate) {
                    FilledTonalButton(
                        onClick = { showAiPlanningDialog = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Planificar IA",
                            style = MaterialTheme.typography.labelMedium
                        )
                    }
                }
            }

            if (uiState.isTripModeActive) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.FlightTakeoff, contentDescription = null, tint = MaterialTheme.colorScheme.onSecondaryContainer, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = stringResource(R.string.active_trip_mode, uiState.activeTripName ?: ""),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }

            // Instrucción IA compacta
            OutlinedTextField(
                value = uiState.userInstruction,
                onValueChange = { viewModel.onInstructionChanged(it) },
                label = { Text(stringResource(R.string.ai_instruction_label), style = MaterialTheme.typography.bodySmall) },
                placeholder = { Text(stringResource(R.string.ai_instruction_placeholder), style = MaterialTheme.typography.bodySmall) },
                modifier = Modifier.fillMaxWidth(),
                maxLines = 2,
                textStyle = MaterialTheme.typography.bodyMedium,
                trailingIcon = {
                    if (uiState.isLoading) CircularProgressIndicator(modifier = Modifier.size(20.dp))
                }
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = { viewModel.moveDate(-1) }) {
                    Icon(Icons.Default.ChevronLeft, contentDescription = stringResource(R.string.btn_previous))
                }
                Text(
                    text = sdfDisplay.format(uiState.selectedDate.time),
                    style = MaterialTheme.typography.titleMedium
                )
                IconButton(onClick = { viewModel.moveDate(1) }) {
                    Icon(Icons.Default.ChevronRight, contentDescription = stringResource(R.string.btn_next))
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                if (uiState.plannedOutfits.isEmpty()) {
                    item {
                        Box(modifier = Modifier.fillParentMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(Icons.Default.CalendarToday, contentDescription = null, modifier = Modifier.size(64.dp), tint = MaterialTheme.colorScheme.outline)
                                Spacer(modifier = Modifier.height(16.dp))
                                Text(stringResource(R.string.no_planned_outfits), style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.outline)
                            }
                        }
                    }
                } else {
                    items(uiState.plannedOutfits) { outfit ->
                        val todayStr = sdfDb.format(Date())
                        val isToday = outfit.plannedOutfit.dateString == todayStr

                        PlanningCard(
                            outfit = outfit,
                            conflicts = viewModel.getConflicts(outfit),
                            isToday = isToday,
                            onDelete = { viewModel.deletePlannedOutfit(outfit.plannedOutfit) },
                            onConfirmUse = { viewModel.confirmPlannedOutfit(outfit) }
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun PlanningCard(
    outfit: PlannedOutfitWithDetails,
    conflicts: List<String>,
    isToday: Boolean,
    onDelete: () -> Unit,
    onConfirmUse: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        elevation = CardDefaults.cardElevation(2.dp)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = outfit.plannedOutfit.dateString, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary)
                IconButton(onClick = onDelete, modifier = Modifier.size(24.dp)) {
                    Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.btn_delete), tint = MaterialTheme.colorScheme.error)
                }
            }
            
            Spacer(modifier = Modifier.height(8.dp))
            
            if (outfit.plannedOutfit.notes != null) {
                Text(text = outfit.plannedOutfit.notes, style = MaterialTheme.typography.bodyMedium)
                Spacer(modifier = Modifier.height(12.dp))
            }
            
            // Lista Detallada de Prendas (mantenemos las miniaturas grandes de 56dp)
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                listOfNotNull(
                    outfit.shirt, outfit.pant, outfit.shoe, 
                    outfit.jacket, outfit.dress, outfit.skirt,
                    outfit.tie, outfit.bag, outfit.watch, outfit.fragrance
                ).forEach { item ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        GarmentThumbnail(imageUrl = getGarmentImageUrl(item), size = 56.dp)
                        Spacer(modifier = Modifier.width(12.dp))
                        Text(
                            text = getGarmentIdentifyingDescription(item),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            
            if (conflicts.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = MaterialTheme.shapes.small,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(8.dp)) {
                        conflicts.forEach { conflict ->
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 2.dp)) {
                                Icon(Icons.Default.Warning, contentDescription = null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(text = conflict, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                            }
                        }
                    }
                }
            }

            if (isToday) {
                Spacer(modifier = Modifier.height(16.dp))
                Button(
                    onClick = onConfirmUse,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                ) {
                    Icon(Icons.Default.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.confirm_use_today))
                }
            }
        }
    }
}

@Composable
fun GarmentThumbnail(imageUrl: String, size: androidx.compose.ui.unit.Dp = 40.dp) {
    Card(
        modifier = Modifier.size(size),
        shape = MaterialTheme.shapes.small
    ) {
        AsyncImage(
            model = imageUrl,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
    }
}

private fun getGarmentImageUrl(item: Any?): String {
    return when(item) {
        is ShirtEntity -> item.imageUrl
        is PantEntity -> item.imageUrl
        is ShoeEntity -> item.imageUrl
        is JacketEntity -> item.imageUrl
        is DressEntity -> item.imageUrl
        is SkirtEntity -> item.imageUrl
        is WatchEntity -> item.imageUrl
        is FragranceEntity -> item.imageUrl
        is BagEntity -> item.imageUrl
        is TieEntity -> item.imageUrl
        is CustomGarmentEntity -> item.imageUrl
        else -> ""
    }
}

@Composable
private fun getGarmentIdentifyingDescription(item: Any?): String {
    return when(item) {
        is ShirtEntity -> "${item.subType} ${item.primaryColor} - ${item.brand}"
        is PantEntity -> "${item.subType} ${item.primaryColor} - ${item.brand ?: "S/M"}"
        is ShoeEntity -> "${item.subType} ${item.color} - ${item.brand}"
        is JacketEntity -> "${item.type} ${item.color} - ${item.brand ?: "S/M"}"
        is DressEntity -> "${stringResource(R.string.cat_dresses)} ${item.color} - ${item.brand ?: "S/M"}"
        is SkirtEntity -> "${stringResource(R.string.cat_skirts)} ${item.color} - ${item.brand ?: "S/M"}"
        is WatchEntity -> "${stringResource(R.string.cat_watches)} ${item.brand} ${item.model}"
        is FragranceEntity -> "${stringResource(R.string.cat_fragrances)} ${item.brand} ${item.name}"
        is BagEntity -> "${stringResource(R.string.cat_bags)} ${item.color} - ${item.brand ?: "S/M"}"
        is TieEntity -> "${stringResource(R.string.cat_ties)} ${item.colorRange} ${item.pattern}"
        is CustomGarmentEntity -> stringResource(R.string.custom_garment_label)
        else -> stringResource(R.string.garment_label)
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AiReviewDialog(
    proposedOutfits: List<PlannedOutfitWithDetails>,
    weather: com.myperfectoutfit.data.weather.WeatherForecastResult? = null,
    onDismiss: () -> Unit,
    onConfirm: (List<PlannedOutfitWithDetails>) -> Unit
) {
    val selectedItems = remember { mutableStateListOf<PlannedOutfitWithDetails>().apply { addAll(proposedOutfits) } }
    val weatherMap = remember(weather) { weather?.days?.associateBy { it.dateIso } ?: emptyMap() }
    val pagerState = rememberPagerState(pageCount = { proposedOutfits.size })

    var lightboxItems by remember { mutableStateOf<List<Pair<String?, String>>?>(null) }
    var lightboxIndex by remember { mutableIntStateOf(0) }

    if (lightboxItems != null) {
        com.myperfectoutfit.ui.components.GarmentImageLightboxDialog(
            garmentsWithDescriptions = lightboxItems!!,
            initialIndex = lightboxIndex,
            onDismiss = { lightboxItems = null }
        )
    }

    BasicAlertDialog(
        onDismissRequest = onDismiss,
        properties = androidx.compose.ui.window.DialogProperties(usePlatformDefaultWidth = false),
        modifier = Modifier.fillMaxWidth(0.96f).fillMaxHeight(0.92f).padding(8.dp)
    ) {
        Surface(
            shape = MaterialTheme.shapes.extraLarge,
            tonalElevation = 6.dp,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(modifier = Modifier.padding(12.dp)) {
                // Cabecera compacta de pronóstico si está disponible
                if (weather != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Text(
                                text = "🌤️ Pronóstico: ${weather.locationLabel}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            if (weather.hasHistoricalEstimate) {
                                Text(
                                    text = "⚠️ Algunas fechas contienen estimación histórica del año previo",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            com.myperfectoutfit.ui.components.WeatherAttributionView()
                        }
                    }
                }

                // HorizontalPager ocupando el máximo espacio vertical
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    pageSpacing = 8.dp
                ) { page ->
                    val outfit = proposedOutfits[page]
                    val isSelected = selectedItems.contains(outfit)
                    val dayWeather = weatherMap[outfit.plannedOutfit.dateString]

                    val outfitGarments = listOfNotNull(
                        outfit.shirt, outfit.pant, outfit.shoe,
                        outfit.jacket, outfit.dress, outfit.skirt,
                        outfit.tie, outfit.bag, outfit.watch, outfit.fragrance
                    )
                    val outfitGarmentsWithDesc = outfitGarments.map { item ->
                        getGarmentImageUrl(item) to getGarmentIdentifyingDescription(item)
                    }

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .fillMaxHeight(),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected)
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                            else
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f)
                        ),
                        border = if (isSelected)
                            androidx.compose.foundation.BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
                        else
                            androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            // Encabezado de la Tarjeta: Fecha + Chip a la Derecha
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = outfit.plannedOutfit.dateString,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Día ${page + 1} de ${proposedOutfits.size}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        if (isSelected) selectedItems.remove(outfit) else selectedItems.add(outfit)
                                    },
                                    label = { Text(if (isSelected) "Guardar" else "Omitir") },
                                    leadingIcon = if (isSelected) {
                                        { Icon(Icons.Default.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                    } else null
                                )
                            }

                            if (dayWeather != null) {
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "🌤️ ${dayWeather.tempMinC}°C - ${dayWeather.tempMaxC}°C · ${dayWeather.condition}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }

                            Spacer(modifier = Modifier.height(6.dp))

                            if (!outfit.plannedOutfit.notes.isNullOrBlank()) {
                                Text(
                                    text = outfit.plannedOutfit.notes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                            }

                            HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                            Spacer(modifier = Modifier.height(6.dp))

                            // Lista de Prendas Desplazable con Click para Ampliar
                            LazyColumn(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                itemsIndexed(outfitGarments) { garmentIndex, item ->
                                    val url = getGarmentImageUrl(item)
                                    val desc = getGarmentIdentifyingDescription(item)
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                lightboxItems = outfitGarmentsWithDesc
                                                lightboxIndex = garmentIndex
                                            }
                                    ) {
                                        GarmentThumbnail(imageUrl = url, size = 44.dp)
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = desc,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 2,
                                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Indicador de Puntos del Paginador (Dots)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 6.dp),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(proposedOutfits.size) { iteration ->
                        val isCurrent = pagerState.currentPage == iteration
                        Box(
                            modifier = Modifier
                                .padding(3.dp)
                                .clip(CircleShape)
                                .background(if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant)
                                .size(if (isCurrent) 10.dp else 6.dp)
                        )
                    }
                }

                // Barra Fija de Botones en la Parte Inferior
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(onClick = onDismiss) {
                        Text(stringResource(R.string.btn_cancel))
                    }
                    Button(
                        onClick = { onConfirm(selectedItems.toList()) },
                        enabled = selectedItems.isNotEmpty()
                    ) {
                        Icon(Icons.Default.Done, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Guardar (${selectedItems.size})")
                    }
                }
            }
        }
    }
}


