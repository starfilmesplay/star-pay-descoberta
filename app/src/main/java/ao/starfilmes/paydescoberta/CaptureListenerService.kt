package ao.starfilmes.paydescoberta

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import org.json.JSONObject

class CaptureListenerService : NotificationListenerService() {

    companion object {
        const val MCX = "com.sibsint.mcxwallet"
    }

    override fun onListenerConnected() { Sender.flushAsync(this) }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName != MCX) return            // só Multicaixa Express
        val cfg = Config(this)
        if (!cfg.discoveryOn) return
        val n = sbn.notification ?: return
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        val ex = n.extras
        val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = ex.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val big = ex.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val full = if (big.isNotBlank()) big else text

        if (full.contains("efetuada", ignoreCase = true)) return   // dinheiro enviado: ignora

        val item = JSONObject()
            .put("device_id", cfg.deviceId)
            .put("source", "notification")
            .put("package", sbn.packageName)
            .put("title", title.take(1000))
            .put("text", full.take(4000))
            .put("big_text", "")
            .put("posted_at", sbn.postTime)

        Sender.enqueue(this, item)
    }
}
