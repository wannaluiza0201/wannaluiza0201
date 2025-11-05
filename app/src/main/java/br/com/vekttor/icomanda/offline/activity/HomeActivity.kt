package br.com.vekttor.icomanda.offline.activity

import android.annotation.SuppressLint
import android.content.Intent
import android.os.Bundle
import android.text.SpannableString
import android.text.Spannable
import android.text.style.BackgroundColorSpan
import android.view.View
import android.view.inputmethod.EditorInfo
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
import br.com.vekttor.icomanda.offline.fragmento.DialogGenerico
import br.com.vekttor.icomanda.offline.utilitario.ObterDataHora
import br.com.vekttor.icomanda.offline.utilitario.RequisitarTokenAutenticacao
import br.com.vekttor.icomanda.offline.utilitario.TextToasts
import br.com.vekttor.icomanda.offline.utilitario.Cores
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.gson.Gson
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@SuppressLint("MissingSuperCall")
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

    /**
     * Método chamado ao criar a Activity. Inicializa a interface,
     * configura botões, recupera o tipo de atendimento e inicia o monitoramento de dados.
     */
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_home)

        dbOperacoes = DBOperacoes(this)
        inicializarViews()
        barraProgresso.visibility = View.VISIBLE
        iniciarMonitoramentoBarraProgresso()
        configurarBotaoSair()
        configurarBotaoSuporte()
        tipoAtendimento = intent.getStringExtra("tipoAtendimento") ?: ""
        verificarRecarregamento()
    }

    /**
     * Método chamado quando a Activity volta a ficar visível.
     * Verifica se os dados precisam ser recarregados.
     */
    override fun onResume() {
        super.onResume()
        verificarRecarregamento()
    }

    /**
     * Sobrescreve o comportamento do botão "Voltar".
     * Exibe um alerta solicitando confirmação para sair do app.
     */
    override fun onBackPressed() {
        AlertDialog.Builder(this)
            .setMessage(getString(R.string.close_app))
            .setPositiveButton(getString(R.string.sim)) { _, _ ->
                finishAffinity() // Fecha todas as Activities e encerra o app
            }
            .setNegativeButton(getString(R.string.nao)) { dialog, _ -> dialog.dismiss() }
            .create()
            .show()
    }

    /**
     * Verifica se os dados precisam ser recarregados
     */
    private fun verificarRecarregamento() {
        trabalhoProcessamento?.cancel()
        iniciarTrabalhoProcessamento()
    }

    /**
     * Inicia o processamento dos dados exibidos na tela
     */
    private fun iniciarTrabalhoProcessamento() {
        trabalhoProcessamento = lifecycleScope.launch {
            inicializarDadosUsuarioCliente()

            numeroMesas = buscarValorInteiroNoBanco(
                DBConstantes.TABELA_PREFERENCIAS_SISTEMA,
                DBConstantes.COLUNA_PREFERENCIAS_CAIXA_MESAS
            ) ?: numeroMesas

            while (isActive) {
                if (tipoAtendimento == "checkin") processarCheckinCheckout()
                else processarMesasBalcoes()
                delay(3000)
            }
        }
    }

    /**
     * Inicializa as views da interface
     */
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

    /**
     * Configura o botão de sair para realizar logout e redirecionar à tela de login
     */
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

    /**
     * Configura o botão de suporte para exibir um alerta
     * com o número de contato da empresa
     */
    private fun configurarBotaoSuporte() {
        btnSuporte.setOnClickListener {
            DialogGenerico.exibir(
                contexto = this,
                titulo = getString(R.string.fale_conosco),
                corpo = getString(R.string.ligue_92_99244_7705),
                permiteFechar = false,
                botoes = listOf(
                    BotaoDialogo(
                        texto = getString(R.string.cancelar),
                        aoClicar = { /* Apenas fecha, ação já é padrão no DialogGenerico */ }
                    )
                )
            )
        }
    }

    /**
     * Realiza o logout do usuário de forma assíncrona
     */
    private fun realizarLogout() {
        // Inicia uma nova coroutine no escopo do ciclo de vida da Activity
        lifecycleScope.launch {
            try {
                // Cria uma instância do serviço Retrofit com o contexto da HomeActivity
                val serviceRetrofit = ClienteRetrofit.create(this@HomeActivity)

                // Chama o endpoint de logout no backend
                serviceRetrofit.logout()

            } catch (e: Exception) {
                // Em caso de erro, imprime a exceção no log
                e.printStackTrace()
            }
        }
    }

    /**
     * Inicializa os dados do usuário e cliente
     * buscando informações armazenadas localmente
     * e atualiza os campos visuais correspondentes
     */
    private suspend fun inicializarDadosUsuarioCliente() {
        // Define o nome do usuário no campo de texto
        txtUsuario.text = buscarValorStringNoBanco(
            DBConstantes.TABELA_SESSAO, DBConstantes.COLUNA_SESSAO_USUARIO
        )

        // Define o nome fantasia do cliente no campo de texto
        txtCliente.text = buscarValorStringNoBanco(
            DBConstantes.TABELA_SESSAO, DBConstantes.COLUNA_SESSAO_NOME_FANTASIA
        )

        // Define a quantidade de colunas conforme a preferência do usuário (se existir)
        numeroColunas = buscarValorInteiroNoBanco(
            DBConstantes.TABELA_PREFERENCIAS_USUARIO,
            DBConstantes.COLUNA_PREFERENCIAS_USUARIO_INDICAR_MESAS
        ) ?: numeroColunas
    }

    /**
     * Busca um valor inteiro em uma tabela específica do banco de dados
     * executando a operação em uma thread de I/O para não travar a interface
     */
    private suspend fun buscarValorInteiroNoBanco(tabela: String, coluna: String): Int? {
        return withContext(Dispatchers.IO) {
            // Realiza a busca do valor inteiro no banco de dados
            dbOperacoes.buscarValorTabelaColuna(tabela, coluna)
        }
    }

    /**
     * Busca um valor de texto (String) em uma tabela específica do banco de dados
     * executando a operação em uma thread de I/O para evitar bloqueio da UI
     */
    private suspend fun buscarValorStringNoBanco(tabela: String, coluna: String): String? {
        return withContext(Dispatchers.IO) {
            // Realiza a busca do valor de texto no banco de dados
            dbOperacoes.buscarValorTabelaColuna(tabela, coluna)
        }
    }

    /**
     * Atualiza a data e hora da última alteração
     * na tabela de preferências do sistema
     */
    private suspend fun atualizarDataHoraTabela() {
        val data = ObterDataHora.dataHoraAtual() // Obtém a data e hora atual do sistema

        withContext(Dispatchers.IO) {
            // Atualiza o valor da coluna de data/hora de alteração na tabela
            dbOperacoes.atualizarValorTabela(
                DBConstantes.TABELA_PREFERENCIAS_SISTEMA,
                1, // ID da linha a ser atualizada
                DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_DATA_HORA_ALTERACAO,
                data
            )
        }
    }

    /**
     * Consulta o status atualizado na API
     * utilizando a data/hora da última atualização
     * e trata os possíveis códigos de resposta
     */
    private suspend fun buscarStatusNaApi(): StatusRes? {
        return withContext(Dispatchers.IO) {
            // Busca a data/hora da última alteração salva localmente
            val dataHora = buscarValorStringNoBanco(
                DBConstantes.TABELA_PREFERENCIAS_SISTEMA,
                DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_DATA_HORA_ALTERACAO
            )

            // Cria o serviço Retrofit
            val servicoRetrofit = ClienteRetrofit.create(this@HomeActivity)

            // Faz a requisição de status à API, tratando possíveis exceções
            val statusResposta = try {
                servicoRetrofit.status(dataHora)
            } catch (e: Exception) {
                e.printStackTrace()
                return@withContext null
            }

            // Trata a resposta de acordo com o código HTTP retornado
            when (statusResposta.code()) {
                200 -> {
                    // Sucesso: converte o corpo da resposta para a classe de status
                    val statusClasse = Gson().fromJson(statusResposta.body(), StatusRes::class.java)
                    atualizarDataHoraTabela() // Atualiza a data/hora local
                    statusClasse
                }

                304 -> {
                    // Sem alterações no servidor
                    atualizarDataHoraTabela()
                    null
                }

                401 -> {
                    // Token expirado ou inválido: solicita novo token e tenta novamente
                    RequisitarTokenAutenticacao(this@HomeActivity).novoToken()
                    buscarStatusNaApi()
                }

                409 -> {
                    // Conflito de usuário logado em outro lugar: notifica e redireciona
                    withContext(Dispatchers.Main) {
                        TextToasts.long(this@HomeActivity, R.string.conflito_usuario)
                        val intentLogin = Intent(
                            this@HomeActivity, LoginActivity::class.java
                        )
                        startActivity(intentLogin)
                        finish()
                    }
                    null
                }

                else -> null // Outros códigos não tratados
            }
        }
    }

    /**
     * Processa os dados de check-in e check-out
     * consultando o status na API e atualizando a UI
     * com base nas informações recebidas
     */
    private suspend fun processarCheckinCheckout() {
        val statusDados = buscarStatusNaApi()

        statusDados?.let {
            // Oculta elementos que não serão exibidos nesta tela
            barraProgresso.visibility = View.GONE
            recyclerViewMesas.visibility = View.GONE
            recyclerViewBalcoes.visibility = View.GONE
            recyclerViewCheckouts.visibility = View.GONE

            // Exibe apenas a lista de check-ins
            recyclerViewCheckins.visibility = View.VISIBLE

            // Renderiza os dados recebidos e configura os botões
            renderizarCheckin(statusDados)
            configurarListenersBotoes(statusDados)
        }
    }

    /**
     * Processa os dados de mesas e balcões
     * consultando o status na API e atualizando a UI
     * com base nas informações recebidas
     */
    private suspend fun processarMesasBalcoes() {
        val statusDados = buscarStatusNaApi()

        statusDados?.let {
            // Oculta elementos que não serão exibidos nesta tela
            barraProgresso.visibility = View.GONE
            recyclerViewCheckins.visibility = View.GONE
            recyclerViewBalcoes.visibility = View.GONE
            recyclerViewCheckouts.visibility = View.GONE

            // Exibe apenas a lista de mesas
            recyclerViewMesas.visibility = View.VISIBLE

            // Renderiza os dados recebidos e configura os botões
            renderizarMesas(statusDados)
            configurarListenersBotoes(statusDados)
        }
    }

    /**
     * Configura os botões de navegação entre as telas
     * de atendimento (Mesas, Balcão, Check-in, Check-out),
     * atualizando os textos e comportamentos com base no modo atual
     */
    private fun configurarListenersBotoes(statusDados: StatusRes) {
        // Atualiza os textos dos botões conforme o modo atual de atendimento
        btnBalcao.text = if (tipoAtendimento == getString(R.string.checkin))
            getString(R.string.check_out_c_mai) else getString(R.string.balcao)
        btnMesas.text = if (tipoAtendimento == getString(R.string.checkin))
            getString(R.string.check_in_c_mai) else getString(R.string.mesas)

        // Define o comportamento do botão "Balcão" (ou "Check-out")
        btnBalcao.setOnClickListener {
            if (tipoAtendimento == "checkin") {
                // Exibe a lista de check-outs e oculta as outras
                atualizarVisibilidade(
                    recyclerViewPrincipal = recyclerViewCheckouts,
                    recyclerViewsSecundarios = listOf(
                        recyclerViewMesas, recyclerViewBalcoes, recyclerViewCheckins
                    )
                )
                renderizarCheckout(statusDados)
            } else {
                // Exibe a lista de balcões e oculta as outras
                atualizarVisibilidade(
                    recyclerViewPrincipal = recyclerViewBalcoes,
                    recyclerViewsSecundarios = listOf(
                        recyclerViewMesas, recyclerViewCheckouts, recyclerViewCheckins
                    )
                )
                renderizarBalcoes(statusDados)
            }
        }

        // Define o comportamento do botão "Mesas" (ou "Check-in")
        btnMesas.setOnClickListener {
            if (tipoAtendimento == "checkin") {
                // Exibe a lista de check-ins e oculta as outras
                atualizarVisibilidade(
                    recyclerViewPrincipal = recyclerViewCheckins,
                    recyclerViewsSecundarios = listOf(
                        recyclerViewBalcoes, recyclerViewCheckouts, recyclerViewMesas
                    )
                )
                renderizarCheckin(statusDados)
            } else {
                // Exibe a lista de mesas e oculta as outras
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

    /**
     * Atualiza a visibilidade dos RecyclerViews, ocultando os secundários
     * e exibindo apenas o principal. Também oculta a barra de progresso.
     */
    private fun atualizarVisibilidade(
        recyclerViewPrincipal: View, recyclerViewsSecundarios: List<View>
    ) {
        barraProgresso.visibility = View.GONE // Oculta a barra de carregamento
        recyclerViewPrincipal.visibility = View.VISIBLE // Exibe a lista principal
        recyclerViewsSecundarios.forEach { it.visibility = View.GONE } // Oculta as demais listas
    }

    /**
     * Renderiza a lista de check-ins na tela principal.
     * Configura o campo de busca, cria o adaptador e trata os cliques nos itens.
     */
    private fun renderizarCheckin(statusDados: StatusRes) {
        editNumeroPraBuscar.hint = "Nº check-in" // Altera o texto de dica do campo de busca
        numeroCheckins = statusDados.checkin.size // Armazena a quantidade de check-ins

        // Configura o campo de busca com base nos dados recebidos
        configurarEditTextDeBusca(numeroCheckins, "Check-in", statusDados)

        // Cria e configura o adaptador para exibir os check-ins
        val adaptadorCheckins = AdaptadorCheckin(statusDados.checkin, numeroColunas).apply {
            setOnItemClickListener { sequencia, comandaId, clienteNome ->
                // Trata o clique no card de check-in
                tratarCliqueItemHomeCard(
                    sequencia,
                    1, // Indica que é check-in
                    statusDados,
                    comandaId,
                    clienteNome,
                    false, // Não é mesa
                    true   // É check-in
                )
            }
        }

        // Associa o adaptador ao RecyclerView de check-ins
        configurarRecyclerView(recyclerViewCheckins, adaptadorCheckins)
    }

    /**
     * Renderiza a lista de check-outs na tela principal.
     * Configura o campo de busca, cria o adaptador e define a ação de checkout.
     */
    private fun renderizarCheckout(statusDados: StatusRes) {
        editNumeroPraBuscar.hint = "Nº check-out" // Altera o texto de dica do campo de busca
        numeroCheckouts = statusDados.checkout.size // Armazena a quantidade de check-outs

        // Configura o campo de busca com base nos dados recebidos
        configurarEditTextDeBusca(numeroCheckouts, "Check-out", statusDados)

        // Cria e configura o adaptador para exibir os check-outs
        val adaptadorCheckouts = AdaptadorCheckout(statusDados.checkout, numeroColunas).apply {
            setOnItemClickListener { sequencia, comandaId, clienteNome, realizarCheckout ->
                // Exibe o modal para confirmar o check-out
                renderizarModalCheckout(sequencia, comandaId, clienteNome, realizarCheckout)
            }
        }

        // Associa o adaptador ao RecyclerView de check-outs
        configurarRecyclerView(recyclerViewCheckouts, adaptadorCheckouts)
    }

    /**
     * Renderiza a lista de mesas na tela principal.
     * Define o texto de dica, gera a lista de mesas e configura o adaptador.
     */
    private fun renderizarMesas(statusDados: StatusRes) {
        editNumeroPraBuscar.hint = "Nº mesa" // Altera o texto de dica do campo de busca

        val listaMesasAbertas =
            (1..numeroMesas).toList() // Gera uma lista de números de mesas de 1 até o total

        // Configura o campo de busca com base nos dados recebidos
        configurarEditTextDeBusca(numeroMesas, "Mesa", statusDados)

        // Cria e configura o adaptador para exibir as mesas
        val adapterMesas =
            AdaptadorMesa(listaMesasAbertas, statusDados.mesas, numeroColunas).apply {
                setOnItemClickListener { numeroMesa, qtdComandas, comandaId, clienteNome, pediuConta ->
                    // Trata o clique no card de mesa
                    tratarCliqueItemHomeCard(
                        numeroMesa,
                        qtdComandas,
                        statusDados,
                        comandaId,
                        clienteNome,
                        pediuConta,
                        null // Não é check-in nem check-out
                    )
                }
            }

        // Associa o adaptador ao RecyclerView de mesas
        configurarRecyclerView(recyclerViewMesas, adapterMesas)
    }

    /**
     * Renderiza a lista de balcões na tela principal.
     * Define o texto de dica, atualiza o contador e configura o adaptador.
     */
    private fun renderizarBalcoes(statusDados: StatusRes) {
        editNumeroPraBuscar.hint = "Nº balcão" // Altera o texto de dica do campo de busca
        numeroBalcoes = statusDados.balcao.size // Armazena a quantidade de balcões

        // Configura o campo de busca com base nos dados recebidos
        configurarEditTextDeBusca(numeroBalcoes, "Balcão", statusDados)

        // Cria e configura o adaptador para exibir os balcões
        val adapterBalcoes = AdaptadorBalcao(statusDados.balcao, numeroColunas)
            .apply {
                setOnItemClickListener { sequencia, comandaId, clienteNome ->
                    // Abre a BalcaoActivity com os dados do item selecionado
                    iniciarAtividadeComExtra(
                        BalcaoActivity::class.java,
                        "sequencia",
                        sequencia,
                        comandaId,
                        clienteNome,
                    )
                }
            }

        // Associa o adaptador ao RecyclerView de balcões
        configurarRecyclerView(recyclerViewBalcoes, adapterBalcoes)
    }

    /**
     * Configura o comportamento do campo de busca numérica (EditText).
     * Ao pressionar "Done" ou "Next" no teclado, dispara o tratamento da busca.
     */
    private fun configurarEditTextDeBusca(
        valorMaximo: Int, tipo: String, statusDados: StatusRes
    ) {
        editNumeroPraBuscar.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE || actionId == EditorInfo.IME_ACTION_NEXT) {
                lifecycleScope.launch {
                    // Lança a função que trata o valor digitado e busca o item correspondente
                    tratarAcaoEditTextNumeroEditado(
                        editNumeroPraBuscar.text.toString(), valorMaximo, tipo, statusDados
                    )
                }
                true
            } else false
        }
    }

    /**
     * Trata a entrada numérica digitada no campo de busca.
     * Valida o número e redireciona para a ação correspondente (mesa, balcão, check-in, check-out).
     */
    private fun tratarAcaoEditTextNumeroEditado(
        textoDigitado: String, valorMaximo: Int, tipo: String, statusDados: StatusRes
    ) {
        val regex = Regex("^-?\\d+$") // Apenas números inteiros, incluindo negativos
        if (!textoDigitado.matches(regex)) return

        val numeroDigitado = textoDigitado.toInt()

        when (tipo) {
            "Mesa" -> {
                if (numeroDigitado in 1..valorMaximo) {
                    val qtdComandas = statusDados.mesas[textoDigitado]?.size ?: 0
                    if (qtdComandas > 1) {
                        // Se houver mais de uma comanda, abre diálogo de seleção
                        tratarCliqueItemHomeCard(
                            numeroDigitado,
                            qtdComandas,
                            statusDados,
                            null,
                            null,
                            null,
                            null
                        )
                    } else {
                        // Apenas uma comanda: abre diretamente a MesaActivity
                        iniciarAtividadeComExtra(
                            MesaActivity::class.java,
                            "mesaNumero",
                            textoDigitado,
                            statusDados.mesas[textoDigitado]?.firstOrNull()?.id,
                            statusDados.mesas[textoDigitado]?.firstOrNull()?.nomeCliente,
                            if (
                                statusDados.mesas[textoDigitado]?.firstOrNull()?.corHex == "#46b741c2"
                            ) true else null
                        )
                    }
                } else {
                    TextToasts.long(this, R.string.mesa_invalida)
                }
            }

            "Balcão" -> {
                val balcao = statusDados.balcao[textoDigitado]?.firstOrNull()
                if (balcao != null) {
                    iniciarAtividadeComExtra(
                        BalcaoActivity::class.java,
                        "sequencia",
                        numeroDigitado,
                        balcao.id,
                        balcao.nomeCliente
                    )
                } else {
                    TextToasts.long(this, R.string.balcao_invalido)
                }
            }

            "Check-in" -> {
                val checkin = statusDados.checkin.entries.firstOrNull { entry ->
                    entry.value.firstOrNull()?.sequencia == numeroDigitado
                }

                val checkinData = checkin?.value?.firstOrNull()

                if (checkinData != null) {
                    iniciarAtividadeComExtra(
                        MesaActivity::class.java,
                        "mesaNumero",
                        textoDigitado,
                        checkinData.id,
                        checkinData.nomeCliente,
                        checkinData.corHex == "#46b741c2",
                        true // Flag para identificar como check-in
                    )
                } else {
                    TextToasts.long(this, R.string.checkin_invalido)
                }
            }

            "Check-out" -> {
                val checkout = statusDados.checkout.entries.firstOrNull { entry ->
                    entry.value.firstOrNull()?.sequencia == numeroDigitado
                }

                val checkoutData = checkout?.value?.firstOrNull()

                if (checkoutData != null) {
                    renderizarModalCheckout(
                        numeroDigitado,
                        checkoutData.id,
                        checkoutData.nomeCliente,
                        true // Flag para identificar como check-out
                    )
                } else {
                    TextToasts.long(this, R.string.checkout_invalido)
                }
            }

            else -> TextToasts.long(this, R.string.invalido)
        }
    }

    /**
     * Configura o RecyclerView de acordo com o tipo de adaptador recebido.
     * Aplica o layout em grid e associa o adaptador correspondente.
     */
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

    /**
     * Trata o clique em um card da home (mesa).
     * Se houver mais de uma comanda, abre um diálogo de escolha.
     * Caso contrário, inicia diretamente a atividade da mesa.
     */
    private fun tratarCliqueItemHomeCard(
        mesaNumero: Int,
        qtdComandas: Int?,
        statusDados: StatusRes,
        comandaId: Int?,
        clienteNome: String?,
        pediuConta: Boolean?,
        checkin: Boolean?
    ) {
        if (qtdComandas != null && qtdComandas > 1) {
            // Mostra diálogo para seleção de uma das comandas
            mostrarDialogoMesaDividida(
                mesaNumero, qtdComandas, statusDados, pediuConta
            )
        } else {
            // Abre diretamente a atividade da mesa com os dados disponíveis
            iniciarAtividadeComExtra(
                MesaActivity::class.java,
                "mesaNumero",
                mesaNumero.toString(),
                comandaId,
                clienteNome,
                pediuConta,
                checkin
            )
        }
    }

    /**
     * Exibe um diálogo listando as comandas de uma mesa dividida.
     * Permite ao usuário escolher qual comanda deseja abrir.
     * @param mesaNumero Número da mesa selecionada.
     * @param qtdComandas Quantidade de comandas associadas à mesa.
     * @param statusDados Dados atuais com informações das mesas.
     * @param pediuConta Indica se o cliente já pediu a conta.
     */
    private fun mostrarDialogoMesaDividida(
        mesaNumero: Int, qtdComandas: Int, statusDados: StatusRes, pediuConta: Boolean?
    ) {
        // Obtém a lista de comandas da mesa. Se não houver, retorna.
        val mesa = statusDados.mesas[mesaNumero.toString()] ?: return

        // Cria um array de itens (SpannableString) representando cada comanda.
        val arrayItens = Array(qtdComandas) { i ->
            val comanda = mesa[i]
            val nomeCliente = comanda.nomeCliente.ifEmpty { "" }
            val corHex = comanda.corHex

            // Define o texto da opção e aplica a cor de fundo se necessário.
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

        // Exibe o AlertDialog com as opções de comandas.
        AlertDialog.Builder(this)
            .setTitle("Mesa $mesaNumero dividida em:")
            .setItems(arrayItens) { _, qual ->
                // Ao selecionar, inicia a atividade com os dados da comanda escolhida.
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

    /**
     * Inicia uma nova atividade (Activity) passando extras opcionais via Intent.
     * @param atividade Classe da atividade a ser iniciada.
     * @param nomeExtra Nome do extra principal (como "mesaNumero" ou "sequencia").
     * @param valorExtra Valor do extra principal (pode ser Int ou String).
     * @param comandaId ID da comanda (opcional).
     * @param clienteNome Nome do cliente (opcional).
     * @param pediuConta Flag que indica se a conta foi solicitada (opcional).
     * @param checkin Flag que indica se é um check-in (opcional).
     */
    private fun <T> iniciarAtividadeComExtra(
        atividade: Class<T>,
        nomeExtra: String,
        valorExtra: Any,
        comandaId: Int? = null,
        clienteNome: String? = null,
        pediuConta: Boolean? = null,
        checkin: Boolean? = null
    ) {
        // Cancela qualquer trabalho de processamento em andamento.
        trabalhoProcessamento?.cancel()

        // Cria a intent com os dados extras fornecidos.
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

        // Inicia a nova atividade.
        startActivity(intent)
    }

    /**
     * Inicia uma corrotina que monitora a visibilidade da barra de progresso.
     * Se após 10 segundos ela ainda estiver visível, assume que houve erro no login
     * e redireciona o usuário para a tela de login.
     */
    private fun iniciarMonitoramentoBarraProgresso() {
        lifecycleScope.launch {
            delay(10000) // Aguarda 10 segundos

            // Se a barra de progresso ainda estiver visível, redireciona para login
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

    /**
     * Exibe um diálogo de confirmação de check-out da comanda.
     * Se a comanda já tiver sido finalizada, apenas informa ao usuário.
     * @param sequencia Sequência da comanda (ex: 3.1, 3.2, etc).
     * @param comandaId ID da comanda no banco de dados.
     * @param clienteNome Nome do cliente associado à comanda.
     * @param realizarCheckout Indica se o checkout ainda pode ser feito.
     */
    private fun renderizarModalCheckout(
        sequencia: Int, comandaId: Int?, clienteNome: String?, realizarCheckout: Boolean
    ) {
        // Caso o checkout já tenha sido feito, exibe aviso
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
                // Se o usuário confirmar, inicia chamada de checkout
                lifecycleScope.launch { realizarChamadaHttpCheckout(comandaId) }
                dialog.dismiss()
            }
            .setNegativeButton("Cancelar") { dialog, _ ->
                dialog.dismiss()
            }
            .create()
            .show()
    }

    /**
     * Realiza a chamada HTTP para efetuar o checkout da comanda.
     * Atualiza o status da tela após o sucesso.
     * @param comandaId ID da comanda a ser finalizada.
     */
    private suspend fun realizarChamadaHttpCheckout(comandaId: Int?) {
        val retrofit = ClienteRetrofit.create(this)

        // Executa a chamada de checkout se o ID for válido
        val resposta = comandaId?.let { retrofit.realizarCheckout(it) }

        if (resposta != null) {
            if (resposta.code() != 200) {
                // Se houver erro, exibe mensagem
                TextToasts.long(this, R.string.erroCheckout)
            } else {
                // Se sucesso, atualiza interface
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
}