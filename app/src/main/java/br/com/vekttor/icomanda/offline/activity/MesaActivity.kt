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
import br.com.vekttor.icomanda.offline.dado.dto.ComandaResposta
import br.com.vekttor.icomanda.offline.dado.dto.ProdutoDadosRes
import br.com.vekttor.icomanda.offline.dado.dto.ComandaCabecalho
import br.com.vekttor.icomanda.offline.dado.dto.Grupos
import br.com.vekttor.icomanda.offline.dado.sqlite.CRUDCompartilhados
import br.com.vekttor.icomanda.offline.dado.sqlite.DBConstantes
import br.com.vekttor.icomanda.offline.fragmento.DialogGenerico
import br.com.vekttor.icomanda.offline.utilitario.BtnsCompartilhadosNavGrupoProduto
import br.com.vekttor.icomanda.offline.utilitario.Comanda
import br.com.vekttor.icomanda.offline.utilitario.ProdutosBuscadosHelper
import br.com.vekttor.icomanda.offline.utilitario.ValoresUteis
import br.com.vekttor.icomanda.offline.fragmento.DialogPessoasNaMesa
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.toString

class MesaActivity : AppCompatActivity() {
    private lateinit var crudCompartilhados: CRUDCompartilhados
    private lateinit var recyclerViewGrupos: RecyclerView
    private lateinit var recyclerProdutosBuscados: RecyclerView
    private lateinit var txtIdMesa: TextView
    private lateinit var edtBuscarProduto: EditText
    private lateinit var editNomeCliente: EditText
    private lateinit var editNumeroClientes: EditText
    private lateinit var progressoMesa: ProgressBar
    private lateinit var btnDividirComanda: Button
    private lateinit var btnVerConta: Button
    private lateinit var btnConfirmar: Button
    private lateinit var btnReimprimir: Button
    private lateinit var pessoasNaMesa: String

    private var buscaProdutosJob: Job? = null
    private var nomeWatcher: TextWatcher? = null
    private var numeroWatcher: TextWatcher? = null
    private var numeroMesa: String = ""
    private var numeroClientes: Int = 1
    private var textoMesa: String = ""
    private var codigoComanda: Int = 0
    private var nomeCliente: String = ""
    private var numeroMesaAtual: Float = 0.0f
    private var mesaDividida: Boolean = false
    private var pediuConta: Boolean = false
    private var comandaInserida: Boolean = false
    private var checkin: Boolean = false
    private var qtdColunasGrupos: Int = 4
    private var qtdColunasProdutos: Int = 2
    private var comandaBuscada: ComandaResposta? = null
    private var autorizaPessoasMesa: Int = 0

    // Sobrescreve o comportamento do botão "Voltar"
    override fun onBackPressed() {
        lifecycleScope.launch {
            // Verifica se existem lançamentos (produtos adicionados)
            val lancamentos = crudCompartilhados.buscarProdutosSqlite()

            // Se houver lançamentos, exibe um diálogo de confirmação antes de sair
            if (lancamentos.isNotEmpty()) exibirDialogoConfirmacaoSaida()
            else super.onBackPressed() // Caso contrário, volta normalmente
        }
    }

    // Exibe um diálogo perguntando se o usuário realmente deseja sair e perder os dados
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

