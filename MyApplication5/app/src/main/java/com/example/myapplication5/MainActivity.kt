package com.example.myapplication5

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.localbroadcastmanager.content.LocalBroadcastManager

class MainActivity : ComponentActivity() {

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == TimerService.BROADCAST_ACTION) {
                val seconds = intent.getIntExtra(TimerService.EXTRA_TIME, 0)
                _seconds.value = seconds
            }
        }
    }

    // State для отображения секунд
    private val _seconds = mutableStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            TimerScreen(
                seconds = _seconds.value,
                onStart = { startTimerService() },
                onStop = { stopTimerService() }
            )
        }
    }

    private fun startTimerService() {
        // Для Android 13+ проверяем разрешение на уведомления
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    this,
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            ) {
                Intent(this, TimerService::class.java).apply {
                    action = TimerService.ACTION_START
                    startService(this)
                }
            } else {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        } else {
            Intent(this, TimerService::class.java).apply {
                action = TimerService.ACTION_START
                startService(this)
            }
        }
    }

    private fun stopTimerService() {
        Intent(this, TimerService::class.java).apply {
            action = TimerService.ACTION_STOP
            startService(this)
        }
    }

    private val notificationPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                startTimerService()
            } else {
                Toast.makeText(
                    this,
                    "Без разрешения на уведомления сервис не может быть запущен",
                    Toast.LENGTH_LONG
                ).show()
            }
        }

    override fun onResume() {
        super.onResume()
        LocalBroadcastManager.getInstance(this).registerReceiver(
            receiver,
            IntentFilter(TimerService.BROADCAST_ACTION)
        )
    }

    override fun onPause() {
        super.onPause()
        LocalBroadcastManager.getInstance(this).unregisterReceiver(receiver)
    }
}

@Composable
fun TimerScreen(
    seconds: Int,
    onStart: () -> Unit,
    onStop: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = seconds.toString(),
            fontSize = 100.sp,
            color = MaterialTheme.colorScheme.primary
        )
        Spacer(modifier = Modifier.height(32.dp))
        Button(onClick = onStart, modifier = Modifier.fillMaxWidth(0.5f)) {
            Text("Старт")
        }
        Spacer(modifier = Modifier.height(16.dp))
        Button(onClick = onStop, modifier = Modifier.fillMaxWidth(0.5f)) {
            Text("Стоп")
        }
    }
}