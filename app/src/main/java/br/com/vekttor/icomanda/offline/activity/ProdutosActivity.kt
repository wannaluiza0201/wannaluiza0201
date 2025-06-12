package br.com.vekttor.icomanda.offline.activity

import android.content.Intent
import android.os.Bundle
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
import br.com.vekttor.icomanda.offline.adaptador.AdaptadorProdutos
import br.com.vekttor.icomanda.offline.dado.api.BuscarFormatarDadosApi
import br.com.vekttor.icomanda.offline.dado.dto.ComandaCabecalho
import br.com.vekttor.icomanda.offline.dado.dto.ComandaSqlite
import br.com.vekttor.icomanda.offline.dado.dto.MesaBalcaoSqlite
import br.com.vekttor.icomanda.offline.dado.dto.ProdutoDadosRes
import br.com.vekttor.icomanda.offline.dado.dto.ProdutoSqlite
import br.com.vekttor.icomanda.offline.dado.dto.ProdutosPorGrupoIdRes
import br.com.vekttor.icomanda.offline.dado.sqlite.CRUDCompartilhados
import br.com.vekttor.icomanda.offline.dado.sqlite.DBConstantes
import br.com.vekttor.icomanda.offline.modelo.ItemListaProduto
import br.com.vekttor.icomanda.offline.utilitario.BtnsCompartilhadosNavGrupoProduto
import br.com.vekttor.icomanda.offline.utilitario.ObterDataHora
import br.com.vekttor.icomanda.offline.utilitario.TextToasts
import kotlinx.coroutines.launch
import kotlin.text.toFloat

class ProdutosActivity : AppCompatActivity() {
    private lateinit var editNomeCliente: EditText
    private lateinit var editNumeroClientes: EditText
    private lateinit var txtMesaSequencia: TextView
    private lateinit var txtNomeGrupo: TextView
    private lateinit var recyclerProdutos: RecyclerView
    private lateinit var barraProgresso: ProgressBar
    private lateinit var btnVerConta: Button
    private lateinit var btnConfirmar: Button
    private lateinit var btnImprimir: Button
    private lateinit var btnDividirComanda: Button
    private lateinit var crudCompartilhados: CRUDCompartilhados
    private lateinit var btnFinalizarPizza: Button

