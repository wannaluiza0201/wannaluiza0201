package br.com.vekttor.icomanda.offline.activity

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.res.Resources
import android.os.Bundle
import android.text.SpannableString
import android.text.Spannable
import android.text.style.BackgroundColorSpan
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.Button
import android.widget.EditText
import android.widget.ImageButton
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import br.com.vekttor.icomanda.offline.utilitario.CaixaUtils
import br.com.vekttor.icomanda.offline.R
import br.com.vekttor.icomanda.offline.adaptador.AdaptadorBalcao
import br.com.vekttor.icomanda.offline.adaptador.AdaptadorCheckin
import br.com.vekttor.icomanda.offline.adaptador.AdaptadorCheckout
import br.com.vekttor.icomanda.offline.adaptador.AdaptadorMesa
import br.com.vekttor.icomanda.offline.dado.api.ClienteRetrofit
import br.com.vekttor.icomanda.offline.dado.dto.BotaoDialogo
import br.com.vekttor.icomanda.offline.dado.dto.StatusRes
import br.com.vekttor.icomanda.offline.dado.sqlite.CRUDCompartilhados
import br.com.vekttor.icomanda.offline.dado.sqlite.DBConstantes
import br.com.vekttor.icomanda.offline.dado.sqlite.DBOperacoes
import br.com.vekttor.icomanda.offline.fragmento.DialogAbrirCaixa
import br.com.vekttor.icomanda.offline.fragmento.DialogFechamentoCaixa
import br.com.vekttor.icomanda.offline.fragmento.DialogGenerico
import br.com.vekttor.icomanda.offline.utilitario.ObterDataHora
import br.com.vekttor.icomanda.offline.utilitario.RequisitarTokenAutenticacao
import br.com.vekttor.icomanda.offline.utilitario.TextToasts
import br.com.vekttor.icomanda.offline.utilitario.Cores
import br.com.vekttor.icomanda.offline.utilitario.PermissoesUsuarioUtils
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.sequences.ifEmpty
import kotlin.text.get

class HomeActivity : AppCompatActivity() {
    private lateinit var dbOperacoes: DBOperacoes
    private lateinit var crudCompartilhados: CRUDCompartilhados
    private lateinit var recyclerViewMesas: RecyclerView
    private lateinit var recyclerViewBalcoes: RecyclerView
    private lateinit var recyclerViewCheckins: RecyclerView
    private lateinit var recyclerViewCheckouts: RecyclerView
    private lateinit var btnMesas: MaterialButton
    private lateinit var btnBalcao: MaterialButton
    private lateinit var btnSair: ImageButton
    private lateinit var btnSuporte: ImageButton
    private lateinit var btnCaixa: ImageButton
    private lateinit var btnFecharCaixa: ImageButton
    private lateinit var barraProgresso: ProgressBar
    private lateinit var editNumeroPraBuscar: EditText
    private lateinit var txtCaixa: TextView
    private lateinit var txtUsuario: TextView
    private lateinit var txtCliente: TextView

