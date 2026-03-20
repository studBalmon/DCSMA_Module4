package com.example.myapplication11

import android.Manifest
import android.app.AlarmManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewmodel.compose.viewModel
import java.text.SimpleDateFormat
import java.util.*

class MainActivity : ComponentActivity() {

    private lateinit var reminderManager: ReminderManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        reminderManager = ReminderManager(this)

        setContent {
            ReminderApp(reminderManager)
        }
    }
}

@Composable
fun ReminderApp(reminderManager: ReminderManager) {

    val viewModel: ReminderViewModel = viewModel(
        factory = object : ViewModelProvider.Factory {
            override fun <T : ViewModel> create(modelClass: Class<T>): T {
                return ReminderViewModel(reminderManager) as T
            }
        }
    )

    val context = LocalContext.current
    val isReminderEnabled by viewModel.reminderState.collectAsState()
    val nextReminderTime by viewModel.nextReminderTime.collectAsState()

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
        onResult = { granted ->
            if (granted) {
                val time = reminderManager.setDailyReminder()
                viewModel.setReminderState(true)
                viewModel.setNextReminderTime(time)
                Toast.makeText(context, "Напоминание включено", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(
                    context,
                    "Нужно разрешение на уведомления",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    )

    fun turnOnReminder() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            if (!alarmManager.canScheduleExactAlarms()) {
                requestExactAlarmPermission(context)
                Toast.makeText(context, "Нужно разрешение на точный будильник", Toast.LENGTH_LONG)
                    .show()
                return
            }
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.POST_NOTIFICATIONS
                ) != PackageManager.PERMISSION_GRANTED
            ) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                return
            }
        }

        val time = reminderManager.setDailyReminder()
        viewModel.setReminderState(true)
        viewModel.setNextReminderTime(time)
        Toast.makeText(context, "Напоминание включено", Toast.LENGTH_SHORT).show()
    }

    fun turnOffReminder() {
        reminderManager.cancelReminder()
        viewModel.setReminderState(false)
        viewModel.setNextReminderTime(0)
        Toast.makeText(context, "Напоминание выключено", Toast.LENGTH_SHORT).show()
    }

    val statusColor = if (isReminderEnabled) Color(0xFF4CAF50) else Color.Gray
    val statusText = if (isReminderEnabled) "Включено" else "Выключено"
    val buttonText = if (isReminderEnabled) "Выключить напоминание" else "Включить напоминание"

    val nextReminderText = if (nextReminderTime > 0) {
        val dayText = if (isToday(nextReminderTime)) "сегодня" else "завтра"
        "Следующее напоминание: $dayText в 20:00"
    } else {
        "Напоминание не установлено"
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .background(statusColor, CircleShape)
                )
                Text(
                    text = statusText,
                    color = statusColor,
                    fontSize = 20.sp
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = nextReminderText,
                fontSize = 16.sp
            )

            Spacer(modifier = Modifier.height(32.dp))

            Button(
                onClick = {
                    if (isReminderEnabled) turnOffReminder() else turnOnReminder()
                }
            ) {
                Text(buttonText)
            }
        }
    }
}

fun isToday(timeInMillis: Long): Boolean {
    val reminderDate = Date(timeInMillis)
    val today = Date()
    val sdf = SimpleDateFormat("yyyyMMdd", Locale.getDefault())
    return sdf.format(reminderDate) == sdf.format(today)
}


fun requestExactAlarmPermission(context: Context) {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        try {
            val intent = Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
            intent.data = Uri.parse("package:${context.packageName}")
            context.startActivity(intent)
        } catch (e: Exception) {
            Toast.makeText(
                context,
                "Не удалось открыть настройки точного будильника",
                Toast.LENGTH_LONG
            ).show()
        }
    }
}