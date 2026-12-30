package de.dasuku.synocourier.backup

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager

/** Bedingungen für geplante Läufe: Ohne Ladekabel (falls verlangt) entfällt der Lauf, ohne passendes Netz wartet er. */
object RunConditions {
    private const val RECHECK_DELAY_MS = 5_000L

    /**
     * Netzlage der App. [wifi]/[internet]: geprüfte Verbindung vorhanden (LAN zählt als WLAN).
     * [mobileBlocked]: Android sperrt mobile Daten im Hintergrund.
     */
    data class NetworkState(val wifi: Boolean, val internet: Boolean, val mobileBlocked: Boolean)

    /** Worauf ein geplanter Lauf warten muss. */
    enum class Waiting { WIFI, INTERNET, MOBILE_BLOCKED }

    /** Regel ohne Android-Abhängigkeit (unit-getestet); null = der Lauf kann sofort starten. */
    fun waitingFor(state: NetworkState, wifiOnly: Boolean, inForeground: Boolean): Waiting? = when {
        state.wifi -> null
        wifiOnly -> Waiting.WIFI
        !state.internet -> Waiting.INTERNET
        // Die Sperre gilt nur im Hintergrund.
        state.mobileBlocked && !inForeground -> Waiting.MOBILE_BLOCKED
        else -> null
    }

    /** Angeschlossen genügt: Beim adaptiven Laden pausiert Android das Laden trotz Kabel. */
    fun isPluggedIn(app: Context): Boolean =
        (app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0

    /** Wie [network], prüft bei fehlendem Netz nach 5 s erneut: Nach dem Aufwachen meldet Android es teils verspätet. */
    fun settledNetwork(context: Context, wifiOnly: Boolean): NetworkState {
        val first = network(context)
        if (if (wifiOnly) first.wifi else first.internet) return first
        Thread.sleep(RECHECK_DELAY_MS)
        return network(context)
    }

    /** Prüft alle Netze statt `activeNetwork`: Das ist im Doze-Modus auch bei bestehender Verbindung null. */
    @Suppress("DEPRECATION")
    fun network(context: Context): NetworkState {
        val manager = context.applicationContext.getSystemService(ConnectivityManager::class.java)
            ?: return NetworkState(wifi = false, internet = false, mobileBlocked = false)
        val usable = manager.allNetworks.mapNotNull { manager.getNetworkCapabilities(it) }.filter {
            it.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                it.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        }
        return NetworkState(
            wifi = usable.any(::isWifi),
            internet = usable.isNotEmpty(),
            mobileBlocked = manager.restrictBackgroundStatus == ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED
        )
    }

    /** Liefe eine Anfrage jetzt über WLAN? Maßgeblich ist das aktive Netz; ist es nicht lesbar (Doze), zählt vorhandenes WLAN. */
    fun usesWifi(context: Context): Boolean {
        val manager = context.applicationContext.getSystemService(ConnectivityManager::class.java) ?: return false
        return manager.getNetworkCapabilities(manager.activeNetwork)?.let(::isWifi) ?: network(context).wifi
    }

    fun isInForeground(): Boolean {
        val process = ActivityManager.RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(process)
        return process.importance == ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND
    }

    fun describe(state: NetworkState, wifiOnly: Boolean): String =
        "WLAN=${yesNo(state.wifi)}, Internet=${yesNo(state.internet)}, mobile Daten gesperrt=${yesNo(state.mobileBlocked)}, " +
            "nur über WLAN=${if (wifiOnly) "an" else "aus"}"

    private fun yesNo(value: Boolean) = if (value) "ja" else "nein"

    private fun isWifi(capabilities: NetworkCapabilities): Boolean =
        capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
}
