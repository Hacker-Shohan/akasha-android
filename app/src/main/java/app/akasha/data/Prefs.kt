package app.akasha.data

import android.content.Context
import android.content.SharedPreferences

/** Local settings only. Standalone app: no account, no token, no server. */
class Prefs(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("akasha_settings", Context.MODE_PRIVATE)

    var currencyCode: String
        get() = prefs.getString("currency_code", "USD") ?: "USD"
        set(v) = prefs.edit().putString("currency_code", v).apply()

    var currencySymbol: String
        get() = prefs.getString("currency_symbol", "$") ?: "$"
        set(v) = prefs.edit().putString("currency_symbol", v).apply()

    var lastDirection: String
        get() = prefs.getString("last_direction", "spend") ?: "spend"
        set(v) = prefs.edit().putString("last_direction", v).apply()
}
