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
import br.com.vekttor.icomanda.offline.dado.dto.AtualizarPrePagamentoReq
import br.com.vekttor.icomanda.offline.dado.dto.ComandaPostProcessarPagamento
import br.com.vekttor.icomanda.offline.dado.dto.FormaPagamento
import br.com.vekttor.icomanda.offline.adiquirente.dado.FormaPgAdiquirente
import br.com.vekttor.icomanda.offline.adiquirente.servico.impressao.SolicitarImpressao
import br.com.vekttor.icomanda.offline.dado.sqlite.CRUDCompartilhados
import br.com.vekttor.icomanda.offline.dado.sqlite.DBConstantes
import br.com.vekttor.icomanda.offline.dado.sqlite.DBOperacoes
import br.com.vekttor.icomanda.offline.adiquirente.servico.pagamento.PagamentoActivity
import br.com.vekttor.icomanda.offline.dado.api.BuscarFormatarDadosApi
import br.com.vekttor.icomanda.offline.utilitario.TextToasts
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class TipoPagamentoActivity : AppCompatActivity() {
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
    private lateinit var btnDinheiro: Button


    private var codigosFormaPagamento: List<FormaPagamento>? = null
    private var tipoAtendimento: String? = null
    private var valorPagamento: Float = 0f
    private var valorPagamentoPagBank: String? = null
    private var comandaNumero: Int = 0
    private var comandaTipo: String = "mesa"
    private var adiantamento: Boolean = false
    private var codigoPagamentoCredito: String? = null
    private var codigoPagamentoDebito: String? = null
    private var codigoPagamentoPix: String? = null
    private var codigoPagamentoVoucher: String? = null
    private var callerId: String? = null
    private var isProcessing = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_tipo_pagamento)
        inicializarViews()
        configurarValoresIniciais()
        configurarBotoesPagamento()
    }

    private fun inicializarViews() {
        editValorPagamento = findViewById(R.id.editValorPagamento)
        txtValorMaximo = findViewById(R.id.txtValorMaximo)
        btnCredito = findViewById(R.id.btnCredito)
        btnDebito = findViewById(R.id.btnDebito)
        btnPix = findViewById(R.id.btnPix)
        btnVoucher = findViewById(R.id.btnVoucher)
        btnCancelarPag = findViewById(R.id.btnCancelarPag)
        txtAguardandoOpcPagAct = findViewById(R.id.txtAguardandoOpcPagAct)
        progressBarOpcPagaAct = findViewById(R.id.progressBarOpcPagaAct)
        btnDinheiro = findViewById(R.id.btnDinheiro)

    }

    private fun configurarValoresIniciais() {
        crudCompartilhados = CRUDCompartilhados(this)
        dbOperacoes = DBOperacoes(this)
        comandaNumero = intent.getIntExtra("comandaNumero", 0)
        comandaTipo = intent.getStringExtra("comandaTipo")!!
        adiantamento = intent.getBooleanExtra("adiantamento", false)
        val valorMaximo = intent.getFloatExtra("valorMaximo", 0f)

        txtValorMaximo.text = "Valor Máximo R$: ${"%.2f".format(valorMaximo)}"

        if (!adiantamento) {
            editValorPagamento.setText("%.2f".format(valorMaximo).replace('.', ','))
            editValorPagamento.isEnabled = false
            valorPagamento = valorMaximo
        } else {
            val inputMethodManager =
                getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            editValorPagamento.postDelayed({
                editValorPagamento.requestFocus()
                inputMethodManager.showSoftInput(
                    editValorPagamento, InputMethodManager.SHOW_IMPLICIT
                )
            }, 200)
            editValorPagamento.addTextChangedListener(object : TextWatcher {
                private var current = ""
                override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {
                    current = s.toString()
                }

                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

                override fun afterTextChanged(s: Editable?) {
                    if (s.toString() != current) {
                        editValorPagamento.removeTextChangedListener(this)

                        var cleanString = s.toString().replace("[R$,.]".toRegex(), "")

                        if (cleanString.isEmpty()) {

                            valorPagamento = 0f
                            valorPagamentoPagBank = "0"
                            editValorPagamento.setText("")
                            editValorPagamento.addTextChangedListener(this)
                            return
                        }

                        val parsed = cleanString.toFloat() / 100

                        val formatted = "%.2f".format(parsed).replace('.', ',')

                        current = formatted
                        editValorPagamento.setText(formatted)
                        editValorPagamento.setSelection(formatted.length)

                        if (parsed > valorMaximo) {
                            val maxFormatted = "%.2f".format(valorMaximo).replace('.', ',')
                            editValorPagamento.setText(maxFormatted)
                            editValorPagamento.setSelection(maxFormatted.length)
                            valorPagamento = valorMaximo
                        } else {
                            valorPagamento = parsed
                        }

                        valorPagamentoPagBank = (valorPagamento * 100).toInt().toString()


                        editValorPagamento.addTextChangedListener(this)
                    }
                }
            })
        }

        lifecycleScope.launch {
            val podeVerDinheiro = crudCompartilhados.buscarInteiroTabela(
                DBConstantes.TABELA_PREFERENCIAS_SISTEMA_USUARIO,
                DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_USUARIO_PODE_EDITAR_CAIXA
            )

            btnDinheiro.visibility = if (podeVerDinheiro == 1) View.VISIBLE else View.GONE

            tipoAtendimento = buscarTipoAtendimento()
            codigosFormaPagamento = dbOperacoes.buscarFormasPagamento()

            if (codigosFormaPagamento.isNullOrEmpty()) TextToasts
                .long(this@TipoPagamentoActivity, R.string.forma_pag_n_encontrada)
            else {
                configurarBotao(FormaPgAdiquirente.credito, btnCredito) {
                    codigoPagamentoCredito = it
                }
                configurarBotao(FormaPgAdiquirente.debito, btnDebito) { codigoPagamentoDebito = it }
                configurarBotao(FormaPgAdiquirente.pix, btnPix) { codigoPagamentoPix = it }
                configurarBotao(FormaPgAdiquirente.voucher, btnVoucher) {
                    codigoPagamentoVoucher = it
                }
            }
        }
    }

    private fun configurarBotao(codigo: String, botao: Button, onSuccess: (String) -> Unit) {
        val formaPagamento = obterFormaPagamentoPorCodigo(codigo)
        if (formaPagamento != null) {
            onSuccess(formaPagamento.id.toString())
            botao.isEnabled = true
            botao.alpha = 1.0f
        } else {
            botao.isEnabled = false
            botao.alpha = 0.2f
        }
    }

    private fun configurarBotoesPagamento() {
        val listenerPagamento = pagamento@{ tipoPagamento: String, codigoPagamento: String? ->
            if (isProcessing) return@pagamento
            if (valorPagamento <= 0f) {
                TextToasts.short(this@TipoPagamentoActivity, R.string.valor_zerado)
                return@pagamento
            }

            isProcessing = true
            visualizarEsconderBotoesProgresso(true)

            lifecycleScope.launch {
                try {
                    val uuid = java.util.UUID.randomUUID().toString()
                    callerId = "$comandaNumero@$uuid"

                    if (tipoPagamento == "cash") {
                        val registrarPagamentoResposta = BuscarFormatarDadosApi.criarPrePagamento(
                            this@TipoPagamentoActivity, comandaNumero,
                            ComandaPostProcessarPagamento(
                                vlr = valorPagamento,
                                formaId = 651,
                                tBand = "DINHEIRO",
                                clienteFornecedorId = "0",
                                desconto = "0",
                                pagoTroco = "0",
                                callerId = callerId!!
                            )
                        )

                        registrarPagamentoResposta.dados?.let { dados ->
                            dbOperacoes.deletarTodosDadosTabelas(listOf(DBConstantes.TABELA_PRE_PAGAMENTO))
                            DBOperacoes(this@TipoPagamentoActivity).inserirPrePagamentoSqlite(
                                dados.prePagamentoId, comandaNumero, if (adiantamento) 1 else 0
                            )

                            val respostaAtualizacao = try {
                                val resposta =  BuscarFormatarDadosApi.atualizarPrePagamento(
                                    this@TipoPagamentoActivity,
                                    dados.prePagamentoId,
                                    "0",
                                    AtualizarPrePagamentoReq(
                                        "DINHEIRO",
                                        "1",
                                        "PAGAMENTO EM DINHEIRO"
                                    )
                                )



                                val urls = extrairUrlsDeImpressao(resposta.dados) ?: emptyList()

                                if (urls.isNotEmpty()) {
                                    withContext(Dispatchers.IO) {
                                        baixarEImprimirUrlsDeProducao(urls)
                                    }
                                } else {

                                }

                            } catch (e: Exception) {
                                e.printStackTrace()
                                null
                            }

                            if (respostaAtualizacao != null) {
                                val duracao=2500L

                                lifecycleScope.launch {
                                    delay(duracao)
                                    startActivity(Intent(this@TipoPagamentoActivity, HomeActivity::class.java))
                                    finish()
                                }

                            } else {
                                TextToasts.long(
                                    this@TipoPagamentoActivity,
                                    R.string.erro_ao_enviar_pag_api
                                )
                            }
                        }
                    } else {
                        // 🔸 Cartão/Pix/Voucher: fluxo anterior com PRÉ-PAGAMENTO
                        val registrarPagamentoResposta = BuscarFormatarDadosApi.criarPrePagamento(
                            this@TipoPagamentoActivity, comandaNumero,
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
                            DBOperacoes(this@TipoPagamentoActivity).inserirPrePagamentoSqlite(
                                dados.prePagamentoId, comandaNumero, if (adiantamento) 1 else 0
                            )
                            val valorStr = valorPagamento.toString()
                            val partes =
                                valorStr.split("\\.".toRegex()).dropLastWhile { it.isEmpty() }
                                    .toTypedArray()
                            val parteInteira = partes[0]
                            val parteDecimal = if (partes.size > 1) partes[1] else ""

                            val valorPagamentoStone = when (parteDecimal.length) {
                                1 -> parteInteira + parteDecimal + "0"
                                2 -> parteInteira + parteDecimal
                                else -> parteInteira + "00"
                            }
                            val intentStone = Intent(
                                this@TipoPagamentoActivity, PagamentoActivity::class.java
                            )

                            intentStone.putExtra("prePagamentoId", dados.prePagamentoId.toString())
                            intentStone.putExtra("comandaNumero", comandaNumero.toString())
                            intentStone.putExtra("comandaTipo", comandaTipo)
                            intentStone.putExtra("valorPagamento", valorPagamentoStone)
                            intentStone.putExtra("valorPagamentoPagBank", valorPagamentoPagBank)
                            intentStone.putExtra("adiantamento", adiantamento)
                            intentStone.putExtra("tipoAtendimento", tipoAtendimento)
                            intentStone.putExtra("tipoPagamento", tipoPagamento)
                            intentStone.putExtra("callerId", callerId)
                            startActivity(intentStone)
                            finish()
                        } ?: run {
                            TextToasts.long(
                                this@TipoPagamentoActivity,
                                R.string.erro_ao_enviar_pag_api
                            )
                        }
                    }

                } finally {
                    // reativa UI somente se ainda na tela
                    if (!isFinishing) {
                        visualizarEsconderBotoesProgresso(false)
                        isProcessing = false
                    }
                }
            }
        }

        btnCredito.setOnClickListener { listenerPagamento("credit", codigoPagamentoCredito) }
        btnDebito.setOnClickListener { listenerPagamento("debit", codigoPagamentoDebito) }
        btnPix.setOnClickListener { listenerPagamento("pix", codigoPagamentoPix) }
        btnVoucher.setOnClickListener { listenerPagamento("voucher", codigoPagamentoVoucher) }
        btnDinheiro.setOnClickListener {
            listenerPagamento(
                "cash",
                "651"
            )
        } // se tiver ID real de dinheiro, usa ele aqui
    }


    private fun visualizarEsconderBotoesProgresso(ativo: Boolean) {
        val visBotoes = if (ativo) View.GONE else View.VISIBLE
        val visProg = if (ativo) View.VISIBLE else View.GONE

        // inclui DINHEIRO e CANCELAR pra evitar reentrada
        listOf(btnCredito, btnDebito, btnPix, btnVoucher, btnDinheiro, btnCancelarPag)
            .forEach { it.visibility = visBotoes }

        progressBarOpcPagaAct.visibility = visProg
        txtAguardandoOpcPagAct.visibility = visProg
    }

    private suspend fun buscarTipoAtendimento(): String? {
        return crudCompartilhados.buscarStringTabela(
            DBConstantes.TABELA_PREFERENCIAS_CAIXA,
            DBConstantes.COLUNA_PREFERENCIAS_CAIXA_TIPO_ATENDIMENTO
        )
    }

    private fun obterFormaPagamentoPorCodigo(codigo: String): FormaPagamento? {
        return codigosFormaPagamento?.find { formaPagamento ->
            formaPagamento.integracaoIntegradora.codigo.trim()
                .equals(codigo.trim(), ignoreCase = true)
        }
    }

    private suspend fun baixarEImprimirUrlsDeProducao(urls: List<String>?) {
        if (urls.isNullOrEmpty()) return

        for (url in urls) {
            try {
                val imagem = BuscarFormatarDadosApi.baixarImagemProtegida(this@TipoPagamentoActivity, url)
                imagem?.let {
                    SolicitarImpressao.imprimirImagem(this@TipoPagamentoActivity, it, "0", "retornostone")
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun extrairUrlsDeImpressao(body: Any?): List<String>? {
        try {
            when (body) {
                is JsonObject -> {
                    val dados = body.getAsJsonObject("dados")
                    val alvo: JsonElement? = when {
                        dados?.has("impressoes") == true -> dados.get("impressoes")
                        body.has("impressoes") -> body.get("impressoes")
                        else -> null
                    }
                    if (alvo != null && alvo.isJsonArray) {
                        return alvo.asJsonArray.mapNotNull { el ->
                            if (el.isJsonPrimitive && el.asJsonPrimitive.isString) el.asString else null
                        }
                    }
                }
            }
        } catch (_: Exception) { }
        return null
    }


}