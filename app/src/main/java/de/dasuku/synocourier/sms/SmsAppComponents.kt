package de.dasuku.synocourier.sms

import android.app.Activity
import android.app.Service
import android.content.ContentValues
import android.content.Intent
import android.net.Uri
import android.os.IBinder
import android.provider.Telephony
import android.util.Log
import android.widget.TextView
import de.dasuku.synocourier.backup.Notifier
import de.dasuku.synocourier.R
import de.dasuku.synocourier.tr

/**
 * Receives delivered SMS messages when SynoCourier is selected as the default SMS app.
 * The platform does not write these messages to the SMS provider on behalf of the app.
 */
class SmsDeliverReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: android.content.Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.SMS_DELIVER_ACTION) return

        runCatching {
            val messages = Telephony.Sms.Intents.getMessagesFromIntent(intent)
            if (messages.isEmpty()) return

            val address = messages.first().originatingAddress ?: return
            val body = messages.joinToString(separator = "") { it.messageBody.orEmpty() }
            val timestamp = messages.first().timestampMillis

            val values = ContentValues().apply {
                put(Telephony.Sms.ADDRESS, address)
                put(Telephony.Sms.BODY, body)
                put(Telephony.Sms.DATE, timestamp)
                put(Telephony.Sms.READ, 0)
                put(Telephony.Sms.SEEN, 0)
                put(Telephony.Sms.TYPE, Telephony.Sms.MESSAGE_TYPE_INBOX)
            }
            context.contentResolver.insert(Telephony.Sms.Inbox.CONTENT_URI, values)
        }.onFailure {
            Log.e("SynoCourier", "Could not store delivered SMS", it)
        }
    }
}

/**
 * MMS reception is declared for default-SMS-app eligibility. Full MMS decoding/storage
 * is not implemented yet; do not use SynoCourier as the everyday SMS app until it is.
 */
class MmsDeliverReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: android.content.Context, intent: Intent) {
        Log.w("SynoCourier", "MMS delivery received; MMS processing is not implemented yet")
    }
}

/** Android meldet hier, wenn SynoCourier Standard-SMS-App wird oder nicht mehr ist: Erinnerung zeigen bzw. entfernen. */
class DefaultSmsAppReceiver : android.content.BroadcastReceiver() {
    override fun onReceive(context: android.content.Context, intent: Intent) {
        if (intent.action != Telephony.Sms.Intents.ACTION_DEFAULT_SMS_PACKAGE_CHANGED) return
        if (intent.getBooleanExtra(Telephony.Sms.Intents.EXTRA_IS_DEFAULT_SMS_APP, false)) {
            Notifier.showResetSmsApp(context)
        } else {
            Notifier.cancelResetSmsApp(context)
        }
    }
}

/**
 * Placeholder endpoint required by Android's default SMS application contract.
 * SMS composition/reply handling is not implemented yet.
 */
class RespondViaMessageService : Service() {
    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.w("SynoCourier", "Respond-via-message requested; message composition is not implemented yet")
        stopSelf(startId)
        return START_NOT_STICKY
    }
}

/**
 * Handles sms:, smsto:, mms: and mmsto: links. The compose UI will be added with
 * the SMS restore/send workflow.
 */
class SendToActivity : Activity() {
    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        val view = TextView(this).apply {
            text = tr(R.string.sms_versand_ist_in_synocourier_noch_nicht)
            textSize = 18f
            setPadding(32, 32, 32, 32)
        }
        setContentView(view)
        intent?.data?.let { Log.i("SynoCourier", "SENDTO target: $it") }
    }
}
