package com.example.myapplication9

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.work.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import java.util.*

class WeatherViewModel(application: Application) : AndroidViewModel(application) {
    private val workManager = WorkManager.getInstance(application)

    private val _uiState = MutableStateFlow(WeatherUiState())
    val uiState: StateFlow<WeatherUiState> = _uiState

    private val cities = listOf("Москва", "Лондон", "Нью-Йорк", "Токио")

    init {
        _uiState.value = _uiState.value.copy(cities = cities)
    }

    fun startLoading() {
        viewModelScope.launch {
            _uiState.value = WeatherUiState(
                cities = cities,
                isLoading = true,
                status = "Загружаем погоду для ${cities.size} городов..."
            )

            val context = getApplication<Application>()
            // Первичное уведомление
            WeatherNotificationManager.updateNotification(
                context,
                "Загрузка прогноза",
                "Загружаем погоду для ${cities.size} городов..."
            )

            val weatherWorks = cities.map { city ->
                OneTimeWorkRequestBuilder<WeatherWorker>()
                    .setInputData(workDataOf(WeatherWorker.KEY_CITY to city))
                    .build()
            }

            workManager.beginWith(weatherWorks).enqueue()

            observeWeatherWorkers(weatherWorks.map { it.id })
        }
    }

    private fun observeWeatherWorkers(workIds: List<UUID>) {
        val context = getApplication<Application>()
        val results = mutableListOf<WeatherData>()

        viewModelScope.launch {
            workManager.getWorkInfosFlow(WorkQuery.Builder.fromIds(workIds).build())
                .collect { infos ->
                    val completedWorks = infos.filter { it.state == WorkInfo.State.SUCCEEDED }

                    completedWorks.forEach { info ->
                        val city = info.outputData.getString(WeatherWorker.KEY_CITY)
                        val temp = info.outputData.getDouble(WeatherWorker.KEY_TEMPERATURE, 0.0)
                        if (city != null && results.none { it.city == city }) {
                            results.add(WeatherData(city, temp))
                        }
                    }

                    val completedCount = results.size
                    val totalCount = workIds.size
                    val inProgress = totalCount - completedCount

                    val status = if (completedCount < totalCount) {
                        val citiesText = results.joinToString(", ") {
                            "${it.city}: ${
                                String.format(
                                    "%.1f",
                                    it.temperature
                                )
                            }°C"
                        }
                        val text = if (citiesText.isNotEmpty()) {
                            "Готово: $citiesText, ещё $inProgress городов..."
                        } else {
                            "Загружаем данные..."
                        }

                        WeatherNotificationManager.updateNotification(
                            context,
                            "Загрузка прогноза",
                            text
                        )
                        text
                    } else {
                        "Все данные получены, формируем отчёт..."
                    }

                    _uiState.value = _uiState.value.copy(
                        isLoading = completedCount < totalCount,
                        status = status,
                        completedCities = completedCount,
                        totalCities = totalCount,
                        weatherResults = results.toList()
                    )

                    if (completedCount == totalCount) {
                        // Отменяем уведомление о загрузке погоды
                        WeatherNotificationManager.cancelNotification(
                            context,
                            WeatherWorker.NOTIFICATION_ID
                        )
                        launchReportWorker(results)
                    }
                }
        }
    }

    private fun launchReportWorker(citiesData: List<WeatherData>) {
        val context = getApplication<Application>()

        val inputMap = mutableMapOf<String, Any>()
        citiesData.forEachIndexed { index, data ->
            inputMap["city_$index"] = data.city
            inputMap["temperature_$index"] = data.temperature
        }
        inputMap["cities_count"] = citiesData.size
        val inputData = workDataOf(*inputMap.map { it.key to it.value }.toTypedArray())

        val reportWork = OneTimeWorkRequestBuilder<ReportWorker>()
            .setInputData(inputData)
            .build()

        workManager.enqueue(reportWork)

        viewModelScope.launch {
            workManager.getWorkInfoByIdLiveData(reportWork.id).observeForever { info ->
                if (info.state == WorkInfo.State.SUCCEEDED) {
                    val result = info.outputData.getString(ReportWorker.KEY_RESULT) ?: ""
                    _uiState.value = _uiState.value.copy(
                        isLoading = false,
                        status = "",
                        result = result
                    )

                    WeatherNotificationManager.updateNotification(
                        context,
                        "Отчёт готов!",
                        result,
                        ongoing = false,
                        notificationId = WeatherNotificationManager.REPORT_NOTIFICATION_ID
                    )

                    viewModelScope.launch {
                        kotlinx.coroutines.delay(15000)
                        WeatherNotificationManager.cancelNotification(
                            context,
                            WeatherNotificationManager.REPORT_NOTIFICATION_ID
                        )
                    }
                }
            }
        }
    }

    data class WeatherUiState(
        val cities: List<String> = emptyList(),
        val isLoading: Boolean = false,
        val status: String = "",
        val result: String = "",
        val error: String = "",
        val completedCities: Int = 0,
        val totalCities: Int = 0,
        val weatherResults: List<WeatherData> = emptyList()
    )
}