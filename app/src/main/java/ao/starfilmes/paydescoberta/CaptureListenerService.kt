package ao.starfilmes.paydescoberta

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import org.json.JSONObject

/**
 * Lê as notificações. Só guarda/envia as candidatas (palavras-chave no pacote,
 * título ou texto). Tudo o resto é ignorado logo e não fica registado.
 * Não reconhece pagamentos — só captura.
 */
class CaptureListenerService : NotificationListenerService() {

    override fun onListenerConnected() {
        Sender.flushAsync(this)
    }

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        val cfg = Config(this)
        if (!cfg.discoveryOn) return
        if (sbn.packageName == packageName) return

        val n = sbn.notification ?: return
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        val ex = n.extras
        val title = ex.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = ex.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val big = ex.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()

        val haystack = "${sbn.packageName} $title $text $big".lowercase()
        if (cfg.keywords.none { haystack.contains(it) }) return   // não é candidata: ignora

        val item = JSONObject()
            .put("device_id", cfg.deviceId)
            .put("source", "notification")
            .put("package", sbn.packageName)
            .put("title", title.take(1000))
            .put("text", text.take(4000))
            .put("big_text", if (big == text) "" else big.take(4000))
            .put("posted_at", sbn.postTime)

        Sender.enqueue(this, item)
    }
}
