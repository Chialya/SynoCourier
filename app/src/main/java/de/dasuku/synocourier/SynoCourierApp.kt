package de.dasuku.synocourier

import android.app.Application

class SynoCourierApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Texts.init(this)
    }
}
