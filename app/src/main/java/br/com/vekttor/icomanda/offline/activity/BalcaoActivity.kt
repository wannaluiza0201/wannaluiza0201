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
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import br.com.vekttor.icomanda.offline.utilitario.ComandaUtils
import br.com.vekttor.icomanda.offline.R
import br.com.vekttor.icomanda.offline.adaptador.AdaptadorGrupoProduto
import br.com.vekttor.icomanda.offline.dado.api.BuscarFormatarDadosApi
import br.com.vekttor.icomanda.offline.dado.dto.BotaoDialogo
import br.com.vekttor.icomanda.offline.dado.dto.ComandaCabecalho
import br.com.vekttor.icomanda.offline.dado.dto.Grupos
import br.com.vekttor.icomanda.offline.dado.dto.ProdutoDadosRes
import br.com.vekttor.icomanda.offline.dado.sqlite.CRUDCompartilhados
import br.com.vekttor.icomanda.offline.dado.sqlite.DBConstantes
import br.com.vekttor.icomanda.offline.fragmento.DialogGenerico
import br.com.vekttor.icomanda.offline.utilitario.BtnsCompartilhadosNavGrupoProduto
import br.com.vekttor.icomanda.offline.utilitario.ProdutosBuscadosHelper
import br.com.vekttor.icomanda.offline.utilitario.StringsUtils.normalizado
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
    var bloqueiaAtualizacaoAPI: Boolean = true

    override fun onBackPressed() {
        CoroutineScope(Dispatchers.Main).launch {
            val dadosComanda = crudCompartilhados.buscarProdutosSqlite()
            if (dadosComanda.isNotEmpty()) exibirDialogoConfirmacaoSaida()
            else super.onBackPressed()
        }
    }

    private fun exibirDialogoConfirmacaoSaida() {
        val dialogView = layoutInflater.inflate(R.layout.botoes_dialog_modelo, null)

        val dialogo = AlertDialog.Builder(this)
            .setMessage(getString(R.string.launchers_started))
            .setView(dialogView)
            .create()

        val btnCancelar = dialogView.findViewById<Button>(R.id.btnCancelarDialog)
        val btnConfirmar = dialogView.findViewById<Button>(R.id.btnConfirmarDialog)

        btnConfirmar.setOnClickListener {
            CoroutineScope(Dispatchers.Main).launch {
                crudCompartilhados.deletarTodosDadosDasTabelas(
                    listOf(DBConstantes.TABELA_MESA_BALCAO)
                )
                super@BalcaoActivity.onBackPressed()
                dialogo.dismiss()
            }
        }

        btnCancelar.setOnClickListener {
            dialogo.dismiss()
        }

        dialogo.show()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_balcao)
        crudCompartilhados = CRUDCompartilhados(this)

        inicializarComponentes()
        configurarCamposIniciais()
        inicializarListeners()
        carregarConfiguracoesBanco()

        editNumeroClientes.isEnabled = false;
        bloqueiaAtualizacaoAPI = false
    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch {
            ComandaUtils.buscarEPreencherComanda(
                this@BalcaoActivity, codigoComanda, editNomeCliente, editNumeroClientes
            )
        }
    }


    private fun inicializarComponentes() {
        editNomeCliente = findViewById(R.id.editClientName)
        editBuscarProduto = findViewById(R.id.editFindProdCounter)
        editNumeroClientes = findViewById(R.id.editNumeroClientes)
        txtSequenciaBalcao = findViewById(R.id.tableSeqId)
        btnVerConta = findViewById(R.id.btnViewAccount)
        btnReimprimir = findViewById(R.id.btnPrint)
        btnConfirmar = findViewById(R.id.btnConfirm)
        btnDividirComanda = findViewById(R.id.btnDivideCommand)
        barraProgresso = findViewById(R.id.progBarCounterAct)
        recyclerViewGrupos = findViewById(R.id.recycler_groups_counters)
        recyclerProdutosBuscados = findViewById(R.id.recycler_searched_products_counter_atc)
        numeroClientes = intent.getIntExtra("numeroClientes", 1)
        numeroBalcao = intent.getIntExtra("sequencia", 0)
        nomeCliente = intent.getStringExtra("clienteNome").toString()
        codigoComanda = intent.getIntExtra("comandaId", 0)
        numeroBalcaoAtual = numeroBalcao.toFloat()
    }

    private fun configurarCamposIniciais() {
        if (nomeCliente == "null") editNomeCliente.clearFocus()
        else editNomeCliente.setText(nomeCliente)

        txtSequenciaBalcao.text = if (numeroBalcao == 0) "  +" else "SEQ: $numeroBalcao"
    }

    private fun inicializarListeners() {
        editNumeroClientes.setText("1")

        btnDividirComanda.setOnClickListener { exibirDialogoDividirComanda() }

        if (codigoComanda == 0) {
            btnVerConta.isEnabled = false
            btnVerConta.alpha = 0.2f
        }

        BtnsCompartilhadosNavGrupoProduto.setarOuvinteVerConta(
            btnVerConta,
            this,
            ComandaCabecalho("0", numeroBalcao, codigoComanda, ""),
            true
        )
        BtnsCompartilhadosNavGrupoProduto.setarOuvinteImprimir(btnReimprimir, this)
        BtnsCompartilhadosNavGrupoProduto.setarOuvinteConfirmar(btnConfirmar, this){
            crudCompartilhados.atualizarCabecalhoComanda(
                comandaId = 1,
                clienteNome = editNomeCliente.text.toString().trim(),
                numPessoas = editNumeroClientes.text.toString().toIntOrNull() ?: 1
            )
        }

        editBuscarProduto.addTextChangedListener(object : TextWatcher {

            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val produtoBuscado = s.toString()

                buscaProdutosJob?.cancel()

                if (produtoBuscado.isEmpty()) {
                    recyclerViewGrupos.visibility = View.VISIBLE
                    recyclerProdutosBuscados.visibility = View.GONE
                } else {
                    buscaProdutosJob =
                        lifecycleScope.launch {
                            val produtosEncontrados = buscarProdutos(produtoBuscado)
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

                            if (produtoInserido) comandaInserida = true
                        }
                }
            }
        })

        editNomeCliente.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                ComandaUtils.atualizarNomeOuPessoas(
                    this@BalcaoActivity, codigoComanda, editNomeCliente, editNumeroClientes
                )
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        })

    }

    private suspend fun buscarProdutos(query: String): List<ProdutoDadosRes> {
        val nomeFiltro = if (query.isNotBlank()) query else null
        val resposta = BuscarFormatarDadosApi.buscarProdutosPorNome(this, nomeFiltro.toString())
        val produtos = resposta.dados?.data ?: emptyList()

        return produtos.filter { produto ->
            produto.nome.normalizado().contains(query.normalizado())
        }
    }

    private fun exibirDialogoDividirComanda() {
        val dialogView = layoutInflater.inflate(R.layout.botoes_dialog_modelo, null)

        val dialogo = AlertDialog.Builder(this)
            .setMessage(getString(R.string.deseja_nova_comanda))
            .setView(dialogView)
            .create()

        val btnCancelar = dialogView.findViewById<Button>(R.id.btnCancelarDialog)
        val btnConfirmar = dialogView.findViewById<Button>(R.id.btnConfirmarDialog)

        btnConfirmar.setOnClickListener {
            txtSequenciaBalcao.text = " +"
            editNomeCliente.text.clear()
            numeroBalcao = 0
            codigoComanda = 0
            lifecycleScope.launch {
                crudCompartilhados.deletarTodosDadosDasTabelas(
                    listOf(DBConstantes.TABELA_COMANDA)
                )
            }
            btnDividirComanda.isEnabled = false
            btnDividirComanda.alpha = 0.2f
        }

        btnCancelar.setOnClickListener { dialogo.dismiss() }

        dialogo.show()
    }

    private fun carregarConfiguracoesBanco() {
        lifecycleScope.launch {
            qtdColunasGrupos = crudCompartilhados.buscarInteiroTabela(
                DBConstantes.TABELA_PREFERENCIAS_USUARIO,
                DBConstantes.COLUNA_PREFERENCIAS_USUARIO_INDICAR_GRUPOS
            ) ?: qtdColunasGrupos
            qtdColunasProdutos = crudCompartilhados.buscarInteiroTabela(
                DBConstantes.TABELA_PREFERENCIAS_USUARIO,
                DBConstantes.COLUNA_PREFERENCIAS_USUARIO_INDICAR_PRODUTOS
            ) ?: qtdColunasProdutos

            exibirGrupos()
        }
    }

    private suspend fun exibirGrupos() {
        val dadosGrupos = BuscarFormatarDadosApi.buscarGrupos(this)
        dadosGrupos.dados.let {
            barraProgresso.visibility = View.GONE
            recyclerViewGrupos.visibility = View.VISIBLE
            configurarAdaptadorGrupos(dadosGrupos.dados!!)
        }
    }

    private fun configurarAdaptadorGrupos(grupos: Grupos) {
        val adaptador = AdaptadorGrupoProduto(grupos, qtdColunasGrupos, this@BalcaoActivity)
        adaptador.definirOuvinte(object : AdaptadorGrupoProduto.AoClicarNoItem {
            override fun aoClicar(
                grupoId: Int,
                grupoNome: String,
                grupoPizza: Int
            ) {
                iniciarAtividadeProdutos(grupoId, grupoNome, grupoPizza)
            }
        })

        recyclerViewGrupos.layoutManager = GridLayoutManager(this, qtdColunasGrupos)
        recyclerViewGrupos.adapter = adaptador
    }

    private fun iniciarAtividadeProdutos(grupoId: Int, grupoNome: String, grupoPizza: Int) {
        val intentProdutos = Intent(
            this@BalcaoActivity, ProdutosActivity::class.java
        ).apply {
            putExtra("sequencia", numeroBalcao)
            putExtra("grupoId", grupoId)
            putExtra("grupoNome", grupoNome)
            putExtra("grupoPizza", grupoPizza)
            putExtra("comandaId", codigoComanda)
            putExtra("clienteNome", editNomeCliente.text.toString().trim())
            putExtra("numeroClientes", 1)
        }
        startActivity(intentProdutos)
    }
}