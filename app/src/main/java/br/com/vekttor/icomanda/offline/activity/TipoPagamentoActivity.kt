package br.com.vekttor.icomanda.offline.activity

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import br.com.vekttor.icomanda.offline.R
import br.com.vekttor.icomanda.offline.adiquirente.servico.pagamento.PagamentoActivity
import br.com.vekttor.icomanda.offline.dado.api.BuscarFormatarDadosApi
import br.com.vekttor.icomanda.offline.dado.dto.ComandaPostProcessarPagamento
import br.com.vekttor.icomanda.offline.dado.dto.FormaPagamento
import br.com.vekttor.icomanda.offline.dado.sqlite.CRUDCompartilhados
import br.com.vekttor.icomanda.offline.dado.sqlite.DBConstantes
import br.com.vekttor.icomanda.offline.dado.sqlite.DBOperacoes
import br.com.vekttor.icomanda.offline.utilitario.TextToasts
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.toString

class TipoPagamentoActivity : AppCompatActivity() {
    // Variáveis de banco de dados e UI
    private lateinit var dbOperacoes: DBOperacoes
    private lateinit var crudCompartilhados: CRUDCompartilhados
    private lateinit var editValorPagamento: EditText
    private lateinit var txtValorMaximo: TextView
    private lateinit var btnCredito: Button
    private lateinit var btnDebito: Button
    private lateinit var btnPix: Button
    private lateinit var btnVoucher: Button
    private lateinit var btnCancelarPag: Button
    private lateinit var txtAguardandoOpcPagAct: TextView
    private lateinit var progressBarOpcPagaAct: ProgressBar

    // Variáveis de controle
    private var codigosFormaPagamento: List<FormaPagamento>? = null
    private var tipoAtendimento: String? = null
    private var valorPagamento: Float = 0f
    private var valorPagamentoGetNet: String? = null
    private var comandaCodigo: Int = 0
    private var comandaTipo: String = "mesa"
    private var adiantamento: Boolean = false
    private var codigoPagamentoCredito: String? = null
    private var codigoPagamentoDebito: String? = null
    private var codigoPagamentoPix: String? = null
    private var codigoPagamentoVoucher: String? = null
    private var callerId: String? = null

