package br.com.vekttor.icomanda.offline.fragmento

import android.app.AlertDialog
import android.app.Dialog
import android.os.Bundle
import android.text.InputType
import android.view.WindowManager
import android.widget.EditText
import androidx.fragment.app.DialogFragment
import android.content.DialogInterface
import br.com.vekttor.icomanda.offline.R

/**
 * Diálogo personalizado para solicitar ao usuário o número de pessoas na mesa.
 *
 * @param onConfirm Função chamada quando o usuário confirma com um número válido (> 0).
 * @param exibirBotaoCancelar Indica se o botão "Cancelar" deve ser exibido. Padrão é falso.
 * @param onCancel Função opcional chamada quando o botão "Cancelar" é pressionado.
 * @param onDismiss Função opcional chamada quando o diálogo é descartado.
 */
class DialogPessoasNaMesa(
    private val onConfirm: (Int) -> Unit, // Callback obrigatório para retorno da quantidade
    private val exibirBotaoCancelar: Boolean = false, // Exibe ou não botão de cancelar
    private val onCancel: (() -> Unit)? = null, // Callback opcional para cancelamento
    private val onDismiss: (() -> Unit)? = null // Callback opcional para descarte do diálogo
) : DialogFragment() {

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val builder = AlertDialog.Builder(requireContext()) // Cria o construtor do diálogo
        val inflater = requireActivity().layoutInflater
        val view = inflater.inflate(R.layout.dialog_pessoas_na_mesa, null) // Infla o layout XML personalizado

        // Referência ao EditText e definição para aceitar apenas números
        val edtPessoas = view.findViewById<EditText>(R.id.edtPessoas).apply {
            inputType = InputType.TYPE_CLASS_NUMBER // Só permite números
            requestFocus() // Garante que o campo já esteja focado ao abrir o diálogo
        }

        // Criação do diálogo com botão positivo, mas o click será tratado manualmente abaixo
        val dialog = builder
            .setView(view)
            .setTitle(getString(R.string.quantas_pessoas_na_mesa)) // Define o título do diálogo
            .setPositiveButton(getString(R.string.Ok), null) // Botão OK (click listener manual)
            .create()

        // Se exibirBotaoCancelar for verdadeiro, adiciona o botão "Cancelar" com callback
        if (exibirBotaoCancelar) {
            dialog.setButton(AlertDialog.BUTTON_NEGATIVE, getString(R.string.cancelar)) { _, _ ->
                dialog.dismiss()
                onCancel?.invoke() // Chama callback de cancelamento, se existir
            }
        }

        // Impede que o diálogo seja cancelado ao tocar fora
        dialog.setCanceledOnTouchOutside(false)
        isCancelable = false // Também impede o uso do botão voltar para cancelar

        // Listener acionado quando o diálogo é exibido (janela já criada)
        dialog.setOnShowListener {
            val botaoOk = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            botaoOk.setOnClickListener {
                // Obtém o número digitado no EditText e valida
                val quantidade = edtPessoas.text.toString().toIntOrNull() ?: 0
                if (quantidade > 0) {
                    onConfirm(quantidade) // Chama callback com a quantidade
                    dialog.dismiss() // Fecha o diálogo
                } else {
                    // Mostra erro se a quantidade for inválida
                    edtPessoas.error = getString(R.string.digite_maior_que_zero)
                }
            }
        }

        // Garante que o teclado seja exibido automaticamente
        dialog.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE)
        return dialog
    }

    // Callback opcional para quando o diálogo for completamente descartado (não só cancelado)
    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        onDismiss?.invoke()
    }
}
