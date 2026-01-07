package br.com.vekttor.icomanda.offline.activity

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.Html
import android.text.TextWatcher
import android.util.Log
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import br.com.vekttor.icomanda.offline.R
import br.com.vekttor.icomanda.offline.adaptador.AdaptadorEnviarComanda
import br.com.vekttor.icomanda.offline.adiquirente.servico.impressao.SolicitarImpressao
import br.com.vekttor.icomanda.offline.dado.api.BuscarFormatarDadosApi
import br.com.vekttor.icomanda.offline.dado.api.ClienteRetrofit
import br.com.vekttor.icomanda.offline.dado.dto.ComandaPostProdutos
import br.com.vekttor.icomanda.offline.dado.dto.ComandaPostPut
import br.com.vekttor.icomanda.offline.dado.dto.ComandaRepostaMensagem
import br.com.vekttor.icomanda.offline.dado.dto.MesaBalcaoSqlite
import br.com.vekttor.icomanda.offline.dado.dto.ProdutoSqlite
import br.com.vekttor.icomanda.offline.dado.sqlite.CRUDCompartilhados
import br.com.vekttor.icomanda.offline.dado.sqlite.DBConstantes
import br.com.vekttor.icomanda.offline.utilitario.TextToasts
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.Response
import kotlin.compareTo
import kotlin.text.forEachIndexed
import kotlin.text.orEmpty
import kotlin.text.toDouble
import kotlin.text.toFloat

class EnviarComandaActivity : AppCompatActivity() {
    private lateinit var crudCompartilhados: CRUDCompartilhados
    private lateinit var recyclerViewItensPreComanda: RecyclerView
    private lateinit var progressBarEnviarComanda: ProgressBar
    private lateinit var subTotalPreComanda: TextView
    private lateinit var taxaServicoPreComanda: TextView
    private lateinit var totalPreComanda: TextView
    private lateinit var editTextComandaObs: EditText
    private lateinit var btnEnviarPreComanda: Button

    private var mesa: Int = 0
    private var balcao: Int = 0
    private var taxaServico: Int = 0
    private var sertorIdSelecionado = 0
    private var modoAtendimento = ""
    private var tipo_comanda = "mesa"
    private var valorTotal: Float = 0f

