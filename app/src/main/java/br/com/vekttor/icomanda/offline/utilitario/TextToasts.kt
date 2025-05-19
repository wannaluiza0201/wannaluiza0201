package br.com.vekttor.icomanda.offline.utilitario

import android.content.Context
import android.widget.Toast

object TextToasts {
    fun short(context: Context,  stringResId: Int, complemento: String = "") {
        showToast(context, stringResId, complemento, Toast.LENGTH_LONG)
    }

    fun long(context: Context, stringResId: Int, complemento: String = "") {
        showToast(context, stringResId, complemento, Toast.LENGTH_SHORT)
    }

    private fun showToast(context: Context,  stringResId: Int, complemento: String, duration: Int) {
        val message = if (stringResId != 0) {
            context.getString(stringResId) + complemento
        } else {
            complemento
        }
        Toast.makeText(context, message, duration).show()
    }
}