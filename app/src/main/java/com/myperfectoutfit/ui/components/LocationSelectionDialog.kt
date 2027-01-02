package com.myperfectoutfit.ui.components

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.myperfectoutfit.data.location.LocationRepository
import com.myperfectoutfit.data.location.LocationSource
import com.myperfectoutfit.data.location.SavedCity
import kotlinx.coroutines.launch

val worldCountriesAndCities = linkedMapOf(
    "Alemania" to listOf("Berlín", "Múnich", "Fráncfort del Meno", "Hamburgo", "Colonia", "Otra localidad..."),
    "Argentina" to listOf("Buenos Aires", "Córdoba", "Rosario", "Mendoza", "La Plata", "Mar del Plata", "Salta", "Otra localidad..."),
    "Australia" to listOf("Sídney", "Melbourne", "Brisbane", "Perth", "Adelaida", "Otra localidad..."),
    "Bolivia" to listOf("La Paz", "Santa Cruz de la Sierra", "Cochabamba", "Sucre", "Otra localidad..."),
    "Brasil" to listOf("São Paulo", "Río de Janeiro", "Brasilia", "Salvador", "Belo Horizonte", "Curitiba", "Otra localidad..."),
    "Canadá" to listOf("Toronto", "Vancouver", "Montreal", "Calgary", "Ottawa", "Otra localidad..."),
    "Chile" to listOf("Santiago", "Valparaíso", "Concepción", "La Serena", "Antofagasta", "Temuco", "Otra localidad..."),
    "China" to listOf("Pekín (Beijing)", "Shanghái", "Cantón (Guangzhou)", "Shenzhen", "Hong Kong", "Otra localidad..."),
    "Colombia" to listOf("Bogotá", "Medellín", "Cali", "Barranquilla", "Cartagena", "Bucaramanga", "Otra localidad..."),
    "Corea del Sur" to listOf("Seúl", "Busán", "Incheon", "Daegu", "Otra localidad..."),
    "Costa Rica" to listOf("San José", "Alajuela", "Cartago", "Heredia", "Otra localidad..."),
    "Cuba" to listOf("La Habana", "Santiago de Cuba", "Camagüey", "Otra localidad..."),
    "Dinamarca" to listOf("Copenhague", "Aarhus", "Odense", "Otra localidad..."),
    "Ecuador" to listOf("Quito", "Guayaquil", "Cuenca", "Santo Domingo", "Otra localidad..."),
    "Egipto" to listOf("El Cairo", "Alejandría", "Giza", "Otra localidad..."),
    "El Salvador" to listOf("San Salvador", "Santa Ana", "San Miguel", "Otra localidad..."),
    "España" to listOf("Madrid", "Barcelona", "Valencia", "Sevilla", "Zaragoza", "Málaga", "Bilbao", "Alicante", "Otra localidad..."),
    "Estados Unidos" to listOf("New York", "Los Angeles", "Miami", "Chicago", "Houston", "San Francisco", "Seattle", "Boston", "Orlando", "Las Vegas", "Otra localidad..."),
    "Filipinas" to listOf("Manila", "Quezon City", "Cebú", "Otra localidad..."),
    "Francia" to listOf("París", "Marsella", "Lyon", "Tolosa (Toulouse)", "Niza", "Otra localidad..."),
    "Grecia" to listOf("Atenas", "Salónica", "Patras", "Otra localidad..."),
    "Guatemala" to listOf("Ciudad de Guatemala", "Mixco", "Quetzaltenango", "Otra localidad..."),
    "Honduras" to listOf("Tegucigalpa", "San Pedro Sula", "La Ceiba", "Otra localidad..."),
    "India" to listOf("Nueva Delhi", "Bombay (Mumbai)", "Bangalore", "Calcuta", "Chennai", "Otra localidad..."),
    "Italia" to listOf("Roma", "Milán", "Nápoles", "Turín", "Florencia", "Venecia", "Otra localidad..."),
    "Japón" to listOf("Tokio", "Osaka", "Kioto", "Yokohama", "Nagoya", "Otra localidad..."),
    "México" to listOf("Ciudad de México", "Guadalajara", "Monterrey", "Puebla", "Tijuana", "Mérida", "Cancún", "Otra localidad..."),
    "Nicaragua" to listOf("Managua", "León", "Masaya", "Otra localidad..."),
    "Noruega" to listOf("Oslo", "Bergen", "Trondheim", "Otra localidad..."),
    "Nueva Zelanda" to listOf("Auckland", "Wellington", "Christchurch", "Otra localidad..."),
    "Países Bajos" to listOf("Ámsterdam", "Rótterdam", "La Haya", "Utrecht", "Otra localidad..."),
    "Panamá" to listOf("Ciudad de Panamá", "San Miguelito", "David", "Otra localidad..."),
    "Paraguay" to listOf("Asunción", "Ciudad del Este", "San Lorenzo", "Luque", "Otra localidad..."),
    "Perú" to listOf("Lima", "Arequipa", "Trujillo", "Cusco", "Piura", "Otra localidad..."),
    "Polonia" to listOf("Varsovia", "Cracovia", "Łódź", "Otra localidad..."),
    "Portugal" to listOf("Lisboa", "Oporto", "Coímbra", "Faro", "Otra localidad..."),
    "Reino Unido" to listOf("Londres", "Mánchester", "Birmingham", "Edimburgo", "Glasgow", "Liverpool", "Otra localidad..."),
    "República Dominicana" to listOf("Santo Domingo", "Santiago de los Caballeros", "La Romana", "Otra localidad..."),
    "Rusia" to listOf("Moscú", "San Petersburgo", "Novosibirsk", "Otra localidad..."),
    "Suecia" to listOf("Estocolmo", "Gotemburgo", "Malmö", "Otra localidad..."),
    "Suiza" to listOf("Zúrich", "Ginebra", "Berna", "Basilea", "Otra localidad..."),
    "Turquía" to listOf("Estambul", "Ankara", "Esmirna", "Otra localidad..."),
    "Uruguay" to listOf("Montevideo", "Salto", "Paysandú", "Otra localidad..."),
    "Venezuela" to listOf("Caracas", "Maracaibo", "Valencia", "Barquisimeto", "Maracay", "Otra localidad..."),
    "Otro país / Global" to listOf("Escribir país y ciudad manualmente...")
)

