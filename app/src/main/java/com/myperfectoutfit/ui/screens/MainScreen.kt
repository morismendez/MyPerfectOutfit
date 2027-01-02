package com.myperfectoutfit.ui.screens

import android.net.Uri
import android.os.Build
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import com.myperfectoutfit.ui.theme.LoraFontFamily
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.*
import coil.compose.AsyncImage
import java.io.File
import com.myperfectoutfit.ui.navigation.Screen
import com.myperfectoutfit.ui.viewmodel.LocationViewModel
import com.myperfectoutfit.ui.components.LocationSelectionDialog
import com.myperfectoutfit.ui.viewmodel.UserViewModel
import com.myperfectoutfit.ui.viewmodel.TripReviewViewModel
import com.myperfectoutfit.ui.components.PostTripReviewAssistant
import kotlinx.coroutines.launch
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import com.myperfectoutfit.ui.components.ImageFramingDialog
import com.myperfectoutfit.ui.components.OfflineBanner
import com.myperfectoutfit.util.NetworkConnectivityObserver
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.FileProvider
import com.myperfectoutfit.R
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    initialBatchId: Long? = null,
    userViewModel: UserViewModel = hiltViewModel(),
    tripReviewViewModel: TripReviewViewModel = hiltViewModel()
) {
    val userState by userViewModel.uiState.collectAsState()
    val tripReviewState by tripReviewViewModel.uiState.collectAsState()
    val locationViewModel: LocationViewModel = hiltViewModel()
    val locationConfig by locationViewModel.locationConfig.collectAsState()
    val dailyWeather by locationViewModel.dailyWeather.collectAsState()
    var showLocationDialog by remember { mutableStateOf(false) }

    val navController = rememberNavController()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var showEditProfile by remember { mutableStateOf(false) }
    var showMenu by remember { mutableStateOf(false) }
    
    var tempBackupFile by remember { mutableStateOf<File?>(null) }
    var backupLoadingTitle by remember { mutableStateOf<String?>(null) }
    var backupLoadingMessage by remember { mutableStateOf<String?>(null) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        // No necesitamos hacer nada especial si no se concede, 
        // simplemente no recibirá notificaciones.
    }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            notificationPermissionLauncher.launch(android.Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    val createDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/zip")
    ) { uri: Uri? ->
        if (uri != null) {
            val file = tempBackupFile
            if (file != null) {
                backupLoadingTitle = context.getString(R.string.backup_saving_title)
                backupLoadingMessage = context.getString(R.string.backup_saving_message)
                scope.launch {
                    try {
                        context.contentResolver.openOutputStream(uri)?.use { output ->
                            file.inputStream().use { input ->
                                input.copyTo(output)
                            }
                        }
                        backupLoadingTitle = null
                        backupLoadingMessage = null
                        Toast.makeText(context, context.getString(R.string.backup_save_success), Toast.LENGTH_SHORT).show()
                    } catch (_: Exception) {
                        backupLoadingTitle = null
                        backupLoadingMessage = null
                        Toast.makeText(context, context.getString(R.string.backup_save_error), Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }
    }

    val restoreLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let {
            backupLoadingTitle = context.getString(R.string.restore_in_progress_title)
            backupLoadingMessage = context.getString(R.string.restore_in_progress_message)
            scope.launch {
                val success = userViewModel.restoreBackupFile(it)
                backupLoadingTitle = null
                backupLoadingMessage = null
                if (success) {
                    Toast.makeText(context, context.getString(R.string.restore_success), Toast.LENGTH_LONG).show()
                } else {
                    Toast.makeText(context, context.getString(R.string.restore_failed), Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val onBackup = {
        backupLoadingTitle = context.getString(R.string.backup_creating_title)
        backupLoadingMessage = context.getString(R.string.backup_creating_message)
        scope.launch {
            val file = userViewModel.createBackupFile()
            backupLoadingTitle = null
            backupLoadingMessage = null
            if (file != null) {
                val uri = FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    file
                )
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "application/zip"
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(intent, "Compartir Respaldo"))
            } else {
                Toast.makeText(context, context.getString(R.string.backup_error), Toast.LENGTH_SHORT).show()
            }
        }
    }

    if (userState.isLoading) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    if (userState.user == null) {
        RegistrationScreen()
        return
    }

    if (tripReviewState.finishedTripToReview != null) {
        PostTripReviewAssistant(
            suitcase = tripReviewState.finishedTripToReview!!,
            items = tripReviewState.garmentsToReview,
            viewModel = tripReviewViewModel
        )
    }

    val items = listOf(
        Screen.Wardrobe,
        Screen.AiAdvisor,
        Screen.History,
        Screen.Laundry
    )

    if (showLocationDialog) {
        LocationSelectionDialog(
            onDismiss = { showLocationDialog = false },
            locationRepository = locationViewModel.getRepository()
        )
    }

    if (showEditProfile) {
        EditProfileDialog(
            user = userState.user!!,
            styleRules = userState.styleRules,
            onDismiss = { showEditProfile = false },
            onSave = { name, email, photo, categories, displayMode ->
                userViewModel.updateUser(name, email, photo, categories, displayMode)
                showEditProfile = false
            },
            onAddRule = { title, desc -> userViewModel.addStyleRule(title, desc) },
            onToggleRule = { id, active -> userViewModel.toggleStyleRule(id, active) },
            onDeleteRule = { rule -> userViewModel.deleteStyleRule(rule) }
        )
    }

    if (backupLoadingTitle != null && backupLoadingMessage != null) {
        AlertDialog(
            onDismissRequest = {}, // Bloquea cerrar accidentalmente tocando afuera
            confirmButton = {},
            title = {
                Text(
                    text = backupLoadingTitle!!,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    CircularProgressIndicator(
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = backupLoadingMessage!!,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        )
    }

    Scaffold(
        topBar = {
            val networkObserver = remember { NetworkConnectivityObserver(context) }
            val isOnline by networkObserver.isConnected.collectAsState(initial = networkObserver.isCurrentlyConnected())

            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth().statusBarsPadding()
                ) {
                    // Fila 1: Nombre de la App (Centrado)
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "My Perfect Outfit",
                            fontFamily = LoraFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    // Fila 2: Perfil, Ubicación centrada y Menú
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        // Grupo Izquierdo: Foto + Nombre
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.clickable { showEditProfile = true }
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(CircleShape),
                                contentAlignment = Alignment.Center
                            ) {
                                if (userState.user?.profilePictureUrl != null) {
                                    AsyncImage(
                                        model = userState.user?.profilePictureUrl,
                                        contentDescription = "Perfil",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Crop
                                    )
                                } else {
                                    Surface(
                                        modifier = Modifier.fillMaxSize(),
                                        color = MaterialTheme.colorScheme.primaryContainer
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Person,
                                            contentDescription = null,
                                            modifier = Modifier.padding(6.dp),
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = userState.user?.name ?: "",
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1
                            )
                        }

                        // Centro: Ubicación en azul (link) + clima sutil debajo
                        val currentCity = locationConfig.homeCity ?: locationConfig.tripDestination ?: locationConfig.lastKnownCity
                        val locationDisplay = currentCity?.label ?: "Configurar"
                        val dayWeather = dailyWeather?.days?.firstOrNull()

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 4.dp)
                                .clickable { showLocationDialog = true }
                        ) {
                            Text(
                                text = locationDisplay,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary,
                                textDecoration = androidx.compose.ui.text.style.TextDecoration.Underline,
                                maxLines = 1,
                                overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                            )
                            if (dayWeather != null) {
                                Text(
                                    text = "🌤️ ${dayWeather.tempMinC}°C - ${dayWeather.tempMaxC}°C · ${dayWeather.condition}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                                Text(
                                    text = stringResource(R.string.weather_attribution),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                    maxLines = 1,
                                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis
                                )
                            } else {
                                Text(
                                    text = "🌤️ Cargando clima...",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                    maxLines = 1
                                )
                            }
                        }

                        // Menú Derecha
                        Box {
                            IconButton(onClick = { showMenu = true }) {
                                Icon(Icons.Default.MoreVert, contentDescription = "Menú")
                            }
                            DropdownMenu(
                                expanded = showMenu,
                                onDismissRequest = { showMenu = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Ubicación: $locationDisplay") },
                                    leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null) },
                                    onClick = {
                                        showMenu = false
                                        showLocationDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.share_backup)) },
                                    leadingIcon = { Icon(Icons.Default.CloudUpload, contentDescription = null) },
                                    onClick = {
                                        showMenu = false
                                        onBackup()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.save_to_folder)) },
                                    leadingIcon = { Icon(Icons.Default.CloudUpload, contentDescription = null) },
                                    onClick = {
                                        showMenu = false
                                        backupLoadingTitle = context.getString(R.string.backup_creating_title)
                                        backupLoadingMessage = context.getString(R.string.backup_creating_message)
                                        scope.launch {
                                            val file = userViewModel.createBackupFile()
                                            backupLoadingTitle = null
                                            backupLoadingMessage = null
                                            if (file != null) {
                                                tempBackupFile = file
                                                createDocumentLauncher.launch("myperfectoutfit_backup_${System.currentTimeMillis()}.zip")
                                            } else {
                                                Toast.makeText(context, context.getString(R.string.backup_error), Toast.LENGTH_SHORT).show()
                                            }
                                        }
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.restore_from_file)) },
                                    leadingIcon = { Icon(Icons.Default.CloudDownload, contentDescription = null) },
                                    onClick = {
                                        showMenu = false
                                        restoreLauncher.launch("application/zip")
                                    }
                                )
                            }
                        }
                    }

                    // Banner de Estado Offline
                    OfflineBanner(isOffline = !isOnline)
                }
            }
        },
        bottomBar = {
            NavigationBar {
                val navBackStackEntry by navController.currentBackStackEntryAsState()
                val currentRoute = navBackStackEntry?.destination?.route

                items.forEach { screen ->
                    NavigationBarItem(
                        icon = { Icon(screen.icon, contentDescription = stringResource(screen.titleRes)) },
                        label = { Text(stringResource(screen.titleRes)) },
                        selected = currentRoute == screen.route,
                        onClick = {
                            navController.navigate(screen.route) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    )
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = if (initialBatchId != null) Screen.Wardrobe.route else Screen.AiAdvisor.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            composable(Screen.Wardrobe.route) {
                WardrobeScreen(initialBatchId = initialBatchId)
            }
            composable(Screen.AiAdvisor.route) {
                AiAdvisorScreen()
            }
            composable(Screen.Laundry.route) {
                LaundryScreen()
            }
            composable(Screen.History.route) {
                HistoryScreen()
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun EditProfileDialog(
    user: com.myperfectoutfit.data.local.entities.UserEntity,
    styleRules: List<com.myperfectoutfit.data.local.entities.StyleRuleEntity> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (name: String, email: String, photo: String?, categories: String, displayMode: com.myperfectoutfit.data.local.enums.CategoryDisplayMode) -> Unit,
    onAddRule: (String, String) -> Unit,
    onToggleRule: (Long, Boolean) -> Unit,
    onDeleteRule: (com.myperfectoutfit.data.local.entities.StyleRuleEntity) -> Unit
) {
    var name by remember { mutableStateOf(user.name) }
    var email by remember { mutableStateOf(user.email) }
    var displayMode by remember { mutableStateOf(user.categoryDisplayMode) }
    var showAddRuleDialog by remember { mutableStateOf(false) }
    var selectedImageUri by remember { 
        mutableStateOf(user.profilePictureUrl?.toUri()) 
    }
    
    val selectableCategories = com.myperfectoutfit.ui.state.CategoryFilter.entries.filter { 
        it != com.myperfectoutfit.ui.state.CategoryFilter.ALL && it != com.myperfectoutfit.ui.state.CategoryFilter.LAUNDRY 
    }
    val activeCategories = remember { 
        val saved = user.activeCategories.split(",").mapNotNull { name ->
            try { com.myperfectoutfit.ui.state.CategoryFilter.valueOf(name) } catch(_: Exception) { null }
        }
        mutableStateListOf<com.myperfectoutfit.ui.state.CategoryFilter>().apply { addAll(saved) }
    }

    val context = LocalContext.current
    var showSourceDialog by remember { mutableStateOf(false) }
    var tempCameraUri by remember { mutableStateOf<Uri?>(null) }
    
    // Nuevo estado para el encuadre
    var imageToFrame by remember { mutableStateOf<Uri?>(null) }

    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        selectedImageUri = uri ?: selectedImageUri
        uri?.let { imageToFrame = it }
    }

    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success: Boolean ->
        if (success) imageToFrame = tempCameraUri
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { _ ->
        val tempFile = File(context.cacheDir, "profile_edit_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            tempFile
        )
        tempCameraUri = uri
        cameraLauncher.launch(uri)
    }

    if (showSourceDialog) {
        AlertDialog(
            onDismissRequest = { showSourceDialog = false },
            title = { Text(stringResource(R.string.select_image_title)) },
            text = {
                Column {
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.btn_take_photo)) },
                        leadingContent = { Icon(Icons.Default.CameraAlt, contentDescription = null) },
                        modifier = Modifier.clickable {
                            showSourceDialog = false
                            permissionLauncher.launch(android.Manifest.permission.CAMERA)
                        }
                    )
                    ListItem(
                        headlineContent = { Text(stringResource(R.string.btn_choose_gallery)) },
                        leadingContent = { Icon(Icons.Default.PhotoLibrary, contentDescription = null) },
                        modifier = Modifier.clickable {
                            showSourceDialog = false
                            galleryLauncher.launch("image/*")
                        }
                    )
                }
            },
            confirmButton = {},
            dismissButton = {
                TextButton(onClick = { showSourceDialog = false }) { Text(stringResource(R.string.btn_cancel)) }
            }
        )
    }

    imageToFrame?.let { uri ->
        ImageFramingDialog(
            imageUri = uri,
            onDismiss = { imageToFrame = null },
            onImageFramed = { framedUri ->
                selectedImageUri = framedUri
                imageToFrame = null
            }
        )
    }

    if (showAddRuleDialog) {
        AddStyleRuleDialog(
            onDismiss = { showAddRuleDialog = false },
            onSave = { title, desc ->
                onAddRule(title, desc)
                showAddRuleDialog = false
            }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.edit_profile_title)) },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.verticalScroll(rememberScrollState())
            ) {
                Box(
                    modifier = Modifier
                        .size(80.dp)
                        .align(Alignment.CenterHorizontally)
                        .clip(CircleShape)
                        .clickable { showSourceDialog = true },
                    contentAlignment = Alignment.Center
                ) {
                    if (selectedImageUri != null) {
                        AsyncImage(
                            model = selectedImageUri,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    } else {
                        Surface(
                            modifier = Modifier.fillMaxSize(),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Icon(
                                imageVector = Icons.Default.CameraAlt,
                                contentDescription = null,
                                modifier = Modifier.padding(16.dp),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
                
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text(stringResource(R.string.name_label)) },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = email,
                    onValueChange = { email = it },
                    label = { Text(stringResource(R.string.email_label)) },
                    modifier = Modifier.fillMaxWidth()
                )

                HorizontalDivider()

                Text(text = stringResource(R.string.display_mode_title), style = MaterialTheme.typography.titleSmall)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    com.myperfectoutfit.data.local.enums.CategoryDisplayMode.entries.forEach { mode ->
                        FilterChip(
                            selected = displayMode == mode,
                            onClick = { displayMode = mode },
                            label = { 
                                Text(when(mode) {
                                    com.myperfectoutfit.data.local.enums.CategoryDisplayMode.TEXT_ONLY -> stringResource(R.string.display_mode_text)
                                    com.myperfectoutfit.data.local.enums.CategoryDisplayMode.ICON_ONLY -> stringResource(R.string.display_mode_icons)
                                    com.myperfectoutfit.data.local.enums.CategoryDisplayMode.BOTH -> stringResource(R.string.display_mode_both)
                                })
                            }
                        )
                    }
                }

                HorizontalDivider()

                Text(text = stringResource(R.string.active_categories_title), style = MaterialTheme.typography.titleSmall)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    selectableCategories.forEach { category ->
                        FilterChip(
                            selected = activeCategories.contains(category),
                            onClick = {
                                if (activeCategories.contains(category)) {
                                    if (activeCategories.size > 1) activeCategories.remove(category)
                                } else {
                                    activeCategories.add(category)
                                }
                            },
                            label = { Text(stringResource(category.displayNameRes)) }
                        )
                    }
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = stringResource(R.string.style_rules_title), style = MaterialTheme.typography.titleSmall)
                    IconButton(onClick = { showAddRuleDialog = true }) {
                        Icon(Icons.Default.Add, contentDescription = stringResource(R.string.add_rule_title), tint = MaterialTheme.colorScheme.primary)
                    }
                }

                styleRules.forEach { rule ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = if (rule.isActive) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = rule.isActive,
                                onCheckedChange = { onToggleRule(rule.id, it) }
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = rule.title, style = MaterialTheme.typography.labelLarge)
                                Text(text = rule.description, style = MaterialTheme.typography.bodySmall)
                            }
                            IconButton(onClick = { onDeleteRule(rule) }) {
                                Icon(Icons.Default.Delete, contentDescription = stringResource(R.string.btn_delete), tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { 
                    val photoPath = if (selectedImageUri?.toString() != user.profilePictureUrl) {
                        selectedImageUri?.let { saveProfileImageToInternalStorage(context, it) }
                    } else user.profilePictureUrl
                    val categoriesStr = activeCategories.joinToString(",") { it.name }
                    onSave(name, email, photoPath, categoriesStr, displayMode) 
                },
                enabled = name.isNotBlank() && email.contains("@") && activeCategories.isNotEmpty()
            ) {
                Text(stringResource(R.string.btn_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.btn_cancel)) }
        }
    )
}

@Composable
fun AddStyleRuleDialog(
    onDismiss: () -> Unit,
    onSave: (String, String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.add_rule_title)) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(stringResource(R.string.rule_title_label)) },
                    placeholder = { Text("Ej: Viernes Casual") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = desc,
                    onValueChange = { desc = it },
                    label = { Text(stringResource(R.string.rule_desc_label)) },
                    placeholder = { Text("Ej: Sin corbata y usar jeans...") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(title, desc) }, enabled = title.isNotBlank() && desc.isNotBlank()) {
                Text(stringResource(R.string.btn_add))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.btn_cancel)) }
        }
    )
}

private fun saveProfileImageToInternalStorage(context: android.content.Context, uri: Uri): String? {
    return try {
        val inputStream = context.contentResolver.openInputStream(uri)
        val file = File(context.filesDir, "profile_update_${System.currentTimeMillis()}.jpg")
        val outputStream = java.io.FileOutputStream(file)
        inputStream?.use { input ->
            outputStream.use { output ->
                input.copyTo(output)
            }
        }
        file.absolutePath
    } catch (e: Exception) {
        e.printStackTrace()
        null
    }
}