    // Método chamado ao criar a activity (inicialização da tela)
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_mesa)

        // Inicializa o CRUD compartilhado
        crudCompartilhados = CRUDCompartilhados(this)

        // Inicializa os componentes da tela
        inicializarComponentes()

        // Define os listeners (eventos de clique, etc.)
        inicializarListeners()

        // Carrega as configurações do banco de dados
        carregarConfiguracoesBanco()

        // Verifica se é obrigatório informar a quantidade de pessoas na mesa
        lifecycleScope.launch {
            verificarExigirPessoasNaMesa()
        }
    }

    // Método chamado quando a activity volta ao foco (reexibição da tela)
    override fun onResume() {
        super.onResume()

        lifecycleScope.launch {
            // Remove os TextWatchers para evitar duplicidade ao reatribuir
            removerTextWatchers()

            // Busca e preenche os dados da comanda (cliente e número de pessoas)
            Comanda.buscarEPreencherComanda(
                this@MesaActivity, codigoComanda, editNomeCliente, editNumeroClientes
            )

            // Reatribui os TextWatchers nos campos de texto
            adicionarTextWatchers()
        }
    }

    /**
     * Inicializa os componentes da interface gráfica, recuperando os elementos do layout
     * e carregando os dados recebidos via `Intent` (como número da mesa, ID da comanda, nome do cliente etc).
     * Também limpa o foco dos campos de texto e define o texto de identificação da mesa na tela.
     */
    private fun inicializarComponentes() {
        // Recupera os componentes da interface pelo ID do layout
        editNomeCliente = findViewById(R.id.editClientName)
        edtBuscarProduto = findViewById(R.id.editFindProdTableAct)
        editNumeroClientes = findViewById(R.id.editNumeroClientes)
        btnDividirComanda = findViewById(R.id.btnDivideCommand)
        btnVerConta = findViewById(R.id.btnViewAccount)
        btnReimprimir = findViewById(R.id.btnPrint)
        btnConfirmar = findViewById(R.id.btnConfirm)
        progressoMesa = findViewById(R.id.progBarTableAct)
        txtIdMesa = findViewById(R.id.tableSeqId)
        recyclerViewGrupos = findViewById(R.id.recycler_groups_table)
        recyclerProdutosBuscados = findViewById(R.id.recycler_searched_products_table_atc)

        // Remove foco inicial dos campos de texto
        editNomeCliente.clearFocus()
        edtBuscarProduto.clearFocus()

        // Exibe a barra de progresso inicialmente
        progressoMesa.visibility = View.VISIBLE

        // Recupera dados da comanda e da mesa passados pela Intent
        numeroMesa = intent.getStringExtra("mesaNumero").toString()
        codigoComanda = intent.getIntExtra("comandaId", 0)
        nomeCliente = intent.getStringExtra("clienteNome").toString()
        numeroClientes = intent.getIntExtra("numeroClientes", 1)
        pediuConta = intent.getBooleanExtra("pediuConta", false)
        checkin = intent.getBooleanExtra("checkin", false)

        // Converte o número da mesa para float e depois para inteiro
        numeroMesaAtual = ValoresUteis.extrairFloatDaString(numeroMesa) ?: 0.0f
        textoMesa = ValoresUteis.transformaFloatEmInteiro(numeroMesaAtual).toString()

        // Define o texto identificador da mesa com base no tipo (checkin ou não)
        if (checkin) txtIdMesa.text = "Seq: $textoMesa"
        else txtIdMesa.text = "M: $textoMesa"
    }

    /**
     * Configura os ouvintes (listeners) dos botões e do campo de busca.
     * Também define regras de visibilidade e interatividade com base nas condições da comanda.
     */
    private fun inicializarListeners() {
        // Se estiver no modo checkin, oculta o botão de dividir comanda
        if (checkin) btnDividirComanda.visibility = View.GONE
        else btnDividirComanda.setOnClickListener { exibirDialogoDividirComanda() }

        // Se não houver comanda ativa, desabilita o botão de ver conta
        if (codigoComanda == 0) {
            btnVerConta.isEnabled = false
            btnVerConta.alpha = 0.5f
        }

        // Define o comportamento dos botões compartilhados (ver conta, reimprimir e confirmar)
        BtnsCompartilhadosNavGrupoProduto.setarOuvinteVerConta(
            btnVerConta, this, ComandaCabecalho(
                numeroMesa, 0, codigoComanda, ""
            ), pediuConta
        )
        BtnsCompartilhadosNavGrupoProduto.setarOuvinteImprimir(btnReimprimir, this)

        BtnsCompartilhadosNavGrupoProduto.setarOuvinteConfirmar(btnConfirmar, this) {
            // Atualiza os dados do cabeçalho da comanda (nome e número de pessoas)
            crudCompartilhados.atualizarCabecalhoComanda(
                comandaId = 1,
                clienteNome = editNomeCliente.text.toString().trim(),
                numPessoas = editNumeroClientes.text.toString().toIntOrNull() ?: 1
            )
        }

        // Listener do campo de busca de produtos
        edtBuscarProduto.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

            override fun afterTextChanged(s: Editable?) {
                val produtoBuscado = s.toString()

                // Cancela a busca anterior (se ainda estiver ativa)
                buscaProdutosJob?.cancel()

                if (produtoBuscado.isEmpty()) {
                    // Se o campo estiver vazio, exibe os grupos de produtos
                    recyclerViewGrupos.visibility = View.VISIBLE
                    recyclerProdutosBuscados.visibility = View.GONE
                } else {
                    // Se houver texto, inicia a busca pelos produtos
                    buscaProdutosJob = lifecycleScope.launch {
                        val produtosEncontrados = buscarProdutos(produtoBuscado)

                        val produtoInserido = ProdutosBuscadosHelper
                            .exibirProdutosBuscadosInserirNoClick(
                                context = this@MesaActivity,
                                produtos = produtosEncontrados,
                                numeroMesa = numeroMesa,
                                sequencia = 0,
                                comandaId = codigoComanda,
                                clienteNome = editNomeCliente.text.toString().trim(),
                                numPessoas = editNumeroClientes.text.toString().toIntOrNull() ?: 1,
                                comandaInserida = comandaInserida,
                                recyclerProdutosBuscados = recyclerProdutosBuscados,
                                recyclerViewGrupos = recyclerViewGrupos,
                                qtdColunasProdutos = qtdColunasProdutos,
                                crudCompartilhados = crudCompartilhados,
                                lifecycleScope = lifecycleScope
                            )

                        // Marca que a comanda foi inserida ao adicionar um produto
                        if (produtoInserido) comandaInserida = true
                    }
                }
            }
        })
    }

    private suspend fun verificarExigirPessoasNaMesa() {
        // Se já existe uma comanda ativa e o sistema **não obriga** informar pessoas, sai da função
        if (codigoComanda > 0 && autorizaPessoasMesa != 1) return

        // Busca da configuração que define se é obrigatório informar a quantidade de pessoas na mesa
        pessoasNaMesa = crudCompartilhados.buscarStringTabela(
            DBConstantes.TABELA_PREFERENCIAS_SISTEMA,
            DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_PESSOAS_MESA
        ) ?: "0"

        // Define se é obrigatório informar pessoas e se o botão de cancelar deve aparecer
        val exigePessoas = pessoasNaMesa == "1" || pessoasNaMesa == "3"
        val exibirBotaoCancelar = pessoasNaMesa == "3"

        // Se a configuração exige pessoas, exibe o diálogo personalizado
        if (exigePessoas) {
            DialogPessoasNaMesa(
                onConfirm = { quantidade ->
                    editNumeroClientes.setText(quantidade.toString())
                },
                exibirBotaoCancelar = exibirBotaoCancelar,
                onDismiss = {
                    // Ao fechar o diálogo (caso o botão cancelar seja clicado), preenche os dados da comanda
                    lifecycleScope.launch {
                        Comanda.buscarEPreencherComanda(
                            this@MesaActivity, codigoComanda, editNomeCliente, editNumeroClientes
                        )
                    }
                }
            ).show(supportFragmentManager, "DialogPessoasNaMesa")
        }
    }

    /**
    ** Função que busca produtos a partir de uma string de consulta (query)
    ** Essa função é 'suspend' porque realiza uma chamada de API (assíncrona)
     */
    private suspend fun buscarProdutos(query: String): List<ProdutoDadosRes> {

        // Se a query não estiver vazia ou em branco, usa como filtro; senão, passa null
        val nomeFiltro = if (query.isNotBlank()) query else null

        // Faz a requisição à API para buscar produtos com base no nome (mesmo que null)
        val resposta = BuscarFormatarDadosApi.buscarProdutosPorNome(this, nomeFiltro.toString())

        // Pega a lista de produtos retornados ou uma lista vazia se não vier nada
        val produtos = resposta.dados?.data ?: emptyList()

        // Filtra a lista para garantir que o nome do produto contenha a query (ignora maiúsculas/minúsculas)
        return produtos.filter { produto ->
            produto.nome.contains(query, ignoreCase = true)
        }
    }

    /**
    ** Exibe um diálogo perguntando se o usuário deseja dividir a comanda atual.
    ** Se confirmar, limpa os dados da comanda atual e prepara para uma nova.
     */
    private fun exibirDialogoDividirComanda() {
        DialogGenerico.exibir(
            contexto = this,
            corpo = getString(R.string.deseja_nova_comanda),
            permiteFechar = true,
            botoes = listOf(
                // Botão "Sim": realiza a divisão da comanda
                BotaoDialogo(getString(R.string.sim)) {
                    txtIdMesa.text = " +"
                    editNomeCliente.text.clear()
                    codigoComanda = 0
                    mesaDividida = true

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

    /**
    ** Carrega configurações do banco relacionadas à exibição de grupos, produtos e pessoas na mesa.
    ** Utiliza o lifecycleScope para fazer chamadas assíncronas seguras no contexto da Activity.
     */
    private fun carregarConfiguracoesBanco() {
        lifecycleScope.launch {
            // Busca a quantidade de colunas para exibir os grupos no layout, vinda das preferências do usuário.
            qtdColunasGrupos = crudCompartilhados.buscarInteiroTabela(
                DBConstantes.TABELA_PREFERENCIAS_USUARIO,
                DBConstantes.COLUNA_PREFERENCIAS_USUARIO_INDICAR_GRUPOS
            ) ?: qtdColunasGrupos // Se não encontrar no banco, mantém o valor atual.

            // Busca a quantidade de colunas para exibir os produtos no layout, vinda das preferências do usuário.
            qtdColunasProdutos = crudCompartilhados.buscarInteiroTabela(
                DBConstantes.TABELA_PREFERENCIAS_USUARIO,
                DBConstantes.COLUNA_PREFERENCIAS_USUARIO_INDICAR_PRODUTOS
            ) ?: qtdColunasProdutos // Se não encontrar, mantém o valor atual.

            // Verifica se o campo de número de clientes na mesa deve ser habilitado ou não.
            autorizaPessoasMesa = crudCompartilhados.buscarStringTabela(
                DBConstantes.TABELA_PREFERENCIAS_SISTEMA,
                DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_AUTORIZA_QUANTIDADE_MESA
            )?.toIntOrNull() ?: 0

            // Habilita o campo apenas se a configuração permitir.
            editNumeroClientes.isEnabled = autorizaPessoasMesa != 1

            // Após carregar as preferências, exibe os grupos de produtos na tela.
            exibirGrupos()
        }
    }

    //Busca os grupos via API e exibe-os no RecyclerView.
    private suspend fun exibirGrupos() {
        // Realiza a chamada à API (ou fonte de dados) para buscar os grupos
        val gruposDados = BuscarFormatarDadosApi.buscarGrupos(this)

        // Quando os dados forem retornados, executa o bloco com os grupos
        gruposDados.dados.let { grupos ->
            // Oculta a barra de progresso da tela (indicador de carregamento)
            progressoMesa.visibility = View.GONE

            // Torna o RecyclerView visível para mostrar os grupos
            recyclerViewGrupos.visibility = View.VISIBLE

            // Prepara o RecyclerView com os dados dos grupos (não pode ser nulo)
            prepararRecyclerViewGrupos(grupos!!)
        }
    }

    // Prepara e configura o RecyclerView que exibe os grupos de produtos.
    private fun prepararRecyclerViewGrupos(grupos: Grupos) {
        // Cria o adaptador, passando os dados dos grupos, número de colunas e contexto da activity.
        val adaptador = AdaptadorGruposProdutos(grupos, qtdColunasGrupos, this@MesaActivity)

        // Define o ouvinte de clique nos itens do adaptador (cada grupo).
        adaptador.definirOuvinte(object : AdaptadorGruposProdutos.AoClicarNoItem {
            override fun aoClicar(grupoId: Int, grupoNome: String, grupoPizza: Int) {
                // Quando um grupo for clicado, inicia a tela de produtos passando as informações da mesa e do grupo.
                val intentProduto = Intent(this@MesaActivity, ProdutosActivity::class.java).apply {
                    putExtra("numeroMesa", textoMesa)
                    putExtra("grupoId", grupoId)
                    putExtra("grupoNome", grupoNome)
                    putExtra("grupoPizza", grupoPizza)
                    putExtra("comandaId", codigoComanda)
                    putExtra("clienteNome", editNomeCliente.text.toString().trim())
                    putExtra(
                        "numeroClientes",
                        editNumeroClientes.text.toString().toIntOrNull() ?: 1
                    )
                    putExtra("mesaDividida", mesaDividida)
                    putExtra("pediuConta", pediuConta)
                }
                // Abre a tela ProdutosActivity
                startActivity(intentProduto)
            }
        })

        // Define o layout do RecyclerView como uma grade com o número de colunas configurado.
        recyclerViewGrupos.layoutManager = GridLayoutManager(this, qtdColunasGrupos)

        // Associa o adaptador configurado ao RecyclerView.
        recyclerViewGrupos.adapter = adaptador
    }

    // Adiciona TextWatchers para monitorar alterações nos campos de nome do cliente e número de pessoas.
    private fun adicionarTextWatchers() {
        // Watcher do campo nome do cliente
        nomeWatcher = object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                // Atualiza a comanda com o nome e o número de pessoas atualizados.
                Comanda.atualizarNomeOuPessoas(
                    this@MesaActivity, codigoComanda, editNomeCliente, editNumeroClientes
                )
            }

            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        }

        // Watcher do campo número de pessoas
        numeroWatcher = object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                // Atualiza a comanda com o nome e o número de pessoas atualizados.
                Comanda.atualizarNomeOuPessoas(
                    this@MesaActivity, codigoComanda, editNomeCliente, editNumeroClientes
                )
            }

            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        }

        // Aplica os watchers aos campos correspondentes.
        editNomeCliente.addTextChangedListener(nomeWatcher)
        editNumeroClientes.addTextChangedListener(numeroWatcher)
    }

    /**
    ** Remove os TextWatchers dos campos de nome do cliente e número de pessoas.
    ** Útil para evitar chamadas desnecessárias ao banco ou para evitar vazamento de memória.
     */
    private fun removerTextWatchers() {
        editNomeCliente.removeTextChangedListener(nomeWatcher)
        editNumeroClientes.removeTextChangedListener(numeroWatcher)
    }
}