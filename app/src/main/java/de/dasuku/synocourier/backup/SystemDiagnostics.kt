package de.dasuku.synocourier.backup

import android.app.ActivityManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.BatteryManager
import android.os.Build
import android.os.PowerManager

/** Systemzustand für das Ablauf-Log (Analyse von Verzögerungen und Rechteproblemen). Nur lesend. */
object SystemDiagnostics {
    fun describe(context: Context): String {
        val app = context.applicationContext
        val parts = mutableListOf<String>()
        parts += "Stand=WhatsApp-Kopie, Standby-Wechsel-Log, Modul-Umbenennung"
        runCatching {
            val bucket = app.getSystemService(UsageStatsManager::class.java)?.appStandbyBucket
            parts += "Standby=${bucketName(bucket)}"
        }
        runCatching {
            val pm = app.getSystemService(PowerManager::class.java)
            if (pm != null) {
                parts += "Doze=${pm.isDeviceIdleMode}"
                if (Build.VERSION.SDK_INT >= 33) parts += "LeichterDoze=${pm.isDeviceLightIdleMode}"
                parts += "Display=${if (pm.isInteractive) "an" else "aus"}"
                parts += "Energiesparmodus=${pm.isPowerSaveMode}"
                if (Build.VERSION.SDK_INT >= 33) parts += "LowPowerStandby=${runCatching { pm.isLowPowerStandbyEnabled }.getOrNull()}"
                parts += "AkkuOptimierungIgnoriert=${pm.isIgnoringBatteryOptimizations(app.packageName)}"
            }
        }
        runCatching {
            parts += "HintergrundEingeschränkt=${app.getSystemService(ActivityManager::class.java)?.isBackgroundRestricted}"
        }
        runCatching {
            val battery = app.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = battery?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
            val status = battery?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
            val charging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
            parts += "Akku=$level%${if (charging) " lädt" else ""}"
        }
        runCatching {
            val cm = app.getSystemService(ConnectivityManager::class.java)
            val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
            val net = when {
                caps == null -> "keins"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "WLAN"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobilfunk"
                else -> "anderes"
            }
            parts += "Netz=$net"
            parts += "Datensparmodus=${cm?.restrictBackgroundStatus}"
        }
        runCatching {
            val installer = if (Build.VERSION.SDK_INT >= 30) {
                app.packageManager.getInstallSourceInfo(app.packageName).installingPackageName
            } else {
                @Suppress("DEPRECATION")
                app.packageManager.getInstallerPackageName(app.packageName)
            }
            parts += "Installer=${installer ?: "unbekannt"}"
        }
        parts += "Build=${if ((app.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE) != 0) "Debug" else "Release"}"
        parts += "Android=${Build.VERSION.SDK_INT}"
        parts += "Gerät=${Build.MODEL}"
        return parts.joinToString(", ")
    }

    /** Kurzfassung für das Ende eines Laufs: welches Netz, getaktet, was Android zu Hintergrunddaten meldet. */
    fun networkSummary(context: Context): String {
        val app = context.applicationContext
        return runCatching {
            val cm = app.getSystemService(ConnectivityManager::class.java)
            val caps = cm?.getNetworkCapabilities(cm.activeNetwork)
            val net = when {
                caps == null -> "keins"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "WLAN"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobilfunk"
                else -> "anderes"
            }
            val data = when (cm?.restrictBackgroundStatus) {
                ConnectivityManager.RESTRICT_BACKGROUND_STATUS_DISABLED -> "erlaubt"
                ConnectivityManager.RESTRICT_BACKGROUND_STATUS_WHITELISTED -> "erlaubt (Ausnahme)"
                ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED -> "angeblich blockiert"
                else -> "unbekannt"
            }
            "Verbindung=$net, getaktet=${cm?.isActiveNetworkMetered}, Hintergrunddaten laut Android=$data"
        }.getOrDefault("Netzstatus nicht lesbar")
    }

    /**
     * Prüft die Hintergrunddaten-Meldung von Android erneut, falls sie „blockiert“ lautet (Verdacht: zu früh nach dem
     * Aufwachen gelesen). Blockiert den Aufrufer bis zu 5 s, daher nur aus Hintergrund-Threads aufrufen.
     */
    fun recheckBlockedDataStatus(context: Context, where: String) {
        val app = context.applicationContext
        val cm = app.getSystemService(ConnectivityManager::class.java) ?: return
        if (cm.restrictBackgroundStatus != ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED) return
        Thread.sleep(5000L)
        val now = cm.restrictBackgroundStatus
        FlowLog.event(app, "PRÜFUNG", "Nachprüfung Hintergrunddaten ($where) nach 5 s: Datensparmodus=$now")
    }

    /** Protokolliert jeden Wechsel der Standby-Gruppe (zur Analyse der Hintergrunddaten-Meldung). */
    fun logStandbyChange(context: Context) {
        val app = context.applicationContext
        val now = runCatching { app.getSystemService(UsageStatsManager::class.java)?.appStandbyBucket }.getOrNull() ?: return
        val p = app.getSharedPreferences("diag_state", Context.MODE_PRIVATE)
        val before = if (p.contains("bucket_last")) p.getInt("bucket_last", now) else null
        if (before != null && before != now) {
            FlowLog.event(app, "PRÜFUNG", "Standby-Gruppe geändert: ${bucketName(before)} → ${bucketName(now)}")
        }
        p.edit().putInt("bucket_last", now).apply()
    }

    private fun bucketName(bucket: Int?): String = when (bucket) {
        null -> "?"
        5 -> "EXEMPTED"
        10 -> "ACTIVE"
        20 -> "WORKING_SET"
        30 -> "FREQUENT"
        40 -> "RARE"
        45 -> "RESTRICTED"
        50 -> "NEVER"
        else -> bucket.toString()
    }
}
