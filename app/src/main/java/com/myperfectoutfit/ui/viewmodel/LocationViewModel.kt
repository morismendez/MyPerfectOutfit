package com.myperfectoutfit.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.myperfectoutfit.data.location.LocationRepository
import com.myperfectoutfit.data.location.LocationSource
import com.myperfectoutfit.data.location.SavedCity
import com.myperfectoutfit.data.weather.WeatherRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class LocationViewModel @Inject constructor(
    private val locationRepository: LocationRepository,
    private val weatherRepository: WeatherRepository
) : ViewModel() {
    val locationConfig = locationRepository.locationConfig
    val effectiveLocation = locationRepository.effectiveLocation
    val dailyWeather = weatherRepository.dailyWeatherState

    fun refreshWeather() {
        viewModelScope.launch {
            weatherRepository.getDailyForecast()
        }
    }

    fun refreshGps() {
        viewModelScope.launch {
            locationRepository.refreshOneShotGps()
            refreshWeather()
        }
    }

    fun setHomeCity(city: SavedCity) {
        viewModelScope.launch {
            locationRepository.setHomeCity(city, LocationSource.MANUAL)
            refreshWeather()
        }
    }

    fun getRepository() = locationRepository
}
