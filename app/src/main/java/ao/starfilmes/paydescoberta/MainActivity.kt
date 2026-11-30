package ao.starfilmes.paydescoberta

import android.animation.ArgbEvaluator
import android.animation.ValueAnimator
import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.CountDownTimer
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.widget.*
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

class MainActivity : Activity() {

    private lateinit var cfg: Config
    private val prefs by lazy { getSharedPreferences("starpay", MODE_PRIVATE) }
    private val ui = Handler(Looper.getMainLooper())
    private val ev = ArgbEvaluator()

    private val DARK = Color.parseColor("#040B1F")
    private val NAVY = Color.parseColor("#0B1C48")
    private val STEEL = Color.parseColor("#22457F")
    private val SILVER = Color.parseColor("#5A78B5")
    private val GLASS = Color.argb(185, 16, 36, 86)
    private val EDGE = Color.argb(110, 190, 205, 240)
    private val GOLD = Color.parseColor("#F5B800")
    private val LIGHT = Color.parseColor("#FFE58A")
    private val DEEP = Color.parseColor("#C98F00")
    private val GREEN = Color.parseColor("#22C55E")
    private val RED = Color.parseColor("#FF6B6B")
    private val GREY = Color.parseColor("#AFC0E4")
    private val DEFAULT_URL = "https://marcaltv.starfilmesplay.online/starpay"

