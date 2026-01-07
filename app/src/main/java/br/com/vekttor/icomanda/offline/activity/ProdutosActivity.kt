package br.com.vekttor.icomanda.offline.activity

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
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
import br.com.vekttor.icomanda.offline.adaptador.AdaptadorProduto
import br.com.vekttor.icomanda.offline.dado.dto.ComandaCabecalho
import br.com.vekttor.icomanda.offline.dado.dto.ComandaSqlite
import br.com.vekttor.icomanda.offline.dado.dto.MesaBalcaoSqlite
import br.com.vekttor.icomanda.offline.dado.dto.ProdutoDadosRes
import br.com.vekttor.icomanda.offline.dado.dto.ProdutoSqlite
import br.com.vekttor.icomanda.offline.dado.dto.ProdutosPorGrupoIdRes
import br.com.vekttor.icomanda.offline.dado.sqlite.CRUDCompartilhados
import br.com.vekttor.icomanda.offline.dado.sqlite.DBConstantes
import br.com.vekttor.icomanda.offline.modelo.ItemListaProduto
import br.com.vekttor.icomanda.offline.dado.api.BuscarFormatarDadosApi
import br.com.vekttor.icomanda.offline.utilitario.BtnsCompartilhadosNavGrupoProduto
import br.com.vekttor.icomanda.offline.utilitario.ObterDataHora
import br.com.vekttor.icomanda.offline.utilitario.TextToasts
import kotlinx.coroutines.launch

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
    private lateinit var adaptadorProdutos: AdaptadorProduto


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_produtos)

        crudCompartilhados = CRUDCompartilhados(this)


        recuperarDadosIntent()
        inicializarComponentesUI()
        configurarCamposIniciais()



        lifecycleScope.launch {

            val autorizaPessoasMesa = crudCompartilhados.buscarStringTabela(
                DBConstantes.TABELA_PREFERENCIAS_SISTEMA,
                DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_AUTORIZA_QUANTIDADE_MESA
            )?.toIntOrNull() ?: 0

            editNumeroClientes.isEnabled = autorizaPessoasMesa != 1

            numeroColunasProdutos = obterNumeroColunas() ?: numeroColunasProdutos
            renderizarProdutos()
        }

        configurarOuvintesBotoes()
    }

    private fun inicializarComponentesUI() {
        editNomeCliente = findViewById(R.id.editClientName)
        editNumeroClientes = findViewById(R.id.editNumeroClientes)
        txtMesaSequencia = findViewById(
            R.id.tableSeqId
        )
        txtNomeGrupo = findViewById(R.id.txtGroupNameActProd)
        barraProgresso =
            findViewById<ProgressBar>(R.id.progBarProdAct).apply { visibility = View.VISIBLE }
        recyclerProdutos = findViewById(R.id.recycler_products)
        btnVerConta = findViewById(R.id.btnViewAccount)
        btnImprimir = findViewById(R.id.btnPrint)
        btnConfirmar = findViewById(R.id.btnConfirm)
        btnDividirComanda = findViewById<Button?>(R.id.btnDivideCommand).apply {
            isEnabled = false
            alpha = 0.2f
        }
        btnFinalizarPizza = findViewById(R.id.btnFinalizarPizza)

        btnFinalizarPizza.setOnClickListener {
            val saboresSelecionados = adaptadorProdutos.obterSaboresSelecionados()
            val subgrupoMinimos = adaptadorProdutos.obterSubgruposComMinimosNaoRespeitados()


            when {
                saboresSelecionados.isEmpty() -> {
                    TextToasts.short(this@ProdutosActivity, R.string.selecione_sabor)
                }

                subgrupoMinimos.isNotEmpty() -> {
                    val nomeGrupos = subgrupoMinimos.joinToString { it }
                    TextToasts.long(this@ProdutosActivity, R.string.selecione_minimos_por_grupo, nomeGrupos)
                }

                else -> {
                    mostrarDialogConfirmacaoPizza()
                }
            }
        }


        txtNomeGrupo.text = grupoNome


    }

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

    private fun configurarCamposIniciais() {
        editNumeroClientes.setText(numeroClientes.toString())
        editNumeroClientes.clearFocus()

        txtMesaSequencia.text = when {
            mesaDividida -> "  +"
            sequencia != 0 -> "Seq: $sequencia"
            numeroMesa != "0" -> "M: $numeroMesa"
            else -> "0"
        }

        editNomeCliente.setText(clienteNome ?: "")
    }

    private suspend fun obterNumeroColunas(): Int? {
        return crudCompartilhados.buscarInteiroTabela(
            DBConstantes.TABELA_PREFERENCIAS_USUARIO,
            DBConstantes.COLUNA_PREFERENCIAS_USUARIO_INDICAR_PRODUTOS
        )
    }

    private suspend fun renderizarProdutos() {
        val resposta = BuscarFormatarDadosApi.buscarProdutosPorGrupoId(this, grupoId)
        val dados = resposta.dados ?: return
        grupoModalidadePizza = dados.grupo.modalidadePizza ?: "maior_valor"

        barraProgresso.visibility = View.GONE

        val listaUnificada = mutableListOf<ItemListaProduto>()

        // Sempre mostra apenas os produtos principais inicialmente
        dados.data.forEach {
            listaUnificada.add(ItemListaProduto.ProdutoItem(it))
        }

        exibirProdutosUnificados(
            itens = listaUnificada,
            produtosDoGrupo = dados,
            subgruposComAdicional = emptyMap(),
            idSelecionado = null
        )
    }


    private fun exibirProdutosUnificados(
        itens: List<ItemListaProduto>,
        produtosDoGrupo: ProdutosPorGrupoIdRes,
        subgruposComAdicional: Map<Int, Pair<Int, Int>>,
        idSelecionado: Int? = null // ✅ novo parâmetro
    ) {
        txtNomeGrupo.text = grupoNome
        val layoutManager = GridLayoutManager(this, numeroColunasProdutos)

        layoutManager.spanSizeLookup = object : GridLayoutManager.SpanSizeLookup() {
            override fun getSpanSize(position: Int): Int {
                return when (itens[position]) {
                    is ItemListaProduto.SubgrupoTitulo -> numeroColunasProdutos
                    is ItemListaProduto.ProdutoItem -> 1
                }
            }
        }

        recyclerProdutos.layoutManager = layoutManager

        val indicesPrincipais = itens.mapIndexedNotNull { index, item ->
            if (item is ItemListaProduto.ProdutoItem && item.produto.produtoGrupoId == null) {
                index
            } else null
        }.toSet()

        adaptadorProdutos = AdaptadorProduto(this, itens, numeroColunasProdutos)
        recyclerProdutos.adapter = adaptadorProdutos

        adaptadorProdutos.definirProdutoPrincipalSqliteId(idProdutoSqlite)

        val saboresMax = itens.filterIsInstance<ItemListaProduto.ProdutoItem>()
            .firstOrNull { it.produto.id == idSelecionado }?.produto?.saboresMaximo

        adaptadorProdutos.configurarModoPizza(
            ehPizza = grupoPizza == 1,
            indicesPrincipais = indicesPrincipais,
            saboresMax = saboresMax,
            subgruposAdicionais = subgruposComAdicional
        )

        adaptadorProdutos.definirProdutoPrincipalSelecionado(idSelecionado)

        adaptadorProdutos.definirOuvinteClique { produtoCodigo ->
            val produto = (itens.find {
                it is ItemListaProduto.ProdutoItem && it.produto.id == produtoCodigo
            } as? ItemListaProduto.ProdutoItem)?.produto

            produto?.let { tratarCliqueProduto(it.id, produtosDoGrupo) }
        }

        adaptadorProdutos.definirOuvinteToque { produtoCodigo ->
            lifecycleScope.launch {
                crudCompartilhados.deletarUtimoProdutoInserido(produtoCodigo)
            }
        }
    }

    private fun configurarRecyclerView(produtosDoGrupo: ProdutosPorGrupoIdRes) {
        val layoutManager = GridLayoutManager(this, numeroColunasProdutos)
        recyclerProdutos.layoutManager = layoutManager

        val adaptador = AdaptadorProduto(this, produtosDoGrupo.data, numeroColunasProdutos)
        recyclerProdutos.adapter = adaptador

        adaptador.definirOuvinteClique { produtoCodigo ->
            tratarCliqueProduto(produtoCodigo, produtosDoGrupo)
        }

        adaptador.definirOuvinteToque { produtoCodigo ->
            lifecycleScope.launch {
                crudCompartilhados.deletarUtimoProdutoInserido(produtoCodigo)
            }
        }
    }

    private fun tratarCliqueProduto(produtoId: Int, produtosDoGrupo: ProdutosPorGrupoIdRes) {
        val produtoSelecionado = produtosDoGrupo.data.find { it.id == produtoId }

        produtoSelecionado?.let { produto ->

            lifecycleScope.launch {

                if (produto.tipo == "balanca") {
                    exibirDialogQuantidadeBalanca(produto, produtosDoGrupo)
                    return@launch
                }

                if (grupoPizza == 1 && idProdutoSqlite > 0) {
                    crudCompartilhados.deletarProdutoPorId(idProdutoSqlite)
                }
                idProdutoSqlite = inserirProdutoNaComanda(produtoSelecionado)


                if (grupoPizza == 1) {
                    atualizarEstadoBotaoConfirmar()
                    adaptadorProdutos.definirProdutoPrincipalSqliteId(idProdutoSqlite)

                    // ✅ MOSTRA o spinner antes de buscar os opcionais
                    barraProgresso.visibility = View.VISIBLE

                    val opcionaisResposta = BuscarFormatarDadosApi.buscarOpcionaisPorProdutoId(
                        this@ProdutosActivity,
                        produto.id
                    )
                    val opcionais = opcionaisResposta.dados?.opcionais ?: emptyList()

                    val subgruposComAdicional = mutableMapOf<Int, Pair<Int, Int>>()
                    val listaUnificada = mutableListOf<ItemListaProduto>()

                    produtosDoGrupo.data.forEach {
                        listaUnificada.add(ItemListaProduto.ProdutoItem(it))
                    }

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

                    // ✅ ESCONDE o spinner depois de montar tudo
                    barraProgresso.visibility = View.GONE

                    exibirProdutosUnificados(
                        itens = listaUnificada,
                        produtosDoGrupo = produtosDoGrupo,
                        subgruposComAdicional = subgruposComAdicional,
                        idSelecionado = produto.id
                    )
                }


                if (grupoPizza != 1 && produtosDoGrupo.grupo.temOpcionais) {
                    iniciarItensAdicionaisActivity(produto.id)
                }
            }
        }
    }


    private fun iniciarItensAdicionaisActivity(produtoId: Int) {
        val intentAdicionaisActivity = Intent(
            this, ItensAdicionaisActivity::class.java
        ).apply {
            putExtra("produtoId", produtoId)
            putExtra("idProdutoSqlite", idProdutoSqlite)
        }
        startActivity(intentAdicionaisActivity)
    }

    private fun configurarOuvintesBotoes() {
        if (comandaId == 0) {
            btnVerConta.apply {
                isEnabled = false
                alpha = 0.2f
            }
            btnImprimir.apply {
                isEnabled = false
                alpha = 0.2f
            }
        }

        BtnsCompartilhadosNavGrupoProduto.setarOuvinteVerConta(
            btnVerConta,
            this,
            ComandaCabecalho(numeroMesa!!, sequencia, comandaId, ""),
            pediuConta
        )
        BtnsCompartilhadosNavGrupoProduto.setarOuvinteImprimir(btnImprimir, this)
        BtnsCompartilhadosNavGrupoProduto.setarOuvinteConfirmar(btnConfirmar, this){
            crudCompartilhados.atualizarCabecalhoComanda(
                comandaId = 1,
                clienteNome = editNomeCliente.text.toString().trim(),
                numPessoas = editNumeroClientes.text.toString().toIntOrNull() ?: 1
            )
        }
    }

    private fun mostrarDialogConfirmacaoPizza() {
        val dialogView = layoutInflater.inflate(R.layout.dialog_confirmar_pizza, null)

        val txtDescricao = dialogView.findViewById<TextView>(R.id.txtDescricaoDialog)
        val btnCancelar = dialogView.findViewById<Button>(R.id.btnCancelarDialog)
        val btnAdicionar = dialogView.findViewById<Button>(R.id.btnAdicionarDialog)

        val nomePrincipal = adaptadorProdutos.obterNomeProdutoPrincipal() ?: "Pizza"
        val sabores = adaptadorProdutos.obterSaboresSelecionados()
        val adicionais = adaptadorProdutos.obterSaboresSelecionados(false)

        val todosProdutos = adaptadorProdutos.itens
            .filterIsInstance<ItemListaProduto.ProdutoItem>()
            .map { it.produto }

        val saboresSelecionados = todosProdutos.filter { sabores.contains(it.nome) }
        val precoPizza = when (grupoModalidadePizza) {
            "proporcional" -> saboresSelecionados.map { it.precoVenda }.average()
            else -> saboresSelecionados.maxOfOrNull { it.precoVenda } ?: 0.0
        }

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

        txtDescricao.text = descricao.trim()

        val dialog = android.app.AlertDialog.Builder(this)
            .setView(dialogView)
            .setCancelable(false)
            .create()

        btnCancelar.setOnClickListener {
            lifecycleScope.launch {
                crudCompartilhados.deletarProdutoPorId(idProdutoSqlite)
                dialog.dismiss()

                val intent = intent
                finish()
                startActivity(intent)
            }
        }

        btnAdicionar.setOnClickListener {
            lifecycleScope.launch {
                crudCompartilhados.atualizaSaboresPizza(idProdutoSqlite, sabores.size)

                dialog.dismiss()
                val intent = intent
                finish()
                overridePendingTransition(0, 0)
                startActivity(intent)
                overridePendingTransition(0, 0)
            }
        }

        dialog.show()
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        if (grupoPizza == 1 && idProdutoSqlite > 0) {
            val view = LayoutInflater.from(this).inflate(R.layout.dialog_botoes, null)
            val buttonConfirmar = view.findViewById<Button>(R.id.btnConfirmarDialog)
            val buttonCancelar = view.findViewById<Button>(R.id.btnCancelarDialog)

            val dialog = android.app.AlertDialog.Builder(this)
                .setTitle(getString(R.string.deseja_sair_pergunta))
                .setMessage(getString(R.string.voc_est_montando_uma_pizza_deseja_descartar_as_altera_es))
                .setView(view)
                .create()

            buttonConfirmar.setOnClickListener {
                lifecycleScope.launch {
                    crudCompartilhados.deletarProdutoPorId(idProdutoSqlite)
                    dialog.dismiss()
                    super.onBackPressed()
                }
            }

            buttonCancelar.setOnClickListener {
                dialog.dismiss()
            }

            dialog.show()
        } else {
            super.onBackPressed()
        }
    }


    private fun atualizarEstadoBotaoConfirmar() {
        btnFinalizarPizza.visibility = View.VISIBLE
        btnConfirmar.isEnabled = false
        btnConfirmar.alpha = 0.2f
    }

    private fun exibirDialogQuantidadeBalanca(produto: ProdutoDadosRes, produtosDoGrupo: ProdutosPorGrupoIdRes) {
        val dialogView = layoutInflater.inflate(R.layout.dialog_quantidade_balanca, null)
        val editGramas = dialogView.findViewById<EditText>(R.id.editGramas)
        val btnInserir = dialogView.findViewById<Button>(R.id.btnInserirGramas)
        val btnCancelar = dialogView.findViewById<Button>(R.id.btnCancelarGramas)

        val dialog = android.app.AlertDialog.Builder(this)
            .setView(dialogView)
            .setCancelable(false)
            .create()

        btnCancelar.setOnClickListener { dialog.dismiss() }

        btnInserir.setOnClickListener {
            val qtdGramas = editGramas.text.toString().replace(",", ".").toDoubleOrNull()
            if (qtdGramas == null || qtdGramas <= 0f) {
                TextToasts.short(this, R.string.informe_uma_quantidade_valida)
                return@setOnClickListener
            }

            lifecycleScope.launch {
                idProdutoSqlite = inserirProdutoNaComanda(produto, qtdGramas)
                dialog.dismiss()
            }
        }

        dialog.show()
    }


    private suspend fun inserirProdutoNaComanda(produto: ProdutoDadosRes, quantidade: Double = 1.0): Int {

        val precoCalculado = if (produto.tipo == "balanca") {
            quantidade * produto.precoVenda
        } else {
            produto.precoVenda
        }

        return crudCompartilhados.inserirProdutoSqlite(
            MesaBalcaoSqlite(
                id = 0,
                numero = numeroMesa!!.toFloat().toInt(),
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
                preco = precoCalculado.toFloat(),
                observacao = "",
                null
            )
        )
    }



}
