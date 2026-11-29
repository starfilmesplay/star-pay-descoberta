package ao.starfilmes.paydescoberta

import android.content.Context
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean
import org.json.JSONObject

/** Fila simples em ficheiro: se a internet falhar, fica guardado e é reenviado depois. */
object Sender {
    private val lock = Any()
    private val running = AtomicBoolean(false)

    private fun queueFile(ctx: Context) = File(ctx.filesDir, "fila.jsonl")

    private fun readQueue(ctx: Context): List<String> = synchronized(lock) {
        val f = queueFile(ctx)
        if (!f.exists()) emptyList() else f.readLines().filter { it.isNotBlank() }
    }

    fun pending(ctx: Context): Int = readQueue(ctx.applicationContext).size

    fun enqueue(ctx: Context, item: JSONObject) {
        val app = ctx.applicationContext
        synchronized(lock) { queueFile(app).appendText(item.toString() + "\n") }
        flushAsync(app)
    }

    fun flushAsync(ctx: Context, onDone: (() -> Unit)? = null) {
        val app = ctx.applicationContext
        Thread {
            flush(app)
            onDone?.invoke()
        }.start()
    }

    private fun flush(ctx: Context) {
        if (!running.compareAndSet(false, true)) return
        try {
            val cfg = Config(ctx)
            if (cfg.serverUrl.isBlank() || cfg.apiKey.isBlank()) {
                cfg.lastStatus = "Falta endereço ou chave"
                return
            }
            while (true) {
                val lines = readQueue(ctx)
                if (lines.isEmpty()) return
                var sent = 0
                for (line in lines) {
                    if (post(cfg, line)) sent++ else break
                }
                if (sent > 0) synchronized(lock) {
                    // só se acrescenta no fim, por isso basta tirar as primeiras "sent"
                    val now = queueFile(ctx).readLines().filter { it.isNotBlank() }
                    queueFile(ctx).writeText(now.drop(sent).joinToString("") { it + "\n" })
                }
                if (sent < lines.size) return   // falhou: tenta mais tarde
            }
        } finally {
            running.set(false)
        }
    }

    private fun post(cfg: Config, body: String): Boolean {
        val hora = SimpleDateFormat("dd/MM HH:mm:ss", Locale.US).format(Date())
        return try {
            val c = URL(cfg.serverUrl + "/api/captures").openConnection() as HttpURLConnection
            c.requestMethod = "POST"
            c.connectTimeout = 15000
            c.readTimeout = 15000
            c.doOutput = true
            c.setRequestProperty("Content-Type", "application/json; charset=utf-8")
            c.setRequestProperty("X-Api-Key", cfg.apiKey)
            c.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = c.responseCode
            c.disconnect()
            cfg.lastStatus = "HTTP $code às $hora"
            // 422 = dados inválidos: descarta para não bloquear a fila
            code in 200..299 || code == 422
        } catch (e: Exception) {
            cfg.lastStatus = "Sem ligação às $hora (${e.javaClass.simpleName})"
            false
        }
    }
}
