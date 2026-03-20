package com.example.myapplication6

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat

class MainActivity : ComponentActivity() {

    private var lastInputSeconds: Int? = null

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                lastInputSeconds?.let { startTimerService(it) }
            } else {
                Toast.makeText(
                    this,
                    "Разрешение на уведомления необходимо для работы таймера",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            TimerInputScreen(
                onStart = { seconds ->
                    if (seconds <= 0) {
                        Toast.makeText(this, "Введите положительное число", Toast.LENGTH_SHORT)
                            .show()
                        return@TimerInputScreen
                    }

                    lastInputSeconds = seconds

                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        if (ContextCompat.checkSelfPermission(
                                this,
                                Manifest.permission.POST_NOTIFICATIONS
                            ) == PackageManager.PERMISSION_GRANTED
                        ) {
                            startTimerService(seconds)
                        } else {
                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                        }
                    } else {
                        startTimerService(seconds)
                    }
                }
            )
        }
    }

    private fun startTimerService(seconds: Int) {
        Intent(this, TimerService::class.java).apply {
            putExtra(TimerService.EXTRA_SECONDS, seconds)
            startService(this)
        }
        Toast.makeText(this, "Таймер запущен на $seconds секунд", Toast.LENGTH_SHORT).show()
        finish() // Закрываем активность после запуска
    }
}

@Composable
fun TimerInputScreen(onStart: (Int) -> Unit) {
    val context = LocalContext.current
    var inputText by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        OutlinedTextField(
            value = inputText,
            onValueChange = { inputText = it.filter { c -> c.isDigit() } },
            label = { Text("Введите количество секунд") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(modifier = Modifier.height(32.dp))
        Button(
            onClick = {
                val seconds = inputText.toIntOrNull()
                if (seconds != null) {
                    onStart(seconds)
                } else {
                    Toast.makeText(
                        context,  // <- используем context из remember
                        "Введите положительное число",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            },
            modifier = Modifier.fillMaxWidth(0.5f)
        ) {
            Text("Запустить таймер", fontSize = 16.sp)
        }
    }
}