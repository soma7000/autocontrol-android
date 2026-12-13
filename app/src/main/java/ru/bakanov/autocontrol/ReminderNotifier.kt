package ru.bakanov.autocontrol

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import java.text.NumberFormat
import java.util.Calendar
import java.util.Locale

object ReminderNotifier {

    private const val CHANNEL_ID = "maintenance_reminders"

    fun notifyIfDue(
        context: Context,
        car: Car,
        tasks: List<MaintenanceTask>
    ): Boolean {
        if (!car.reminderEnabled || !hasNotificationPermission(context)) return false
        if (isSameDay(car.lastReminderAt, System.currentTimeMillis())) return false

        val focusTask = tasks
            .filter { it.dueInKm(car.mileage) <= car.reminderThresholdKm }
            .minByOrNull { it.dueInKm(car.mileage) }
            ?: return false

        val due = focusTask.dueInKm(car.mileage)
        val taskTitle = context.getString(focusTask.titleRes)
        val text = if (due < 0) {
            context.getString(
                R.string.notification_text_overdue,
                taskTitle,
                formatNumber(-due)
            )
        } else {
            context.getString(
                R.string.notification_text_soon,
                taskTitle,
                formatNumber(due)
            )
        }

        ensureChannel(context)

        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_warning)
            .setContentTitle(context.getString(R.string.notification_title, car.name))
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setColor(ContextCompat.getColor(context, R.color.blue_500))
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        return try {
            NotificationManagerCompat.from(context)
                .notify(car.id.hashCode(), notification)
            car.lastReminderAt = System.currentTimeMillis()
            true
        } catch (exception: SecurityException) {
            false
        }
    }

    fun cancel(context: Context, car: Car) {
        NotificationManagerCompat.from(context).cancel(car.id.hashCode())
    }

    fun hasNotificationPermission(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val manager = context.getSystemService(NotificationManager::class.java)
        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.notification_channel_name),
            NotificationManager.IMPORTANCE_DEFAULT
        ).apply {
            description = context.getString(R.string.notification_channel_description)
        }
        manager.createNotificationChannel(channel)
    }

    private fun isSameDay(first: Long, second: Long): Boolean {
        if (first == 0L) return false

        val firstCalendar = Calendar.getInstance().apply { timeInMillis = first }
        val secondCalendar = Calendar.getInstance().apply { timeInMillis = second }
        return firstCalendar.get(Calendar.YEAR) == secondCalendar.get(Calendar.YEAR) &&
            firstCalendar.get(Calendar.DAY_OF_YEAR) == secondCalendar.get(Calendar.DAY_OF_YEAR)
    }

    private fun formatNumber(value: Int): String =
        NumberFormat.getIntegerInstance(Locale.forLanguageTag("ru-RU")).format(value)
}
