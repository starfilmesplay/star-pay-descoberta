package ao.starfilmes.paydescoberta

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONArray
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : Activity() {

    private lateinit var cfg: Config
    private val prefs by lazy { getSharedPreferences("starpay", MODE_PRIVATE) }
    private val ui = Handler(Looper.getMainLooper())

    private val DARK = Color.parseColor("#050D24")
    private val NAVY = Color.parseColor("#0B1C48")
    private val CARD = Color.parseColor("#12275C")
    private val GOLD = Color.parseColor("#F5B800")
    private val GREEN = Color.parseColor("#22C55E")
    private val GREY = Color.parseColor("#9FB0D8")
    private val DEFAULT_URL = "https://marcaltv.starfilmesplay.online/starpay"

    private lateinit var content: FrameLayout
    private val navButtons = mutableListOf<TextView>()
    private var unlocked = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cfg = Config(this)
        if (cfg.serverUrl.isEmpty()) cfg.serverUrl = DEFAULT_URL
        window.statusBarColor = DARK
        window.navigationBarColor = DARK
        showPin()
    }

    override fun onRestart() {
        super.onRestart()
        unlocked = false
        showPin()
    }

    // ---------- ajudas de design ----------
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun box(color: Int, radius: Int, stroke: Int? = null) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat()
        if (stroke != null) setStroke(dp(1), stroke)
    }

    private fun txt(s: String, size: Float, color: Int = Color.WHITE, bold: Boolean = false) =
        TextView(this).apply {
            text = s; textSize = size; setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }

    private fun goldButton(label: String, onClick: () -> Unit) = TextView(this).apply {
        text = label; textSize = 17f; gravity = Gravity.CENTER
        setTextColor(DARK); typeface = Typeface.DEFAULT_BOLD
        background = box(GOLD, 14)
        setPadding(dp(16), dp(14), dp(16), dp(14))
        setOnClickListener { onClick() }
    }

    private fun lp(top: Int = 0) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) }

    private fun page(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(18), dp(10), dp(18), dp(18))
    }

    private fun scroll(inner: View) = ScrollView(this).apply { addView(inner) }

    private fun bgGradient() = GradientDrawable(
        GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(NAVY, DARK)
    )

    private fun logo() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
        addView(txt("SP", 46f, GOLD, true).apply { gravity = Gravity.CENTER })
        addView(txt("Star Pay", 22f, Color.WHITE, true).apply { gravity = Gravity.CENTER })
    }

    // ---------- PIN ----------
    private fun showPin() {
        val saved = prefs.getString("pin", "") ?: ""
        val creating = saved.isEmpty()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            background = bgGradient(); setPadding(dp(32), dp(32), dp(32), dp(32))
        }
        root.addView(logo())
        root.addView(txt(if (creating) "Cria o teu PIN de 4 números" else "Introduz o teu PIN",
            16f, GREY).apply { gravity = Gravity.CENTER }, lp(28))

        fun pinField() = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            filters = arrayOf(InputFilter.LengthFilter(4))
            gravity = Gravity.CENTER; textSize = 26f; setTextColor(Color.WHITE)
            background = box(CARD, 14, GOLD); setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        val p1 = pinField()
        root.addView(p1, lp(16))
        val p2 = pinField().apply { hint = "Repetir PIN"; setHintTextColor(GREY) }
        if (creating) root.addView(p2, lp(12))
        val msg = txt("", 14f, Color.parseColor("#FF6B6B")).apply { gravity = Gravity.CENTER }
        root.addView(msg, lp(10))

        root.addView(goldButton(if (creating) "Criar PIN" else "Entrar") {
            val a = p1.text.toString()
            if (a.length != 4) { msg.text = "O PIN tem de ter 4 números"; return@goldButton }
            if (creating) {
                if (a != p2.text.toString()) { msg.text = "Os PIN não são iguais"; return@goldButton }
                prefs.edit().putString("pin", a).apply()
                openMain()
            } else {
                if (a == saved) openMain() else { msg.text = "PIN errado"; p1.setText("") }
            }
        }, lp(16))
        setContentView(root)
    }

    // ---------- ecrã principal ----------
    private fun openMain() {
        unlocked = true
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = bgGradient()
        }
        // cabeçalho
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(16), dp(18), dp(8))
        }
        head.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            addView(txt("SP ", 26f, GOLD, true))
            addView(txt("Star Pay", 22f, Color.WHITE, true))
        }, LinearLayout.LayoutParams(0, -2, 1f))
        val on = cfg.apiKey.isNotEmpty() && cfg.discoveryOn
        head.addView(txt(if (on) "●  Ligado" else "●  Desligado", 13f,
            if (on) GREEN else Color.parseColor("#FF6B6B"), true).apply {
            background = box(Color.parseColor("#0E2A22"), 20, if (on) GREEN else Color.parseColor("#FF6B6B"))
            setPadding(dp(12), dp(6), dp(12), dp(6))
        })
        root.addView(head)

        content = FrameLayout(this)
        root.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))

        // barra de baixo
        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = box(Color.parseColor("#0A1838"), 18)
            setPadding(dp(6), dp(6), dp(6), dp(6))
        }
        navButtons.clear()
        listOf("Início", "Pagamentos", "Licença", "Definições").forEachIndexed { i, name ->
            val b = txt(name, 13f, GREY, true).apply {
                gravity = Gravity.CENTER; setPadding(0, dp(12), 0, dp(12))
                setOnClickListener { selectTab(i) }
            }
            navButtons.add(b)
            nav.addView(b, LinearLayout.LayoutParams(0, -2, 1f).apply { setMargins(dp(3), 0, dp(3), 0) })
        }
        root.addView(nav, LinearLayout.LayoutParams(-1, -2).apply { setMargins(dp(12), 0, dp(12), dp(12)) })

        setContentView(root)
        selectTab(if (cfg.apiKey.isEmpty()) 3 else 0)
    }

    private fun selectTab(i: Int) {
        navButtons.forEachIndexed { j, b ->
            if (j == i) { b.background = box(GOLD, 14); b.setTextColor(DARK) }
            else { b.background = null; b.setTextColor(GREY) }
        }
        content.removeAllViews()
        content.addView(when (i) {
            0 -> tabHome()
            1 -> tabPayments()
            2 -> tabLicense()
            else -> tabSettings()
        })
    }

    // ---------- pagamentos (servidor) ----------
    private fun loadPayments(done: (JSONArray?) -> Unit) {
        Thread {
            val r = try {
                val c = URL(cfg.serverUrl + "/api/app/payments").openConnection() as HttpURLConnection
                c.setRequestProperty("X-Api-Key", cfg.apiKey)
                c.connectTimeout = 8000; c.readTimeout = 8000
                if (c.responseCode == 200) JSONArray(c.inputStream.bufferedReader().readText()) else null
            } catch (e: Exception) { null }
            ui.post { done(r) }
        }.start()
    }

    private fun paymentRow(amount: String, time: String) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        background = box(CARD, 14, Color.parseColor("#22408A"))
        setPadding(dp(14), dp(12), dp(14), dp(12))
        addView(txt("●", 26f, GOLD, true).apply { setPadding(0, 0, dp(12), 0) })
        addView(LinearLayout(this@MainActivity).apply {
            orientation = LinearLayout.VERTICAL
            addView(txt("$amount Kz", 17f, Color.WHITE, true))
            addView(txt(time, 12f, GREY))
        }, LinearLayout.LayoutParams(0, -2, 1f))
        addView(txt("✓ Confirmado", 12f, Color.WHITE, true).apply {
            background = box(Color.parseColor("#15803D"), 20)
            setPadding(dp(10), dp(5), dp(10), dp(5))
        })
    }

    private fun fillList(list: LinearLayout, arr: JSONArray?, max: Int) {
        list.removeAllViews()
        if (arr == null) { list.addView(txt("Sem ligação ao servidor", 14f, GREY)); return }
        if (arr.length() == 0) { list.addView(txt("Ainda não há pagamentos", 14f, GREY)); return }
        for (k in 0 until minOf(max, arr.length())) {
            val o = arr.getJSONObject(k)
            list.addView(paymentRow(o.optString("amount"), o.optString("time")), lp(10))
        }
    }

    private fun tabHome(): View {
        val p = page()
        val total = txt("…", 30f, GOLD, true)
        val count = txt("…", 14f, GREY)
        p.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = box(Color.parseColor("#1A2F6B"), 20, GOLD)
            setPadding(dp(20), dp(18), dp(20), dp(18))
            addView(txt("Recebido hoje", 16f, Color.WHITE, true))
            addView(total); addView(count)
        }, lp(6))
        p.addView(txt("Últimos pagamentos", 18f, Color.WHITE, true), lp(20))
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        p.addView(list)
        loadPayments { arr ->
            fillList(list, arr, 5)
            if (arr != null) {
                total.text = arr.optJSONObject(0)?.optString("today_total", "0,00") ?.let { "$it Kz" } ?: "0,00 Kz"
                count.text = "${arr.optJSONObject(0)?.optInt("today_count", 0) ?: 0} pagamentos hoje"
            } else { total.text = "—"; count.text = "" }
        }
        return scroll(p)
    }

    private fun tabPayments(): View {
        val p = page()
        p.addView(txt("Todos os pagamentos", 20f, Color.WHITE, true))
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        p.addView(list)
        loadPayments { fillList(list, it, 200) }
        return scroll(p)
    }

    private fun tabLicense(): View {
        val p = page()
        p.addView(txt("Licença", 20f, Color.WHITE, true))
        p.addView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = box(CARD, 18, GOLD); setPadding(dp(18), dp(16), dp(18), dp(16))
            addView(txt(if (cfg.apiKey.isNotEmpty()) "Estado: Ativa" else "Estado: Não ativada",
                17f, if (cfg.apiKey.isNotEmpty()) GREEN else GREY, true))
            addView(txt("Mensalidade: 25.000,00 Kz", 15f), lp(10))
            addView(txt("Comissão: 5% por transação", 15f), lp(4))
            addView(txt("Validade e valor em dívida: em breve", 14f, GREY), lp(10))
        }, lp(12))
        return scroll(p)
    }

    // ---------- definições ----------
    private fun tabSettings(): View {
        val p = page()
        p.addView(txt("Definições", 20f, Color.WHITE, true))

        if (cfg.apiKey.isEmpty()) {
            p.addView(txt("Código de ativação", 15f, GREY), lp(16))
            val code = EditText(this).apply {
                setTextColor(Color.WHITE); textSize = 15f
                background = box(CARD, 12, GOLD); setPadding(dp(12), dp(12), dp(12), dp(12))
            }
            p.addView(code, lp(6))
            p.addView(goldButton("Ativar") {
                val c = code.text.toString().trim()
                if (c.length < 6) { toast("Código inválido"); return@goldButton }
                cfg.apiKey = c; cfg.discoveryOn = true
                toast("Ativado"); openMain()
            }, lp(12))
        } else {
            p.addView(txt("✓ Aparelho ativado", 16f, GREEN, true), lp(16))
            val sw = Switch(this).apply {
                text = "Captura de pagamentos"; setTextColor(Color.WHITE); textSize = 16f
                isChecked = cfg.discoveryOn
                setOnCheckedChangeListener { _, v -> cfg.discoveryOn = v }
            }
            p.addView(sw, lp(14))
        }

        p.addView(goldButton("Acesso às notificações") {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }, lp(20))
        p.addView(goldButton("Bateria sem restrições") {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }, lp(10))
        val status = txt("", 14f, GREY)
        p.addView(goldButton("Testar servidor") {
            status.text = "A testar…"
            Thread {
                val code = try {
                    (URL(cfg.serverUrl + "/health").openConnection() as HttpURLConnection).run {
                        connectTimeout = 8000; responseCode
                    }
                } catch (e: Exception) { -1 }
                ui.post { status.text = if (code == 200) "Servidor OK (200)" else "Falhou ($code)" }
            }.start()
        }, lp(10))
        p.addView(status, lp(6))
        p.addView(goldButton("Trocar PIN") {
            prefs.edit().remove("pin").apply(); showPin()
        }, lp(10))
        if (cfg.apiKey.isNotEmpty()) {
            p.addView(goldButton("Desativar aparelho") {
                cfg.apiKey = ""; cfg.discoveryOn = false; openMain()
            }, lp(10))
        }
        return scroll(p)
    }

    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_SHORT).show()
}
