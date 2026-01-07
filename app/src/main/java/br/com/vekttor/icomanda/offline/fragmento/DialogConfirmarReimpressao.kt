package br.com.vekttor.icomanda.offline.fragmento

import android.content.Context
import android.view.LayoutInflater
import android.widget.Button
import androidx.appcompat.app.AlertDialog
import br.com.vekttor.icomanda.offline.R
import br.com.vekttor.icomanda.offline.activity.VerComandaActivity
class DialogConfirmarReimpressao {

    companion object {
        fun mostrar(
            context: Context,
            pediuConta: Boolean,
            onConfirmar: () -> Unit
        ) {
            if (pediuConta) {
                val dialogView = LayoutInflater.from(context)
                    .inflate(R.layout.botoes_dialog_modelo, null)

                val alertDialog = AlertDialog.Builder(context)
                    .setTitle("Reimprimir Comanda?")
                    .setMessage("A comanda já foi impressa. Deseja imprimir novamente?")
                    .setView(dialogView)
                    .create()

                val btnCancelar =
                    dialogView.findViewById<Button>(R.id.btnCancelarDialog)
                val btnConfirmar =
                    dialogView.findViewById<Button>(R.id.btnConfirmarDialog)

                btnCancelar.setOnClickListener {
                    alertDialog.dismiss()
                }

                btnConfirmar.setOnClickListener {
                    onConfirmar()
                    alertDialog.dismiss()
                }

                alertDialog.show()
            } else {
                onConfirmar()
            }
        }
    }
}
