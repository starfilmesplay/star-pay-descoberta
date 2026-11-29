package ao.starfilmes.paydescoberta

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import org.json.JSONObject

class MainActivity : Activity() {

    private lateinit var cfg: Config
    private lateinit var status: TextView

    @SuppressLint("BatteryLife")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cfg = Config(this)

        val pad = (16 * resources.displayMetrics.density).toInt()
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(pad, pad, pad, pad)
        }

        fun label(t: String) = TextView(this).apply { text = t; setPadding(0, pad / 2, 0, 0) }

        val url = EditText(this).apply {
            hint = "https://SEU-SUBDOMINIO/starpay"
            setText(cfg.serverUrl)
            inputType = InputType.TYPE_TEXT_VARIATION_URI
        }
        val key = EditText(this).apply {
            hint = "Chave de envio (STARPAY_INGEST_KEY)"
            setText(cfg.apiKey)
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val kw = EditText(this).apply { setText(cfg.keywordsRaw) }
        val sw = Switch(this).apply {
            text = "Modo de descoberta (captura ligada)"
            isChecked = cfg.discoveryOn
            setOnCheckedChangeListener { _, on -> cfg.discoveryOn = on; refresh() }
        }

        fun button(t: String, action: () -> Unit) = Button(this).apply {
            text = t
            setOnClickListener { action() }
        }

        status = TextView(this).apply { setPadding(0, pad, 0, 0) }

        col.addView(label("Endereço do servidor"))
        col.addView(url)
        col.addView(label("Chave"))
        col.addView(key)
        col.addView(label("Palavras-chave (separadas por vírgula)"))
        col.addView(kw)
        col.addView(button("Guardar") {
            cfg.serverUrl = url.text.toString()
            cfg.apiKey = key.text.toString()
            cfg.keywordsRaw = kw.text.toString().ifBlank { Config.DEFAULT_KW }
            Toast.makeText(this, "Guardado", Toast.LENGTH_SHORT).show()
            refresh()
        })
        col.addView(sw)
        col.addView(button("1. Dar acesso às notificações") {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        })
        col.addView(button("2. Isentar da optimização de bateria") {
            val pm = getSystemService(POWER_SERVICE) as PowerManager
            if (Build.VERSION.SDK_INT >= 23 && !pm.isIgnoringBatteryOptimizations(packageName)) {
                startActivity(
                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                        .setData(Uri.parse("package:$packageName"))
                )
            } else {
                Toast.makeText(this, "Já está isenta", Toast.LENGTH_SHORT).show()
            }
        })
        col.addView(button("3. Enviar teste ao servidor") {
            Sender.enqueue(
                this, JSONObject()
                    .put("device_id", cfg.deviceId)
                    .put("source", "teste")
                    .put("package", packageName)
                    .put("title", "Teste Star Pay")
                    .put("text", "Envio de teste")
                    .put("big_text", "")
                    .put("posted_at", System.currentTimeMillis())
            )
            status.postDelayed({ refresh() }, 2500)
        })
        col.addView(button("Reenviar fila agora") {
            Sender.flushAsync(this) { runOnUiThread { refresh() } }
        })
        col.addView(status)

        setContentView(ScrollView(this).apply { addView(col) })
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        val listeners = Settings.Secure.getString(contentResolver, "enabled_notification_listeners") ?: ""
        val access = listeners.contains(packageName)
        val pm = getSystemService(POWER_SERVICE) as PowerManager
        val battery = Build.VERSION.SDK_INT < 23 || pm.isIgnoringBatteryOptimizations(packageName)
        status.text = buildString {
            appendLine("Acesso a notificações: ${if (access) "SIM" else "NÃO"}")
            appendLine("Isenta de bateria: ${if (battery) "SIM" else "NÃO"}")
            appendLine("Descoberta: ${if (cfg.discoveryOn) "LIGADA" else "desligada"}")
            appendLine("Na fila: ${Sender.pending(this@MainActivity)}")
            appendLine("Último envio: ${cfg.lastStatus}")
            append("ID do aparelho: ${cfg.deviceId.take(8)}")
        }
    }
}
