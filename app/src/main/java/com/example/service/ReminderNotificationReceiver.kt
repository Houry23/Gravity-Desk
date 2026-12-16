package com.example.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class ReminderNotificationReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent == null) return
        val reminderId = intent.getStringExtra(ReminderNotificationHelper.EXTRA_REMINDER_ID)
            ?: return
        val title = intent.getStringExtra(ReminderNotificationHelper.EXTRA_TITLE)
            ?: "Revisar tarea de Antigravity"
        val workspace = intent.getStringExtra(ReminderNotificationHelper.EXTRA_WORKSPACE).orEmpty()
        val url = intent.getStringExtra(ReminderNotificationHelper.EXTRA_URL).orEmpty()

        ReminderNotificationHelper.showReminderNotification(
            context = context,
            reminderId = reminderId,
            title = title,
            workspaceName = workspace,
            sessionUrl = url
        )
    }
}