    private lateinit var content: FrameLayout
    private lateinit var statusLbl: TextView
    private val navButtons = mutableListOf<TextView>()
    private var timer: CountDownTimer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        cfg = Config(this)
        if (cfg.serverUrl.isEmpty()) cfg.serverUrl = DEFAULT_URL
        window.statusBarColor = DARK
        window.navigationBarColor = DARK
        showPin()
    }

    override fun onRestart() { super.onRestart(); showPin() }

    // ================= ajudas =================
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun mix(a: Int, b: Int, f: Float) = ev.evaluate(f, a, b) as Int

    private fun loop(v: View, ms: Long, f: (Float) -> Unit) {
        val a = ValueAnimator.ofFloat(0f, 1f).apply {
            duration = ms; repeatCount = ValueAnimator.INFINITE; repeatMode = ValueAnimator.REVERSE
            addUpdateListener { f(it.animatedValue as Float) }
        }
        v.addOnAttachStateChangeListener(object : View.OnAttachStateChangeListener {
            override fun onViewAttachedToWindow(x: View) { a.start() }
            override fun onViewDetachedFromWindow(x: View) { a.cancel() }
        })
    }

    private fun metalBg(v: View) {
        val g = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(DARK, STEEL, DARK))
        v.background = g
        loop(v, 6000) { f ->
            g.colors = intArrayOf(mix(DARK, NAVY, f), mix(STEEL, SILVER, f), mix(NAVY, DARK, f))
        }
    }

    private fun glass(radius: Int = 18, stroke: Int = EDGE) = GradientDrawable().apply {
        setColor(GLASS); cornerRadius = dp(radius).toFloat(); setStroke(dp(1), stroke)
    }

    private fun txt(s: String, size: Float, color: Int = Color.WHITE, bold: Boolean = false) =
        TextView(this).apply {
            text = s; textSize = size; setTextColor(color)
            if (bold) typeface = Typeface.DEFAULT_BOLD
        }

    private fun goldButton(label: String, onClick: () -> Unit) = TextView(this).apply {
        text = label; textSize = 16f; gravity = Gravity.CENTER
        setTextColor(DARK); typeface = Typeface.DEFAULT_BOLD
        setPadding(dp(16), dp(14), dp(16), dp(14))
        val g = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(GOLD, LIGHT, GOLD)).apply {
            cornerRadius = dp(14).toFloat(); setStroke(dp(1), LIGHT)
        }
        background = g; elevation = dp(8).toFloat()
        loop(this, 1400) { f ->
            g.colors = intArrayOf(mix(DEEP, LIGHT, f), mix(LIGHT, GOLD, f), mix(GOLD, DEEP, f))
        }
        setOnClickListener { onClick() }
    }

    private fun lp(top: Int = 0) = LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(top) }
    private fun page() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; setPadding(dp(18), dp(8), dp(18), dp(24))
    }
    private fun scroll(inner: View) = ScrollView(this).apply { addView(inner) }

    private fun logo() = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
        addView(txt("SP", 52f, GOLD, true).apply { gravity = Gravity.CENTER; setShadowLayer(24f, 0f, 0f, GOLD) })
        addView(txt("Star Pay", 24f, Color.WHITE, true).apply { gravity = Gravity.CENTER })
    }

    private fun coin() = TextView(this).apply {
        text = "Kz"; textSize = 12f; gravity = Gravity.CENTER
        setTextColor(DARK); typeface = Typeface.DEFAULT_BOLD
        background = GradientDrawable().apply {
            shape = GradientDrawable.OVAL; colors = intArrayOf(LIGHT, GOLD); setStroke(dp(2), DEEP)
        }
    }

    private fun dataPt(s: String) = s.split("-").let { if (it.size == 3) "${it[2]}/${it[1]}/${it[0]}" else s }
    private fun detail(t: String) = try { JSONObject(t).optString("detail", "Erro") } catch (e: Exception) { "Erro" }
    private fun toast(s: String) = Toast.makeText(this, s, Toast.LENGTH_LONG).show()

    private fun http(method: String, path: String, body: String? = null, done: (Int, String) -> Unit) {
        Thread {
            var code = -1; var out = ""
            try {
                val c = URL(cfg.serverUrl + path).openConnection() as HttpURLConnection
                c.requestMethod = method; c.connectTimeout = 10000; c.readTimeout = 10000
                c.setRequestProperty("Content-Type", "application/json")
                if (cfg.apiKey.isNotEmpty()) c.setRequestProperty("X-Api-Key", cfg.apiKey)
                if (body != null) { c.doOutput = true; c.outputStream.use { it.write(body.toByteArray()) } }
                code = c.responseCode
                out = (if (code < 400) c.inputStream else c.errorStream)?.bufferedReader()?.readText() ?: ""
            } catch (e: Exception) { }
            ui.post { done(code, out) }
        }.start()
    }

    // ================= PIN =================
    private fun showPin() {
        timer?.cancel()
        val saved = prefs.getString("pin", "") ?: ""
        val creating = saved.isEmpty()
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER
            setPadding(dp(32), dp(32), dp(32), dp(32))
        }
        metalBg(root)
        root.addView(logo())
        root.addView(txt(if (creating) "Cria o teu PIN de 4 números" else "Introduz o teu PIN",
            16f, GREY).apply { gravity = Gravity.CENTER }, lp(28))
        fun pinField() = EditText(this).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
            filters = arrayOf(InputFilter.LengthFilter(4))
            gravity = Gravity.CENTER; textSize = 26f; setTextColor(Color.WHITE)
            background = glass(14, GOLD); setPadding(dp(12), dp(12), dp(12), dp(12))
        }
        val p1 = pinField(); root.addView(p1, lp(16))
        val p2 = pinField().apply { hint = "Repetir PIN"; setHintTextColor(GREY) }
        if (creating) root.addView(p2, lp(12))
        val msg = txt("", 14f, RED).apply { gravity = Gravity.CENTER }
        root.addView(msg, lp(10))
        root.addView(goldButton(if (creating) "Criar PIN" else "Entrar") {
            val a = p1.text.toString()
            if (a.length != 4) { msg.text = "O PIN tem de ter 4 números"; return@goldButton }
            if (creating) {
                if (a != p2.text.toString()) { msg.text = "Os PIN não são iguais"; return@goldButton }
                prefs.edit().putString("pin", a).apply(); openMain()
            } else if (a == saved) openMain() else { msg.text = "PIN errado"; p1.setText("") }
        }, lp(16))
        setContentView(root)
    }

    // ================= bloqueio =================
    private fun openMain() {
        if (cfg.apiKey.isEmpty()) { buildMain(); return }
        http("GET", "/api/app/bill") { code, out ->
            if (code == 200 && JSONObject(out).optString("estado") != "Ativa") showBlocked(JSONObject(out))
            else buildMain()
        }
    }

    private fun showBlocked(b: JSONObject) {
        timer?.cancel()
        val p = page().apply { gravity = Gravity.CENTER; setPadding(dp(24), dp(60), dp(24), dp(24)) }
        p.addView(logo())
        p.addView(txt("Licença ${b.optString("estado").lowercase()}", 22f, RED, true).apply { gravity = Gravity.CENTER }, lp(24))
        p.addView(txt("Para continuar a receber pagamentos, paga a mensalidade.", 15f, GREY).apply { gravity = Gravity.CENTER }, lp(8))
        p.addView(txt("${b.optString("em_divida")} Kz", 32f, GOLD, true).apply { gravity = Gravity.CENTER; setShadowLayer(16f, 0f, 0f, GOLD) }, lp(16))
        val extra = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        extra.addView(goldButton("Pagar agora com Multicaixa Express") { payBill(extra) }, lp(16))
        p.addView(extra)
        setContentView(ScrollView(this).apply { metalBg(this); isFillViewport = true; addView(p) })
    }

    // ================= ecrã principal =================
    private fun buildMain() {
        val root = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        metalBg(root)
        val head = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(10))
        }
        head.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            addView(txt("SP ", 28f, GOLD, true).apply { setShadowLayer(18f, 0f, 0f, GOLD) })
            addView(txt("Star Pay", 22f, Color.WHITE, true))
        }, LinearLayout.LayoutParams(0, -2, 1f))
        statusLbl = txt("", 13f, GREY, true).apply { setPadding(dp(12), dp(6), dp(12), dp(6)) }
        setStatus(null)
        head.addView(statusLbl)
        root.addView(head)

        content = FrameLayout(this)
        root.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))

        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            background = glass(20); setPadding(dp(6), dp(6), dp(6), dp(6))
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

    private fun setStatus(ativo: Boolean?) {
        val on = ativo ?: (cfg.apiKey.isNotEmpty() && cfg.discoveryOn)
        statusLbl.text = if (on) "●  Ativo" else "●  Inativo"
        statusLbl.setTextColor(if (on) GREEN else RED)
        statusLbl.background = GradientDrawable().apply {
            setColor(Color.argb(120, 4, 30, 25)); cornerRadius = dp(20).toFloat()
            setStroke(dp(1), if (on) GREEN else RED)
        }
    }

    private fun selectTab(i: Int) {
        timer?.cancel()
        navButtons.forEachIndexed { j, b ->
            if (j == i) {
                b.background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(GOLD, LIGHT))
                    .apply { cornerRadius = dp(14).toFloat() }
                b.setTextColor(DARK)
            } else { b.background = null; b.setTextColor(GREY) }
        }
        content.removeAllViews()
        content.addView(when (i) { 0 -> tabHome(); 1 -> tabPayments(); 2 -> tabLicense(); else -> tabSettings() })
    }

    // ================= pagamentos =================
    private fun paymentRow(amount: String, time: String) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
        background = glass(14); setPadding(dp(12), dp(12), dp(12), dp(12))
        addView(coin(), LinearLayout.LayoutParams(dp(40), dp(40)).apply { rightMargin = dp(12) })
        addView(LinearLayout(this@MainActivity).apply {
            orientation = LinearLayout.VERTICAL
            addView(txt("$amount Kz", 17f, Color.WHITE, true))
            addView(txt(time, 12f, GREY))
        }, LinearLayout.LayoutParams(0, -2, 1f))
        addView(txt("✓ Confirmado", 12f, Color.WHITE, true).apply {
            background = GradientDrawable().apply { setColor(Color.parseColor("#15803D")); cornerRadius = dp(20).toFloat() }
            setPadding(dp(10), dp(5), dp(10), dp(5))
        })
    }

    private fun loadPayments(done: (JSONObject?, String) -> Unit) {
        if (cfg.apiKey.isEmpty()) { done(null, "Ativa a app em Definições"); return }
        http("GET", "/api/app/payments") { code, out ->
            when (code) {
                200 -> { val o = JSONObject(out); setStatus(o.optBoolean("ativo") && cfg.discoveryOn); done(o, "") }
                402 -> openMain()
                -1 -> done(null, "Sem internet. Tenta de novo.")
                401 -> done(null, "Ativa a app com o teu código em Definições")
                else -> done(null, detail(out))
            }
        }
    }

    private fun fillList(list: LinearLayout, o: JSONObject?, msg: String, max: Int) {
        list.removeAllViews()
        if (o == null) { list.addView(txt(msg, 14f, GREY), lp(10)); return }
        val arr = o.getJSONArray("items")
        if (arr.length() == 0) { list.addView(txt("Ainda não há pagamentos", 14f, GREY), lp(10)); return }
        for (k in 0 until minOf(max, arr.length())) {
            val it = arr.getJSONObject(k)
            list.addView(paymentRow(it.optString("amount"), it.optString("time")), lp(10))
        }
    }

    private fun tabHome(): View {
        val p = page()
        val total = txt("…", 32f, GOLD, true).apply { setShadowLayer(16f, 0f, 0f, GOLD) }
        val count = txt("", 14f, GREY)
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(18), dp(20), dp(18))
            addView(txt("Recebido hoje", 16f, Color.WHITE, true)); addView(total); addView(count)
        }
        val g = glass(20, GOLD); card.background = g
        loop(card, 1800) { f -> g.setStroke(dp(2), mix(DEEP, LIGHT, f)) }
        p.addView(card, lp(4))
        p.addView(txt("Últimos pagamentos", 18f, Color.WHITE, true), lp(22))
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        p.addView(list)
        loadPayments { o, msg ->
            fillList(list, o, msg, 5)
            if (o != null) {
                total.text = "${o.optString("today_total", "0,00")} Kz"
                count.text = "${o.optInt("today_count")} pagamentos hoje"
            } else total.text = "—"
        }
        return scroll(p)
    }

    private fun tabPayments(): View {
        val p = page()
        p.addView(txt("Todos os pagamentos", 20f, Color.WHITE, true))
        val list = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        p.addView(list)
        loadPayments { o, msg -> fillList(list, o, msg, 200) }
        return scroll(p)
    }

    // ================= licença e conta =================
    private fun line(label: String, value: String, color: Int = Color.WHITE) = LinearLayout(this).apply {
        orientation = LinearLayout.HORIZONTAL; setPadding(0, dp(6), 0, dp(6))
        addView(txt(label, 15f, GREY), LinearLayout.LayoutParams(0, -2, 1f))
        addView(txt(value, 15f, color, true))
    }

    private fun tabLicense(): View {
        val p = page()
        p.addView(txt("Licença", 20f, Color.WHITE, true))
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; background = glass(18, GOLD)
            setPadding(dp(18), dp(16), dp(18), dp(16))
        }
        p.addView(box, lp(12))
        val extra = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        p.addView(extra)
        if (cfg.apiKey.isEmpty()) { box.addView(txt("Ativa a app em Definições", 15f, GREY)); return scroll(p) }
        box.addView(txt("A carregar…", 15f, GREY))
        http("GET", "/api/app/bill") { code, out ->
            box.removeAllViews()
            if (code != 200) { box.addView(txt(if (code == -1) "Sem internet. Tenta de novo." else detail(out), 15f, GREY)); return@http }
            val b = JSONObject(out)
            val est = b.optString("estado")
            box.addView(line("Estado", est, if (est == "Ativa") GREEN else RED))
            box.addView(line("Válida até", dataPt(b.optString("licenca_ate"))))
            box.addView(View(this).apply { setBackgroundColor(EDGE) }, LinearLayout.LayoutParams(-1, dp(1)).apply { topMargin = dp(8); bottomMargin = dp(8) })
            box.addView(txt("Conta deste mês", 16f, LIGHT, true))
            box.addView(line("Mensalidade", "${b.optString("mensalidade")} Kz"))
            val pcv = b.optDouble("percent", 0.0)
            if (pcv > 0) {
                box.addView(line("Recebido no mês", "${b.optString("recebido")} Kz"))
                val pc = if (pcv % 1.0 == 0.0) pcv.toInt().toString() else pcv.toString()
                box.addView(line("Comissão ($pc%)", "${b.optString("comissao")} Kz"))
                box.addView(line("Total do mês", "${b.optString("total")} Kz"))
            }
            box.addView(line("Já pago", "${b.optString("pago")} Kz", GREEN))
            box.addView(txt("A pagar", 15f, GREY), lp(10))
            box.addView(txt("${b.optString("em_divida")} Kz", 30f, GOLD, true).apply { setShadowLayer(16f, 0f, 0f, GOLD) })
            if (b.optLong("due_cents") > 0) {
                extra.addView(goldButton("Pagar agora com Multicaixa Express") { payBill(extra) }, lp(16))
            } else extra.addView(txt("✓ Tudo pago", 16f, GREEN, true).apply { gravity = Gravity.CENTER }, lp(16))
        }
        return scroll(p)
    }

    private fun payBill(extra: LinearLayout) {
        extra.removeAllViews()
        extra.addView(txt("A preparar o pagamento…", 15f, GREY), lp(14))
        http("POST", "/api/app/bill/pay", "{}") { code, out ->
            extra.removeAllViews()
            if (code != 200) { extra.addView(txt(if (code == -1) "Sem internet. Tenta de novo." else detail(out), 15f, RED), lp(14)); return@http }
            val o = JSONObject(out)
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL; background = glass(18, GOLD)
                setPadding(dp(18), dp(16), dp(18), dp(16))
            }
            card.addView(txt("Transfere pelo Multicaixa Express", 16f, Color.WHITE, true))
            card.addView(txt("Número", 14f, GREY), lp(10))
            card.addView(txt(o.optString("numero"), 24f, LIGHT, true))
            card.addView(txt("Valor exato", 14f, GREY), lp(8))
            card.addView(txt("${o.optString("pagar")} Kz", 28f, GOLD, true))
            val left = txt("", 15f, Color.WHITE, true); card.addView(left, lp(10))
            extra.addView(card, lp(14))
            extra.addView(goldButton("Já paguei — atualizar") { openMain() }, lp(12))
            timer?.cancel()
            timer = object : CountDownTimer(o.optLong("segundos", 600) * 1000, 1000) {
                override fun onTick(ms: Long) { val s = ms / 1000; left.text = "Tempo: %02d:%02d".format(s / 60, s % 60) }
                override fun onFinish() { left.text = "O tempo acabou. Gera um novo pagamento."; left.setTextColor(RED) }
            }.start()
        }
    }

    // ================= definições =================
    private fun tabSettings(): View {
        val p = page()
        p.addView(txt("Definições", 20f, Color.WHITE, true))
        if (cfg.apiKey.isEmpty()) {
            p.addView(txt("Código de ativação", 15f, GREY), lp(16))
            val code = EditText(this).apply {
                setTextColor(Color.WHITE); textSize = 22f; gravity = Gravity.CENTER
                inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
                filters = arrayOf(InputFilter.LengthFilter(6), InputFilter.AllCaps())
                background = glass(14, GOLD); setPadding(dp(12), dp(12), dp(12), dp(12))
            }
            p.addView(code, lp(6))
            val msg = txt("", 14f, RED); p.addView(msg, lp(6))
            p.addView(goldButton("Ativar") {
                val c = code.text.toString().trim().uppercase()
                if (c.length != 6) { msg.text = "O código tem 6 caracteres"; return@goldButton }
                msg.setTextColor(GREY); msg.text = "A ativar…"
                http("POST", "/api/app/activate", JSONObject().put("code", c).toString()) { st, out ->
                    if (st == 200) {
                        val o = JSONObject(out)
                        cfg.apiKey = o.getString("key"); cfg.discoveryOn = true
                        prefs.edit().putString("cliente", o.optString("name")).apply()
                        toast("Ativado: ${o.optString("name")}"); openMain()
                    } else { msg.setTextColor(RED); msg.text = if (st == -1) "Sem internet. Tenta de novo." else detail(out) }
                }
            }, lp(8))
        } else {
            p.addView(txt("✓ ${prefs.getString("cliente", "Aparelho ativado")}", 18f, GREEN, true), lp(16))
            p.addView(Switch(this).apply {
                text = "Receber pagamentos"; setTextColor(Color.WHITE); textSize = 16f
                isChecked = cfg.discoveryOn
                setOnCheckedChangeListener { _, v -> cfg.discoveryOn = v; setStatus(null) }
            }, lp(14))
        }
        p.addView(goldButton("Acesso às notificações") {
            startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        }, lp(20))
        p.addView(goldButton("Bateria sem restrições") {
            startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).setData(android.net.Uri.parse("package:$packageName")))
        }, lp(10))
        val st = txt("", 14f, GREY)
        p.addView(goldButton("Testar ligação") {
            st.text = "A testar…"
            http("GET", "/health") { c, _ -> st.text = if (c == 200) "✓ Ligação OK" else "Sem ligação. Verifica a internet." }
        }, lp(10))
        p.addView(st, lp(6))
        p.addView(goldButton("Trocar PIN") { prefs.edit().remove("pin").apply(); showPin() }, lp(10))
        if (cfg.apiKey.isNotEmpty()) {
            p.addView(goldButton("Desativar aparelho") {
                cfg.apiKey = ""; cfg.discoveryOn = false; prefs.edit().remove("cliente").apply(); openMain()
            }, lp(10))
        }
        return scroll(p)
    }
}
