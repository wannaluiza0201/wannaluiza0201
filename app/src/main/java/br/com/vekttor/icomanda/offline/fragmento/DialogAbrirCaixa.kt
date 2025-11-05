package br.com.vekttor.icomanda.offline.fragmento

import android.app.AlertDialog
import android.app.Dialog
import android.content.DialogInterface
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.RadioGroup
import android.widget.TextView
import androidx.fragment.app.DialogFragment
import androidx.lifecycle.lifecycleScope
import br.com.vekttor.icomanda.offline.R
import br.com.vekttor.icomanda.offline.dado.api.BuscarFormatarDadosApi
import br.com.vekttor.icomanda.offline.dado.dto.CaixaPostRequest
import br.com.vekttor.icomanda.offline.dado.sqlite.CRUDCompartilhados
import br.com.vekttor.icomanda.offline.dado.sqlite.DBConstantes
import br.com.vekttor.icomanda.offline.dado.sqlite.DBOperacoes
import br.com.vekttor.icomanda.offline.utilitario.Caixa
import br.com.vekttor.icomanda.offline.utilitario.Iniciar
import br.com.vekttor.icomanda.offline.utilitario.PermissoesUsuarioUtils
import br.com.vekttor.icomanda.offline.utilitario.ReaisUteis
import kotlinx.coroutines.launch

class DialogAbrirCaixa: DialogFragment(){

    private lateinit var dbOperacoes: DBOperacoes
    private lateinit var crud: CRUDCompartilhados

    companion object {
        fun novo(modoEdicao: Boolean = false): DialogAbrirCaixa {
            val fragment = DialogAbrirCaixa()
            val args = Bundle()
            args.putBoolean("modoEdicao", modoEdicao)
            fragment.arguments = args
            return fragment
        }
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val builder = androidx.appcompat.app.AlertDialog.Builder(requireContext(), R.style.CustomDialogStyle)
        val view = requireActivity().layoutInflater.inflate(R.layout.dialog_abrir_caixa, null)
        builder.setView(view)

        dbOperacoes = DBOperacoes(requireContext())
        crud = CRUDCompartilhados(requireContext())
        val modoEdicao = arguments?.getBoolean("modoEdicao") ?: false

        val btnConfirmar = view.findViewById<Button>(R.id.btnAbrirCaixa)
        val btnCancelar = view.findViewById<Button>(R.id.btnDeslogar)

        val edtSuprimento = view.findViewById<EditText>(R.id.valorSuprimento)
        val edtCouvert = view.findViewById<EditText>(R.id.valorCouvert)
        val edtServico = view.findViewById<EditText>(R.id.percentualServico)
        val edtQtdMesas = view.findViewById<EditText>(R.id.quantidadeMesas)
        val labelSuprimento = view.findViewById<TextView>(R.id.labelSuprimento)

        val radioGrupoAtendimento = view.findViewById<RadioGroup>(R.id.radioGrupoAtendimento)
        val radioGrupoTurno = view.findViewById<RadioGroup>(R.id.radioGrupoTurno)

        // máscaras
        ReaisUteis.aplicarMascaraMonetaria(edtSuprimento)
        ReaisUteis.aplicarMascaraMonetaria(edtCouvert)
        ReaisUteis.aplicarMascaraMonetaria(edtServico)

        if (!modoEdicao) {
            edtSuprimento.setText("0,00")
            edtCouvert.setText("0,00")
            edtServico.setText("0,00")
        }

        // Suprimento só na criação
        labelSuprimento.visibility = if (modoEdicao) View.GONE else View.VISIBLE
        edtSuprimento.visibility = if (modoEdicao) View.GONE else View.VISIBLE

        // Listeners dos RadioGroups
        radioGrupoAtendimento.setOnCheckedChangeListener { _, _ ->
            validarCampos(
                btnConfirmar,
                modoEdicao,
                edtQtdMesas,
                edtCouvert,
                edtServico,
                edtSuprimento
            )
        }
        radioGrupoTurno.setOnCheckedChangeListener { _, _ ->
            validarCampos(
                btnConfirmar,
                modoEdicao,
                edtQtdMesas,
                edtCouvert,
                edtServico,
                edtSuprimento
            )
        }

        // TextWatchers dos campos obrigatórios
        val inputsObrigatorios = listOf(edtQtdMesas, edtCouvert, edtServico) +
                if (!modoEdicao) listOf(edtSuprimento) else emptyList()

        inputsObrigatorios.forEach {
            it.addTextChangedListener(object : android.text.TextWatcher {
                override fun beforeTextChanged(
                    s: CharSequence?,
                    start: Int,
                    count: Int,
                    after: Int
                ) {
                }

                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: android.text.Editable?) {
                    validarCampos(
                        btnConfirmar,
                        modoEdicao,
                        edtQtdMesas,
                        edtCouvert,
                        edtServico,
                        edtSuprimento
                    )
                }
            })
        }

        btnConfirmar.isEnabled = false
        btnConfirmar.text = if (modoEdicao) "Atualizar" else "Abrir"

