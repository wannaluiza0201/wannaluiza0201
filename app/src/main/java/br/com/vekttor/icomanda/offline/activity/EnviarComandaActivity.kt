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

@SuppressLint("MissingInflatedId")
class EnviarComandaActivity : AppCompatActivity() {

    // Declaração de variáveis da interface e controle
    private lateinit var crudCompartilhados: CRUDCompartilhados
    private lateinit var recyclerViewItensPreComanda: RecyclerView
    private lateinit var progressBarEnviarComanda: ProgressBar
    private lateinit var subTotalPreComanda: TextView
    private lateinit var taxaServicoPreComanda: TextView
    private lateinit var totalPreComanda: TextView
    private lateinit var editTextComandaObs: EditText
    private lateinit var btnEnviarPreComanda: Button

    // Variáveis auxiliares de controle
    private var mesa: Int = 0
    private var balcao: Int = 0
    private var taxaServico: Int = 0
    private var sertorIdSelecionado = 0

    // Função principal chamada ao iniciar a tela
    override fun onCreate(savedInstanceState: Bundle?) {
        // Impede o teclado de abrir automaticamente
        window.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)

        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_enviar_comanda)

        // Inicializa o CRUD local
        crudCompartilhados = CRUDCompartilhados(this)

        // Vincula os componentes da tela aos objetos
        progressBarEnviarComanda = findViewById(R.id.progressBarEnviarComanda)
        subTotalPreComanda = findViewById(R.id.subTotalOrderAct)
        taxaServicoPreComanda = findViewById(R.id.taxaServicoOrderAct)
        totalPreComanda = findViewById(R.id.totalOrderAct)
        editTextComandaObs = findViewById(R.id.editTextComandaObs)
        btnEnviarPreComanda = findViewById(R.id.btnOrderAtcPushOrder)

        // Inicia a lógica de carregamento de dados
        lifecycleScope.launch {
            val dadosProdutosSqlite = crudCompartilhados.buscarProdutosSqlite()

            // Verifica se há itens na pré-comanda
            if (dadosProdutosSqlite.isEmpty()) {
                TextToasts.short(this@EnviarComandaActivity, R.string.sem_lancamentos)
            } else {
                renderizarItensPreComanda(dadosProdutosSqlite) // Exibe os itens na RecyclerView
                renderizarValoresTotais() // Calcula subtotal, serviço e total
            }

            // Atualiza observação da comanda ao digitar
            editTextComandaObs.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(
                    s: CharSequence?, start: Int, before: Int, count: Int
                ) {}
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

    // Exibe os itens da comanda na RecyclerView e configura os botões de + e -
    private suspend fun renderizarItensPreComanda(dadosProdutosSqlite: List<ProdutoSqlite>) {
        recyclerViewItensPreComanda = findViewById(R.id.recycler_itens_order)
        recyclerViewItensPreComanda.layoutManager = LinearLayoutManager(this)

        val adaptadorEnviarComanda = AdaptadorEnviarComanda(this, dadosProdutosSqlite)

        // Listener dos botões de adicionar e remover
        adaptadorEnviarComanda.definirOuvinteAcoesBotoes(object :
            AdaptadorEnviarComanda.OuvinteAcoesBotoes {
            override fun aoAdicionar(idComandaSqlite: Int) {
                val itemNaPreComanda = dadosProdutosSqlite.find { it.id == idComandaSqlite }
                itemNaPreComanda?.let {
                    lifecycleScope.launch {
                        crudCompartilhados.adicionaQtdPrecoItem(idComandaSqlite, it.preco)
                        renderizarValoresTotais() // Atualiza valores totais
                    }
                }
            }

            override fun aoRemover(idComandaSqlite: Int) {
                val itemNaPreComanda = dadosProdutosSqlite.find { it.id == idComandaSqlite }
                itemNaPreComanda?.let {
                    lifecycleScope.launch {
                        crudCompartilhados.deduzirQtdPrecoItem(idComandaSqlite, it.preco)
                        renderizarValoresTotais()
                    }
                }
            }
        })

        recyclerViewItensPreComanda.adapter = adaptadorEnviarComanda

        enviarPreComanda() // Inicia lógica de envio
    }

    // Calcula e exibe os valores do subtotal, taxa de serviço e total
    private suspend fun renderizarValoresTotais() {
        val taxaServicoSqlite = crudCompartilhados.buscarInteiroTabela(
            DBConstantes.TABELA_PREFERENCIAS_SISTEMA,
            DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_COBRAR_TAXA
        )
        if (taxaServicoSqlite != null) taxaServico = taxaServicoSqlite

        val dadosPreComanda = crudCompartilhados.buscarProdutosSqlite()
        val somaPrecosPreComanda = dadosPreComanda.sumOf { it.preco.toDouble() }.toFloat()

        val dadosItensAdicionais = crudCompartilhados.buscarAdicionaisSqlite()
        val somaPrecosItensAdicionais = dadosItensAdicionais.sumOf { it.preco.toDouble() }.toFloat()

        val valorSubTotal = somaPrecosPreComanda + somaPrecosItensAdicionais
        val valorTaxa = valorSubTotal * taxaServico / 100.0
        val total = valorSubTotal + valorTaxa

        subTotalPreComanda.text = "SubTotal: R$ ${String.format("%.2f", valorSubTotal)}"
        taxaServicoPreComanda.text = "Serviço: R$ ${String.format("%.2f", valorTaxa)}"
        totalPreComanda.text = "Total: R$ ${String.format("%.2f", total)}"
    }

    // Envia a pré-comanda para o servidor
    private fun enviarPreComanda() {
        btnEnviarPreComanda.setOnClickListener {
            // Desativa botão e exibe progressBar
            progressBarEnviarComanda.visibility = ProgressBar.VISIBLE
            recyclerViewItensPreComanda.visibility = RecyclerView.GONE
            btnEnviarPreComanda.alpha = 0.5f
            btnEnviarPreComanda.isEnabled = false

            lifecycleScope.launch {
                val selecionaImpressaoProducao = crudCompartilhados.buscarStringTabela(
                    DBConstantes.TABELA_PREFERENCIAS_SISTEMA,
                    DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_IMPRESSAO_POR_SETOR
                ) == "sim"

                // Caso tenha impressão por setor, exibe o modal de seleção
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

                    // Tenta enviar ou atualizar comanda no servidor
                    val respostaEnvio = try {
                        if (numeroComanda != 0) {
                            servicoRetrofit.atualizarComanda(numeroComanda, dadosComanda)
                        } else {
                            servicoRetrofit.enviarComanda(dadosComanda)
                        }
                    } catch (e: ClienteRetrofit.NoConnectivityException) {
                        TextToasts.long(this@EnviarComandaActivity, R.string.sem_conexao)
                        null
                    } catch (e: Exception) {
                        mostrarErroEnvio()
                        e.printStackTrace()
                        null
                    }

                    // Trata resposta do envio
                    respostaEnvio?.let { tratarRespostaEnvio(it) }
                    btnEnviarPreComanda.isEnabled = true
                } ?: run {
                    mostrarErroEnvio()
                    btnEnviarPreComanda.isEnabled = true
                }
            }
        }
    }

    // Exibe modal de seleção de setor (caso necessário)
    private suspend fun mostrarModalSelecao(): Int = withContext(Dispatchers.Main) {
        val setoresBuscados = BuscarFormatarDadosApi.buscarSetoresDisponiveis(
            this@EnviarComandaActivity
        )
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

    // Cria e exibe o AlertDialog de seleção de setor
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

    // Monta o objeto da comanda para envio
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

            // Adiciona adicionais como itens vinculados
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

            // Atualiza o item pai com os ids dos adicionais
            itens[posicaoPai] = itemPrincipal.copy(adicional = idsAdicionais)
        }

        return ComandaPostPut(
            nMesa = dadosCompletosComandaSqlite.numero,
            tipoComanda = dadosCompletosComandaSqlite.comandas!!.first().tipo,
            nomeCliente = dadosCompletosComandaSqlite.comandas.first().clienteNome,
            obsComanda = dadosCompletosComandaSqlite.comandas.first().observacao,
            pessoas = dadosCompletosComandaSqlite.comandas.first().numPessoas,
            setorId = if (sertorIdSelecionado == 0) null else sertorIdSelecionado,
            itens = itens
        )
    }

    // Trata a resposta recebida do servidor após envio
    private suspend fun tratarRespostaEnvio(respostaEnvio: Response<ComandaRepostaMensagem>) {
        if (respostaEnvio.code() == 200 || respostaEnvio.code() == 201) {
            crudCompartilhados.deletarTodosDadosDasTabelas(listOf(DBConstantes.TABELA_MESA_BALCAO))
            TextToasts.long(this@EnviarComandaActivity, R.string.enviado_com_sucesso)

            val modoAtendimento = crudCompartilhados.buscarStringTabela(
                DBConstantes.TABELA_PREFERENCIAS_SISTEMA,
                DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_MODO_ATENDIMENTO
            ) ?: "mesa"

            val resposta = respostaEnvio.body()

            baixarEImprimirUrlsDeProducao(resposta?.itensImpressaoProducao)

            // Navega para tela de visualização ou volta para home
            if (modoAtendimento == "frente" && resposta != null) {
                if (resposta.comandaId > 0) iniciarVerComandaActivity(resposta.comandaId)
                else iniciarHomeActivity()
            } else iniciarHomeActivity()

        } else if (respostaEnvio.code() == 206) {
            val resposta = respostaEnvio.body()
            val mensagemErro = resposta?.mensagem ?: "Erro de impressão"
            exibirDialogoeErroImpressao(mensagemErro)

        } else {
            mostrarErroEnvio()
        }
    }

    // Inicia tela de visualização da comanda
    private fun iniciarVerComandaActivity(comandaNumero: Int) {
        try {
            val comandaExtra = arrayOf("0", "0", comandaNumero.toString())
            val intentVerComanda =
                Intent(this@EnviarComandaActivity, VerComandaActivity::class.java)
            intentVerComanda.putExtra("comandaNumero", comandaNumero)
            intentVerComanda.putExtra("pediuConta", true)
            intentVerComanda.putExtra("comandaExtra", comandaExtra)
            startActivity(intentVerComanda)
            finish()
        } catch (e: Exception) {
            Log.e("EnviarComandaActivity", "Erro ao iniciar verComandaActivity", e)
        }
    }

    // Inicia tela inicial (home)
    private suspend fun iniciarHomeActivity() {
        try {
            crudCompartilhados.deletarTodosDadosDasTabelas(listOf(DBConstantes.TABELA_MESA_BALCAO))
            val intentHome = Intent(this@EnviarComandaActivity, HomeActivity::class.java)
            if (buscarCheckin()) intentHome.putExtra("tipoAtendimento", "checkin")
            startActivity(intentHome)
            finish()
        } catch (e: Exception) {
            Log.e("EnviarComandaActivity", "Erro ao iniciar HomeActivity", e)
        }
    }

    // Verifica se o atendimento atual é do tipo check-in
    private suspend fun buscarCheckin(): Boolean {
        return crudCompartilhados.buscarStringTabela(
            DBConstantes.TABELA_PREFERENCIAS_SISTEMA,
            DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_TIPO_ATENDIMENTO
        ) == "checkin"
    }

    // Exibe diálogo de erro no envio da comanda
    private fun mostrarErroEnvio() {
        val txtMesaBalcao = when {
            mesa != 0 -> "a mesa: $mesa está com lançamento na produção. "
            balcao != 0 -> "o balcão: $balcao está com lançamento na produção. "
            else -> "a mesa $mesa.$balcao está com lançamento na produção. "
        }

        val mesagemErro = "*** ATENÇÃO ***  Detectou-se uma instabilidade na rede e não foi " +
                "possível validar os dados, verfique se $txtMesaBalcao" +
                "Se precisar, repita o lançamento após uma verificação no wifi"

        AlertDialog.Builder(this).apply {
            setMessage(mesagemErro)
            setPositiveButton("OK, ESTOU CIENTE!") { _, _ ->
                lifecycleScope.launch { iniciarHomeActivity() }
            }
            setOnDismissListener {
                lifecycleScope.launch { iniciarHomeActivity() }
            }
            create()
            show()
        }
    }

    // Exibe diálogo em caso de erro na impressão
    private fun exibirDialogoeErroImpressao(mensagem: String) {
        val mensagemFormatada = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            Html.fromHtml(mensagem, Html.FROM_HTML_MODE_LEGACY)
        } else {
            Html.fromHtml(mensagem)
        }

        AlertDialog.Builder(this).apply {
            setMessage(mensagemFormatada)
            setPositiveButton("OK, ESTOU CIENTE!") { _, _ ->
                lifecycleScope.launch { iniciarHomeActivity() }
            }
            setOnDismissListener {
                lifecycleScope.launch { iniciarHomeActivity() }
            }
            create()
            show()
        }
    }

    // Faz o download e imprime imagens de produção (caso existam URLs)
    private suspend fun baixarEImprimirUrlsDeProducao(urls: List<String>?) {
        if (urls.isNullOrEmpty()) return

        for (url in urls) {
            try {
                val imagem =
                    BuscarFormatarDadosApi.baixarImagemProtegida(this@EnviarComandaActivity, url)
                //imagem?.let { GerenciadorImpressao.imprimirImagem(it) }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }
}
