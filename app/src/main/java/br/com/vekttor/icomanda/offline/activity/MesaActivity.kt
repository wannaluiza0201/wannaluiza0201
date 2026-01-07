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
import br.com.vekttor.icomanda.offline.R
import br.com.vekttor.icomanda.offline.adaptador.AdaptadorGrupoProduto
import br.com.vekttor.icomanda.offline.adaptador.AdaptadorProduto
import br.com.vekttor.icomanda.offline.dado.dto.ComandaCabecalho
import br.com.vekttor.icomanda.offline.dado.dto.ComandaResposta
import br.com.vekttor.icomanda.offline.dado.dto.Grupos
import br.com.vekttor.icomanda.offline.dado.dto.ProdutoDadosRes
import br.com.vekttor.icomanda.offline.dado.sqlite.CRUDCompartilhados
import br.com.vekttor.icomanda.offline.dado.sqlite.DBConstantes
import br.com.vekttor.icomanda.offline.fragmento.DialogPessoasNaMesa
import br.com.vekttor.icomanda.offline.dado.api.BuscarFormatarDadosApi
import br.com.vekttor.icomanda.offline.utilitario.BtnsCompartilhadosNavGrupoProduto
import br.com.vekttor.icomanda.offline.utilitario.ComandaUtils
import br.com.vekttor.icomanda.offline.utilitario.ProdutosBuscadosHelper
import br.com.vekttor.icomanda.offline.utilitario.StringsUtils.normalizado
import br.com.vekttor.icomanda.offline.utilitario.ValoresUteis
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