        lifecycleScope.launch {
            val caixaPodeEditarServico = crud.buscarInteiroTabela(
                DBConstantes.TABELA_PREFERENCIAS_SISTEMA,
                DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_CAIXA_PODE_EDITAR_TAXA
            )
            val podeEditarServico = (caixaPodeEditarServico ?: 1) == 1

            if (!podeEditarServico) {
                // Travar edição visual e funcional
                edtServico.isEnabled = false
                edtServico.isFocusable = false
                edtServico.isFocusableInTouchMode = false
                edtServico.isCursorVisible = false

                // Opcional: deixar visual "desabilitado"
                edtServico.alpha = 0.6f
            }

            Iniciar.bsucarEAtualizar(requireContext(), dbOperacoes)
            val linha = Caixa.buscarCaixaAtualCompleto(requireContext())
            linha?.let {
                edtQtdMesas.setText(
                    it[DBConstantes.COLUNA_PREFERENCIAS_CAIXA_MESAS]?.toString() ?: ""
                )
                edtCouvert.setText(
                    ReaisUteis.formatarParaEdicao(
                        it[DBConstantes.COLUNA_PREFERENCIAS_CAIXA_COUVERT]?.toString()
                            ?: "0"
                    )
                )
                edtServico.setText(
                    ReaisUteis.formatarParaEdicao(
                        it[DBConstantes.COLUNA_PREFERENCIAS_CAIXA_COBRAR_TAXA]?.toString() ?: "0"
                    )
                )

                when (it[DBConstantes.COLUNA_PREFERENCIAS_CAIXA_TIPO_ATENDIMENTO]?.toString()) {
                    "mesa" -> radioGrupoAtendimento.check(R.id.rbMesa)
                    "checkin" -> radioGrupoAtendimento.check(R.id.rbCheckin)
                    "balcao" -> radioGrupoAtendimento.check(R.id.rbBalcao)
                }
                when (it[DBConstantes.COLUNA_PREFERENCIAS_CAIXA_TIPO_TURNO]?.toString()) {
                    "cafe" -> radioGrupoTurno.check(R.id.rbCafe)
                    "almoco" -> radioGrupoTurno.check(R.id.rbAlmoco)
                    "jantar" -> radioGrupoTurno.check(R.id.rbJantar)
                }

                validarCampos(
                    btnConfirmar,
                    modoEdicao,
                    edtQtdMesas,
                    edtCouvert,
                    edtServico,
                    edtSuprimento
                )
            }
        }


        btnConfirmar.setOnClickListener {
            btnConfirmar.isEnabled = false

            lifecycleScope.launch {
                val tipoAtendimento = when (radioGrupoAtendimento.checkedRadioButtonId) {
                    R.id.rbMesa -> "mesa"
                    R.id.rbCheckin -> "checkin"
                    R.id.rbBalcao -> "balcao"
                    else -> ""
                }
                val turnoSelecionado = when (radioGrupoTurno.checkedRadioButtonId) {
                    R.id.rbCafe -> "cafe"
                    R.id.rbAlmoco -> "almoco"
                    R.id.rbJantar -> "jantar"
                    else -> ""
                }

                val caixaPost = CaixaPostRequest(
                    mesas = edtQtdMesas.text.toString(),
                    checkinInicial = 1,
                    checkinFinal = 100,
                    suprimento = if (modoEdicao) "0.0" else ReaisUteis.limparMascara(edtSuprimento.text.toString()),
                    cobrarTax = ReaisUteis.limparMascara(edtServico.text.toString()),
                    couvert = ReaisUteis.limparMascara(edtCouvert.text.toString()),
                    tipoAtendimento = tipoAtendimento,
                    tipoTurno = turnoSelecionado
                )

                val resposta = BuscarFormatarDadosApi.abrirOuAtualizarCaixa(
                    requireContext(),
                    caixaPost,
                    modoEdicao
                )

                if (resposta.statusCode == 200 || resposta.statusCode == 201) {
                    Iniciar.bsucarEAtualizar(requireContext(), dbOperacoes)
                    requireActivity().recreate()
                    dismiss()
                } else {
                    btnConfirmar.isEnabled = true
                }
            }
        }

        btnCancelar.setOnClickListener { dismiss() }

        val tituloAbrirCaixa = view.findViewById<TextView>(R.id.tituloAbrirCaixa)
        lifecycleScope.launch {
            val usuario = PermissoesUsuarioUtils.buscarUsuario(crud)
            val nome = usuario?.get("nome")?.toString() ?: "usuário"
            val saudacao = getString(R.string.ol_usuario_vamos_abrir_o_caixa, nome)
            tituloAbrirCaixa.text = saudacao
        }

        return builder.create()
    }

    override fun onStart() {
        super.onStart()
        dialog?.window?.setLayout(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        )
        dialog?.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
    }

    private fun validarCampos(
        btnConfirmar: Button,
        modoEdicao: Boolean,
        edtQtdMesas: EditText,
        edtCouvert: EditText,
        edtServico: EditText,
        edtSuprimento: EditText
    ) {
        val camposPreenchidos = listOf(
            edtQtdMesas.text.toString().isNotBlank(),
            edtCouvert.text.toString().isNotBlank(),
            edtServico.text.toString().isNotBlank()
        ).all { it }

        val suprimentoOk = modoEdicao || edtSuprimento.text.toString().isNotBlank()

        val radioGrupoAtendimento = dialog?.findViewById<RadioGroup>(R.id.radioGrupoAtendimento)
        val radioGrupoTurno = dialog?.findViewById<RadioGroup>(R.id.radioGrupoTurno)

        val tipoAtendimentoSelecionado = (radioGrupoAtendimento?.checkedRadioButtonId ?: -1) != -1
        val turnoSelecionado = (radioGrupoTurno?.checkedRadioButtonId ?: -1) != -1

        btnConfirmar.isEnabled =
            camposPreenchidos && suprimentoOk && tipoAtendimentoSelecionado && turnoSelecionado
    }
}