    @SuppressLint("MissingInflatedId")
    override fun onCreate(savedInstanceState: Bundle?) {
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)

        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_enviar_comanda)
        crudCompartilhados = CRUDCompartilhados(this)

        progressBarEnviarComanda = findViewById(R.id.progressBarEnviarComanda)
        subTotalPreComanda = findViewById(R.id.subTotalOrderAct)
        taxaServicoPreComanda = findViewById(R.id.taxaServicoOrderAct)
        totalPreComanda = findViewById(R.id.totalOrderAct)
        editTextComandaObs = findViewById(R.id.editTextComandaObs)
        btnEnviarPreComanda = findViewById(R.id.btnOrderAtcPushOrder)


        lifecycleScope.launch {

            modoAtendimento = crudCompartilhados.buscarStringTabela(
                DBConstantes.TABELA_PREFERENCIAS_SISTEMA,
                DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_MODO_ATENDIMENTO
            ) ?: "mesa"

            if (modoAtendimento == "frente" && tipo_comanda == "balcao") {
                btnEnviarPreComanda.text = "Pagamento"
            }

            val dadosProdutosSqlite = crudCompartilhados.buscarProdutosSqlite()
            if (dadosProdutosSqlite.isEmpty()) TextToasts.short(
                this@EnviarComandaActivity, R.string.sem_lancamentos
            )
            else {
                renderizarItensPreComanda(dadosProdutosSqlite)
                renderizarValoresTotais()
            }
            editTextComandaObs.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?,start: Int,count: Int,after: Int) {}
                override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
                override fun afterTextChanged(s: Editable?) {
                    val observacaoComanda = s.toString()
                    lifecycleScope.launch {
                        if (observacaoComanda.isNotEmpty()) {
                            crudCompartilhados.atualizaValorStringTabela(
                                DBConstantes.TABELA_COMANDA,
                                DBConstantes.COLUNA_COMANDA_OBSERVACAO,
                                dadosProdutosSqlite.first().idComanda,
                                observacaoComanda
                            )
                        }
                    }
                }
            })
        }
    }

    private suspend fun renderizarItensPreComanda(dadosProdutosSqlite: List<ProdutoSqlite>) {
        recyclerViewItensPreComanda = findViewById(R.id.recycler_itens_order)
        recyclerViewItensPreComanda.layoutManager = LinearLayoutManager(this)

        val adaptadorEnviarComanda =
            AdaptadorEnviarComanda(this, dadosProdutosSqlite)
        adaptadorEnviarComanda.definirOuvinteAcoesBotoes(object :
            AdaptadorEnviarComanda.OuvinteAcoesBotoes {
            override fun aoAdicionar(idComandaSqlite: Int) {
                val itemNaPreComanda = dadosProdutosSqlite.find { it.id == idComandaSqlite }
                if (itemNaPreComanda != null) {
                    lifecycleScope.launch {
                        crudCompartilhados.adicionaQtdPrecoItem(
                            idComandaSqlite, itemNaPreComanda.preco
                        )
                        renderizarValoresTotais()
                    }
                }
            }

            override fun aoRemover(idComandaSqlite: Int) {
                val itemNaPreComanda = dadosProdutosSqlite.find { it.id == idComandaSqlite }
                if (itemNaPreComanda != null) {
                    lifecycleScope.launch {
                        crudCompartilhados.deduzirQtdPrecoItem(
                            idComandaSqlite, itemNaPreComanda.preco
                        )
                        renderizarValoresTotais()
                    }
                }
            }
        })

        recyclerViewItensPreComanda.adapter = adaptadorEnviarComanda

        enviarPreComanda()
    }

    private suspend fun renderizarValoresTotais() {
        val taxaServicoSqlite = crudCompartilhados.buscarInteiroTabela(
            DBConstantes.TABELA_PREFERENCIAS_CAIXA,
            DBConstantes.COLUNA_PREFERENCIAS_CAIXA_COBRAR_TAXA
        )

        tipo_comanda = crudCompartilhados.buscarStringTabela(
            DBConstantes.TABELA_COMANDA,
            DBConstantes.COLUNA_COMANDA_TIPO
        ).toString()

        if (taxaServicoSqlite != null) taxaServico = taxaServicoSqlite

        val dadosPreComanda = crudCompartilhados.buscarProdutosSqlite()
        val somaPrecosPreComanda = dadosPreComanda.sumOf { it.preco.toDouble() }.toFloat()
        val dadosItensAdicionais = crudCompartilhados.buscarAdicionaisSqlite()
        val somaPrecosItensAdicionais =
            dadosItensAdicionais.sumOf { it.preco.toDouble() }.toFloat()
        val valorSubTotal = somaPrecosPreComanda + somaPrecosItensAdicionais
        var valorTaxa = valorSubTotal * taxaServico / 100.0


        if(tipo_comanda == "balcao"){
            val taxaBalcaoHabilitada = crudCompartilhados.buscarInteiroTabela(
                DBConstantes.TABELA_PREFERENCIAS_SISTEMA,
                DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_BALCAO_TAXA
            )
            val podeAplicarTaxaBalcao = (taxaBalcaoHabilitada ?: 1) == 1
            if(!podeAplicarTaxaBalcao){
                valorTaxa = 0.00
            }
        }
        val total = valorSubTotal + valorTaxa
        valorTotal = total.toFloat()
        subTotalPreComanda.text = "SubTotal: R$ ${String.format("%.2f", valorSubTotal)}"
        taxaServicoPreComanda.text = "Serviço: R$ ${String.format("%.2f", valorTaxa)}"
        totalPreComanda.text = "Total: R$ ${String.format("%.2f", total)}"
    }

    private fun enviarPreComanda() {
        btnEnviarPreComanda.setOnClickListener {
            progressBarEnviarComanda.visibility = ProgressBar.VISIBLE
            recyclerViewItensPreComanda.visibility = RecyclerView.GONE
            btnEnviarPreComanda.alpha = 0.2f
            btnEnviarPreComanda.isEnabled = false
            lifecycleScope.launch {
                val selecionaImpressaoProducao =
                    crudCompartilhados.buscarStringTabela(
                        DBConstantes.TABELA_PREFERENCIAS_SISTEMA,
                        DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_IMPRESSAO_POR_SETOR
                    ) == "sim"

                if (selecionaImpressaoProducao) {
                    val setorSelecionado = mostrarModalSelecao()
                    sertorIdSelecionado = setorSelecionado ?: 0
                }

                val servicoRetrofit = ClienteRetrofit.create(this@EnviarComandaActivity)
                val dadosCompletosComandaSqlite = crudCompartilhados.buscarComandaCompleta()

                dadosCompletosComandaSqlite?.let {
                    mesa = it.numero
                    balcao = it.sequencia
                    val dadosComanda = montarDadosComanda(it)
                    val numeroComanda = it.comandas!!.first().numero

                    val respostaEnvio = try {
                        if (numeroComanda != 0) servicoRetrofit.atualizarComanda(
                            numeroComanda, dadosComanda
                        ) else servicoRetrofit.enviarComanda(dadosComanda)
                    } catch (e: ClienteRetrofit.NoConnectivityException) {
                        TextToasts.long(this@EnviarComandaActivity, R.string.sem_conexao)
                        null
                    } catch (e: Exception) {
                        mostrarErroEnvio()
                        e.printStackTrace()
                        null
                    }

                    respostaEnvio?.let { tratarRespostaEnvio(it) }
                    btnEnviarPreComanda.isEnabled = true
                } ?: run {
                    mostrarErroEnvio()
                    btnEnviarPreComanda.isEnabled = true
                }
            }
        }
    }

    private suspend fun mostrarModalSelecao(): Int = withContext(Dispatchers.Main) {
        val setoresBuscados =
            BuscarFormatarDadosApi.buscarSetoresDisponiveis(this@EnviarComandaActivity)

        when {
            setoresBuscados.statusCode != 200 -> {
                TextToasts.long(this@EnviarComandaActivity, R.string.erro_buscar_setores)
                return@withContext -1
            }
            setoresBuscados.dados?.data.isNullOrEmpty() -> {
                TextToasts.long(this@EnviarComandaActivity, R.string.setor_n_cadastrado)
                return@withContext -1
            }
            else -> {
                val setores = setoresBuscados.dados!!.data
                val nomesSetores = setores.map { it.nome }.toTypedArray()
                val idsSetores = setores.map { it.id }

                return@withContext criarDialogoSelecaoSetor(nomesSetores, idsSetores).await()
            }
        }
    }

    private fun criarDialogoSelecaoSetor(
        nomesSetores: Array<String>, idsSetores: List<Int>
    ): CompletableDeferred<Int> {
        val resultado = CompletableDeferred<Int>()
        val builder = AlertDialog.Builder(this@EnviarComandaActivity).apply {
            setTitle("Selecione um Setor")
            setItems(nomesSetores) { _, which -> resultado.complete(idsSetores[which]) }
            setCancelable(false)
        }

        val dialog = builder.create()
        dialog.setCanceledOnTouchOutside(false)
        dialog.show()

        return resultado
    }

    private fun montarDadosComanda(dadosCompletosComandaSqlite: MesaBalcaoSqlite): ComandaPostPut {
        val produtos = dadosCompletosComandaSqlite.comandas?.first()?.produtos.orEmpty()
        val itens = mutableListOf<ComandaPostProdutos>()

        produtos.forEachIndexed { index, produto ->

            val idsAdicionais = mutableListOf<Int>()
            val itemPrincipal = ComandaPostProdutos(
                produtoId = produto.codigo,
                qtd = produto.qtd,
                obs = produto.observacao,
                itemOrigemPosicao = null,
                adicional = null
            )

            itens.add(itemPrincipal)

            val posicaoPai = itens.size - 1

            produto.adicionais?.forEach { adicional ->
                val itemAdicional = ComandaPostProdutos(
                    produtoId = adicional.codigo,
                    qtd = adicional.qtd,
                    obs = adicional.observacao,
                    itemOrigemPosicao = posicaoPai,
                    adicional = null
                )

                itens.add(itemAdicional)

                idsAdicionais.add(itemAdicional.produtoId)
            }

            itens[posicaoPai] = itemPrincipal.copy(adicional = idsAdicionais)
        }

        val itensComanda = itens.toList()

        return ComandaPostPut(
            nMesa = dadosCompletosComandaSqlite.numero,
            tipoComanda = dadosCompletosComandaSqlite.comandas!!.first().tipo,
            nomeCliente = dadosCompletosComandaSqlite.comandas.first().clienteNome,
            obsComanda = dadosCompletosComandaSqlite.comandas.first().observacao,
            pessoas = dadosCompletosComandaSqlite.comandas.first().numPessoas,
            setorId = if (sertorIdSelecionado == 0) null else sertorIdSelecionado,
            itens = itensComanda
        )
    }

    private suspend fun tratarRespostaEnvio(respostaEnvio: Response<ComandaRepostaMensagem>) {

        if (respostaEnvio.code() == 200 || respostaEnvio.code() == 201 || respostaEnvio.code() == 206) {
            val resposta = respostaEnvio.body()


            val urls = resposta?.itensImpressaoProducao
            if (!urls.isNullOrEmpty()) {
                try {
                    withContext(Dispatchers.IO) {
                        kotlinx.coroutines.withTimeout(15_000) {
                            baixarEImprimirUrlsDeProducao(urls, applicationContext)
                        }
                    }
                } catch (e: Exception) {
                    Log.e("EnviarComandaActivity", "Falha ao imprimir produção", e)
                }
            }
            crudCompartilhados.deletarTodosDadosDasTabelas(listOf(DBConstantes.TABELA_MESA_BALCAO))
            TextToasts.long(this@EnviarComandaActivity, R.string.enviado_com_sucesso)

            if (modoAtendimento == "frente" && resposta != null && tipo_comanda == "balcao") {
                val comandaNumero = resposta.comandaId
                if (comandaNumero > 0) iniciarTipoPagamentoActivity(comandaNumero)
                else iniciarHomeActivity()
            } else {
                iniciarHomeActivity()
            }
        } else {
            mostrarErroEnvio()
        }
    }

    private suspend fun baixarEImprimirUrlsDeProducao(urls: List<String>, appCtx: android.content.Context) {
        for (url in urls) {
            try {
                val bmp = BuscarFormatarDadosApi.baixarImagemProtegida(appCtx, url)
                if (bmp != null) {
                    SolicitarImpressao.imprimirImagem(appCtx, bmp, "0")
                } else {
                    Log.w("EnviarComandaActivity", "Imagem nula ao baixar: $url")
                }
            } catch (e: Exception) {
                Log.e("EnviarComandaActivity", "Erro imprimindo url $url", e)
            }
        }
    }


    private fun iniciarTipoPagamentoActivity(comandaNumero: Int) {
        try {
            val intentTipoPagamento =
                Intent(this@EnviarComandaActivity, TipoPagamentoActivity::class.java)
            intentTipoPagamento.putExtra("comandaNumero", comandaNumero)
            intentTipoPagamento.putExtra("comandaTipo", tipo_comanda)
            intentTipoPagamento.putExtra("valorMaximo", valorTotal)
            startActivity(intentTipoPagamento)
            finish()
        } catch (e: Exception) {
            Log.e("EnviarComandaActivity", "Erro ao iniciar verComandaActivity", e)
        }
    }

    private suspend fun iniciarHomeActivity() {
        try {
            crudCompartilhados.deletarTodosDadosDasTabelas(listOf(DBConstantes.TABELA_MESA_BALCAO))
            val intentHome =
                Intent(this@EnviarComandaActivity, HomeActivity::class.java)
            if (buscarCheckin()) intentHome.putExtra("tipoAtendimento", "checkin")
            startActivity(intentHome)
            finish()
        } catch (e: Exception) {
            Log.e("EnviarComandaActivity", "Erro ao iniciar HomeActivity", e)
        }
    }

    private suspend fun buscarCheckin(): Boolean {
        return crudCompartilhados.buscarStringTabela(
            DBConstantes.TABELA_PREFERENCIAS_CAIXA,
            DBConstantes.COLUNA_PREFERENCIAS_CAIXA_TIPO_ATENDIMENTO
        ) == "checkin"
    }

    private fun mostrarErroEnvio() {
        val txtMesaBalcao = if (mesa != 0) "a mesa: $mesa está com lançamento na produção. "
        else if (balcao != 0) "o balcão: $balcao está com lançamento na produção. "
        else "a mesa $mesa.$balcao está com lançamento na produção. "

        val mesagemErro = "*** ATENÇÃO ***  Detectou-se uma instabilidade na rede e não foi " +
                "possível validar os dados, verfique se $txtMesaBalcao" +
                "Se precisar, repita o lançamento após uma verificação no wifi"

        AlertDialog.Builder(this).apply {
            setMessage(mesagemErro)
            setPositiveButton("OK, ESTOU CIENTE!") { _, _ ->
                lifecycleScope.launch {
                    iniciarHomeActivity()
                }
            }
            setOnDismissListener {
                lifecycleScope.launch {
                    iniciarHomeActivity()
                }
            }
            create()
            show()
        }
    }

    private fun exibirDialogoeErroImpressao(mensagem: String) {
        val mensagemFormatada = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            Html.fromHtml(mensagem, Html.FROM_HTML_MODE_LEGACY)
        } else {
            Html.fromHtml(mensagem)
        }

        AlertDialog.Builder(this).apply {
            setMessage(mensagemFormatada)
            setPositiveButton("OK, ESTOU CIENTE!") { _, _ ->
                lifecycleScope.launch {
                    iniciarHomeActivity()
                }
            }
            setOnDismissListener {
                lifecycleScope.launch {
                    iniciarHomeActivity()
                }
            }
            create()
            show()
        }
    }


}