//    override fun onBackPressed() {
////        lifecycleScope.launch {
////            val lancamentos = crudCompartilhados.buscarProdutosSqlite()
////            if (lancamentos.isNotEmpty()) exibirDialogoConfirmacaoSaida()
////            else super.onBackPressed()
////        }
//    }
////
////    private fun exibirDialogoConfirmacaoSaida() {
////        val view = layoutInflater.inflate(R.layout.dialog_botoes, null)
////
////        val alertDialog = AlertDialog.Builder(this)
////            .setView(view)
////            .create()
////
////        val buttonConfirmar = view.findViewById<Button>(R.id.btnConfirmarDialog)
////        val buttonCancelar = view.findViewById<Button>(R.id.btnCancelarDialog)
////
////        buttonConfirmar.setOnClickListener {
////            lifecycleScope.launch {
////                crudCompartilhados.deletarTodosDadosDasTabelas(
////                    listOf(DBConstantes.TABELA_MESA_BALCAO)
////                )
////                alertDialog.dismiss()
////                super@MesaActivity.onBackPressed()
////            }
////        }
////
////        buttonCancelar.setOnClickListener {
////            alertDialog.dismiss()
////        }
////
////        alertDialog.show()
////    }


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_mesa)
        crudCompartilhados = CRUDCompartilhados(this)

        inicializarComponentes()
        inicializarListeners()
        carregarConfiguracoesBanco()

        lifecycleScope.launch {
            verificarExigirPessoasNaMesa()
        }
    }

    override fun onResume() {
        super.onResume()

        lifecycleScope.launch {
            removerTextWatchers()

            ComandaUtils.buscarEPreencherComanda(
                this@MesaActivity, codigoComanda, editNomeCliente, editNumeroClientes
            )

            adicionarTextWatchers()
        }
    }



    private fun inicializarComponentes() {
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
        editNomeCliente.clearFocus()
        edtBuscarProduto.clearFocus()
        progressoMesa.visibility = View.VISIBLE
        numeroMesa = intent.getStringExtra("mesaNumero").toString()
        codigoComanda = intent.getIntExtra("comandaId", 0)
        nomeCliente = intent.getStringExtra("clienteNome").toString()
        numeroClientes = intent.getIntExtra("numeroClientes", 1)
        pediuConta = intent.getBooleanExtra("pediuConta", false)
        checkin = intent.getBooleanExtra("checkin", false)
        numeroMesaAtual = ValoresUteis.extrairFloatDaString(numeroMesa) ?: 0.0f
        textoMesa = ValoresUteis.transformaFloatEmInteiro(numeroMesaAtual).toString()
        if (checkin) txtIdMesa.text = "Seq: $textoMesa"
        else txtIdMesa.text = "M: $textoMesa"
    }

    private fun inicializarListeners() {
        if (checkin) btnDividirComanda.visibility = View.GONE
        else btnDividirComanda.setOnClickListener { exibirDialogoDividirComanda() }

        if (codigoComanda == 0) {
            btnVerConta.isEnabled = false
            btnVerConta.alpha = 0.2f
        }

        BtnsCompartilhadosNavGrupoProduto.setarOuvinteVerConta(
            btnVerConta, this, ComandaCabecalho(
                numeroMesa, 0, codigoComanda, ""
            ), pediuConta
        )
        BtnsCompartilhadosNavGrupoProduto.setarOuvinteImprimir(btnReimprimir, this)
        BtnsCompartilhadosNavGrupoProduto.setarOuvinteConfirmar(btnConfirmar, this){
            crudCompartilhados.atualizarCabecalhoComanda(
                comandaId = 1,
                clienteNome = editNomeCliente.text.toString().trim(),
                numPessoas = editNumeroClientes.text.toString().toIntOrNull() ?: 1
            )
        }

        edtBuscarProduto.addTextChangedListener(object : TextWatcher {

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

                            if (produtoInserido) comandaInserida = true
                        }
                }
            }
        })

    }

    private suspend fun verificarExigirPessoasNaMesa() {
        if (codigoComanda > 0 && autorizaPessoasMesa != 1) return
        pessoasNaMesa = crudCompartilhados.buscarStringTabela(
            DBConstantes.TABELA_PREFERENCIAS_SISTEMA,
            DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_PESSOAS_MESA
        ) ?: "0"

        val exigePessoas = pessoasNaMesa == "1" || pessoasNaMesa == "3"
        val exibirBotaoCancelar = pessoasNaMesa == "3"

        if (exigePessoas) {
            DialogPessoasNaMesa(
                onConfirm = { quantidade -> editNumeroClientes.setText(quantidade.toString()) },
                exibirBotaoCancelar = exibirBotaoCancelar,
                onDismiss = {
                    lifecycleScope.launch {
                        ComandaUtils.buscarEPreencherComanda(
                            this@MesaActivity, codigoComanda, editNomeCliente, editNumeroClientes
                        )
                    }
                }
            ).show(supportFragmentManager, "DialogPessoasNaMesa")
        }
    }

    private suspend fun buscarProdutos(query: String): List<ProdutoDadosRes> {
        val nomeFiltro = if (query.isNotBlank()) query else null
        val resposta = BuscarFormatarDadosApi.buscarProdutosPorNome(this, nomeFiltro.toString())
        val produtos = resposta.dados?.data ?: emptyList()

        return produtos.filter { produto ->
            produto.nome.normalizado().contains(query.normalizado())
        }
    }

    private suspend fun buscarComanda() {
        val respostaComanda = BuscarFormatarDadosApi.buscarComanda(this, codigoComanda)
        comandaBuscada = respostaComanda.dados
    }

    private fun exibirDialogoDividirComanda() {
        // Infla o layout customizado dos botões
        val dialogView = layoutInflater.inflate(R.layout.dialog_botoes, null)

        // Cria o AlertDialog com o layout customizado
        val alertDialog = AlertDialog.Builder(this)
            .setView(dialogView)
            .setMessage(getString(R.string.deseja_nova_comanda))
            .create()

        // Referencia os botões do layout
        val btnSim = dialogView.findViewById<Button>(R.id.btnConfirmarDialog)
        val btnNao = dialogView.findViewById<Button>(R.id.btnCancelarDialog)

        btnSim.setOnClickListener {
            // Ação do botão "Sim"
            txtIdMesa.text = " +"
            removerTextWatchers()
            editNomeCliente.text.clear()
            adicionarTextWatchers()
            codigoComanda = 0
            mesaDividida = true

            lifecycleScope.launch {
                crudCompartilhados.deletarTodosDadosDasTabelas(
                    listOf(DBConstantes.TABELA_COMANDA)
                )
            }

            btnDividirComanda.isEnabled = false
            btnDividirComanda.alpha = 0.2f

            alertDialog.dismiss()
        }

        btnNao.setOnClickListener {
            // Ação do botão "Não"
            alertDialog.dismiss()
        }

        alertDialog.show()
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

            autorizaPessoasMesa = crudCompartilhados.buscarStringTabela(
                DBConstantes.TABELA_PREFERENCIAS_SISTEMA,
                DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_AUTORIZA_QUANTIDADE_MESA
            )?.toIntOrNull() ?: 0

            editNumeroClientes.isEnabled = autorizaPessoasMesa != 1
            exibirGrupos()
        }
    }

    private suspend fun exibirGrupos() {
        val gruposDados = BuscarFormatarDadosApi.buscarGrupos(this)
        gruposDados.dados.let { grupos ->
            progressoMesa.visibility = View.GONE
            recyclerViewGrupos.visibility = View.VISIBLE
            prepararRecyclerViewGrupos(grupos!!)
        }
    }

    private fun prepararRecyclerViewGrupos(grupos: Grupos) {
        val adaptador = AdaptadorGrupoProduto(grupos, qtdColunasGrupos, this@MesaActivity)
        adaptador.definirOuvinte(object : AdaptadorGrupoProduto.AoClicarNoItem {
            override fun aoClicar(
                grupoId: Int,
                grupoNome: String,
                grupoPizza: Int
            ) {
                val intentProduto = Intent(
                    this@MesaActivity, ProdutosActivity::class.java
                ).apply {
                    putExtra("numeroMesa", textoMesa)
                    putExtra("grupoId", grupoId)
                    putExtra("grupoNome", grupoNome)
                    putExtra("grupoPizza", grupoPizza)
                    putExtra("comandaId", codigoComanda)
                    putExtra("clienteNome", editNomeCliente.text.toString().trim())
                    putExtra( "numeroClientes", editNumeroClientes.text.toString().toIntOrNull() ?: 1)
                    putExtra("mesaDividida", mesaDividida)
                    putExtra("pediuConta", pediuConta)
                }
                startActivity(intentProduto)
            }
        })
        recyclerViewGrupos.layoutManager = GridLayoutManager(this, qtdColunasGrupos)
        recyclerViewGrupos.adapter = adaptador
    }

    private fun adicionarTextWatchers() {
        nomeWatcher = object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                ComandaUtils.atualizarNomeOuPessoas(
                    this@MesaActivity, codigoComanda, editNomeCliente, editNumeroClientes
                )
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        }

        numeroWatcher = object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                ComandaUtils.atualizarNomeOuPessoas(
                    this@MesaActivity, codigoComanda, editNomeCliente, editNumeroClientes
                )
            }
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        }

        editNomeCliente.addTextChangedListener(nomeWatcher)
        editNumeroClientes.addTextChangedListener(numeroWatcher)
    }

    private fun removerTextWatchers() {
        editNomeCliente.removeTextChangedListener(nomeWatcher)
        editNumeroClientes.removeTextChangedListener(numeroWatcher)
    }
}

