package br.com.vekttor.icomanda.offline.utilitario

import android.text.Editable
import android.text.TextWatcher
import android.widget.EditText
import java.text.NumberFormat
import java.util.Locale

object ReaisUteis {

    fun aplicarMascaraMonetaria(editText: EditText) {
        val locale = Locale("pt", "BR")
        val formatador = NumberFormat.getCurrencyInstance(locale)

        var isUpdating = false
        var textoAtual = ""

        editText.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

            override fun afterTextChanged(s: Editable?) {
                if (isUpdating) return

                val texto = s.toString().replace(Regex("[R$,.\\s]"), "")
                if (texto == textoAtual || texto.isEmpty()) return

                isUpdating = true

                try {
                    val valor = texto.toDouble() / 100
                    val textoFormatado = formatador.format(valor)
                    textoAtual = texto
                    editText.setText(textoFormatado)
                    editText.setSelection(textoFormatado.length)
                } catch (e: Exception) {
                    editText.setText("")
                }

                isUpdating = false
            }
        })
    }

    fun limparMascara(texto: String): String {
        return texto.replace(Regex("[R$\\s.]"), "").replace(",", ".")
    }

    fun formatarParaEdicao(valor: String): String {
        val valorFloat = valor.replace(",", ".").toFloatOrNull() ?: 0f
        return String.format("%.2f", valorFloat).replace(".", ",")
    }

}