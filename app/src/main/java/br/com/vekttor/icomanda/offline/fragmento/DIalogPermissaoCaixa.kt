package br.com.vekttor.icomanda.offline.fragmento

import android.app.AlertDialog
import android.app.Dialog
import android.content.DialogInterface
import android.os.Bundle
import androidx.fragment.app.DialogFragment

class DIalogPermissaoCaixa (
    private val onConfirm: () -> Unit,
    private val onDismiss: (() -> Unit)? = null
): DialogFragment(){
    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = AlertDialog.Builder(requireContext())
            .setTitle("Abertura de Caixa")
            .setMessage("Você não tem permissão para abrir um novo caixa.\nFale com o responsável.")
            .setCancelable(false)
            .setPositiveButton("OK") { _, _ ->
                onConfirm()
                dismiss()
            }
            .create()

        isCancelable = false
        return dialog
    }

    override fun onDismiss(dialog: DialogInterface) {
        super.onDismiss(dialog)
        onDismiss?.invoke()
    }
}