@Composable
fun LocationSelectionDialog(
    onDismiss: () -> Unit,
    locationRepository: LocationRepository? = null,
    onCitySelected: ((SavedCity) -> Unit)? = null,
    showGpsAndIpOptions: Boolean = true
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isLoading by remember { mutableStateOf(false) }

    var showCountryDialog by remember { mutableStateOf(false) }
    var selectedCountry by remember { mutableStateOf<String?>(null) }
    var showCustomCityInput by remember { mutableStateOf(false) }
    var customCountryName by remember { mutableStateOf("") }
    var customCityName by remember { mutableStateOf("") }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted && locationRepository != null) {
            isLoading = true
            scope.launch {
                val detected = locationRepository.refreshOneShotGps()
                isLoading = false
                onDismiss()
                Toast.makeText(
                    context,
                    if (detected != null) "Ubicación GPS obtenida: ${detected.label}" else "No se pudo obtener ubicación GPS",
                    Toast.LENGTH_LONG
                ).show()
            }
        } else {
            Toast.makeText(context, "Permiso de ubicación denegado", Toast.LENGTH_SHORT).show()
        }
    }

    if (showCustomCityInput) {
        AlertDialog(
            onDismissRequest = { showCustomCityInput = false },
            title = { Text("Ingresar País y Localidad") },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = customCountryName,
                        onValueChange = { customCountryName = it },
                        label = { Text("País") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                    OutlinedTextField(
                        value = customCityName,
                        onValueChange = { customCityName = it },
                        label = { Text("Ciudad / Localidad") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (customCityName.isNotBlank() && customCountryName.isNotBlank()) {
                            val label = "${customCityName.trim()}, ${customCountryName.trim()}"
                            if (onCitySelected != null) {
                                onCitySelected(SavedCity(label = label))
                                showCustomCityInput = false
                                onDismiss()
                            } else if (locationRepository != null) {
                                scope.launch {
                                    locationRepository.setHomeCity(SavedCity(label = label), LocationSource.MANUAL)
                                    showCustomCityInput = false
                                    onDismiss()
                                }
                            }
                        }
                    },
                    enabled = customCityName.isNotBlank() && customCountryName.isNotBlank()
                ) {
                    Text("Guardar")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { showCustomCityInput = false }) {
                    Text("Volver")
                }
            }
        )
        return
    }

    if (showCountryDialog && selectedCountry == null) {
        AlertDialog(
            onDismissRequest = { showCountryDialog = false },
            title = { Text("Selecciona un País") },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(350.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(worldCountriesAndCities.keys.toList()) { country ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (country.contains("Global")) {
                                        showCountryDialog = false
                                        showCustomCityInput = true
                                    } else {
                                        selectedCountry = country
                                        showCountryDialog = false
                                    }
                                },
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = country,
                                modifier = Modifier.padding(16.dp),
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                OutlinedButton(onClick = { showCountryDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
        return
    }

    if (selectedCountry != null) {
        val cities = worldCountriesAndCities[selectedCountry] ?: emptyList()
        AlertDialog(
            onDismissRequest = { selectedCountry = null },
            title = { Text("Ciudad ($selectedCountry)") },
            text = {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(320.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(cities) { city ->
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (city.contains("Otra")) {
                                        showCustomCityInput = true
                                    } else {
                                        val label = "$city, $selectedCountry"
                                        if (onCitySelected != null) {
                                            onCitySelected(SavedCity(label = label))
                                            onDismiss()
                                        } else if (locationRepository != null) {
                                            scope.launch {
                                                locationRepository.setHomeCity(SavedCity(label = label), LocationSource.MANUAL)
                                                onDismiss()
                                            }
                                        }
                                    }
                                },
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small
                        ) {
                            Text(
                                text = city,
                                modifier = Modifier.padding(16.dp),
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                OutlinedButton(onClick = { selectedCountry = null }) {
                    Text("Cambiar País")
                }
            }
        )
        return
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configuración de Destino") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Selecciona el destino de tu viaje:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (showGpsAndIpOptions && locationRepository != null) {
                    // Opción 1: Detectar por Red (IP)
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isLoading) {
                                isLoading = true
                                scope.launch {
                                    val detected = locationRepository.refreshIpLocation()
                                    isLoading = false
                                    if (detected != null && onCitySelected != null) {
                                        onCitySelected(detected)
                                    }
                                    onDismiss()
                                }
                            },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Public, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = "Detectar por Red (IP)", style = MaterialTheme.typography.titleMedium)
                                Text(text = "Sugerir ubicación automática por red", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }

                    // Opción 2: GPS
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(enabled = !isLoading) {
                                permissionLauncher.launch(android.Manifest.permission.ACCESS_FINE_LOCATION)
                            },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                    ) {
                        Row(
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.GpsFixed, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(16.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(text = "Usar GPS una vez", style = MaterialTheme.typography.titleMedium)
                                Text(text = "Obtener ubicación exacta actual por satélite", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }

                // Opción 3: Seleccionar País y Ciudad
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = !isLoading) {
                            showCountryDialog = true
                        },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(text = "Seleccionar País y Ciudad", style = MaterialTheme.typography.titleMedium)
                            Text(text = "Elegir de la lista mundial alfabética", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                if (isLoading) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(modifier = Modifier.size(32.dp))
                    }
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            OutlinedButton(onClick = onDismiss, enabled = !isLoading) {
                Text("Cerrar")
            }
        }
    )
}
