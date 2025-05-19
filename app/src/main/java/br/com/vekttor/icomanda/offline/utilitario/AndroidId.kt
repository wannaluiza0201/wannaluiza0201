package br.com.vekttor.icomanda.offline.utilitario

import android.annotation.SuppressLint
import android.content.Context
import android.provider.Settings

object AndroidId {
    @SuppressLint("HardwareIds")
    fun buscar(context: Context): String {
        return Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID)
    }
}