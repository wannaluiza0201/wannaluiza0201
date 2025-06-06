package br.com.vekttor.icomanda.offline.activity

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import br.com.vekttor.icomanda.offline.R
import br.com.vekttor.icomanda.offline.adaptador.AdaptadorGruposProdutos
import br.com.vekttor.icomanda.offline.dado.api.BuscarFormatarDadosApi
import br.com.vekttor.icomanda.offline.dado.dto.BotaoDialogo
import br.com.vekttor.icomanda.offline.dado.dto.ComandaCabecalho
import br.com.vekttor.icomanda.offline.dado.dto.Grupos
import br.com.vekttor.icomanda.offline.dado.dto.ProdutoDadosRes
import br.com.vekttor.icomanda.offline.dado.sqlite.CRUDCompartilhados
import br.com.vekttor.icomanda.offline.dado.sqlite.DBConstantes
import br.com.vekttor.icomanda.offline.fragmento.DialogGenerico
import br.com.vekttor.icomanda.offline.utilitario.BtnsCompartilhadosNavGrupoProduto
import br.com.vekttor.icomanda.offline.utilitario.Comanda
import br.com.vekttor.icomanda.offline.utilitario.ProdutosBuscadosHelper
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class BalcaoActivity : AppCompatActivity() {
    private lateinit var crudCompartilhados: CRUDCompartilhados
    private lateinit var recyclerViewGrupos: RecyclerView
    private lateinit var editNomeCliente: EditText
    private lateinit var editBuscarProduto: EditText
    private lateinit var editNumeroClientes: EditText
    private lateinit var txtSequenciaBalcao: TextView
    private lateinit var recyclerProdutosBuscados: RecyclerView
    private lateinit var barraProgresso: ProgressBar
    private lateinit var btnVerConta: Button
    private lateinit var btnConfirmar: Button
    private lateinit var btnReimprimir: Button
    private lateinit var btnDividirComanda: Button

    private var buscaProdutosJob: Job? = null
    private var numeroBalcao: Int = 0
    private var nomeCliente: String = ""
    private var numeroClientes: Int = 0
    private var codigoComanda: Int = 0
    private var numeroBalcaoAtual: Float = 0.0f
    private var qtdColunasGrupos: Int = 4
    private var qtdColunasProdutos: Int = 2
    private var comandaInserida: Boolean = false
    private var bloqueiaAtualizacaoAPI: Boolean = true

    // Sobrescreve o comportamento padrão ao pressionar o botão "voltar"
    override fun onBackPressed() {
        // Inicia uma Coroutine no dispatcher principal (UI)
        CoroutineScope(Dispatchers.Main).launch {
            // Busca os produtos no banco de dados SQLite local
            val dadosComanda = crudCompartilhados.buscarProdutosSqlite()

            // Se houver produtos salvos, exibe o diálogo de confirmação de saída
            if (dadosComanda.isNotEmpty()) exibirDialogoConfirmacaoSaida()
            else super.onBackPressed() // Caso contrário, segue com o comportamento padrão (fecha a activity)
        }
    }

    // Exibe um diálogo de confirmação antes de sair e limpar os dados locais
    private fun exibirDialogoConfirmacaoSaida() {
        DialogGenerico.exibir(
            contexto = this,
            titulo = getString(R.string.atencao),
            corpo = getString(R.string.launchers_started),
            permiteFechar = false,
            botoes = listOf(
                BotaoDialogo(getString(R.string.sim)) {
                    lifecycleScope.launch {
                        crudCompartilhados.deletarTodosDadosDasTabelas(
                            listOf(DBConstantes.TABELA_MESA_BALCAO)
                        )
                        super.onBackPressed()
                    }
                },
                BotaoDialogo(getString(R.string.nao)) {
                    // Não precisa fazer nada, o diálogo já será fechado automaticamente
                }
            )
        )
    }

    // Função chamada na criação da Activity
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_balcao) // Define o layout da tela

        // Inicializa o helper de acesso ao banco de dados local
        crudCompartilhados = CRUDCompartilhados(this)

        // Inicializa os componentes da interface (EditTexts, RecyclerViews etc.)
        inicializarComponentes()

        // Configura valores e campos iniciais
        configurarCamposIniciais()

        // Define os listeners de cliques e interações
        inicializarListeners()

        // Carrega configurações do banco de dados
        carregarConfiguracoesBanco()

        // Desabilita o campo de número de clientes
        editNumeroClientes.isEnabled = false

        // Libera atualizações via API
        bloqueiaAtualizacaoAPI = false
    }

    // Função chamada toda vez que a Activity volta para o primeiro plano
    override fun onResume() {
        super.onResume()

        // Lança uma coroutine no lifecycleScope (atrelada ao ciclo de vida da Activity)
        lifecycleScope.launch {
            // Busca dados da comanda e preenche os campos da tela com nome e número de clientes
            Comanda.buscarEPreencherComanda(
                this@BalcaoActivity, codigoComanda, editNomeCliente, editNumeroClientes
            )
        }
    }

    // Inicializa todos os componentes visuais da tela com base nos IDs definidos no layout XML
    private fun inicializarComponentes() {
        // Referências para os campos de texto e botões
        editNomeCliente = findViewById(R.id.editClientName)
        editBuscarProduto = findViewById(R.id.editFindProdCounter)
        editNumeroClientes = findViewById(R.id.editNumeroClientes)
        txtSequenciaBalcao = findViewById(R.id.tableSeqId)
        btnVerConta = findViewById(R.id.btnViewAccount)
        btnReimprimir = findViewById(R.id.btnPrint)
        btnConfirmar = findViewById(R.id.btnConfirm)
        btnDividirComanda = findViewById(R.id.btnDivideCommand)

        // Barra de progresso e recyclers da tela
        barraProgresso = findViewById(R.id.progBarCounterAct)
        recyclerViewGrupos = findViewById(R.id.recycler_groups_counters)
        recyclerProdutosBuscados = findViewById(R.id.recycler_searched_products_counter_atc)

        // Recupera os dados enviados pela Intent (de outra Activity)
        numeroClientes = intent.getIntExtra("numeroClientes", 1)
        numeroBalcao = intent.getIntExtra("sequencia", 0)
        nomeCliente = intent.getStringExtra("clienteNome").toString()
        codigoComanda = intent.getIntExtra("comandaId", 0)

        // Converte o número do balcão para Float (usado possivelmente em animações ou cálculos)
        numeroBalcaoAtual = numeroBalcao.toFloat()
    }

    // Configura os valores iniciais dos campos da tela com base nos dados recebidos
    private fun configurarCamposIniciais() {
        // Se não houver nome do cliente (valor nulo vindo como string), remove o foco do campo
        if (nomeCliente == "null") editNomeCliente.clearFocus()
        else editNomeCliente.setText(nomeCliente) // Caso contrário, preenche com o nome recebido

        // Define o texto da sequência do balcão
        // Se o número for 0, mostra "+", indicando novo balcão; caso contrário, exibe "SEQ: <número>"
        txtSequenciaBalcao.text = if (numeroBalcao == 0) "  +" else "SEQ: $numeroBalcao"
    }

    // Define os listeners (ouvintes de eventos) dos componentes da interface
    private fun inicializarListeners() {
        // Define o número inicial de clientes como 1
        editNumeroClientes.setText("1")

        // Listener do botão para dividir comanda
        btnDividirComanda.setOnClickListener { exibirDialogoDividirComanda() }

        // Se não houver comanda (ID == 0), desabilita o botão "Ver Conta"
        if (codigoComanda == 0) {
            btnVerConta.isEnabled = false
            btnVerConta.alpha = 0.5f // Visualmente esmaece o botão
        }

        // Define o listener para o botão "Ver Conta"
        BtnsCompartilhadosNavGrupoProduto.setarOuvinteVerConta(
            btnVerConta,
            this,
            ComandaCabecalho("0", numeroBalcao, codigoComanda, ""), // Cria cabeçalho da comanda
            true
        )

        // Define o listener para o botão de reimpressão
        BtnsCompartilhadosNavGrupoProduto.setarOuvinteImprimir(btnReimprimir, this)

        // Define o listener para o botão de confirmar
        BtnsCompartilhadosNavGrupoProduto.setarOuvinteConfirmar(btnConfirmar, this) {
            // Atualiza os dados do cabeçalho da comanda com nome do cliente e número de pessoas
            crudCompartilhados.atualizarCabecalhoComanda(
                comandaId = 1,
                clienteNome = editNomeCliente.text.toString().trim(),
                numPessoas = editNumeroClientes.text.toString().toIntOrNull() ?: 1
            )
        }

        // Listener para busca de produtos conforme o texto digitado
        editBuscarProduto.addTextChangedListener(object : TextWatcher {

            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}

            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

            override fun afterTextChanged(s: Editable?) {
                val produtoBuscado = s.toString()

                // Cancela uma busca anterior, se ainda estiver rodando
                buscaProdutosJob?.cancel()

                if (produtoBuscado.isEmpty()) {
                    // Mostra grupos padrão quando campo está vazio
                    recyclerViewGrupos.visibility = View.VISIBLE
                    recyclerProdutosBuscados.visibility = View.GONE
                } else {
                    // Lança uma nova busca assíncrona pelos produtos digitados
                    buscaProdutosJob = lifecycleScope.launch {
                        val produtosEncontrados = buscarProdutos(produtoBuscado)

                        // Exibe os produtos encontrados e trata o clique no produto
                        val produtoInserido =
                            ProdutosBuscadosHelper.exibirProdutosBuscadosInserirNoClick(
                                context = this@BalcaoActivity,
                                produtos = produtosEncontrados,
                                numeroMesa = "0",
                                sequencia = numeroBalcao,
                                comandaId = codigoComanda,
                                clienteNome = editNomeCliente.text.toString().trim(),
                                numPessoas = 1,
                                comandaInserida = comandaInserida,
                                recyclerProdutosBuscados = recyclerProdutosBuscados,
                                recyclerViewGrupos = recyclerViewGrupos,
                                qtdColunasProdutos = qtdColunasProdutos,
                                crudCompartilhados = crudCompartilhados,
                                lifecycleScope = lifecycleScope
                            )

                        // Marca que a comanda foi inserida com ao menos um produto
                        if (produtoInserido) comandaInserida = true
                    }
                }
            }
        })

        // Listener para atualização do nome do cliente (salva automaticamente)
        editNomeCliente.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                Comanda.atualizarNomeOuPessoas(
                    this@BalcaoActivity, codigoComanda, editNomeCliente, editNumeroClientes
                )
            }

            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })
    }

    // Função suspensa que busca produtos pelo nome digitado no campo de busca
    private suspend fun buscarProdutos(query: String): List<ProdutoDadosRes> {
        // Se a query não estiver em branco, usa como filtro. Caso contrário, envia null
        val nomeFiltro = if (query.isNotBlank()) query else null

        // Realiza a chamada à API para buscar os produtos filtrados por nome
        val resposta = BuscarFormatarDadosApi.buscarProdutosPorNome(this, nomeFiltro.toString())

        // Extrai a lista de produtos da resposta, ou retorna uma lista vazia se for nula
        val produtos = resposta.dados?.data ?: emptyList()

        // Filtra novamente localmente (garantia de consistência) e retorna apenas os produtos que contêm o termo buscado
        return produtos.filter { produto ->
            produto.nome.contains(query, ignoreCase = true)
        }
    }

    // Exibe um diálogo para confirmar a divisão de comanda
    private fun exibirDialogoDividirComanda() {
        DialogGenerico.exibir(
            contexto = this,
            corpo = getString(R.string.deseja_nova_comanda),
            permiteFechar = true,
            botoes = listOf(
                // Botão "Sim": realiza a divisão da comanda
                BotaoDialogo(getString(R.string.sim)) {
                    txtSequenciaBalcao.text = " +"
                    editNomeCliente.text.clear()
                    numeroBalcao = 0
                    codigoComanda = 0

                    // Limpa os dados da comanda no banco de dados
                    lifecycleScope.launch {
                        crudCompartilhados.deletarTodosDadosDasTabelas(
                            listOf(DBConstantes.TABELA_COMANDA)
                        )
                    }

                    // Desabilita o botão após dividir
                    btnDividirComanda.isEnabled = false
                    btnDividirComanda.alpha = 0.2f
                },

                // Botão "Não": apenas fecha o diálogo (sem ação extra)
                BotaoDialogo(getString(R.string.nao))
            )
        )
    }

    // Carrega configurações do banco local (preferências de exibição) e exibe os grupos
    private fun carregarConfiguracoesBanco() {
        lifecycleScope.launch {
            // Busca número de colunas para exibir os grupos de produtos (padrão mantido se valor não encontrado)
            qtdColunasGrupos = crudCompartilhados.buscarInteiroTabela(
                DBConstantes.TABELA_PREFERENCIAS_USUARIO,
                DBConstantes.COLUNA_PREFERENCIAS_USUARIO_INDICAR_GRUPOS
            ) ?: qtdColunasGrupos

            // Busca número de colunas para exibir os produtos (padrão mantido se valor não encontrado)
            qtdColunasProdutos = crudCompartilhados.buscarInteiroTabela(
                DBConstantes.TABELA_PREFERENCIAS_USUARIO,
                DBConstantes.COLUNA_PREFERENCIAS_USUARIO_INDICAR_PRODUTOS
            ) ?: qtdColunasProdutos

            // Exibe os grupos na tela
            exibirGrupos()
        }
    }

    // Busca os grupos de produtos da API e exibe na tela
    private suspend fun exibirGrupos() {
        val dadosGrupos = BuscarFormatarDadosApi.buscarGrupos(this)

        dadosGrupos.dados.let {
            // Esconde a barra de progresso e exibe o RecyclerView com os grupos
            barraProgresso.visibility = View.GONE
            recyclerViewGrupos.visibility = View.VISIBLE

            // Configura o adaptador para exibir os grupos corretamente
            configurarAdaptadorGrupos(dadosGrupos.dados!!)
        }
    }

    // Configura o adaptador que exibe os grupos de produtos
    private fun configurarAdaptadorGrupos(grupos: Grupos) {
        // Instancia o adaptador passando os grupos e número de colunas
        val adaptador = AdaptadorGruposProdutos(grupos, qtdColunasGrupos, this@BalcaoActivity)

        // Define o comportamento ao clicar em um grupo
        adaptador.definirOuvinte(object : AdaptadorGruposProdutos.AoClicarNoItem {
            override fun aoClicar(grupoId: Int, grupoNome: String, grupoPizza: Int) {
                // Inicia a tela de produtos do grupo selecionado
                iniciarAtividadeProdutos(grupoId, grupoNome, grupoPizza)
            }
        })

        // Configura o RecyclerView com layout em grade e aplica o adaptador
        recyclerViewGrupos.layoutManager = GridLayoutManager(this, qtdColunasGrupos)
        recyclerViewGrupos.adapter = adaptador
    }

    // Inicia a activity que exibe os produtos de um grupo específico
    private fun iniciarAtividadeProdutos(grupoId: Int, grupoNome: String, grupoPizza: Int) {
        val intentProdutos = Intent(
            this@BalcaoActivity, ProdutosActivity::class.java
        ).apply {
            // Envia os dados necessários para a próxima tela (ProdutosActivity)
            putExtra("sequencia", numeroBalcao)
            putExtra("grupoId", grupoId)
            putExtra("grupoNome", grupoNome)
            putExtra("grupoPizza", grupoPizza)
            putExtra("comandaId", codigoComanda)
            putExtra("clienteNome", editNomeCliente.text.toString().trim())
            putExtra("numeroClientes", 1)
        }

        // Inicia a tela de produtos
        startActivity(intentProdutos)
    }
}