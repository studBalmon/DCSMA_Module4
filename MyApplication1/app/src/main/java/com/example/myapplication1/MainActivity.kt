package com.example.myapplication1

import android.os.Bundle
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import kotlinx.coroutines.*
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import kotlin.random.Random
import kotlin.system.measureTimeMillis

class MainActivity : AppCompatActivity() {

    companion object {
        private const val TAG = "APP_CONSOLE"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        runTasks()
    }

    private fun runTasks() {
        lifecycleScope.launch {

            val time = measureTimeMillis {

                val usersDeferred = async { loadUsers() }
                val salesDeferred = async { loadSales() }
                val weatherDeferred = async { loadWeather() }

                val users = usersDeferred.await()
                val sales = salesDeferred.await()
                val weather = weatherDeferred.await()

                Log.d(TAG, "===== RESULT =====")
                Log.d(TAG, "Users: $users")
                Log.d(TAG, "Sales: $sales")
                Log.d(TAG, "Weather: $weather")
            }

            Log.d(TAG, "Execution time: ${time} ms")
        }
    }

    // ---------------- USERS ----------------

    private suspend fun loadUsers(): List<String> {
        return try {
            delay(1800)

            val json = readAsset("users.json")
            val users = Json.decodeFromString<List<User>>(json)

            users.map { it.name }

        } catch (e: Exception) {
            Log.e(TAG, "Ошибка загрузки пользователей")
            emptyList()
        }
    }

    // ---------------- SALES ----------------

    private suspend fun loadSales(): Map<String, Int> {
        return try {
            delay(1200)

            val json = readAsset("sales.json")
            val sales = Json.decodeFromString<Sales>(json)

            sales.items.associate { it.product to it.qty }

        } catch (e: Exception) {
            Log.e(TAG, "Ошибка загрузки продаж")
            emptyMap()
        }
    }

    // ---------------- WEATHER ----------------

    private suspend fun loadWeather(): List<String> {
        return try {
            delay(2500)

            val json = readAsset("weather.json")
            val weather = Json.decodeFromString<List<Weather>>(json)

            weather.map { "${it.city}: ${it.temp}°C" }

        } catch (e: Exception) {
            Log.e(TAG, "Ошибка загрузки погоды")
            emptyList()
        }
    }

    // ---------------- FILE ----------------

    private fun readAsset(fileName: String): String {
        return assets.open(fileName)
            .bufferedReader()
            .use { it.readText() }
    }
}

// ---------------- DATA CLASSES ----------------

@Serializable
data class User(val id: Int, val name: String)

@Serializable
data class SalesItem(val product: String, val qty: Int, val revenue: Int)

@Serializable
data class Sales(val today: String, val items: List<SalesItem>)

@Serializable
data class Weather(val city: String, val temp: Int, val condition: String)