package com.example.util

import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import java.util.Calendar

internal data class PlannedDose(val medicine: ScheduledMedication, val slot: DoseSlot) {
    val minute get() = medicine.minutes.getValue(slot)
    fun key(day: String) = "${medicine.id}:${slot.name}:$minute:$day"
    fun due(now: Long, at: Long, since: Long, status: DoseLogStatus?, shown: Boolean): Boolean =
        status == null && !shown && at >= maxOf(since, medicine.createdAtMs) &&
            now >= at && now - at < DoseAlerts.HOUR && doseDay(now) == doseDay(at) && medicine.activeOn(doseDay(now))

    fun time(day: Calendar): Long = (day.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, minute / 60)
        set(Calendar.MINUTE, minute % 60)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}

internal fun plannedDoses(items: List<ScheduledMedication>) = items.filter { it.scheduleReady }
    .flatMap { med -> med.slots.map { PlannedDose(med, it) } }.sortedBy { it.minute }

internal object DoseAlerts {
    const val REVIEW = "com.example.REVIEW_DOSE"
    private const val CHANNEL = "medicine_checkins"
    internal const val HOUR = 3_600_000L
    private const val FLAGS = PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    private fun store(c: Context) = c.getSharedPreferences("medz_active_alerts", Context.MODE_PRIVATE)
    private fun manager(c: Context) = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private fun alarms(c: Context) = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
    private fun alarm(c: Context) = PendingIntent.getBroadcast(c, 0, Intent(c, DoseAlarmReceiver::class.java), FLAGS)

    fun allowed(c: Context): Boolean {
        val manager = manager(c)
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL, "Medicine reminders", NotificationManager.IMPORTANCE_DEFAULT))
            if (manager.getNotificationChannel(CHANNEL)?.importance == NotificationManager.IMPORTANCE_NONE) return false
        }
        return manager.areNotificationsEnabled() && (Build.VERSION.SDK_INT < 33 ||
            c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED)
    }

    fun stop(c: Context) {
        val prefs = store(c)
        if (!prefs.contains("scope")) return
        alarms(c).cancel(alarm(c))
        prefs.getStringSet("shown", emptySet()).orEmpty().forEach { manager(c).cancel(it, 1) }
        prefs.edit().clear().apply()
    }

    fun sync(c: Context, uid: String, profile: FamilyProfile, items: List<ScheduledMedication>, enabled: Boolean) {
        val prefs = store(c)
        val scope = FamilyProfileManager.appPreferencesStorageId(uid, profile.id)
        if (prefs.getString("scope", null) != scope) stop(c)
        if (!enabled || items.none { it.scheduleReady }) return stop(c)
        if (!prefs.contains("scope")) prefs.edit().putLong("since", System.currentTimeMillis()).apply()
        prefs.edit().putString("scope", scope).putStringSet("active", items.map { it.id }.toSet()).apply()
        refresh(c)
    }

    fun refresh(c: Context) {
        val prefs = store(c)
        val scope = prefs.getString("scope", null) ?: return
        val user = Firebase.auth.currentUser?.takeIf { it.isEmailVerified } ?: return stop(c)
        val profile = FamilyProfileManager(c, user.uid).state.value.activeProfile
        if (FamilyProfileManager.appPreferencesStorageId(user.uid, profile.id) != scope) return stop(c)
        val settings = AppPreferences(c, scope)
        if (!settings.state.value.doseAlerts) return stop(c)
        val active = prefs.getStringSet("active", emptySet()).orEmpty()
        val doses = plannedDoses(settings.state.value.scheduledMedications.filter { it.id in active })
        val now = System.currentTimeMillis()
        val day = doseDay(now)
        val today = Calendar.getInstance().apply { timeInMillis = now }
        val tomorrow = (today.clone() as Calendar).apply { add(Calendar.DATE, 1) }
        val shown = prefs.getStringSet("shown", emptySet()).orEmpty().toMutableSet()
        val pending = doses.filter { it.medicine.activeOn(day) && settings.getDoseLogStatus(it.medicine.id, it.slot) == null }
        val validKeys = pending.map { it.key(day) }.toSet()
        (shown - validKeys).forEach { manager(c).cancel(it, 1) }
        shown.removeAll { !it.endsWith(":$day") }
        val since = prefs.getLong("since", now)
        val permitted = allowed(c)
        val hide = AppPreferences(c, user.uid).state.value.hasAppPin
        var next = Long.MAX_VALUE
        for (dose in pending) {
            val at = dose.time(today)
            val key = dose.key(day)
            if (at > now && key !in shown) next = minOf(next, at)
            else if (permitted && dose.due(now, at, since, settings.getDoseLogStatus(dose.medicine.id, dose.slot), key in shown)) {
                post(c, key, dose, profile.pillDisplayName, hide, HOUR - (now - at))
                shown.add(key)
            }
        }
        prefs.edit().putStringSet("shown", shown).apply()
        val tomorrowKey = doseDay(tomorrow.timeInMillis)
        doses.filter { it.medicine.activeOn(tomorrowKey) }.forEach { next = minOf(next, it.time(tomorrow)) }
        alarms(c).cancel(alarm(c))
        if (next != Long.MAX_VALUE) alarms(c).setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, alarm(c))
    }

    private fun post(c: Context, key: String, dose: PlannedDose, profile: String, hide: Boolean, timeout: Long) {
        if (Build.VERSION.SDK_INT >= 33 && c.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("medz://app/medicines"), c, MainActivity::class.java)
            .putExtra(REVIEW, key).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        val open = PendingIntent.getActivity(c, key.hashCode(), intent, FLAGS)
        val title = if (hide) "Medicine check-in" else "$profile · ${dose.medicine.displayTitle}"
        val body = "Have you taken the ${clockLabel(dose.minute)} dose? Check your log before taking anything."
        val notification = NotificationCompat.Builder(c, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_popup_reminder)
            .setContentTitle(title).setContentText(body).setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setVisibility(NotificationCompat.VISIBILITY_SECRET).setOnlyAlertOnce(true)
            .setAutoCancel(true).setTimeoutAfter(timeout).setContentIntent(open)
            .addAction(0, "Review & mark taken", open).build()
        try { manager(c).notify(key, 1, notification) } catch (_: SecurityException) { /* Permission revoked */ }
    }
}

class DoseAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        DoseAlerts.refresh(context)
    }
}
