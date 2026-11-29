package ao.starfilmes.paydescoberta

import android.content.Context
import java.util.UUID

class Config(ctx: Context) {
    private val p = ctx.applicationContext.getSharedPreferences("starpay", Context.MODE_PRIVATE)

    var serverUrl: String
        get() = p.getString("url", "") ?: ""
        set(v) = p.edit().putString("url", v.trim().trimEnd('/')).apply()

    var apiKey: String
        get() = p.getString("key", "") ?: ""
        set(v) = p.edit().putString("key", v.trim()).apply()

    /** Modo de descoberta: só captura quando está ligado. */
    var discoveryOn: Boolean
        get() = p.getBoolean("discovery", false)
        set(v) = p.edit().putBoolean("discovery", v).apply()

    var keywordsRaw: String
        get() = p.getString("kw", DEFAULT_KW) ?: DEFAULT_KW
        set(v) = p.edit().putString("kw", v).apply()

    val keywords: List<String>
        get() = keywordsRaw.split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }

    var lastStatus: String
        get() = p.getString("status", "—") ?: "—"
        set(v) = p.edit().putString("status", v).apply()

    val deviceId: String
        get() {
            var id = p.getString("device_id", null)
            if (id == null) {
                id = UUID.randomUUID().toString()
                p.edit().putString("device_id", id).apply()
            }
            return id
        }

    companion object {
        const val DEFAULT_KW = "multicaixa,express,kz,kwanza,emis"
    }
}
