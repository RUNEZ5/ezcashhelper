package ru.cs2a.helper

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationCompat

/**
 * Optional, user-enabled listener. It only inspects Telegram notification text and extracts
 * EZCASH promo codes; it never reads Telegram databases or sends notification content anywhere.
 */
class TelegramPromoListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName !in TELEGRAM_PACKAGES) return
        val extras = sbn.notification.extras ?: return
        val title = extras.getCharSequence("android.title")?.toString().orEmpty()
        val body = buildString {
            append(extras.getCharSequence("android.text")?.toString().orEmpty())
            append(" ")
            append(extras.getCharSequence("android.bigText")?.toString().orEmpty())
            val lines = extras.getCharSequenceArray("android.textLines")
            lines?.forEach { append(" "); append(it?.toString().orEmpty()) }
        }
        val source = "$title $body"
        val found = CODE.findAll(source).map { it.value.uppercase() }.distinct().toList()
        if (found.isEmpty()) return

        val prefs = getSharedPreferences(PREFS, MODE_PRIVATE)
        val saved = prefs.getStringSet(CODES, emptySet())?.toMutableSet() ?: mutableSetOf()
        var changed = false
        found.forEach { if (saved.add(it)) changed = true }
        if (!changed) return
        prefs.edit().putStringSet(CODES, saved.toList().takeLast(MAX_CODES).toSet()).apply()
        notifyNewCodes(found.filter { it in saved })
    }

    private fun notifyNewCodes(codes: List<String>) {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL, "EZCASH промокоды", NotificationManager.IMPORTANCE_DEFAULT)
            )
        }
        val intent = Intent(this, MainActivity::class.java)
        val pending = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or if (Build.VERSION.SDK_INT >= 23) PendingIntent.FLAG_IMMUTABLE else 0
        )
        val text = codes.joinToString(", ")
        val notification = NotificationCompat.Builder(this, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("Найден промокод EZCASH")
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pending)
            .setAutoCancel(true)
            .build()
        manager.notify(codes.first().hashCode(), notification)
    }

    companion object {
        const val PREFS = "ezcash_telegram_monitor"
        const val CODES = "codes"
        private const val CHANNEL = "ezcash_promos"
        private const val MAX_CODES = 50
        private val TELEGRAM_PACKAGES = setOf("org.telegram.messenger", "org.telegram.messenger.web", "org.thunderdog.challegram")
        private val CODE = Regex("\\bEZ-[A-Z0-9]{4,12}-SH\\b", RegexOption.IGNORE_CASE)
    }
}
