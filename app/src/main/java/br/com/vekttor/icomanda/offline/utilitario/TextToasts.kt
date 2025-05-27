package br.com.vekttor.icomanda.offline.utilitario

import android.content.Context
import android.widget.Toast

// Objeto singleton que centraliza a exibição de mensagens Toast na aplicação
object TextToasts {

    /**
     * Exibe um Toast com duração curta (Toast.LENGTH_SHORT)
     * @param context Contexto da aplicação
     * @param stringResId ID do recurso de string (R.string.*)
     * @param complemento Texto adicional opcional a ser concatenado
     */
    fun short(context: Context, stringResId: Int, complemento: String = "") {
        /**
         *  Chama o método privado com duração curta
         */
        showToast(context, stringResId, complemento, Toast.LENGTH_SHORT)
    }

    /**
     * Exibe um Toast com duração longa (Toast.LENGTH_LONG)
     * @param context Contexto da aplicação
     * @param stringResId ID do recurso de string (R.string.*)
     * @param complemento Texto adicional opcional a ser concatenado
     */
    fun long(context: Context, stringResId: Int, complemento: String = "") {
        /**
         *  Chama o método privado com duração longa
         */
        showToast(context, stringResId, complemento, Toast.LENGTH_LONG)
    }

    /**
     * Método privado que implementa a lógica comum de exibição do Toast
     * @param context Contexto da aplicação
     * @param stringResId ID do recurso de string (0 para ignorar)
     * @param complemento Texto adicional
     * @param duration Duração do Toast (LENGTH_SHORT ou LENGTH_LONG)
     */
    private fun showToast(context: Context, stringResId: Int, complemento: String, duration: Int) {
        // Monta a mensagem final combinando o recurso de string e o complemento
        val message = if (stringResId != 0) context.getString(stringResId) + complemento
        else complemento

        // Cria e exibe o Toast
        Toast.makeText(context, message, duration).show()
    }
}