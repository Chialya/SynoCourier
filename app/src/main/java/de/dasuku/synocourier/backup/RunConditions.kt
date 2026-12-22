package de.dasuku.synocourier.backup

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import de.dasuku.synocourier.R
import de.dasuku.synocourier.tr

/** Bedingungen, die zum geplanten Termin erfüllt sein müssen; sonst wird der Lauf übersprungen. */
object RunConditions {
    private const val RECHECK_DELAY_MS = 5_000L

    /** Grund, warum jetzt nicht gesichert werden kann, oder null. Blockiert bis zu 5 s. */
    fun missing(context: Context, requireCharging: Boolean): String? {
        val app = context.applicationContext
        if (requireCharging && !isPluggedIn(app)) return tr(R.string.das_ladekabel_ist_nicht_angeschlossen)
        if (!hasInternet(app)) {
            // Direkt nach dem Aufwachen meldet Android das Netz teils verspätet.
            Thread.sleep(RECHECK_DELAY_MS)
            if (!hasInternet(app)) return tr(R.string.keine_internetverbindung)
        }
        return null
    }

    /** Angeschlossen genügt: Beim adaptiven Laden pausiert Android das Laden trotz Kabel. */
    private fun isPluggedIn(app: Context): Boolean =
        (app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            ?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0

    /**
     * Prüft alle Netze statt `activeNetwork`: Das ist im Doze-Modus auch bei bestehender Verbindung null.
     * Gleiche Anforderung wie die Netz-Bedingung von WorkManager (Internet, geprüft).
     */
    @Suppress("DEPRECATION")
    private fun hasInternet(app: Context): Boolean {
        val manager = app.getSystemService(ConnectivityManager::class.java) ?: return false
        return manager.allNetworks.any { network ->
            manager.getNetworkCapabilities(network)?.let {
                it.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    it.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            } == true
        }
    }
}
