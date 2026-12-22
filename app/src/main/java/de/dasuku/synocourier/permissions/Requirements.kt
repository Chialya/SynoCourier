package de.dasuku.synocourier.permissions

import android.Manifest
import android.app.ActivityManager
import android.app.AlarmManager
import android.app.role.RoleManager
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.core.content.PackageManagerCompat
import androidx.core.content.UnusedAppRestrictionsConstants
import de.dasuku.synocourier.settings.AppSettings
import java.util.concurrent.TimeUnit

/** Rohwerte der Android-Berechtigungen. Wird ausschließlich von [Requirements.readPermissions] erzeugt. */
data class PermissionState(
    val sms: Boolean,
    val callLog: Boolean,
    val writeCallLog: Boolean,
    val notifications: Boolean,
    val localNetwork: Boolean,
    val exactAlarm: Boolean,
    val defaultSmsApp: Boolean
)

/**
 * Rohwerte der drei Hintergrundvoraussetzungen (null = nicht ermittelbar).
 * [granted] ist null, sobald ein Wert nicht zuverlässig ermittelt werden konnte.
 */
data class BackgroundState(
    val backgroundRestricted: Boolean?,
    val backgroundDataStatus: Int?,
    val unusedRestrictionsStatus: Int?,
    /** Fehler beim Lesen (Klasse + Meldung), z. B. NoClassDefFoundError bei R8-Problemen. Nur für das Log. */
    val errors: String? = null
) {
    val granted: Boolean?
        get() {
            // Ein sicher erkanntes Hindernis gilt sofort; sonst ist jeder unbekannte Wert „nicht ermittelbar“.
            if (backgroundRestricted == true) return false
            if (REQUIRE_BACKGROUND_DATA && backgroundDataStatus == ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED) return false
            if (unusedRestrictionsStatus != null && unusedRestrictionsStatus in BLOCKING_UNUSED_STATES) return false
            if (backgroundRestricted == null) return null
            if (REQUIRE_BACKGROUND_DATA &&
                backgroundDataStatus != ConnectivityManager.RESTRICT_BACKGROUND_STATUS_DISABLED &&
                backgroundDataStatus != ConnectivityManager.RESTRICT_BACKGROUND_STATUS_WHITELISTED
            ) return null
            return if (unusedRestrictionsStatus == UnusedAppRestrictionsConstants.DISABLED ||
                unusedRestrictionsStatus == UnusedAppRestrictionsConstants.FEATURE_NOT_AVAILABLE
            ) true else null
        }

    companion object {
        /** Vorübergehend aus (Entscheidung D): Hintergrunddaten sind keine Pflicht für das automatische Backup. */
        const val REQUIRE_BACKGROUND_DATA = false

        val BLOCKING_UNUSED_STATES = setOf(
            UnusedAppRestrictionsConstants.API_30_BACKPORT,
            UnusedAppRestrictionsConstants.API_30,
            UnusedAppRestrictionsConstants.API_31
        )
    }
}

/** Alles, was die Pflicht-/Optional-Regel in [PermissionStatusManager] braucht. */
data class RequirementInput(
    val smsModuleEnabled: Boolean,
    val callLogModuleEnabled: Boolean,
    val exactModeSelected: Boolean,
    val permissions: PermissionState,
    val backgroundGranted: Boolean?
)

/** Einzige Stelle, die Berechtigungen und Hintergrundvoraussetzungen bei Android abfragt. */
object Requirements {
    const val LOCAL_NETWORK = "android.permission.ACCESS_LOCAL_NETWORK"

    fun isGranted(context: Context, permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    fun readPermissions(context: Context): PermissionState {
        val app = context.applicationContext
        return PermissionState(
            sms = isGranted(app, Manifest.permission.READ_SMS),
            callLog = isGranted(app, Manifest.permission.READ_CALL_LOG),
            writeCallLog = isGranted(app, Manifest.permission.WRITE_CALL_LOG),
            notifications = isGranted(app, Manifest.permission.POST_NOTIFICATIONS),
            localNetwork = Build.VERSION.SDK_INT < 37 || isGranted(app, LOCAL_NETWORK),
            exactAlarm = app.getSystemService(AlarmManager::class.java)?.canScheduleExactAlarms() == true,
            defaultSmsApp = app.getSystemService(RoleManager::class.java)?.isRoleHeld(RoleManager.ROLE_SMS) == true
        )
    }

    /** Blockiert bis zu 5 s (Status „App bei Nichtnutzung pausieren“). Nicht im Main-Thread aufrufen. */
    fun readBackground(context: Context): BackgroundState {
        val app = context.applicationContext
        val errors = mutableListOf<String>()
        fun <T> read(name: String, block: () -> T): T? = try {
            block()
        } catch (t: Throwable) {
            errors += "$name: ${t.javaClass.simpleName} ${t.message?.take(80).orEmpty()}".trim()
            null
        }
        val restricted = read("Akku-Einschränkung") {
            app.getSystemService(ActivityManager::class.java)?.isBackgroundRestricted
        }
        val dataStatus = read("Hintergrunddaten") {
            app.getSystemService(ConnectivityManager::class.java)?.restrictBackgroundStatus
        }
        val unusedStatus = read("App pausieren") {
            PackageManagerCompat.getUnusedAppRestrictionsStatus(app).get(5, TimeUnit.SECONDS)
        } ?: UnusedAppRestrictionsConstants.ERROR
        return BackgroundState(restricted, dataStatus, unusedStatus, errors.joinToString("; ").ifEmpty { null })
    }

    /** Eingabe für die Regel aus gespeicherten Einstellungen + aktuellem Android-Status. */
    fun input(context: Context, backgroundGranted: Boolean?): RequirementInput =
        RequirementInput(
            smsModuleEnabled = AppSettings.isSmsEnabled(context),
            callLogModuleEnabled = AppSettings.isCallLogEnabled(context),
            exactModeSelected = AppSettings.isExactMode(context),
            permissions = readPermissions(context),
            backgroundGranted = backgroundGranted
        )
}