    private var numeroColunas: Int = 4
    private var numeroMesas: Int = 30
    private var numeroBalcoes: Int = 0
    private var numeroCheckins: Int = 0
    private var numeroCheckouts: Int = 0
    private var trabalhoProcessamento: Job? = null
    private var tipoAtendimento: String = ""
    private var tipoAtendimentoUsuario: String = ""
    private var deveEncerrarSessao = false
    private var existeCaixaAberto = false
    private var podeAbrirCaixa = false
    private var podeEditar = false
    private var primeiraRequisicaoForcada = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home)



        dbOperacoes = DBOperacoes(this)
        crudCompartilhados = CRUDCompartilhados(this)
        inicializarViews()
        lifecycleScope.launch {
//            carregarEstadoLocalInicial()
//
//            validarFluxoCaixaOuEncaminhar()

        }

    }

    override fun onResume() {
        super.onResume()
        lifecycleScope.launch {
            inicializarDadosUsuarioCliente()
            carregarEstadoLocalInicial()
            aplicarRestricaoToggle()
            primeiraRequisicaoForcada = true;
            val inputMethodManager = getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            currentFocus?.let {
                inputMethodManager.hideSoftInputFromWindow(it.windowToken, 0)
            }


            validarFluxoCaixaOuEncaminhar()
//            inicializarDadosUsuarioCliente()
//            podeAbrirCaixa = PermissoesUsuarioUtils.podeAbrirCaixa(crudCompartilhados)
//            podeEditar = PermissoesUsuarioUtils.podeEditarCaixa(crudCompartilhados)
//            existeCaixaAberto = CaixaUtils.existeCaixaAberto(crudCompartilhados)
//
//            configurarBotaoCaixa() // re-aplica ícones/visibilidade com flags certas
//
//            if (existeCaixaAberto) {
//                verificarRecarregamento()
//            }
        }
    }


    override fun onBackPressed() {
        super.onBackPressed()
        AlertDialog.Builder(this)
            .setMessage(getString(R.string.close_app))
            .setPositiveButton("Sim") { _, _ ->
                finishAffinity()
            }
            .setNegativeButton("Não") { dialog, _ -> dialog.dismiss() }
            .create()
            .show()
    }

    /**
     * Verifica se precisa recarregar os dados
     */
    private fun verificarRecarregamento() {
        trabalhoProcessamento?.cancel()
        iniciarTrabalhoProcessamento()
    }

    /**
     * Inicia o processamento dos dados na tela
     */
    private fun iniciarTrabalhoProcessamento() {
        trabalhoProcessamento = lifecycleScope.launch {

            numeroMesas = buscarValorInteiroNoBanco(
                DBConstantes.TABELA_PREFERENCIAS_CAIXA,
                DBConstantes.COLUNA_PREFERENCIAS_CAIXA_MESAS
            ) ?: numeroMesas

            // 🔹 1ª requisição SEMPRE forçada
            if (primeiraRequisicaoForcada) {
                val statusDados = buscarStatusNaApi(precisa = true)
                statusDados?.let {
                    barraProgresso.visibility = View.GONE
                    if (tipoAtendimento == "checkin") {
                        recyclerViewMesas.visibility = View.GONE
                        recyclerViewBalcoes.visibility = View.GONE
                        recyclerViewCheckouts.visibility = View.GONE
                        recyclerViewCheckins.visibility = View.VISIBLE
                        renderizarCheckin(it)
                        configurarListenersBotoes(it)
                    } else {
                        recyclerViewCheckins.visibility = View.GONE
                        recyclerViewCheckouts.visibility = View.GONE
                        when (tipoAtendimentoUsuario) {
                            "mesa" -> {
                                recyclerViewBalcoes.visibility = View.GONE
                                recyclerViewMesas.visibility = View.VISIBLE
                                renderizarMesas(statusDados)
                            }

                            "balcao" -> {
                                recyclerViewMesas.visibility = View.GONE
                                recyclerViewBalcoes.visibility = View.VISIBLE
                                renderizarBalcoes(statusDados)
                            }

                            else -> {
                                // fallback: exibe mesas
                                recyclerViewBalcoes.visibility = View.GONE
                                recyclerViewMesas.visibility = View.VISIBLE
                                renderizarMesas(statusDados)
                            }
                        }
                        configurarListenersBotoes(it)
                    }
                }
                primeiraRequisicaoForcada = false
            }

            // 🔸 depois segue o ciclo normal (respeita 304)
            while (isActive) {
                if (tipoAtendimento == "checkin") processarCheckinCheckout()
                else processarMesasBalcoes()
                delay(3000)
            }
        }
    }


    private fun inicializarViews() {
        txtCliente = findViewById(R.id.txtClient)
        txtCaixa = findViewById(R.id.txtCaixa)
        txtUsuario = findViewById(R.id.txtUsuario)
        recyclerViewMesas = findViewById(R.id.recycler_mesas)
        recyclerViewBalcoes = findViewById(R.id.recycler_balcao)
        recyclerViewCheckins = findViewById(R.id.recycler_checkin)
        recyclerViewCheckouts = findViewById(R.id.recycler_checkout)
        btnSair = findViewById(R.id.btnSair)
        btnSuporte = findViewById<ImageButton>(R.id.btnSuporte)
        btnCaixa = findViewById<ImageButton>(R.id.btnCaixa)
        btnFecharCaixa = findViewById<ImageButton>(R.id.btnFecharCaixa)
        barraProgresso = findViewById(R.id.progsBarHomeAct)
        editNumeroPraBuscar = findViewById(R.id.editTableCounterNumberHomeAct)
        editNumeroPraBuscar.clearFocus()
        btnMesas = findViewById(R.id.btnMesas)
        btnBalcao = findViewById(R.id.btnBalcao)
        val toggleGroup = findViewById<MaterialButtonToggleGroup>(R.id.toggleTipoAtendimento)

        btnMesas.isCheckable = true
        btnBalcao.isCheckable = true
    }

    private fun aplicarRestricaoToggle() {
        val toggleGroup = findViewById<MaterialButtonToggleGroup>(R.id.toggleTipoAtendimento)

        // garante comportamento
        toggleGroup.isSingleSelection = true
        toggleGroup.isSelectionRequired = true

        // aplica seleção e trava o outro
        when (tipoAtendimentoUsuario) {
            "mesa" -> {
                toggleGroup.check(R.id.btnMesas)
                btnBalcao.isEnabled = false
                btnMesas.isEnabled = true
            }

            "balcao" -> {
                toggleGroup.check(R.id.btnBalcao)
                btnMesas.isEnabled = false
                btnBalcao.isEnabled = true
            }

            else -> {
                // fallback
                btnMesas.isEnabled = true
                btnBalcao.isEnabled = true
                toggleGroup.clearChecked()
            }
        }

        // impede troca indevida
        toggleGroup.addOnButtonCheckedListener { group, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            when (tipoAtendimentoUsuario) {
                "mesa" -> if (checkedId != R.id.btnMesas) group.check(R.id.btnMesas)
                "balcao" -> if (checkedId != R.id.btnBalcao) group.check(R.id.btnBalcao)
            }
        }
    }


    private fun configurarBotaoCaixa() {
        lifecycleScope.launch {

            btnFecharCaixa.setImageResource(R.drawable.ic_fechar_caixa_24)

            if (podeAbrirCaixa) {
                btnFecharCaixa.visibility = View.GONE
                btnCaixa.setImageResource(R.drawable.ic_add_24)
                btnCaixa.setOnClickListener {
                    val dialog = DialogAbrirCaixa.novo(modoEdicao = false)
                    dialog.show(supportFragmentManager, "AbrirCaixaDialog")
                }

            } else if (podeEditar) {
                btnFecharCaixa.visibility = View.VISIBLE
                btnCaixa.setImageResource(R.drawable.ic_configuracao)

                btnCaixa.setOnClickListener {
                    val dialog = DialogAbrirCaixa.novo(modoEdicao = true)
                    dialog.show(supportFragmentManager, "EditarCaixaDialog")
                }

                btnFecharCaixa.setOnClickListener {
                    val dialog = DialogFechamentoCaixa()
                    dialog.show(supportFragmentManager, "FechamentoCaixaDialog")
                }

            } else {
                btnCaixa.visibility = View.GONE
                btnFecharCaixa.visibility = View.GONE
            }
        }
    }

    private fun configurarBotaoSair() {
        btnSair.setOnClickListener {
            lifecycleScope.launch {
                realizarLogout()
                val intentLogout = Intent(
                    this@HomeActivity, LoginActivity::class.java
                )
                startActivity(intentLogout)
                finish()
            }
        }
    }

    private fun configurarBotaoSuporte() {
        btnSuporte.setOnClickListener {
            val builder = AlertDialog.Builder(this)
            builder.setTitle("Fale Conosco")
            builder.setMessage("Ligue ou mande um zap para: (92) 99244-7705")
            builder.setNegativeButton("Cancelar") { dialog, _ -> dialog.dismiss() }
            val dialog = builder.create()
            dialog.show()
        }
    }

    private fun realizarLogout() {
        lifecycleScope.launch {
            try {
                val serviceRetrofit = ClienteRetrofit.create(this@HomeActivity)
                serviceRetrofit.logout()

            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private suspend fun inicializarDadosUsuarioCliente() {
        numeroColunas = buscarValorInteiroNoBanco(
            DBConstantes.TABELA_PREFERENCIAS_USUARIO,
            DBConstantes.COLUNA_PREFERENCIAS_USUARIO_INDICAR_MESAS
        ) ?: numeroColunas
    }

    private suspend fun buscarValorInteiroNoBanco(tabela: String, coluna: String): Int? {
        return withContext(Dispatchers.IO) {
            crudCompartilhados.buscarInteiroTabela(tabela, coluna)
        }
    }

    private suspend fun buscarValorStringNoBanco(tabela: String, coluna: String): String? {
        return withContext(Dispatchers.IO) {
            crudCompartilhados.buscarStringTabela(tabela, coluna)
        }
    }

    private suspend fun atualizarDataHoraTabela() {
        val data = ObterDataHora.dataHoraAtual()
        withContext(Dispatchers.IO) {
            dbOperacoes.atualizarValorTabela(
                DBConstantes.TABELA_PREFERENCIAS_SISTEMA,
                1,
                DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_DATA_HORA_ALTERACAO,
                data
            )
        }
    }

    private suspend fun buscarStatusNaApi(precisa: Boolean = false): StatusRes? {
        return withContext(Dispatchers.IO) {
            val dataHora = buscarValorStringNoBanco(
                DBConstantes.TABELA_PREFERENCIAS_SISTEMA,
                DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_DATA_HORA_ALTERACAO
            )
            val servicoRetrofit = ClienteRetrofit.create(this@HomeActivity)

            val statusResposta = try {
                servicoRetrofit.status(dataHora, if (precisa) 1 else null)
            } catch (e: Exception) {
                e.printStackTrace()
                return@withContext null
            }

            when (statusResposta.code()) {
                200 -> {
                    val statusClasse = Gson().fromJson(statusResposta.body(), StatusRes::class.java)
                    atualizarDataHoraTabela()
                    statusClasse
                }

                304 -> {
                    atualizarDataHoraTabela()
                    null
                }

                401 -> {
                    RequisitarTokenAutenticacao(this@HomeActivity).novoToken()
                    buscarStatusNaApi(precisa) // mantém o mesmo flag na reentrada
                }

                409 -> {
                    withContext(Dispatchers.Main) {
                        TextToasts.long(this@HomeActivity, R.string.conflito_usuario)
                        startActivity(Intent(this@HomeActivity, LoginActivity::class.java))
                        finish()
                    }
                    null
                }

                else -> {
                    null
                }
            }
        }
    }


    private suspend fun processarCheckinCheckout() {
        val statusDados = buscarStatusNaApi()
        statusDados?.let {
            barraProgresso.visibility = View.GONE
            recyclerViewMesas.visibility = View.GONE
            recyclerViewBalcoes.visibility = View.GONE
            recyclerViewCheckouts.visibility = View.GONE
            recyclerViewCheckins.visibility = View.VISIBLE
            renderizarCheckin(statusDados)
            configurarListenersBotoes(statusDados)
        }
    }

    private suspend fun processarMesasBalcoes() {
        buscarStatusNaApi()?.let { statusDados ->
            barraProgresso.visibility = View.GONE

            // esconde todos
            recyclerViewCheckins.visibility = View.GONE
            recyclerViewCheckouts.visibility = View.GONE

            when (tipoAtendimentoUsuario) {
                "mesa" -> {
                    recyclerViewBalcoes.visibility = View.GONE
                    recyclerViewMesas.visibility = View.VISIBLE
                    renderizarMesas(statusDados)
                }

                "balcao" -> {
                    recyclerViewMesas.visibility = View.GONE
                    recyclerViewBalcoes.visibility = View.VISIBLE
                    renderizarBalcoes(statusDados)
                }

                else -> {
                    // fallback: exibe mesas
                    recyclerViewBalcoes.visibility = View.GONE
                    recyclerViewMesas.visibility = View.VISIBLE
                    renderizarMesas(statusDados)
                }
            }

            configurarListenersBotoes(statusDados)
        }
    }


    private fun configurarListenersBotoes(statusDados: StatusRes) {

        //tipoAtendimentoUsuario
        btnBalcao.text = if (tipoAtendimento == "checkin") "Check-out" else "Balcão"
        btnMesas.text = if (tipoAtendimento == "checkin") "Check-in" else "Mesas"

        btnBalcao.setOnClickListener {
            if (tipoAtendimento == "checkin") {
                atualizarVisibilidade(
                    recyclerViewPrincipal = recyclerViewCheckouts,
                    recyclerViewsSecundarios = listOf(
                        recyclerViewMesas, recyclerViewBalcoes, recyclerViewCheckins
                    )
                )
                renderizarCheckout(statusDados)
            } else {
                atualizarVisibilidade(
                    recyclerViewPrincipal = recyclerViewBalcoes,
                    recyclerViewsSecundarios = listOf(
                        recyclerViewMesas, recyclerViewCheckouts, recyclerViewCheckins
                    )
                )
                renderizarBalcoes(statusDados)
            }
        }

        btnMesas.setOnClickListener {
            if (tipoAtendimento == "checkin") {
                atualizarVisibilidade(
                    recyclerViewPrincipal = recyclerViewCheckins,
                    recyclerViewsSecundarios = listOf(
                        recyclerViewBalcoes, recyclerViewCheckouts, recyclerViewMesas
                    )
                )
                renderizarCheckin(statusDados)
            } else {
                atualizarVisibilidade(
                    recyclerViewPrincipal = recyclerViewMesas,
                    recyclerViewsSecundarios = listOf(
                        recyclerViewBalcoes, recyclerViewCheckins, recyclerViewCheckouts
                    )
                )
                renderizarMesas(statusDados)
            }
        }
    }


    private fun atualizarVisibilidade(
        recyclerViewPrincipal: View, recyclerViewsSecundarios: List<View>
    ) {
        barraProgresso.visibility = View.GONE
        recyclerViewPrincipal.visibility = View.VISIBLE
        recyclerViewsSecundarios.forEach { it.visibility = View.GONE }
    }

    private fun renderizarCheckin(statusDados: StatusRes) {
        numeroCheckins = statusDados.checkin.size

        configurarEditTextDeBusca(numeroCheckins, "Check-in", statusDados)

        val AdaptadorCheckin = AdaptadorCheckin(statusDados.checkin, numeroColunas).apply {
            setOnItemClickListener { sequencia, comandaId, clienteNome ->
                tratarCliqueItemHomeCard(
                    sequencia,
                    1,
                    statusDados,
                    comandaId,
                    clienteNome,
                    false,
                    true
                )
            }
        }
        configurarRecyclerView(recyclerViewCheckins, AdaptadorCheckin)
    }

    private fun renderizarCheckout(statusDados: StatusRes) {
        numeroCheckouts = statusDados.checkout.size

        configurarEditTextDeBusca(numeroCheckouts, "Check-out", statusDados)

        val AdaptadorCheckout = AdaptadorCheckout(statusDados.checkout, numeroColunas).apply {
            setOnItemClickListener { sequencia, comandaId, clienteNome, realizarCheckout ->
                renderizarModalCheckout(sequencia, comandaId, clienteNome, realizarCheckout)
            }
        }
        configurarRecyclerView(recyclerViewCheckouts, AdaptadorCheckout)
    }

    private fun renderizarMesas(statusDados: StatusRes) {
        val listaMesasAbertas = (1..numeroMesas).toList()

        configurarEditTextDeBusca(numeroMesas, "Mesa", statusDados)

        val adapterMesas =
            AdaptadorMesa(listaMesasAbertas, statusDados.mesas, numeroColunas).apply {
                setOnItemClickListener { numeroMesa, qtdComandas, comandaId, clienteNome, pediuConta ->
                    tratarCliqueItemHomeCard(
                        numeroMesa,
                        qtdComandas,
                        statusDados,
                        comandaId,
                        clienteNome,
                        pediuConta,
                        null
                    )
                }
            }
        configurarRecyclerView(recyclerViewMesas, adapterMesas)
    }

    private fun renderizarBalcoes(statusDados: StatusRes) {

        numeroBalcoes = statusDados.balcao.size

        configurarEditTextDeBusca(numeroBalcoes, "Balcão", statusDados)

        val adapterBalcoes = AdaptadorBalcao(statusDados.balcao, numeroColunas)
            .apply {
                setOnItemClickListener { sequencia, comandaId, clienteNome ->
                    iniciarAtividadeComExtra(
                        BalcaoActivity::class.java,
                        "sequencia",
                        sequencia,
                        comandaId,
                        clienteNome,
                    )
                }
            }
        configurarRecyclerView(recyclerViewBalcoes, adapterBalcoes)
    }

    private fun configurarEditTextDeBusca(
        valorMaximo: Int, tipo: String, statusDados: StatusRes
    ) {
        editNumeroPraBuscar.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE || actionId == EditorInfo.IME_ACTION_NEXT) {
                lifecycleScope.launch {
                    tratarAcaoEditTextNumeroEditado(
                        editNumeroPraBuscar.text.toString(), valorMaximo, tipo, statusDados
                    )
                }
                true
            } else false
        }
    }

    private fun tratarAcaoEditTextNumeroEditado(
        textoDigitado: String, valorMaximo: Int, tipo: String, statusDados: StatusRes
    ) {
        val regex = Regex("^-?\\d+\$")
        if (!textoDigitado.matches(regex)) return
        val numeroDigitado = textoDigitado.toInt()
        when (tipo) {
            "Mesa" -> {
                if (numeroDigitado in 1..valorMaximo) {
                    val mesa = statusDados.mesas[textoDigitado]?.size ?: 0
                    if (mesa > 1) tratarCliqueItemHomeCard(
                        numeroDigitado,
                        mesa,
                        statusDados,
                        null,
                        null,
                        null,
                        null
                    )
                    else iniciarAtividadeComExtra(
                        MesaActivity::class.java,
                        "mesaNumero",
                        textoDigitado,
                        statusDados.mesas[textoDigitado]?.firstOrNull()?.id,
                        statusDados.mesas[textoDigitado]?.firstOrNull()?.nomeCliente,
                        if (
                            statusDados.mesas[textoDigitado]?.firstOrNull()?.corHex == "#46b741c2"
                        ) true else null
                    )
                } else TextToasts.long(this, R.string.mesa_invalida)
            }

            "Balcão" -> {
                val balcao = statusDados.balcao[textoDigitado]?.firstOrNull()
                if (balcao != null) iniciarAtividadeComExtra(
                    BalcaoActivity::class.java,
                    "sequencia",
                    numeroDigitado,
                    balcao.id,
                    balcao.nomeCliente
                )
                else TextToasts.long(this, R.string.balcao_invalido)
            }

            "Check-in" -> {
                val checkin = statusDados.checkin.entries.firstOrNull { entry ->
                    entry.value.firstOrNull()?.sequencia == numeroDigitado
                }

                if (checkin != null) {
                    val checkinData = checkin.value.firstOrNull()
                    if (checkinData != null) {
                        iniciarAtividadeComExtra(
                            MesaActivity::class.java,
                            "mesaNumero",
                            textoDigitado,
                            checkinData.id,
                            checkinData.nomeCliente,
                            checkinData.corHex == "#46b741c2",
                            true
                        )
                    } else TextToasts.long(this, R.string.checkin_invalido)
                } else TextToasts.long(this, R.string.checkin_invalido)
            }

            "Check-out" -> {
                val checkout = statusDados.checkout.entries.firstOrNull { entry ->
                    entry.value.firstOrNull()?.sequencia == numeroDigitado
                }
                if (checkout != null) {
                    val checkoutData = checkout.value.firstOrNull()
                    if (checkoutData != null) {
                        renderizarModalCheckout(
                            numeroDigitado,
                            checkoutData.id,
                            checkoutData.nomeCliente,
                            true
                        )
                    } else TextToasts.long(this, R.string.checkout_invalido)
                } else TextToasts.long(this, R.string.checkout_invalido)
            }

            else -> TextToasts.long(this, R.string.invalido)
        }
    }

    private fun configurarRecyclerView(recyclerView: RecyclerView, adapter: Any) {
        recyclerView.apply {
            layoutManager = GridLayoutManager(this@HomeActivity, numeroColunas)
            when (adapter) {
                is AdaptadorMesa -> this.adapter = adapter
                is AdaptadorBalcao -> this.adapter = adapter
                is AdaptadorCheckin -> this.adapter = adapter
                is AdaptadorCheckout -> this.adapter = adapter
            }
        }
    }

    private fun tratarCliqueItemHomeCard(
        mesaNumero: Int,
        qtdComandas: Int?,
        statusDados: StatusRes,
        comandaId: Int?,
        clienteNome: String?,
        pediuConta: Boolean?,
        checkin: Boolean?
    ) {
        if (qtdComandas != null && qtdComandas > 1) mostrarDialogoMesaDividida(
            mesaNumero, qtdComandas, statusDados, pediuConta
        ) else iniciarAtividadeComExtra(
            MesaActivity::class.java,
            "mesaNumero",
            mesaNumero.toString(),
            comandaId,
            clienteNome,
            pediuConta,
            checkin
        )
    }

    private fun mostrarDialogoMesaDividida(
        mesaNumero: Int, qtdComandas: Int, statusDados: StatusRes, pediuConta: Boolean?
    ) {
        val mesa = statusDados.mesas[mesaNumero.toString()] ?: return
        val arrayItens = Array(qtdComandas) { i ->
            val comanda = mesa[i]
            val nomeCliente = comanda.nomeCliente.ifEmpty { "" }
            val corHex = comanda.corHex
            SpannableString("$mesaNumero.${i + 1} $nomeCliente").apply {
                if (corHex.isNotEmpty()) {
                    setSpan(
                        when (corHex) {
                            "#4f95d5d6" -> BackgroundColorSpan(Cores.corAzul)
                            "#46b741c2" -> BackgroundColorSpan(Cores.corVerde)
                            "#cc4c39c2" -> BackgroundColorSpan(Cores.corVermelha)
                            "#8e44ad" -> BackgroundColorSpan(Cores.corMagenta)
                            else -> null
                        },
                        0,
                        length,
                        Spannable.SPAN_EXCLUSIVE_EXCLUSIVE
                    )
                }
            }
        }

        AlertDialog.Builder(this)
            .setTitle("Mesa $mesaNumero dividida em:")
            .setItems(arrayItens) { _, qual ->
                val comandaSelecionada = mesa[qual]
                iniciarAtividadeComExtra(
                    MesaActivity::class.java,
                    "mesaNumero",
                    arrayItens[qual].toString(),
                    comandaSelecionada.id,
                    comandaSelecionada.nomeCliente,
                    pediuConta
                )
            }
            .show()
    }

    private fun <T> iniciarAtividadeComExtra(
        atividade: Class<T>,
        nomeExtra: String,
        valorExtra: Any,
        comandaId: Int? = null,
        clienteNome: String? = null,
        pediuConta: Boolean? = null,
        checkin: Boolean? = null
    ) {
        trabalhoProcessamento?.cancel()

        val intent = Intent(this, atividade).apply {
            when (valorExtra) {
                is Int -> putExtra(nomeExtra, valorExtra)
                is String -> putExtra(nomeExtra, valorExtra)
            }
            if (comandaId != null) putExtra("comandaId", comandaId)
            if (clienteNome != null) putExtra("clienteNome", clienteNome)
            if (pediuConta != null) putExtra("pediuConta", pediuConta)
            if (checkin != null) putExtra("checkin", checkin)
        }
        startActivity(intent)
    }

    private fun iniciarMonitoramentoBarraProgresso() {
        lifecycleScope.launch {
            delay(10000)

            if (barraProgresso.visibility == View.VISIBLE) {
                withContext(Dispatchers.Main) {
                    TextToasts.long(this@HomeActivity, R.string.repetir_login)
                    val intentLogin = Intent(
                        this@HomeActivity, LoginActivity::class.java
                    )
                    startActivity(intentLogin)
                    finish()
                }
            }
        }
    }

    private fun renderizarModalCheckout(
        sequencia: Int, comandaId: Int?, clienteNome: String?, realizarCheckout: Boolean
    ) {
        if (!realizarCheckout) AlertDialog.Builder(this)
            .setTitle("Aviso")
            .setMessage("Check-out realizado anteriormente")
            .setPositiveButton("OK") { dialog, _ ->
                dialog.dismiss()
            }
            .create()
            .show()
        else AlertDialog.Builder(this)
            .setTitle("Cliente: $clienteNome")
            .setMessage("Comanda: $sequencia")
            .setPositiveButton("Checkout") { dialog, _ ->
                lifecycleScope.launch { realizarChamadaHttpCheckout(comandaId) }
                dialog.dismiss()
            }
            .setNegativeButton("Cancelar") { dialog, _ ->
                dialog.dismiss()
            }
            .create()
            .show()
    }

    private suspend fun realizarChamadaHttpCheckout(comandaId: Int?) {
        val retrofit = ClienteRetrofit.create(this)
        val resposta = comandaId?.let { retrofit.realizarCheckout(it) }
        if (resposta != null) {
            if (resposta.code() != 200) TextToasts.long(this, R.string.erroCheckout)
            else {
                recyclerViewCheckouts.visibility = View.GONE
                barraProgresso.visibility = View.VISIBLE
                val statusAtualizado = buscarStatusNaApi()
                statusAtualizado?.let {
                    renderizarCheckout(statusAtualizado)
                    TextToasts.short(this, R.string.checkoutOk)
                    barraProgresso.visibility = View.GONE
                    recyclerViewCheckouts.visibility = View.VISIBLE
                }
            }
        }
    }

    private fun logoutEFinalizar() {
        lifecycleScope.launch {
            realizarLogout()
            val intentLogout = Intent(this@HomeActivity, LoginActivity::class.java)
            startActivity(intentLogout)
            finish()
        }
    }

    override fun getTheme(): Resources.Theme {
        return resources.newTheme().apply {
            setTo(super.getTheme())
            applyStyle(R.style.Theme_Apk_Material, true)
        }
    }

    private suspend fun carregarEstadoLocalInicial() {
        podeAbrirCaixa = PermissoesUsuarioUtils.podeAbrirCaixa(crudCompartilhados)
        podeEditar = PermissoesUsuarioUtils.podeEditarCaixa(crudCompartilhados)

        tipoAtendimento = crudCompartilhados.buscarStringTabela(
            DBConstantes.TABELA_PREFERENCIAS_SISTEMA,
            DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_MODO_ATENDIMENTO
        ) ?: ""

        tipoAtendimentoUsuario = crudCompartilhados.buscarStringTabela(
            DBConstantes.TABELA_PREFERENCIAS_SISTEMA_USUARIO,
            DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_USUARIO_TIPO_ATENDIMENTO
        ) ?: ""

        existeCaixaAberto = CaixaUtils.existeCaixaAberto(crudCompartilhados)

        val caixaNumero = buscarValorStringNoBanco(
            DBConstantes.TABELA_PREFERENCIAS_CAIXA,
            DBConstantes.COLUNA_PREFERENCIAS_CAIXA_NUMERO
        )
        val usuarioNome = buscarValorStringNoBanco(
            DBConstantes.TABELA_PREFERENCIAS_SISTEMA_USUARIO,
            DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_USUARIO_NOME
        ).orEmpty()
        txtUsuario.text = usuarioNome
        txtCliente.text = buscarValorStringNoBanco(
            DBConstantes.TABELA_SESSAO,
            DBConstantes.COLUNA_SESSAO_NOME_FANTASIA
        )

        txtCaixa.text = if (podeEditar) {
            getString(R.string.caixa_fmt, caixaNumero, usuarioNome.uppercase())
        } else {
            "Caixa: $caixaNumero"
        }

        configurarBotaoSair()
        configurarBotaoSuporte()
        configurarBotaoCaixa()
    }

    private fun validarFluxoCaixaOuEncaminhar() {
        PermissoesUsuarioUtils.verificarPermissaoDeCaixaOuFinalizar(
            activity = this@HomeActivity,
            temCaixa = existeCaixaAberto,
            podeAbrirCaixa = podeAbrirCaixa,
            acaoComCaixa = {
                barraProgresso.visibility = View.VISIBLE
                iniciarMonitoramentoBarraProgresso()
                verificarRecarregamento()
            },
            acaoSemCaixaMasPodeAbrir = {
                val dialog = DialogAbrirCaixa()
                dialog.show(supportFragmentManager, "AbrirCaixaDialog")
            },
            acaoAoRecusar = {
                deveEncerrarSessao = true
                logoutEFinalizar()
            }
        )
    }


}