package com.myperfectoutfit.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.myperfectoutfit.R

@Composable
fun WeatherAttributionView(modifier: Modifier = Modifier) {
    Text(
        text = stringResource(R.string.weather_attribution),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.outline,
        modifier = modifier.padding(vertical = 4.dp)
    )
}