    private var numeroMesa: String? = null
    private var sequencia: Int = 0
    private var grupoId: Int = 0
    private var grupoNome: String? = null
    private var grupoPizza: Int? = 0
    private var grupoModalidadePizza: String? = null
    private var comandaId: Int = 0
    private var idProdutoSqlite: Int = 0
    private var mesaDividida: Boolean = false
    private var pediuConta: Boolean = false
    private var clienteNome: String? = null
    private var numeroClientes: Int = 1
    private var numeroColunasProdutos: Int = 2
    private lateinit var adaptadorProdutos: AdaptadorProdutos

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_produtos)

        // Inicializa o CRUD de dados compartilhados
        crudCompartilhados = CRUDCompartilhados(this)

        // Recupera os dados passados via Intent
        recuperarDadosIntent()

        // Inicializa todos os componentes da UI
        inicializarComponentesUI()

        // Configura os campos iniciais da tela
        configurarCamposIniciais()

        // Executa operações assíncronas relacionadas às preferências e renderização de produtos
        lifecycleScope.launch {
            // Verifica se a edição do número de clientes está habilitada conforme configuração do sistema
            val autorizaPessoasMesa = crudCompartilhados.buscarStringTabela(
                DBConstantes.TABELA_PREFERENCIAS_SISTEMA,
                DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_AUTORIZA_QUANTIDADE_MESA
            )?.toIntOrNull() ?: 0

            editNumeroClientes.isEnabled = autorizaPessoasMesa != 1

            // Obtém o número de colunas configurado pelo usuário, se existir
            numeroColunasProdutos = obterNumeroColunas() ?: numeroColunasProdutos

            // Renderiza os produtos na tela
            renderizarProdutos()
        }

        // Configura os ouvintes (listeners) dos botões da tela
        configurarOuvintesBotoes()
    }

    override fun onBackPressed() {
        // Verifica se o grupo atual é de pizza e se existe um produto já inserido no SQLite
        if (grupoPizza == 1 && idProdutoSqlite > 0) {

            // Exibe um diálogo de confirmação antes de sair da tela
            val dialog = android.app.AlertDialog.Builder(this)
                .setTitle(getString(R.string.deseja_sair_pergunta)) // Título do diálogo
                .setMessage(getString(R.string.voc_est_montando_uma_pizza_deseja_descartar_as_altera_es)) // Mensagem explicando que as alterações serão perdidas
                .setPositiveButton("Sim") { _, _ ->
                    // Se o usuário confirmar, exclui o produto salvo no SQLite e volta à tela anterior
                    lifecycleScope.launch {
                        crudCompartilhados.deletarProdutoPorId(idProdutoSqlite)
                        super.onBackPressed()
                    }
                }
                .setNegativeButton(
                    getString(R.string.cancelar_min),
                    null
                ) // Se o usuário cancelar, nada acontece
                .create()

            dialog.show() // Exibe o diálogo
        } else {
            // Caso não esteja montando uma pizza, permite o comportamento padrão do botão voltar
            super.onBackPressed()
        }
    }

    // Inicializa os componentes da interface com os elementos da tela
    private fun inicializarComponentesUI() {
        editNomeCliente = findViewById(R.id.editClientName)
        editNumeroClientes = findViewById(R.id.editNumeroClientes)
        txtMesaSequencia = findViewById(R.id.tableSeqId)
        txtNomeGrupo = findViewById(R.id.txtGroupNameActProd)
        barraProgresso = findViewById<ProgressBar>(R.id.progBarProdAct)
            .apply { visibility = View.VISIBLE }
        recyclerProdutos = findViewById(R.id.recycler_products)
        btnVerConta = findViewById(R.id.btnViewAccount)
        btnImprimir = findViewById(R.id.btnPrint)
        btnConfirmar = findViewById(R.id.btnConfirm)

        // Botão de dividir comanda começa desabilitado
        btnDividirComanda = findViewById<Button?>(R.id.btnDivideCommand).apply {
            isEnabled = false
            alpha = 0.2f
        }

        btnFinalizarPizza = findViewById(R.id.btnFinalizarPizza)

        // Configura ação do botão de finalizar pizza
        btnFinalizarPizza.setOnClickListener {
            // Obtém os sabores selecionados e subgrupos com mínimo não respeitado
            val saboresSelecionados = adaptadorProdutos.obterSaboresSelecionados()
            val subgrupoMinimos = adaptadorProdutos.obterSubgruposComMinimosNaoRespeitados()

            when {
                // Nenhum sabor selecionado
                saboresSelecionados.isEmpty() -> {
                    TextToasts.short(this@ProdutosActivity, R.string.selecione_sabor)
                }

                // Existem subgrupos com número mínimo de seleção não respeitado
                subgrupoMinimos.isNotEmpty() -> {
                    val nomeGrupos = subgrupoMinimos.joinToString { it }
                    TextToasts.long(
                        this@ProdutosActivity,
                        R.string.selecione_minimos_por_grupo,
                        nomeGrupos
                    )
                }

                // Tudo ok, mostra confirmação
                else -> {
                    mostrarDialogConfirmacaoPizza()
                }
            }
        }

        // Define o nome do grupo atual no TextView
        txtNomeGrupo.text = grupoNome
    }

    // Recupera dados enviados via Intent (dados da comanda e contexto)
    private fun recuperarDadosIntent() {
        numeroMesa = intent.getStringExtra("numeroMesa") ?: "0"
        sequencia = intent.getIntExtra("sequencia", 0)
        grupoId = intent.getIntExtra("grupoId", 0)
        grupoNome = intent.getStringExtra("grupoNome")
        grupoPizza = intent.getIntExtra("grupoPizza", 0)
        comandaId = intent.getIntExtra("comandaId", 0)
        clienteNome = intent.getStringExtra("clienteNome")
        numeroClientes = intent.getIntExtra("numeroClientes", 1)
        mesaDividida = intent.getBooleanExtra("mesaDividida", false)
        pediuConta = intent.getBooleanExtra("pediuConta", false)
    }

    // Preenche os campos da tela com os dados recuperados e configura o texto do identificador de mesa/seq
    private fun configurarCamposIniciais() {
        editNumeroClientes.setText(numeroClientes.toString())
        editNumeroClientes.clearFocus()

        // Mostra a sequência, mesa ou "0" no campo de identificação
        txtMesaSequencia.text = when {
            mesaDividida -> "  +"
            sequencia != 0 -> "Seq: $sequencia"
            numeroMesa != "0" -> "M: $numeroMesa"
            else -> "0"
        }

        // Preenche o nome do cliente, se disponível
        editNomeCliente.setText(clienteNome ?: "")
    }

    // Recupera das preferências do usuário o número de colunas para exibir os produtos
    private suspend fun obterNumeroColunas(): Int? {
        return crudCompartilhados.buscarInteiroTabela(
            DBConstantes.TABELA_PREFERENCIAS_USUARIO,
            DBConstantes.COLUNA_PREFERENCIAS_USUARIO_INDICAR_PRODUTOS
        )
    }

    // Função responsável por buscar os produtos do grupo na API e exibir na tela
    private suspend fun renderizarProdutos() {
        // Faz a requisição para buscar os produtos pelo ID do grupo
        val resposta = BuscarFormatarDadosApi.buscarProdutosPorGrupoId(this, grupoId)

        // Se não houver dados na resposta, encerra a função
        val dados = resposta.dados ?: return

        // Define a modalidade da pizza (padrão: "maior_valor")
        grupoModalidadePizza = dados.grupo.modalidadePizza ?: "maior_valor"

        // Esconde a barra de progresso após carregar os dados
        barraProgresso.visibility = View.GONE

        // Lista unificada que conterá apenas os produtos principais inicialmente
        val listaUnificada = mutableListOf<ItemListaProduto>()

        // Adiciona cada produto principal à lista
        dados.data.forEach {
            listaUnificada.add(ItemListaProduto.ProdutoItem(it))
        }

        // Chama a função para exibir os produtos formatados no RecyclerView
        exibirProdutosUnificados(
            itens = listaUnificada,
            produtosDoGrupo = dados,
            subgruposComAdicional = emptyMap(),
            idSelecionado = null
        )
    }

    // Exibe os produtos formatados no RecyclerView com suporte a grid e configuração de pizza
    private fun exibirProdutosUnificados(
        itens: List<ItemListaProduto>,
        produtosDoGrupo: ProdutosPorGrupoIdRes,
        subgruposComAdicional: Map<Int, Pair<Int, Int>>,
        idSelecionado: Int? = null // Produto selecionado previamente (se houver)
    ) {
        // Define o nome do grupo no TextView
        txtNomeGrupo.text = grupoNome

        // Cria o gerenciador de layout com a quantidade de colunas definida
        val layoutManager = GridLayoutManager(this, numeroColunasProdutos)

        // Configura como os itens vão ocupar o espaço na grid
        layoutManager.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
            override fun getSpanSize(position: Int): Int {
                // Títulos de subgrupos ocupam todas as colunas, produtos apenas uma
                return when (itens[position]) {
                    is ItemListaProduto.SubgrupoTitulo -> numeroColunasProdutos
                    is ItemListaProduto.ProdutoItem -> 1
                }
            }
        }

        recyclerProdutos.layoutManager = layoutManager

        // Mapeia os índices dos produtos principais (sem subgrupo)
        val indicesPrincipais = itens.mapIndexedNotNull { index, item ->
            if (item is ItemListaProduto.ProdutoItem && item.produto.produtoGrupoId == null) {
                index
            } else null
        }.toSet()

        // Inicializa o adaptador com os itens e define no RecyclerView
        adaptadorProdutos = AdaptadorProdutos(this, itens, numeroColunasProdutos)
        recyclerProdutos.adapter = adaptadorProdutos

        // Define o ID do produto principal já armazenado no SQLite (se houver)
        adaptadorProdutos.definirProdutoPrincipalSqliteId(idProdutoSqlite)

        // Recupera a quantidade máxima de sabores (se houver um produto selecionado)
        val saboresMax = itens.filterIsInstance<ItemListaProduto.ProdutoItem>()
            .firstOrNull { it.produto.id == idSelecionado }?.produto?.saboresMaximo

        // Configura o modo de seleção de sabores caso seja um grupo de pizza
        adaptadorProdutos.configurarModoPizza(
            ehPizza = grupoPizza == 1,
            indicesPrincipais = indicesPrincipais,
            saboresMax = saboresMax,
            subgruposAdicionais = subgruposComAdicional
        )

        // Define qual produto está selecionado (se houver)
        adaptadorProdutos.definirProdutoPrincipalSelecionado(idSelecionado)

        // Define o ouvinte de clique no produto para tratar a seleção
        adaptadorProdutos.definirOuvinteClique { produtoCodigo ->
            val produto = (itens.find {
                it is ItemListaProduto.ProdutoItem && it.produto.id == produtoCodigo
            } as? ItemListaProduto.ProdutoItem)?.produto

            // Se o produto for encontrado, trata o clique
            produto?.let { tratarCliqueProduto(it.id, produtosDoGrupo) }
        }

        // Define o ouvinte de toque longo no produto para excluir o último inserido
        adaptadorProdutos.definirOuvinteToque { produtoCodigo ->
            lifecycleScope.launch {
                crudCompartilhados.deletarUtimoProdutoInserido(produtoCodigo)
            }
        }
    }

    // Função chamada quando o usuário clica em um produto da lista
    private fun tratarCliqueProduto(produtoId: Int, produtosDoGrupo: ProdutosPorGrupoIdRes) {
        val produtoSelecionado = produtosDoGrupo.data.find { it.id == produtoId }

        produtoSelecionado?.let { produto ->

            lifecycleScope.launch {

                // 👉 Se for um produto de balança, exibe o diálogo de quantidade
                if (produto.tipo == "balanca") {
                    exibirDialogQuantidadeBalanca(produto, produtosDoGrupo)
                    return@launch
                }

                // 👉 Se for pizza, remove o produto anterior antes de inserir o novo
                if (grupoPizza == 1 && idProdutoSqlite > 0) {
                    crudCompartilhados.deletarProdutoPorId(idProdutoSqlite)
                }

                // 👉 Insere o produto na comanda e armazena o ID retornado
                idProdutoSqlite = inserirProdutoNaComanda(produtoSelecionado)

                // 🍕 Caso o grupo seja de pizza
                if (grupoPizza == 1) {
                    atualizarEstadoBotaoConfirmar()
                    adaptadorProdutos.definirProdutoPrincipalSqliteId(idProdutoSqlite)

                    // Exibe o spinner enquanto busca os opcionais
                    barraProgresso.visibility = View.VISIBLE

                    val opcionaisResposta = BuscarFormatarDadosApi.buscarOpcionaisPorProdutoId(
                        this@ProdutosActivity,
                        produto.id
                    )
                    val opcionais = opcionaisResposta.dados?.opcionais ?: emptyList()

                    // Armazena os subgrupos que têm adicionais obrigatórios
                    val subgruposComAdicional = mutableMapOf<Int, Pair<Int, Int>>()
                    val listaUnificada = mutableListOf<ItemListaProduto>()

                    // Adiciona os produtos principais na lista
                    produtosDoGrupo.data.forEach {
                        listaUnificada.add(ItemListaProduto.ProdutoItem(it))
                    }

                    // Adiciona os opcionais à lista unificada
                    opcionais.forEach { opcional ->
                        val grupoOp = opcional.grupoOpcional
                        if (opcional.adicional == "1") {
                            subgruposComAdicional[grupoOp.id] = opcional.min to opcional.max
                        }
                        listaUnificada.add(ItemListaProduto.SubgrupoTitulo(grupoOp.nome))
                        grupoOp.produtos.forEach { produtoSubgrupo ->
                            val adaptado = ProdutoDadosRes(
                                id = produtoSubgrupo.id,
                                nome = produtoSubgrupo.nome,
                                descricao = "",
                                precoVenda = produtoSubgrupo.precoVenda,
                                tipo = "normal",
                                saboresMaximo = produtoSubgrupo.saboresMaximo,
                                produtoGrupoId = grupoOp.id
                            )
                            listaUnificada.add(ItemListaProduto.ProdutoItem(adaptado))
                        }
                    }

                    // Esconde o spinner após o carregamento
                    barraProgresso.visibility = View.GONE

                    // Exibe a lista completa de produtos e opcionais
                    exibirProdutosUnificados(
                        itens = listaUnificada,
                        produtosDoGrupo = produtosDoGrupo,
                        subgruposComAdicional = subgruposComAdicional,
                        idSelecionado = produto.id
                    )
                }

                // Se não for pizza e tiver opcionais, abre a tela de adicionais
                if (grupoPizza != 1 && produtosDoGrupo.grupo.temOpcionais) {
                    iniciarItensAdicionaisActivity(produto.id)
                }
            }
        }
    }

    // Função que inicia a tela de opcionais/adicionais para o produto selecionado
    private fun iniciarItensAdicionaisActivity(produtoId: Int) {
        val intentAdicionaisActivity = Intent(
            this, ItensAdicionaisActivity::class.java
        ).apply {
            putExtra("produtoId", produtoId)
            putExtra("idProdutoSqlite", idProdutoSqlite)
        }
        startActivity(intentAdicionaisActivity)
    }

    // Configura os ouvintes (listeners) dos botões principais da tela
    private fun configurarOuvintesBotoes() {
        // Desabilita os botões se ainda não houver comanda
        if (comandaId == 0) {
            btnVerConta.apply {
                isEnabled = false
                alpha = 0.5f
            }
            btnImprimir.apply {
                isEnabled = false
                alpha = 0.5f
            }
        }

        // Define o clique no botão "Ver Conta"
        BtnsCompartilhadosNavGrupoProduto.setarOuvinteVerConta(
            btnVerConta,
            this,
            ComandaCabecalho(numeroMesa!!, sequencia, comandaId, ""),
            pediuConta
        )

        // Define o clique no botão "Imprimir"
        BtnsCompartilhadosNavGrupoProduto.setarOuvinteImprimir(btnImprimir, this)

        // Define o clique no botão "Confirmar"
        BtnsCompartilhadosNavGrupoProduto.setarOuvinteConfirmar(btnConfirmar, this) {
            crudCompartilhados.atualizarCabecalhoComanda(
                comandaId = 1,
                clienteNome = editNomeCliente.text.toString().trim(),
                numPessoas = editNumeroClientes.text.toString().toIntOrNull() ?: 1
            )
        }
    }

    private fun mostrarDialogConfirmacaoPizza() {
        // Infla o layout customizado do diálogo de confirmação
        val dialogView = layoutInflater.inflate(R.layout.dialog_confirmar_pizza, null)

        // Obtém as referências dos componentes de UI do diálogo
        val txtDescricao = dialogView.findViewById<TextView>(R.id.txtDescricaoDialog)
        val btnCancelar = dialogView.findViewById<Button>(R.id.btnCancelarDialog)
        val btnAdicionar = dialogView.findViewById<Button>(R.id.btnAdicionarDialog)

        // Busca o nome do produto principal (pizza base) e os sabores selecionados
        val nomePrincipal = adaptadorProdutos.obterNomeProdutoPrincipal() ?: "Pizza"
        val sabores = adaptadorProdutos.obterSaboresSelecionados()
        val adicionais = adaptadorProdutos.obterSaboresSelecionados(false)

        // Filtra a lista de produtos para obter os detalhes dos sabores selecionados
        val todosProdutos = adaptadorProdutos.itens
            .filterIsInstance<ItemListaProduto.ProdutoItem>()
            .map { it.produto }

        val saboresSelecionados = todosProdutos.filter { sabores.contains(it.nome) }

        // Calcula o preço da pizza de acordo com a modalidade
        val precoPizza = when (grupoModalidadePizza) {
            "proporcional" -> saboresSelecionados.map { it.precoVenda }.average()
            else -> saboresSelecionados.maxOfOrNull { it.precoVenda } ?: 0.0
        }

        // Monta a descrição com os sabores e valor final
        val descricao = buildString {
            append("$nomePrincipal\n")
            var qtd = sabores.size
            sabores.forEach {
                val fracao = if (qtd > 1) "1/$qtd " else ""
                append("- $fracao$it\n")
            }
            qtd = adicionais.size
            adicionais.forEach {
                append("- $$it\n")
            }
            append("\nValor da pizza: R$ ${String.format("%.2f", precoPizza)}")
        }

        txtDescricao.text = descricao.trim() // Define o texto da descrição no diálogo

        // Cria e configura o diálogo
        val dialog = android.app.AlertDialog.Builder(this)
            .setView(dialogView)
            .setCancelable(false)
            .create()

        // Ação do botão "Cancelar" → descarta a pizza e reinicia a tela
        btnCancelar.setOnClickListener {
            lifecycleScope.launch {
                crudCompartilhados.deletarProdutoPorId(idProdutoSqlite)
                dialog.dismiss()

                val intent = intent
                finish()
                startActivity(intent)
            }
        }

        // Ação do botão "Adicionar" → confirma a pizza e atualiza os sabores
        btnAdicionar.setOnClickListener {
            lifecycleScope.launch {
                crudCompartilhados.atualizaSaboresPizza(idProdutoSqlite, sabores.size)

                dialog.dismiss()
                val intent = intent
                finish()
                overridePendingTransition(0, 0) // Remove animação de transição
                startActivity(intent)
                overridePendingTransition(0, 0)
            }
        }

        dialog.show() // Exibe o diálogo na tela
    }

    private fun atualizarEstadoBotaoConfirmar() {
        // Torna o botão "Finalizar Pizza" visível
        btnFinalizarPizza.visibility = View.VISIBLE

        // Desativa o botão "Confirmar" e reduz a opacidade para indicar que está inativo
        btnConfirmar.isEnabled = false
        btnConfirmar.alpha = 0.5f
    }

    private fun exibirDialogQuantidadeBalanca(
        produto: ProdutoDadosRes,
        produtosDoGrupo: ProdutosPorGrupoIdRes
    ) {
        // Infla o layout do diálogo personalizado
        val dialogView = layoutInflater.inflate(R.layout.dialog_quantidade_balanca, null)

        // Referência para os elementos do layout
        val editGramas = dialogView.findViewById<EditText>(R.id.editGramas)
        val btnInserir = dialogView.findViewById<Button>(R.id.btnInserirGramas)
        val btnCancelar = dialogView.findViewById<Button>(R.id.btnCancelarGramas)

        // Criação do diálogo
        val dialog = android.app.AlertDialog.Builder(this)
            .setView(dialogView)
            .setCancelable(false) // Usuário não pode fechar o diálogo tocando fora
            .create()

        // Ação ao clicar em "Cancelar" → fecha o diálogo
        btnCancelar.setOnClickListener { dialog.dismiss() }

        // Ação ao clicar em "Inserir"
        btnInserir.setOnClickListener {
            // Converte o texto digitado em número, trocando vírgula por ponto
            val qtdGramas = editGramas.text.toString().replace(",", ".").toDoubleOrNull()

            // Validação: se não for um número ou for menor/igual a zero, mostra erro
            if (qtdGramas == null || qtdGramas <= 0f) {
                TextToasts.short(this, R.string.informe_uma_quantidade_valida)
                return@setOnClickListener
            }

            // Insere o produto na comanda com a quantidade informada
            lifecycleScope.launch {
                idProdutoSqlite = inserirProdutoNaComanda(produto, qtdGramas)
                dialog.dismiss()
            }
        }

        // Exibe o diálogo
        dialog.show()
    }

    private suspend fun inserirProdutoNaComanda(
        produto: ProdutoDadosRes, quantidade: Double = 1.0
    ): Int {

        // Calcula o preço total com base no tipo de produto
        val precoCalculado = if (produto.tipo == "balanca") {
            quantidade * produto.precoVenda // Ex: 100g * R$ 5,00 / 100g
        } else {
            produto.precoVenda
        }

        // Insere os dados no banco de dados SQLite com as entidades:
        // - MesaBalcaoSqlite
        // - ComandaSqlite
        // - ProdutoSqlite
        return crudCompartilhados.inserirProdutoSqlite(
            MesaBalcaoSqlite(
                id = 0,
                numero = numeroMesa!!.toFloat().toInt(), // Converte de string "1" para int
                sequencia = sequencia,
                null
            ),
            ComandaSqlite(
                id = 0,
                idMesasBalcao = 0,
                numero = comandaId,
                tipo = if (numeroMesa == "0") "balcao" else "mesa",
                clienteNome = clienteNome ?: "",
                dataHoraAlteracao = ObterDataHora.dataHoraAtual(),
                numPessoas = numeroClientes,
                observacao = "",
                null
            ),
            ProdutoSqlite(
                id = 0,
                idComanda = 0,
                codigo = produto.id,
                nome = produto.nome,
                qtd = quantidade,
                preco = precoCalculado.toFloat(), // Cast explícito para Float
                observacao = "",
                null
            )
        )
    }
}