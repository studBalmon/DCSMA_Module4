package com.example.myapplication11

import androidx.lifecycle.ViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

class ReminderViewModel(private val reminderManager: ReminderManager) : ViewModel() {

    private val _reminderState = MutableStateFlow(reminderManager.isReminderEnabled())
    val reminderState: StateFlow<Boolean> = _reminderState

    private val _nextReminderTime = MutableStateFlow(0L)
    val nextReminderTime: StateFlow<Long> = _nextReminderTime

    init {
        if (reminderManager.isReminderEnabled()) {
            val time = reminderManager.setDailyReminder()
            _nextReminderTime.value = time
        }
    }

    fun setReminderState(enabled: Boolean) {
        _reminderState.value = enabled
    }

    fun setNextReminderTime(timeInMillis: Long) {
        _nextReminderTime.value = timeInMillis
    }
}