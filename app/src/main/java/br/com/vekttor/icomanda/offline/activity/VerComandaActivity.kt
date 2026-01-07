package br.com.vekttor.icomanda.offline.activity

import android.app.Dialog
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.InputFilter
import android.text.TextWatcher
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.annotation.RequiresApi
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import br.com.vekttor.icomanda.offline.R
import br.com.vekttor.icomanda.offline.adaptador.AdaptadorComandaItem
import br.com.vekttor.icomanda.offline.adaptador.AdaptadorMesaModal
import br.com.vekttor.icomanda.offline.adiquirente.servico.impressao.SolicitarImpressao
import br.com.vekttor.icomanda.offline.dado.dto.ComandaPostPut
import br.com.vekttor.icomanda.offline.utilitario.ValoresUteis
import br.com.vekttor.icomanda.offline.dado.dto.ComandaResposta
import br.com.vekttor.icomanda.offline.dado.dto.FormaPagamento
import br.com.vekttor.icomanda.offline.dado.dto.PrePagamentoData
import br.com.vekttor.icomanda.offline.dado.dto.TaxaDescontoRequest
import br.com.vekttor.icomanda.offline.dado.sqlite.CRUDCompartilhados
import br.com.vekttor.icomanda.offline.dado.sqlite.DBConstantes
import br.com.vekttor.icomanda.offline.dado.sqlite.DBOperacoes
import br.com.vekttor.icomanda.offline.fragmento.DialogConfirmarReimpressao
import br.com.vekttor.icomanda.offline.fragmento.DialogPessoasNaMesa
import br.com.vekttor.icomanda.offline.fragmento.DialogPagamentoPendente
import br.com.vekttor.icomanda.offline.modelo.Mesa
import br.com.vekttor.icomanda.offline.dado.dto.TransferirComandaRequest
import br.com.vekttor.icomanda.offline.dado.api.BuscarFormatarDadosApi
import br.com.vekttor.icomanda.offline.dado.api.ClienteRetrofit
import br.com.vekttor.icomanda.offline.utilitario.RequisitarTokenAutenticacao
import br.com.vekttor.icomanda.offline.utilitario.TextToasts
import com.google.android.material.button.MaterialButton
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.math.BigDecimal
import java.math.RoundingMode
import java.util.regex.Pattern
import kotlin.coroutines.resume

class VerComandaActivity : AppCompatActivity() {
    private lateinit var crudCompartilhados: CRUDCompartilhados
    private lateinit var txtTableCounterViewAccAct: TextView
    private lateinit var txtClientNameInOrder: TextView
    private lateinit var txtObsInOrderSeted: TextView
    private lateinit var recyclerViewItensInOrderView: RecyclerView
    private lateinit var btnPrePagamentosDiag: Button
    private lateinit var progressBarViewAccountAct: ProgressBar
    private lateinit var txtNotLaunchersInOrder: TextView
    private lateinit var btnImprimirComanda: Button
    private lateinit var btnModalPagamento: Button
    private lateinit var modoAtendimento: String
    private lateinit var btnTransferir: Button
    private lateinit var btnCancelarComanda: Button
    private lateinit var btnInfo: Button

    private var comandaBuscada: ComandaResposta? = null
    private var mesaFloat: Float? = null
    private var sequencia: Int? = null
    private var comandaNumero: Int? = null
    private var comandaTipo: String = "mesa"
    private var logoBitmap: Bitmap? = null
    private var pediuConta: Boolean = false
    private var ultimaComanda: Int = 0

