package com.example.myapplication9

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.delay

class ReportWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val count = inputData.getInt("cities_count", 0)
        val citiesData = mutableListOf<WeatherData>()

        for (i in 0 until count) {
            val city = inputData.getString("city_$i") ?: continue
            val temp = inputData.getDouble("temperature_$i", 0.0)
            citiesData.add(WeatherData(city, temp))
        }

        delay(1000)

        val averageTemp = citiesData.map { it.temperature }.average()
        val formattedTemp = String.format("%.1f", averageTemp)
        val citiesList = citiesData.joinToString(", ") { it.city }

        val resultMessage =
            "Отчёт готов! Средняя температура: $formattedTemp°C (Города: $citiesList)"
        val output = workDataOf(KEY_RESULT to resultMessage)

        return Result.success(output)
    }

    override suspend fun getForegroundInfo(): ForegroundInfo {
        return ForegroundInfo(
            WeatherWorker.NOTIFICATION_ID,
            WeatherNotificationManager.createNotification(
                applicationContext,
                "Формируем отчёт...",
                "Обработка полученных данных"
            )
        )
    }

    companion object {
        const val KEY_RESULT = "result"
    }
}