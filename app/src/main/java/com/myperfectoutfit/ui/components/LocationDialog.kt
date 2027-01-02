package com.myperfectoutfit.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.myperfectoutfit.data.location.LocationRepository
import com.myperfectoutfit.data.location.LocationSource
import com.myperfectoutfit.data.location.SavedCity
import kotlinx.coroutines.launch

@Composable
fun LocationDialog(
    onDismiss: () -> Unit,
    locationRepository: LocationRepository
) {
    var cityName by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Establecer Ubicación Manual") },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = "Introduce el nombre de tu ciudad o localidad:",
                    style = MaterialTheme.typography.bodyMedium
                )
                OutlinedTextField(
                    value = cityName,
                    onValueChange = { cityName = it },
                    label = { Text("Ciudad / Localidad") },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (cityName.isNotBlank()) {
                        scope.launch {
                            locationRepository.setHomeCity(SavedCity(label = cityName.trim()), LocationSource.MANUAL)
                            onDismiss()
                        }
                    }
                },
                enabled = cityName.isNotBlank()
            ) {
                Text("Guardar")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