    @RequiresApi(Build.VERSION_CODES.M)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ver_comanda)
        initializeViews()

        crudCompartilhados = CRUDCompartilhados(this)

        verificarPermissoesTransferirMesa()
        verificarPermissoesCancelarComanda()



        val comandaExtra = intent.getStringArrayExtra("comandaExtra")
        pediuConta = intent.getBooleanExtra("pediuConta", false)
        comandaNumero = intent.getIntExtra("comandaNumero", ultimaComanda)



        if (!comandaExtra.isNullOrEmpty()) {
            val mesaComNomeCliente = comandaExtra[0]
            val numeroMesa = mesaComNomeCliente.split(" ")[0]
            mesaFloat = ValoresUteis.extrairFloatDaString(mesaComNomeCliente)
            sequencia = comandaExtra[1].toInt()
            comandaNumero = comandaExtra[2].toInt()
            lifecycleScope.launch {
                buscarComanda()
                buscarModoAtendimento()
                renderizarComanda()
                consultarPagamento()
                when (comandaBuscada?.comanda?.tipoComanda) {
                    "checkin" -> txtTableCounterViewAccAct.text = "Checkin: $numeroMesa"
                    "balcao" -> txtTableCounterViewAccAct.text = "Balcão: $sequencia"
                    else -> txtTableCounterViewAccAct.text = "Mesa: $numeroMesa"
                }
            }
        }

        btnImprimirComanda.setOnClickListener {
            val activity = this@VerComandaActivity

            fun acaoImprimir() {
                lifecycleScope.launch {
                    val podeContinuar = verificarExigirPessoasNaMesa()
                    if (!podeContinuar) {
                        return@launch
                    }

                    try {
                        val numero = comandaNumero
                        if (numero != null && numero > 0) {

                            SolicitarImpressao.verificarPermissoesEImprimir(activity) { context ->
                                lifecycleScope.launch {
                                    SolicitarImpressao.imprimirImagemConferenciaPorComandaId(context, numero)
                                }
                            }

                            if (!pediuConta) {
                                val serviceRetrofit = ClienteRetrofit.create(activity)
                                val respostaImprimir = serviceRetrofit.solicitarConferencia(numero)

                                if (respostaImprimir.code() == 200) {
                                    TextToasts.short(activity, R.string.imprimindo)
                                } else {
                                    TextToasts.long(activity, R.string.erro_ao_imprimir)
                                }
                            }
                        }
                    } catch (e: Exception) {
                        TextToasts.long(activity, R.string.erro_ao_imprimir)
                    }
                }
            }

            if (pediuConta) {
                DialogConfirmarReimpressao.mostrar(activity, true) {
                    acaoImprimir()
                }
            } else {
                pediuConta = true
                acaoImprimir()
            }
        }



        btnTransferir.setOnClickListener {
            abrirDialogTransferirMesas()
        }

        btnCancelarComanda.setOnClickListener {
            mostrarDialogCancelarComanda()
        }

        btnInfo.setOnClickListener {
            verificarPermissoesMudarServico()
        }
    }



    override fun onResume() {
        super.onResume()
        lifecycleScope.launch {
            if (comandaNumero == null || comandaNumero!! <= 0) {
                comandaNumero = crudCompartilhados.buscarStringTabela(
                    tabela = DBConstantes.TABELA_SESSAO,
                    coluna = DBConstantes.COLUNA_SESSAO_ULTIMA_COMANDA_CARREGADA,
                )?.toIntOrNull() ?: 0
                Log.e("deee", comandaNumero.toString())
            }
            initializeViews()
            buscarComanda()
            buscarModoAtendimento()
            renderizarComanda()
            atualizarHeaderComanda()
            consultarPagamento()
        }
    }

    private fun initializeViews() {
        txtNotLaunchersInOrder = findViewById(R.id.txtNotLaunchersInOrder)
        txtTableCounterViewAccAct = findViewById(R.id.txtTableCounterViewAccAct)
        txtClientNameInOrder = findViewById(R.id.txtClientNameInOrder)
        txtObsInOrderSeted = findViewById(R.id.txtObsInOrderSeted)
        recyclerViewItensInOrderView = findViewById(R.id.recyclerViewItensInOrderView)
        btnPrePagamentosDiag = findViewById(R.id.btnPrePagamentosDiag)
        progressBarViewAccountAct = findViewById(R.id.progressBarVerComanda)
        btnImprimirComanda = findViewById(R.id.btnPrintViewAccountAct)
        btnModalPagamento = findViewById(R.id.btnModalPagamento)
        btnTransferir = findViewById(R.id.btnTransferirMesa)
        btnCancelarComanda = findViewById(R.id.btnCancelarComanda)
        btnInfo = findViewById(R.id.btnInfo)
    }

    private suspend fun verificarExigirPessoasNaMesa(): Boolean {
        val pessoasNaMesa = crudCompartilhados.buscarStringTabela(
            DBConstantes.TABELA_PREFERENCIAS_SISTEMA,
            DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_PESSOAS_MESA
        ) ?: "0"

        val autorizaPessoasMesa = crudCompartilhados.buscarStringTabela(
            DBConstantes.TABELA_PREFERENCIAS_SISTEMA,
            DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_AUTORIZA_QUANTIDADE_MESA
        )?.toIntOrNull() ?: 1


        return if ((pessoasNaMesa == "2" || pessoasNaMesa == "4") && autorizaPessoasMesa != 1 && comandaTipo == "mesa") {
            suspendCancellableCoroutine { continuation ->
                val dialog = DialogPessoasNaMesa(
                    onConfirm = { quantidade ->
                        lifecycleScope.launch {
                            if (quantidade > 0) {
                                val atualizou = atualizarComanda(
                                    comandaNumero,
                                    ComandaPostPut(
                                        null, null, null,
                                        null, quantidade, null, emptyList()
                                    )
                                )
                                if (atualizou) {
                                    buscarComanda()
                                    continuation.resume(true)
                                } else {
                                    TextToasts.short(
                                        this@VerComandaActivity,
                                        R.string.impossivel_atualizar
                                    )
                                    continuation.resume(false)
                                }
                            }
                        }
                        //continuation.resume(true)
                    },
                    exibirBotaoCancelar = (pessoasNaMesa == "4"),
                    onCancel = {
                        if (continuation.isActive) continuation.resume(true)
                    }
                )

                dialog.show(supportFragmentManager, "DialogPessoasNaMesa")
            }
        } else true
    }

    private suspend fun buscarComanda() {
        val respostaComanda = BuscarFormatarDadosApi.buscarComanda(this, comandaNumero!!)
        comandaBuscada = respostaComanda.dados
        validarStatusComandaOuVoltar()
    }

    private suspend fun atualizarComanda(
        comandaNumero: Int?,
        comandaPut: ComandaPostPut
    ): Boolean {
        if (comandaNumero == null || comandaNumero <= 0) return false

        val servicoRetrofit = ClienteRetrofit.create(this@VerComandaActivity)
        val respostaAtualizacao = servicoRetrofit.atualizarComanda(comandaNumero, comandaPut)

        return respostaAtualizacao.code() == 200
    }

    private suspend fun consultarPagamento() {
        val respostaPrePagamento = BuscarFormatarDadosApi.buscarPrePagamento(
            this, comandaNumero?:0
        )

        if (respostaPrePagamento.statusCode == 200) {
            val listaPrePagamentos = respostaPrePagamento.dados?.data.orEmpty()

            if (listaPrePagamentos.isNotEmpty()) {
                btnPrePagamentosDiag.visibility = View.VISIBLE

                btnPrePagamentosDiag.setOnClickListener {
                    lifecycleScope.launch {
                        val formasPagamentoBuscadas = buscarFormasPagamentoDB()

                        val dialog = DialogPagamentoPendente(
                            listaPrePagamentos,
                            formasPagamentoBuscadas
                        ) { prePagamento ->
                            if (prePagamento.callerId.isNullOrBlank()) {
                                TextToasts.long(
                                    this@VerComandaActivity, R.string.sem_caller_id
                                )
                            } else processarPagamento(prePagamento)
                        }
                        dialog.show(supportFragmentManager, "DialogPrePagamentos")
                    }
                }
            }
        }
    }

    private fun processarPagamento(prePagamento: PrePagamentoData) {
        TextToasts.short(this, R.string.aguarde)
//        val intentConsultaPagamento = Intent(
//            this, ConsultaPagamentoGetNet::class.java
//        ).apply {
//            putExtra("comandaNumero", comandaNumero)
//            putExtra("prePagamentoId", prePagamento.id)
//            putExtra("callerId", prePagamento.callerId)
//        }
//        startActivity(intentConsultaPagamento)
    }

    private suspend fun buscarModoAtendimento() {
        modoAtendimento = crudCompartilhados.buscarStringTabela(
            DBConstantes.TABELA_PREFERENCIAS_SISTEMA,
            DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_MODO_ATENDIMENTO
        ) ?: "mesa"
    }

    private suspend fun buscarFormasPagamentoDB(): List<FormaPagamento> {
        return DBOperacoes(this).buscarFormasPagamento()
    }

    private suspend fun renderizarComanda() {
        comandaBuscada?.let {

            val total = comandaBuscada!!.comanda.total
            btnModalPagamento.text = "Pagar R$ ${"%.2f".format(total)}"

            comandaTipo = comandaBuscada!!.comanda.tipoComanda

            if (comandaTipo == "balcao") {
                btnImprimirComanda.isEnabled = false
                btnImprimirComanda.alpha = 0.2f
            }

            btnModalPagamento.run {
                isEnabled = total > 0
                alpha = if (total > 0) 1f else 0.2f
                setOnClickListener {
                    lifecycleScope.launch {
                        if (!pediuConta) {
                            val podeContinuar = verificarExigirPessoasNaMesa()
                            if (!podeContinuar) return@launch
                        }
                        if (modoAtendimento == "frente") {
                            val intentOpcoesPagamento =
                                Intent(
                                    this@VerComandaActivity,
                                    TipoPagamentoActivity::class.java
                                ).apply {
                                    putExtra("valorMaximo", total)
                                    putExtra(
                                        "comandaNumero",
                                        comandaNumero
                                    )
                                    putExtra(
                                        "comandaTipo",
                                        comandaTipo
                                    )
                                }
                            startActivity(intentOpcoesPagamento)
                        } else {
                            processarDialogPagamento(total)
                        }
                    }
                }
            }


            progressBarViewAccountAct.visibility = View.GONE

            val listaDeItens = comandaBuscada!!.comanda.itens
            val AdaptadorComandaItem = AdaptadorComandaItem(listaDeItens)
            AdaptadorComandaItem.definirOuvinteClique(object :
                AdaptadorComandaItem.OuvinteCliqueItem {

                override fun aoClicarItem(itemId: Int) {
                    progressBarViewAccountAct.visibility = View.VISIBLE

                    lifecycleScope.launch {
                        try {
                            val detalheItem = withContext(Dispatchers.IO) {
                                BuscarFormatarDadosApi.buscarItemDetalhes(
                                    this@VerComandaActivity,
                                    itemId
                                )
                            }

                            withContext(Dispatchers.Main) {
                                progressBarViewAccountAct.visibility = View.GONE

                                val dialogTexto = if (detalheItem.dados == null) {
                                    "Sem detalhes para esse lançamento"
                                } else {
                                    "lançado há ${detalheItem.dados.data.tempoDecorrido}\n\n" +
                                            "por: ${detalheItem.dados.data.usuario.nome}\n\n" +
                                            "Observações: '${detalheItem.dados.data.obs}'"
                                }

                                AlertDialog.Builder(this@VerComandaActivity)
                                    .setMessage(dialogTexto)
                                    .setPositiveButton("OK", null)
                                    .show()
                            }
                        } catch (e: Exception) {
                            e.printStackTrace()
                            withContext(Dispatchers.Main) {
                                progressBarViewAccountAct.visibility = View.GONE
                                TextToasts.long(
                                    this@VerComandaActivity,
                                    R.string.erro_buscar_detalhes
                                )
                            }
                        }
                    }
                }
            })

            recyclerViewItensInOrderView.apply {
                layoutManager = LinearLayoutManager(this@VerComandaActivity)
                setHasFixedSize(true)
                adapter = AdaptadorComandaItem
            }

        } ?: run {
            progressBarViewAccountAct.visibility = View.GONE
            txtNotLaunchersInOrder.visibility = View.VISIBLE
        }
    }

    private fun processarDialogPagamento(valorTotal: Float) {
        val view = LayoutInflater.from(this).inflate(R.layout.dialog_pagar_adiantar, null)
        val tvValorTotal = view.findViewById<TextView>(R.id.tvValorTotal)
        val btnPagar = view.findViewById<Button>(R.id.btnPagar)
        val btnAdiantar = view.findViewById<Button>(R.id.btnAdiantar)

        tvValorTotal.text = "Valor Total: R$ %.2f".format(valorTotal)

        val dialog = AlertDialog.Builder(this)
            .setView(view)
            .create()

        btnPagar.setOnClickListener {
            val intentOpcoesPagamento = Intent(this, TipoPagamentoActivity::class.java).apply {
                putExtra("valorMaximo", valorTotal)
                putExtra("comandaNumero", comandaNumero)
                putExtra("comandaTipo", comandaTipo)
            }
            startActivity(intentOpcoesPagamento)
            dialog.dismiss()
        }

        if (modoAtendimento != "frente") {
            btnAdiantar.setOnClickListener {
                val intentOpcoesPagamento =
                    Intent(this, TipoPagamentoActivity::class.java).apply {
                        putExtra("valorMaximo", valorTotal)
                        putExtra("adiantamento", true)
                        putExtra("comandaNumero", comandaNumero)
                        putExtra("comandaTipo", comandaTipo)
                    }
                startActivity(intentOpcoesPagamento)
                dialog.dismiss()
            }
        } else {
            btnAdiantar.visibility = View.GONE
        }

        dialog.show()
    }


    private fun validarStatusComandaOuVoltar() {
        if (comandaBuscada?.comanda?.status != 0) {
            TextToasts.short(this, R.string.comanda_indisponivel)
            startActivity(Intent(this, HomeActivity::class.java))
            finish()
        }
    }

    private fun verificarPermissoesTransferirMesa() {
        lifecycleScope.launch {
            var temPermissao = false
            try {
                val servico = ClienteRetrofit.create(this@VerComandaActivity)
                val resposta = servico.iniciar()

                if (resposta.isSuccessful) {
                    val corpo = resposta.body()
                    val jsonObject = JsonParser.parseString(corpo.toString()).asJsonObject

                    val configUsuarioJson = jsonObject.getAsJsonObject("usuario")
                    val transferirComanda = configUsuarioJson.get("transferencias").asString

                    val configNecessaria = transferirComanda.toIntOrNull()
                    if (configNecessaria == 1) {
                        temPermissao = true
                    }
                }
            } catch (e: Exception) {
                Toast.makeText(
                    this@VerComandaActivity,
                    "Falha ao buscar permissão de transferência: ${e.message}",
                    Toast.LENGTH_SHORT
                ).show()
            }
            withContext(Dispatchers.Main) {
                if (temPermissao) {
                    btnTransferir.isEnabled = true
                    btnTransferir.alpha = 1.0f
                } else {
                    btnTransferir.isEnabled = false
                    btnTransferir.alpha = 0.5f

                    btnTransferir.setOnClickListener {
                        Toast.makeText(
                            this@VerComandaActivity,
                            "O usuário não tem permissão para transferir comandas",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }
    }

    fun abrirDialogTransferirMesas() {
        lifecycleScope.launch {
            val numeroMesasStr = crudCompartilhados.buscarStringTabela(
                DBConstantes.TABELA_PREFERENCIAS_CAIXA,
                DBConstantes.COLUNA_PREFERENCIAS_CAIXA_MESAS
            )

            val numeroMesas = numeroMesasStr?.toIntOrNull() ?: 0
            val listaMesas = (1..numeroMesas).map { Mesa(it, it.toString()) }

            withContext(Dispatchers.Main) {
                mostrarDialogTransferir(listaMesas)
            }
        }
    }

    private fun mostrarDialogTransferir(listaMesas: List<Mesa>) {
        val dialogo = Dialog(this)
        dialogo.setContentView(R.layout.dialog_transferir_comanda)
        dialogo.setCancelable(true)

        val recyclerView = dialogo.findViewById<RecyclerView>(R.id.recyclerViewMesas)
        val buttonConfirmar = dialogo.findViewById<Button>(R.id.buttonConfirmar)
        val buttonCancelar = dialogo.findViewById<Button>(R.id.buttonCancelar)

        var mesaSelecionada: Mesa? = null

        val adaptador = AdaptadorMesaModal(listaMesas) { mesa ->
            mesaSelecionada = mesa
            buttonConfirmar.isEnabled = true
        }

        recyclerView.adapter = adaptador
        recyclerView.layoutManager = GridLayoutManager(dialogo.context, 3)


        buttonCancelar.setOnClickListener { dialogo.dismiss() }
        buttonConfirmar.setOnClickListener {
            mesaSelecionada?.let { transferirComanda(it, comandaNumero!!) }
            dialogo.dismiss()
        }

        dialogo.show()
    }

    fun transferirComanda(mesa: Mesa, comandaNumero: Int?) {
        if (comandaNumero == null) {
            Toast.makeText(this, "Comanda inválida", Toast.LENGTH_SHORT).show()
            return
        }

        lifecycleScope.launch {
            try {
                progressBarViewAccountAct.visibility = View.VISIBLE

                val servico = ClienteRetrofit.create(this@VerComandaActivity)
                val request = TransferirComandaRequest(
                    comandaIdOrigem = comandaNumero!!,
                    mesaDestino = mesa.id
                )

                val resposta = withContext(Dispatchers.IO) {
                    servico.transferirComanda(request)
                }

                progressBarViewAccountAct.visibility = View.GONE
                val statusCode = resposta.code()

                Log.d("TRANSFERIR_COMANDA", "Status code retornado: $statusCode")

                when (statusCode) {
                    200, 201 -> {
                        Toast.makeText(
                            this@VerComandaActivity,
                            "Comanda transferida para mesa ${mesa.nome}",
                            Toast.LENGTH_SHORT
                        ).show()

                        val intentHome =
                            Intent(this@VerComandaActivity, HomeActivity::class.java)
                        startActivity(intentHome)
                    }

                    400 -> Toast.makeText(
                        this@VerComandaActivity,
                        "Requisição inválida (400)",
                        Toast.LENGTH_SHORT
                    ).show()

                    401 -> {
                        Toast.makeText(
                            this@VerComandaActivity,
                            "Sessão expirada. Renovando token...",
                            Toast.LENGTH_SHORT
                        ).show()
                        RequisitarTokenAutenticacao(this@VerComandaActivity).novoToken()
                        transferirComanda(mesa, comandaNumero)
                    }

                    404 -> Toast.makeText(
                        this@VerComandaActivity,
                        "Comanda não encontrada (404)",
                        Toast.LENGTH_SHORT
                    ).show()

                    409 -> Toast.makeText(
                        this@VerComandaActivity,
                        "Conflito ao transferir comanda (409)",
                        Toast.LENGTH_SHORT
                    ).show()

                    500 -> {
                        Toast.makeText(
                            this@VerComandaActivity,
                            "Erro no servidor (500). Fechando app...",
                            Toast.LENGTH_SHORT
                        ).show()
                        finishAffinity()
                    }

                    else -> Toast.makeText(
                        this@VerComandaActivity,
                        "Falha ao transferir comanda: $statusCode",
                        Toast.LENGTH_SHORT
                    ).show()
                }

            } catch (e: Exception) {
                progressBarViewAccountAct.visibility = View.GONE
                e.printStackTrace()
                Toast.makeText(
                    this@VerComandaActivity,
                    "Erro ao transferir comanda",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    fun verificarPermissoesCancelarComanda() {
        lifecycleScope.launch {
            var temPermissao = false
            try {
                val servico = ClienteRetrofit.create(this@VerComandaActivity)
                val resposta = servico.iniciar()

                if (resposta.isSuccessful) {
                    val corpo = resposta.body()
                    val jsonObject = JsonParser.parseString(corpo.toString()).asJsonObject

                    val configUsuarioJson = jsonObject.getAsJsonObject("usuario")
                    val cancelarComanda = configUsuarioJson.get("cancelamentos").asString

                    val configNecessaria = cancelarComanda.toInt()
                    if (configNecessaria == 1) {
                        temPermissao = true
                    }
                }
            } catch (e: Exception) {
                Toast.makeText(
                    this@VerComandaActivity,
                    "Falha: ${e.message}",
                    Toast.LENGTH_SHORT
                ).show()
            }
            withContext(Dispatchers.Main) {
                if (temPermissao) {
                    btnCancelarComanda.isEnabled = true
                    btnCancelarComanda.alpha = 1.0f
                } else {
                    btnCancelarComanda.isEnabled = false
                    btnCancelarComanda.alpha = 0.5f
                    btnCancelarComanda.setOnClickListener {
                        Toast.makeText(
                            this@VerComandaActivity,
                            "O usuário não tem permissão para cancelar comandas",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }
    }

    private fun mostrarDialogCancelarComanda() {
        val dialogView = layoutInflater.inflate(R.layout.dialog_botoes, null)

        val dialogo = AlertDialog.Builder(this)
            .setTitle("Cancelar Comanda")
            .setMessage("Você tem certeza que deseja cancelar essa comanda?")
            .setView(dialogView)
            .create()

        val btnCancelar = dialogView.findViewById<Button>(R.id.btnCancelarDialog)
        val btnConfirmar = dialogView.findViewById<Button>(R.id.btnConfirmarDialog)


        btnConfirmar.setOnClickListener {
            lifecycleScope.launch {
                cancelarComanda(comandaNumero)
            }
            dialogo.dismiss()
        }


        btnCancelar.setOnClickListener {
            dialogo.dismiss()
        }

        dialogo.show()
    }

    private suspend fun cancelarComanda(comandaNumero: Int?) {
        if (comandaNumero == null || comandaNumero <= 0) {
            withContext(Dispatchers.Main) {
                Toast.makeText(
                    this@VerComandaActivity,
                    "Número da comanda inválido.",
                    Toast.LENGTH_SHORT
                ).show()

            }
            return
        }

        try {
            val serviceRetrofit = ClienteRetrofit.create(this@VerComandaActivity)

            val resposta = serviceRetrofit.deletarComanda(comandaNumero)

            Log.d("TAG", "COMANDA É $comandaNumero")

            withContext(Dispatchers.Main) {
                if (resposta.isSuccessful) {

                    Toast.makeText(
                        this@VerComandaActivity,
                        "Comanda cancelada com sucesso!",
                        Toast.LENGTH_SHORT
                    ).show()

                    startActivity(Intent(this@VerComandaActivity, HomeActivity::class.java))
                    finish()
                } else {
                    val mensagemErro = when (resposta.code()) {
                        404 -> "Comanda não encontrada."
                        else -> "Erro ao cancelar a comanda: ${resposta.code()}"
                    }
                    Toast.makeText(this@VerComandaActivity, mensagemErro, Toast.LENGTH_LONG)
                        .show()
                }
            }
        } catch (e: Exception) {
            withContext(Dispatchers.Main) {
                Toast.makeText(
                    this@VerComandaActivity,
                    "Erro de comunicação: ${e.message}",
                    Toast.LENGTH_SHORT
                ).show()
                e.printStackTrace()
            }
        }
    }

    fun abrirDialogSemFoco(dialogView: View) {
        dialogView.isFocusableInTouchMode = true
        dialogView.requestFocus()
    }

    private fun configurarLimpezaAoFocar(editText: EditText) {
        var jaLimpou = false

        editText.isFocusableInTouchMode = true
        editText.isFocusable = true
        editText.clearFocus()

        editText.setOnClickListener {
            if (!jaLimpou) {
                editText.post {
                    editText.setText("")
                    jaLimpou = true

                    val imm =
                        editText.context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                    imm.showSoftInput(editText, InputMethodManager.SHOW_IMPLICIT)
                }
            }
        }

        editText.setOnFocusChangeListener { _, hasFocus ->
            if (!hasFocus) {
                val valorString = editText.text.toString().replace(',', '.')
                val valorFloat = valorString.toFloatOrNull() ?: 0f
                editText.setText("%.2f".format(valorFloat).replace('.', ','))
                jaLimpou = false
            } else if (!jaLimpou) {
                editText.post {
                    editText.setText("")
                    jaLimpou = true

                    val imm =
                        editText.context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                    imm.showSoftInput(editText, InputMethodManager.SHOW_IMPLICIT)
                }
            }
        }
    }


    private val decimalInputFilter = InputFilter { source, start, end, dest, dstart, dend ->
        val pattern = Pattern.compile("[0-9,.]*")
        val matcher = pattern.matcher(source)
        if (!matcher.matches()) {
            return@InputFilter ""
        }
        null
    }

    private fun verificarPermissoesMudarServico() {
        lifecycleScope.launch {

            var permiteEdicao = false

            try {
                val servico = ClienteRetrofit.create(this@VerComandaActivity)
                val resposta = servico.iniciar()

                if (resposta.isSuccessful) {
                    val corpo = resposta.body()
                    corpo?.let {
                        val jsonObject = JsonParser.parseString(it.toString()).asJsonObject

                        val configUsuarioJson = jsonObject.getAsJsonObject("configuracao")
                        val editarPermissao =
                            configUsuarioJson.get("caixa_editar_taxa_servico").asString

                        val configNecessaria = editarPermissao.toIntOrNull()
                        if (configNecessaria == 1) {
                            permiteEdicao = true
                        }
                    }
                }
            } catch (e: Exception) {
                Toast.makeText(
                    this@VerComandaActivity,
                    "Falha ao buscar permissão: ${e.message}",
                    Toast.LENGTH_SHORT
                ).show()

            }

            dialogoTaxas(permiteEdicao)
        }
    }


    private fun dialogoTaxas(permiteEdicao: Boolean) {
        val comandaAtual = comandaBuscada ?: run {
            TextToasts.short(this, R.string.comanda_indisponivel)
            return
        }

        val comanda = comandaAtual.comanda

        val servicoOriginalBD = comanda.tax.toBigDecimal().setScale(2, RoundingMode.HALF_UP)
        val descontoOriginalBD = comanda.desconto.toBigDecimal().setScale(2, RoundingMode.HALF_UP)


        val view = LayoutInflater.from(this).inflate(R.layout.dialog_detalhes_conta, null)

        // Referências FIXAS
        val linhaSubtotal: View = view.findViewById(R.id.linha_subtotal)
        val linhaCouvert: View = view.findViewById(R.id.linha_couvert)

        // Referências CONDICIONAIS
        val linhaServicoEditavel: View = view.findViewById(R.id.linha_servico_editavel)
        val linhaDescontoEditavel: View = view.findViewById(R.id.linha_desconto_editavel)
        val linhaServicoReadOnly: View = view.findViewById(R.id.linha_servico_readonly)
        val linhaDescontoReadOnly: View = view.findViewById(R.id.linha_desconto_readonly)

        // Os EditTexts só são inicializados se a edição for permitida, mas referenciamos eles para evitar NullPointer
        val editServico: EditText = linhaServicoEditavel.findViewById(R.id.editValorEditavel)
        val editDesconto: EditText = linhaDescontoEditavel.findViewById(R.id.editValorEditavel)

        val txtTotalGeralPrefix: TextView = view.findViewById(R.id.txtTotalGeralPrefix)
        val txtTotalGeral: TextView = view.findViewById(R.id.txtTotalGeral)
        val buttonFechar: MaterialButton = view.findViewById(R.id.buttonFechar)
        val buttonSalvar: MaterialButton = view.findViewById(R.id.buttonSalvar)

        buttonSalvar.isEnabled = false
        buttonSalvar.alpha = 0.5f

        abrirDialogSemFoco(view)

        val dialog = AlertDialog.Builder(this)
            .setView(view)
            .create()

        dialog.window?.setFlags(
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE
        )

        if (permiteEdicao) {
            editServico.filters = arrayOf(decimalInputFilter)
            editDesconto.filters = arrayOf(decimalInputFilter)
        }

        fun configurarLinha(
            linhaView: View,
            label: String,
            valor: Float,
            isEditavel: Boolean = false
        ) {

            val labelId = if (isEditavel) R.id.txtLabelEditavel else R.id.txtLabel
            val labelView = linhaView.findViewById<TextView>(labelId)
            labelView?.text = label

            if (isEditavel) {
                val editValor = linhaView.findViewById<EditText>(R.id.editValorEditavel)
                editValor?.setText("%.2f".format(valor).replace('.', ',')) // Formato pt-BR
            } else {
                val txtValor = linhaView.findViewById<TextView>(R.id.txtValor)
                txtValor?.text = "%.2f".format(valor)
            }
        }


        fun verificarAlteracaoEAtualizarBotao() {
            val servicoStr = editServico.text.toString().replace(',', '.')
            val descontoStr = editDesconto.text.toString().replace(',', '.')

            val novoServicoBD = servicoStr.toBigDecimalOrNull()?.setScale(2, RoundingMode.HALF_UP)
                ?: BigDecimal.ZERO
            val novoDescontoBD = descontoStr.toBigDecimalOrNull()?.setScale(2, RoundingMode.HALF_UP)
                ?: BigDecimal.ZERO

            val houveAlteracao = novoServicoBD.compareTo(servicoOriginalBD) != 0 ||
                    novoDescontoBD.compareTo(descontoOriginalBD) != 0

            buttonSalvar.isEnabled = houveAlteracao
            buttonSalvar.alpha = if (houveAlteracao) 1.0f else 0.5f
        }

        val textWatcher = object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                verificarAlteracaoEAtualizarBotao()
            }
        }

        configurarLinha(linhaSubtotal, "Subtotal:", comanda.subtotal)
        configurarLinha(linhaCouvert, "Couvert:", comanda.couvert.toFloat())

        if (permiteEdicao) {

            linhaServicoEditavel.visibility = View.VISIBLE
            linhaDescontoEditavel.visibility = View.VISIBLE
            linhaServicoReadOnly.visibility = View.GONE
            linhaDescontoReadOnly.visibility = View.GONE

            configurarLinha(linhaServicoEditavel, "Serviço:", comanda.tax, true)
            configurarLinha(linhaDescontoEditavel, "Desconto:", comanda.desconto, true)

            configurarLimpezaAoFocar(editServico)
            configurarLimpezaAoFocar(editDesconto)
            editServico.addTextChangedListener(textWatcher)
            editDesconto.addTextChangedListener(textWatcher)


            buttonSalvar.setOnClickListener {
                val servico = editServico.text.toString()
                val desconto = editDesconto.text.toString()

                lifecycleScope.launch {
                    val sucesso = enviarNovosValores(servico, desconto)
                    if (sucesso) {
                        dialog.dismiss()
                    } else {
                        verificarAlteracaoEAtualizarBotao()
                    }
                }
            }
        } else {
            linhaServicoEditavel.visibility = View.GONE
            linhaDescontoEditavel.visibility = View.GONE
            linhaServicoReadOnly.visibility = View.VISIBLE
            linhaDescontoReadOnly.visibility = View.VISIBLE

            configurarLinha(linhaServicoReadOnly, "Serviço:", comanda.tax, false)
            configurarLinha(linhaDescontoReadOnly, "Desconto:", comanda.desconto, false)

            buttonSalvar.visibility = View.GONE
        }

        txtTotalGeralPrefix.text = "R$"
        txtTotalGeral.text = "%.2f".format(comanda.total)

        buttonFechar.setOnClickListener {
            dialog.dismiss()
        }

        dialog.setOnShowListener {
            dialog.window?.clearFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE)
        }

        dialog.show()
    }

    suspend private fun enviarNovosValores(servicoStr: String, descontoStr: String): Boolean {
        val comandaAtual = comandaBuscada ?: return false

        val servicoOriginalBD =
            comandaAtual.comanda.tax.toBigDecimal().setScale(2, RoundingMode.HALF_UP)
        val descontoOriginalBD =
            comandaAtual.comanda.desconto.toBigDecimal().setScale(2, RoundingMode.HALF_UP)

        val servicoOriginalStr = servicoOriginalBD.toPlainString()
        val descontoOriginalStr = descontoOriginalBD.toPlainString()

        val finalServicoStr = servicoStr
            .replace(',', '.')
            .ifBlank { servicoOriginalStr }

        val finalDescontoStr = descontoStr
            .replace(',', '.')
            .ifBlank { descontoOriginalStr }

        val novoServicoBD = finalServicoStr.toBigDecimalOrNull() ?: servicoOriginalBD
        val novoDescontoBD = finalDescontoStr.toBigDecimalOrNull() ?: descontoOriginalBD

        if (novoServicoBD == servicoOriginalBD && novoDescontoBD == descontoOriginalBD) {
            Toast.makeText(this, "Nenhuma alteração detectada.", Toast.LENGTH_SHORT).show()
            return false
        }

        try {

            val body = TaxaDescontoRequest(
                tax = novoServicoBD.toPlainString(),
                desconto = novoDescontoBD.toPlainString(),
                autorizacaoMotivo = "sim",
                autorizacaoId = 0
            )

            val resposta = ClienteRetrofit.create(this@VerComandaActivity)
                .atualizarTaxaOuDesconto(comandaAtual.comanda.id, body)

            if (resposta.isSuccessful) {
                val corpo = resposta.body()
                if (corpo != null) {

                    comandaBuscada = comandaAtual.copy(
                        comanda = comandaAtual.comanda.copy(
                            tax = corpo.taxa.toFloat(),
                            desconto = corpo.desconto.toFloat(),
                            total = corpo.total.toFloat()
                        )
                    )

                    renderizarComanda()

                    Toast.makeText(
                        this@VerComandaActivity,
                        corpo.mensagem.orEmpty().ifBlank { "Valores atualizados com sucesso" },
                        Toast.LENGTH_SHORT
                    ).show()

                    return true
                }
            } else {
                buscarComanda()
                Toast.makeText(
                    this@VerComandaActivity,
                    "Erro ao atualizar valores: ${resposta.code()}",
                    Toast.LENGTH_LONG
                ).show()
            }
        } catch (e: Exception) {
            Toast.makeText(
                this@VerComandaActivity,
                "Falha ao comunicar com a API: ${e.message}",
                Toast.LENGTH_LONG
            ).show()
        }
        return false
    }

    private fun atualizarHeaderComanda() {
        val tipo = comandaBuscada?.comanda?.tipoComanda ?: return

        // Fallbacks: usa primeiro o que você já extraiu, depois tenta no objeto retornado,
        // e por último usa o número da comanda (id).
        val numeroMesaStr = mesaFloat?.toInt()?.toString()
            ?: comandaBuscada?.comanda?.mesa?.toString()
            ?: comandaNumero?.toString()
            ?: "-"

        val sequenciaStr = sequencia?.toString()
            ?: comandaBuscada?.comanda?.sequencia?.toString()
            ?: comandaNumero?.toString()
            ?: "-"

        val texto = when (tipo) {
            "checkin" -> "Checkin: $numeroMesaStr"
            "balcao"  -> "Balcão: $sequenciaStr"
            else      -> "Mesa: $numeroMesaStr"
        }

        txtTableCounterViewAccAct.text = texto
    }

}



