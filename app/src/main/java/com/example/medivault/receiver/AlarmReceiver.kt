package com.example.medivault.receiver

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.medivault.MainActivity
import com.example.medivault.data.database.Reminder
import com.example.medivault.utils.ReminderScheduler
import java.util.Calendar

class AlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val reminderId = intent.getLongExtra("reminder_id", 0L)
        val medicationName = intent.getStringExtra("medication_name") ?: "Thuốc"
        val dosage = intent.getStringExtra("dosage") ?: ""
        val memberName = intent.getStringExtra("member_name") ?: "Thành viên"
        val reminderTime = intent.getStringExtra("reminder_time") ?: "08:00"
        val reminderDays = intent.getStringExtra("reminder_days") ?: "2,3,4,5,6,7,8"

        // Check if we should notify today
        val calendar = Calendar.getInstance()
        val dayOfWeek = calendar.get(Calendar.DAY_OF_WEEK) // Sunday=1, Monday=2...
        
        // Map Java Calendar day of week to our string representation (2=Mon, 3=Tue ... 8=Sun)
        val mappedDay = when (dayOfWeek) {
            Calendar.SUNDAY -> "8"
            Calendar.MONDAY -> "2"
            Calendar.TUESDAY -> "3"
            Calendar.WEDNESDAY -> "4"
            Calendar.THURSDAY -> "5"
            Calendar.FRIDAY -> "6"
            Calendar.SATURDAY -> "7"
            else -> "2"
        }

        val activeDays = reminderDays.split(",").map { it.trim() }
        if (activeDays.contains(mappedDay)) {
            showNotification(context, reminderId, memberName, medicationName, dosage)
        }

        // Reschedule for tomorrow
        val reminder = Reminder(
            id = reminderId,
            memberId = 0, // Not strictly needed for alarm intent
            medicationId = 0,
            time = reminderTime,
            daysOfWeek = reminderDays,
            isActive = true
        )
        ReminderScheduler.scheduleReminder(context, reminder, medicationName, dosage, memberName)
    }

    private fun showNotification(context: Context, reminderId: Long, memberName: String, medicationName: String, dosage: String) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val channelId = "medivault_reminders"

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Nhắc nhở uống thuốc MediVault",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Kênh thông báo nhắc uống thuốc đúng giờ của MediVault"
            }
            notificationManager.createNotificationChannel(channel)
        }

        val mainIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        
        val pendingIntent = PendingIntent.getActivity(
            context,
            reminderId.toInt(),
            mainIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Đến giờ uống thuốc! 💊")
            .setContentText("Nhắc nhở: $memberName uống $medicationName ($dosage)")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        notificationManager.notify(reminderId.toInt(), notification)
    }
}