    // Função principal da Activity
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_tipo_pagamento)

        inicializarViews() // Referencia os elementos de layout
        configurarValoresIniciais() // Prepara variáveis e dados
        configurarBotoesPagamento() // Define ações dos botões
    }

    /**
     * Referencia todos os elementos da interface gráfica (XML)
     */
    private fun inicializarViews() {
        editValorPagamento = findViewById(R.id.editValorPagamento)
        txtValorMaximo = findViewById(R.id.txtValorMaximo)
        btnCredito = findViewById(R.id.btnCredito)
        btnDebito = findViewById(R.id.btnDebito)
        btnPix = findViewById(R.id.btnPix)
        btnVoucher = findViewById(R.id.btnvoucher)
        btnCancelarPag = findViewById(R.id.btnCancelarPag)
        txtAguardandoOpcPagAct = findViewById(R.id.txtAguardandoOpcPagAct)
        progressBarOpcPagaAct = findViewById(R.id.progressBarOpcPagaAct)
    }

    /**
     * Configura valores iniciais com base no que foi passado por Intent
     * e também busca dados do banco SQLite
     */
    private fun configurarValoresIniciais() {
        crudCompartilhados = CRUDCompartilhados(this)
        dbOperacoes = DBOperacoes(this)

        // Recupera dados da Intent
        comandaCodigo = intent.getIntExtra("comandaCodigo", 0)
        comandaTipo = intent.getStringExtra("comandaTipo")!!
        adiantamento = intent.getBooleanExtra("adiantamento", false)
        val valorMaximo = intent.getFloatExtra("valorMaximo", 0f)

        // Exibe o valor máximo permitido
        txtValorMaximo.text = "Valor Máximo R$: ${"%.2f".format(valorMaximo)}"

        // Se não for adiantamento, valor é fixo e não editável
        if (!adiantamento) {
            editValorPagamento.setText(valorMaximo.toString())
            editValorPagamento.isEnabled = false
            valorPagamento = valorMaximo
        } else {
            // Mostra teclado e escuta alterações no campo de valor
            val inputMethodManager =
                getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            editValorPagamento.postDelayed({
                editValorPagamento.requestFocus()
                inputMethodManager.showSoftInput(
                    editValorPagamento, InputMethodManager.SHOW_IMPLICIT
                )
            }, 200)

            // Listener para validar e ajustar valor digitado
            editValorPagamento.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?,start: Int,count: Int,after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    var valorDigitado = s.toString().replace(",", ".")

                    if (valorDigitado.isEmpty()) {
                        valorPagamento = 0f
                        valorPagamentoGetNet = "0"
                        return
                    }

                    val regex = """^(\d+)(\.\d{0,2})?""".toRegex()
                    val matchResult = regex.find(valorDigitado)

                    if (matchResult != null) {
                        valorDigitado = matchResult.value
                    }

                    val valorFloat = valorDigitado.toFloatOrNull() ?: 0f

                    // Impede valor maior que o permitido
                    if (valorFloat > valorMaximo) {
                        editValorPagamento.setText("%.2f".format(valorMaximo))
                        editValorPagamento.setSelection(editValorPagamento.text.length)
                    } else {
                        valorPagamento = valorFloat
                        val valorFormatado = "%.2f".format(valorPagamento)
                        valorPagamentoGetNet = valorFormatado.replace(",", "").replace(".", "")
                    }
                }
            })
        }

        // Busca tipo de atendimento e formas de pagamento disponíveis
        lifecycleScope.launch {
            tipoAtendimento = buscarTipoAtendimento()
            codigosFormaPagamento = dbOperacoes.buscarFormasPagamento()

            if (codigosFormaPagamento.isNullOrEmpty()) {
                TextToasts.long(this@TipoPagamentoActivity, R.string.forma_pag_n_encontrada)
            } else {
                // Ativa botões conforme formas disponíveis
                configurarBotao("11", btnCredito) { codigoPagamentoCredito = it }
                configurarBotao("02", btnDebito) { codigoPagamentoDebito = it }
                configurarBotao("01", btnPix) { codigoPagamentoPix = it }
                configurarBotao("03", btnVoucher) { codigoPagamentoVoucher = it }
            }
        }
    }

    /**
     * Ativa ou desativa botão conforme a forma de pagamento estiver disponível
     */
    private fun configurarBotao(codigo: String, botao: Button, onSuccess: (String) -> Unit) {
        val formaPagamento = obterFormaPagamentoPorCodigo(codigo)
        if (formaPagamento != null) {
            onSuccess(formaPagamento.id.toString())
            botao.isEnabled = true
            botao.alpha = 1.0f
        } else {
            botao.isEnabled = false
            botao.alpha = 0.5f
        }
    }

    /**
     * Define os listeners dos botões de pagamento (Crédito, Débito, Pix, Voucher)
     */
    private fun configurarBotoesPagamento() {
        val listenerPagamento = { tipoPagamento: String, codigoPagamento: String? ->
            if (valorPagamento > 0) {
                visualizarEsconderBotoesProgresso(true)
                lifecycleScope.launch {
                    // Gera identificador único para o pagamento
                    val uuid = java.util.UUID.randomUUID().toString()
                    callerId = "$comandaCodigo@$uuid"

                    // Envia pagamento para API
                    val registrarPagamentoResposta = BuscarFormatarDadosApi.criarPrePagamento(
                        this@TipoPagamentoActivity, comandaCodigo,
                        ComandaPostProcessarPagamento(
                            vlr = valorPagamento,
                            formaId = codigoPagamento!!.toInt(),
                            tBand = "Aguardar Adiquirente",
                            clienteFornecedorId = "0",
                            desconto = "0",
                            pagoTroco = "0",
                            callerId = callerId!!
                        )
                    )

                    registrarPagamentoResposta.dados?.let { dados ->
                        // Salva localmente o ID do pré-pagamento
                        DBOperacoes(this@TipoPagamentoActivity).inserirPrePagamentoSqlite(
                            dados.prePagamentoId, comandaCodigo
                        )

                        //Navega para a tela de pagamento da GetNet
                        val intentGetNet = Intent(
                            this@TipoPagamentoActivity, PagamentoActivity::class.java
                        )
                        intentGetNet.putExtra("prePagamentoId", dados.prePagamentoId)
                        intentGetNet.putExtra("comandaCodigo", comandaCodigo)
                        intentGetNet.putExtra("comandaTipo", comandaTipo)
                        intentGetNet.putExtra("valorPagamento", valorPagamento)
                        intentGetNet.putExtra("valorPagamentoGetNet", valorPagamentoGetNet)
                        intentGetNet.putExtra("adiantamento", adiantamento)
                        intentGetNet.putExtra("tipoAtendimento", tipoAtendimento)
                        intentGetNet.putExtra("tipoPagamento", tipoPagamento)
                        intentGetNet.putExtra("callerId", callerId)
                        startActivity(intentGetNet)

                        delay(2000)
                        visualizarEsconderBotoesProgresso(false)
                    } ?: run {
                        TextToasts.long(
                            this@TipoPagamentoActivity, R.string.erro_ao_enviar_pag_api
                        )
                    }
                }
            } else {
                TextToasts.short(this@TipoPagamentoActivity, R.string.valor_zerado)
            }
        }

        // Atribui o listener para cada botão
        btnCredito.setOnClickListener { listenerPagamento("credit", codigoPagamentoCredito) }
        btnDebito.setOnClickListener { listenerPagamento("debit", codigoPagamentoDebito) }
        btnPix.setOnClickListener { listenerPagamento("pix", codigoPagamentoPix) }
        btnVoucher.setOnClickListener { listenerPagamento("voucher", codigoPagamentoVoucher) }
    }

    /**
     * Busca o tipo de atendimento salvo nas preferências do sistema
     */
    private suspend fun buscarTipoAtendimento(): String? {
        return crudCompartilhados.buscarStringTabela(
            DBConstantes.TABELA_PREFERENCIAS_SISTEMA,
            DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_TIPO_ATENDIMENTO
        )
    }

    /**
     * Localiza uma forma de pagamento pelo código de integração
     */
    private fun obterFormaPagamentoPorCodigo(codigo: String): FormaPagamento? {
        return codigosFormaPagamento?.find { formaPagamento ->
            formaPagamento.integracaoIntegradora.codigo.trim()
                .equals(codigo.trim(), ignoreCase = true)
        }
    }

    /**
     * Alterna entre exibir botões de pagamento ou o progress bar
     */
    private fun visualizarEsconderBotoesProgresso(ativo: Boolean) {
        val visibilidadeBotoes = if (ativo) View.GONE else View.VISIBLE
        val visibilidadeProgresso = if (ativo) View.VISIBLE else View.GONE

        listOf(btnCredito, btnDebito, btnPix, btnVoucher)
            .forEach { it.visibility = visibilidadeBotoes }

        progressBarOpcPagaAct.visibility = visibilidadeProgresso
    }
}