package br.com.vekttor.icomanda.offline.fragmento

import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.lifecycleScope
import br.com.vekttor.icomanda.offline.R
import br.com.vekttor.icomanda.offline.dado.api.BuscarFormatarDadosApi
import br.com.vekttor.icomanda.offline.dado.dto.FechamentoCaixaPostRequest
import br.com.vekttor.icomanda.offline.dado.dto.ValorCaixaItem
import br.com.vekttor.icomanda.offline.dado.sqlite.DBOperacoes
import br.com.vekttor.icomanda.offline.utilitario.CaixaUtils
import br.com.vekttor.icomanda.offline.utilitario.Iniciar
import br.com.vekttor.icomanda.offline.utilitario.TextToasts
import kotlinx.coroutines.launch

class DialogFechamentoCaixa : DialogFragment() {

    private lateinit var layoutCampos: LinearLayout
    private val camposValoresDigitados = mutableMapOf<Int, TextView>()
    private lateinit var etSuprimento: EditText
    private lateinit var etDescricao: EditText
    private lateinit var dbOperacoes: DBOperacoes

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val builder = AlertDialog.Builder(requireContext(), R.style.CustomDialogStyle)
        val inflater = requireActivity().layoutInflater
        val view = inflater.inflate(R.layout.dialog_fechamento_caixa, null)

        layoutCampos = view.findViewById(R.id.layoutCamposFechamento)
        etSuprimento = view.findViewById(R.id.etSuprimento)
        etDescricao = view.findViewById(R.id.etDescricaoFechamento)
        val btnConfirmar = view.findViewById<Button>(R.id.btnConfirmarFechamento)
        val btnCancelar = view.findViewById<Button>(R.id.btnCancelarFechamento)
        btnCancelar.setOnClickListener {
            dismiss()
        }
        dbOperacoes = DBOperacoes(requireContext())

        builder.setView(view)

        lifecycleScope.launch {
            val caixaId = CaixaUtils.buscarCaixaAtualId(requireContext())
            carregarCampos(caixaId)
        }

        btnConfirmar.setOnClickListener {
            lifecycleScope.launch {
                val caixaId = CaixaUtils.buscarCaixaAtualId(requireContext())

                val retiradaSuprimento = etSuprimento.text.toString()
                val descricao = etDescricao.text.toString()

                val valoresDigitados = camposValoresDigitados.mapValues { (_, view) ->
                    String.format(
                        "%.2f",
                        view.text.toString().replace(",", ".").toDoubleOrNull() ?: 0.0
                    ).replace(".", ",")
                }

                val request = FechamentoCaixaPostRequest(
                    retiradaSuprimento = retiradaSuprimento.replace(".", ","),
                    fechamentoDesc = descricao,
                    formaConferencia = valoresDigitados
                )

                val resposta =
                    BuscarFormatarDadosApi.fecharCaixa(requireContext(), caixaId, request)

                if (resposta.statusCode == 200 || resposta.statusCode == 201) {
                    Toast.makeText(
                        requireContext(),
                        "Fechamento realizado com sucesso!",
                        Toast.LENGTH_SHORT
                    ).show()

                    resposta.dados?.url_impressao?.let { url ->

                        try {
                            val img =
                                BuscarFormatarDadosApi.baixarImagemProtegida(requireContext(), url)
                            img?.let {
//                                GerenciadorImpressao.imprimirImagem(requireContext(), it, "0")
                            }
                        } catch (_: Exception) {
                        }

                    }
                    Iniciar.bsucarEAtualizar(requireContext(), dbOperacoes)
                    requireActivity().recreate()
                    dismiss()
                } else {
                    Log.d("ImagemDebug", "Carrch")
                }
            }
        }


        return builder.create().apply {
            window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        }
    }

    private suspend fun carregarCampos(caixaId: Int) {
        val resposta: BuscarFormatarDadosApi.RespostaApi<br.com.vekttor.icomanda.offline.dado.dto.InfosFechamentoRes?> =
            BuscarFormatarDadosApi.buscarValoresFechamentoCaixa(requireContext(), caixaId)

        if (resposta.statusCode == 402) {
            TextToasts.long(
                this@DialogFechamentoCaixa
                    .requireContext(), R.string.pagamentos_pendentes
            )
            dialog?.dismiss()
        }else {
            resposta.dados?.caixa?.valores?.forEach { item ->
                adicionarCampo(item)
            }
        }
    }

    private fun adicionarCampo(item: ValorCaixaItem) {
        val linha = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                setMargins(0, 16, 0, 16)
            }
        }

        val label = TextView(requireContext()).apply {
            text = item.nome.trim()
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            textSize = 16f
        }

        val campo: TextView = if (item.automatico == "1") {
            TextView(requireContext()).apply {
                text = String.format("%.2f", item.sugerido).replace('.', ',') // sem "R$"
            }.also { tv ->
                camposValoresDigitados[item.forma_id] = tv
            }
        } else {
            EditText(requireContext()).apply {
                setText(String.format("%.2f", item.sugerido).replace('.', ','))
                inputType = android.text.InputType.TYPE_CLASS_NUMBER or android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL
            }.also { et ->
                camposValoresDigitados[item.forma_id] = et // EditText também é TextView
            }
        }


        linha.addView(label)
        linha.addView(campo)
        layoutCampos.addView(linha)
    }

}