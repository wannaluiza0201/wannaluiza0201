package br.com.vekttor.icomanda.offline.activity

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ProgressBar
import android.widget.Spinner
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import br.com.vekttor.icomanda.offline.R
import br.com.vekttor.icomanda.offline.dado.api.BuscarFormatarDadosApi
import br.com.vekttor.icomanda.offline.dado.api.ClienteRetrofit
import br.com.vekttor.icomanda.offline.dado.dto.Login
import br.com.vekttor.icomanda.offline.dado.dto.BotaoDialogo
import br.com.vekttor.icomanda.offline.dado.dto.LoginRespostaOk
import br.com.vekttor.icomanda.offline.dado.sqlite.DBConstantes
import br.com.vekttor.icomanda.offline.dado.sqlite.DBOperacoes
import br.com.vekttor.icomanda.offline.fragmento.DialogGenerico
import br.com.vekttor.icomanda.offline.utilitario.AndroidId
import br.com.vekttor.icomanda.offline.utilitario.Image
import br.com.vekttor.icomanda.offline.utilitario.Rede
import br.com.vekttor.icomanda.offline.utilitario.TextToasts
import com.google.gson.Gson
import com.google.gson.JsonObject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import retrofit2.Response

class LoginActivity : AppCompatActivity() {
    private lateinit var dbOperacoes: DBOperacoes
    private lateinit var txtDadosCliente: TextView
    private lateinit var txtDesligarServidor: TextView
    private lateinit var txtInfoTesteConexao: TextView
    private lateinit var txtLegendaZoom: TextView
    private lateinit var edtNomeUsuario: EditText
    private lateinit var edtSenhaUsuario: EditText
    private lateinit var btnDeslogarServidor: Button
    private lateinit var btnLogin: Button
    private lateinit var progressoConexaoServidor: ProgressBar
    private lateinit var spinnerGrupos: Spinner
    private lateinit var spinnerProdutos: Spinner
    private lateinit var spinnerMesas: Spinner

    private var numeroGrupos: Int = 4
    private var numeroProdutos: Int = 2
    private var numeroMesas: Int = 4
    private var tipoAtendimento: String = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login)

        // Inicializa a instância do banco de dados
        dbOperacoes = DBOperacoes(this)

        // Verifica se a versão do APK é a "versão core" e exibe um diálogo de ciência
        val versaoApk = getString(R.string.txt_versao_apk)
        if (versaoApk == "versão core") dialogCienciaVersaoCore()

        // Inicializa as views da interface
        inicializarViews()
        // Configura os spinners com as opções disponíveis
        configurarSpinners()

        // Exibe a barra de progresso e o texto de conexão ao servidor
        progressoConexaoServidor.visibility = View.VISIBLE
        txtInfoTesteConexao.visibility = View.VISIBLE

        // Lógica assíncrona usando coroutine
        lifecycleScope.launch {
            val tabelas = listOf(
                DBConstantes.TABELA_PREFERENCIAS_USUARIO,
                DBConstantes.TABELA_FORMAS_PAGAMENTO,
                DBConstantes.TABELA_PREFERENCIAS_SISTEMA,
                DBConstantes.TABELA_MESA_BALCAO,
                DBConstantes.TABELA_COMANDA,
                DBConstantes.TABELA_PRODUTO,
                DBConstantes.TABELA_ADICIONAL,
                DBConstantes.TABELA_PRE_PAGAMENTO
            )

            // Remove os dados antigos e insere valores padrões nas preferências do usuário
            dbOperacoes.deletarTodosDadosTabelas(tabelas)
            dbOperacoes.inserirPreferenciasUsuario(numeroMesas, numeroGrupos, numeroProdutos)

            // Busca valores da sessão no banco de dados
            val url =
                buscarValorTabelaColuna(DBConstantes.TABELA_SESSAO, DBConstantes.COLUNA_SESSAO_URL)
            val nomeFantasia = buscarValorTabelaColuna(
                DBConstantes.TABELA_SESSAO,
                DBConstantes.COLUNA_SESSAO_NOME_FANTASIA
            )

            // Verifica URL e nome fantasia e toma ação conforme os dados
            verificarUrlENomeFantasia(url, nomeFantasia)
        }

        // Ação do botão de login
        btnLogin.setOnClickListener {
            // Desabilita o botão para evitar múltiplos cliques
            btnLogin.isEnabled = false
            btnLogin.alpha = 0.5f

            // Cria o objeto com os dados do login
            val dadosLogin = Login(
                edtNomeUsuario.text.toString(),
                edtSenhaUsuario.text.toString(),
                AndroidId.buscar(this)
            )

            // Realiza a tentativa de login
            realizarLogin(dadosLogin)
        }

        // Ação do botão para deslogar e retornar à tela principal
        btnDeslogarServidor.setOnClickListener {
            startActivity(Intent(this, MainActivity::class.java))
            finish()
        }
    }

    // Inicializa todas as views da tela de login
    private fun inicializarViews() {
        txtDadosCliente = findViewById(R.id.txtClienteData)
        txtDesligarServidor = findViewById(R.id.txtTurnOfftoServer)
        txtInfoTesteConexao = findViewById(R.id.txtInfoConecctTest)
        txtLegendaZoom = findViewById(R.id.txtLegendaZoom)
        edtNomeUsuario = findViewById(R.id.editTextUsername)
        edtSenhaUsuario = findViewById(R.id.editTextPassword)
        btnDeslogarServidor = findViewById(R.id.btnLogoutServidor)
        btnLogin = findViewById(R.id.btnLogin)
        progressoConexaoServidor = findViewById(R.id.prBarConnectServer)
        spinnerGrupos = findViewById(R.id.spinnerGroups)
        spinnerProdutos = findViewById(R.id.spinnerProducts)
        spinnerMesas = findViewById(R.id.spinnerTables)
    }

    // Preenche os spinners com as opções e define as ações ao selecionar um item
    private fun configurarSpinners() {
        val opcoesMesas = resources.getStringArray(R.array.tables_options)
        val opcoesGrupos = resources.getStringArray(R.array.group_options)
        val opcoesProdutos = resources.getStringArray(R.array.product_options)

        // Configura cada spinner com suas respectivas opções e colunas de banco
        configurarSpinner(
            spinnerMesas, opcoesMesas, DBConstantes.COLUNA_PREFERENCIAS_USUARIO_INDICAR_MESAS
        )
        configurarSpinner(
            spinnerGrupos, opcoesGrupos, DBConstantes.COLUNA_PREFERENCIAS_USUARIO_INDICAR_GRUPOS
        )
        configurarSpinner(
            spinnerProdutos,
            opcoesProdutos,
            DBConstantes.COLUNA_PREFERENCIAS_USUARIO_INDICAR_PRODUTOS
        )
    }

    // Configura spinner individualmente e atualiza o valor no banco ao selecionar um item
    private fun configurarSpinner(spinner: Spinner, opcoes: Array<String>, colunaNome: String) {
        val adaptador = ArrayAdapter(
            this, android.R.layout.simple_spinner_dropdown_item, opcoes
        )
        adaptador.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinner.adapter = adaptador

        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>?, view: View?, position: Int, id: Long
            ) {
                // Pega apenas o valor antes do " - " e converte para inteiro
                val valorSelecionado = opcoes[position].split(" - ")[0]
                    .toIntOrNull() ?: return
                // Atualiza a configuração no banco com o valor selecionado
                lifecycleScope.launch { atualizarConfigsNoBanco(valorSelecionado, colunaNome) }
            }

            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    // Verifica se a URL está acessível e exibe a tela de login ou redireciona
    private suspend fun verificarUrlENomeFantasia(url: String?, nomeFantasia: String?) {
        // Se houver nome fantasia, exibe no campo
        if (nomeFantasia != null) txtDadosCliente.text = nomeFantasia

        // Verifica se a URL está disponível
        if (url != null) {
            if (!verificarUrlDisponivel(url)) {
                // URL inválida, redireciona para tela principal
                startActivity(Intent(this@LoginActivity, MainActivity::class.java))
                finish()
            } else mostrarLoginUI() // Mostra campos de login se tudo estiver OK

        } else {
            // URL nula, redireciona para tela principal
            startActivity(Intent(this@LoginActivity, MainActivity::class.java))
            finish()
        }
    }

    // Exibe os elementos da UI necessários para o login
    private fun mostrarLoginUI() {
        progressoConexaoServidor.visibility = View.GONE
        txtInfoTesteConexao.visibility = View.GONE
        txtDadosCliente.visibility = View.VISIBLE
        txtLegendaZoom.visibility = View.VISIBLE
        edtNomeUsuario.visibility = View.VISIBLE
        edtSenhaUsuario.visibility = View.VISIBLE
        txtDesligarServidor.visibility = View.VISIBLE
        spinnerGrupos.visibility = View.VISIBLE
        spinnerProdutos.visibility = View.VISIBLE
        spinnerMesas.visibility = View.VISIBLE
        btnLogin.visibility = View.VISIBLE
        btnDeslogarServidor.visibility = View.VISIBLE
    }

    // Função que realiza o login do usuário
    private fun realizarLogin(dadosLogin: Login) {
        // Inicia uma coroutine vinculada ao ciclo de vida da Activity
        lifecycleScope.launch {
            try {
                // Cria uma instância do cliente Retrofit para fazer a chamada HTTP
                val serviceRetrofit = ClienteRetrofit.create(this@LoginActivity)

                // Envia os dados de login para o servidor e aguarda a resposta
                val respostaLogin: Response<JsonObject> = serviceRetrofit.login(dadosLogin)

                // Trata a resposta recebida do servidor
                tratarRespostaLogin(respostaLogin, dadosLogin)

            } catch (e: Exception) {
                // Caso ocorra algum erro na requisição, reativa o botão de login
                btnLogin.isEnabled = true
                btnLogin.alpha = 1f
                e.printStackTrace()

                // Exibe uma mensagem de erro genérica
                TextToasts.long(this@LoginActivity, R.string.uknow_error)
            }
        }
    }

    // Função que trata a resposta da API de login
    private suspend fun tratarRespostaLogin(resposta: Response<JsonObject>, dadosLogin: Login) {
        // Verifica se a resposta foi bem-sucedida (HTTP 200) e se possui corpo
        if (resposta.code() == 200 && resposta.body() != null) {
            // Converte o JSON da resposta em um objeto LoginRespostaOk
            val loginResposta = Gson().fromJson(resposta.body(), LoginRespostaOk::class.java)

            // Atualiza a sessão no banco local com token, login e senha
            dbOperacoes.atualizarDadosSessao(
                novoToken = loginResposta.token,
                novoUsuario = dadosLogin.login,
                novaSenha = dadosLogin.senha
            )

            // Registra as preferências iniciais do sistema
            val iniciarOk = registrarIniciar()

            // Busca e salva as formas de pagamento disponíveis
            val formasPagamentoOk = buscarSalvarFormasPagamento()

            // Se ambas operações ocorrerem com sucesso
            if (iniciarOk && formasPagamentoOk) {
                // Busca imagens do sistema (como ícones de produtos)
                buscarImagens()

                // Exibe mensagem de sucesso
                TextToasts.long(this, R.string.logged)

                // Abre a tela principal (HomeActivity)
                val intentHome = Intent(this@LoginActivity, HomeActivity::class.java)
                intentHome.putExtra("tipoAtendimento", tipoAtendimento)
                startActivity(intentHome)
                finish()
            } else {
                // Caso falhe em carregar dados iniciais ou formas de pagamento
                TextToasts.long(this, R.string.not_found)
            }

        } else if (resposta.code() == 401) {
            // Credenciais inválidas
            btnLogin.isEnabled = true
            btnLogin.alpha = 1f
            TextToasts.long(this, R.string.invalid_credentials)

        } else if (resposta.code() == 403) {
            // Usuário não encontrado
            btnLogin.isEnabled = true
            btnLogin.alpha = 1f
            TextToasts.long(this, R.string.user_not_found)

        } else {
            // Outro erro desconhecido
            btnLogin.isEnabled = true
            btnLogin.alpha = 1f
            TextToasts.long(this, R.string.uknow_error)
        }
    }

    // Função que registra preferências do sistema após o login
    private suspend fun registrarIniciar(): Boolean {
        // Busca os dados iniciais formatados para inserção
        val iniciarDados = BuscarFormatarDadosApi.buscarDadosIniciar(this)

        return iniciarDados.dados?.let { dados ->
            try {
                // Insere os dados no banco local
                dbOperacoes.inserirPreferenciasSistema(dados)

                // Salva o tipo de atendimento atual
                tipoAtendimento = dados.caixa.tipoAtendimento
                true

            } catch (e: Exception) {
                e.printStackTrace()
                false
            }
        } ?: run {
            false
        }
    }

    // Função que busca um valor específico em uma coluna de uma tabela no banco
    private suspend fun buscarValorTabelaColuna(tabela: String, coluna: String): String? {
        return withContext(Dispatchers.IO) {
            dbOperacoes.buscarValorTabelaColuna(tabela, coluna)
        }
    }

    // Atualiza o valor de configuração no banco conforme a seleção do usuário nos spinners
    private suspend fun atualizarConfigsNoBanco(numero: Int, colunaNome: String) {
        withContext(Dispatchers.IO) {
            when (colunaNome) {
                DBConstantes.COLUNA_PREFERENCIAS_USUARIO_INDICAR_PRODUTOS ->
                    dbOperacoes.atualizarValorTabela(
                        DBConstantes.TABELA_PREFERENCIAS_USUARIO, 1, colunaNome, numero
                    )

                DBConstantes.COLUNA_PREFERENCIAS_USUARIO_INDICAR_GRUPOS ->
                    dbOperacoes.atualizarValorTabela(
                        DBConstantes.TABELA_PREFERENCIAS_USUARIO, 1, colunaNome, numero
                    )

                DBConstantes.COLUNA_PREFERENCIAS_USUARIO_INDICAR_MESAS ->
                    dbOperacoes.atualizarValorTabela(
                        DBConstantes.TABELA_PREFERENCIAS_USUARIO, 1, colunaNome, numero
                    )
            }
        }
    }

    // Verifica se a URL informada está acessível (em uma thread de IO)
    private suspend fun verificarUrlDisponivel(url: String): Boolean {
        return withContext(Dispatchers.IO) {
            Rede.urlEvalida(url)
        }
    }

    // Busca as formas de pagamento da API e salva localmente, se existirem
    private suspend fun buscarSalvarFormasPagamento(): Boolean {
        return withContext(Dispatchers.IO) {
            // Chamada para buscar as formas de pagamento formatadas
            val formasPagamento = BuscarFormatarDadosApi.buscarFormasPagamento(
                this@LoginActivity, getString(R.string.formas_pagamento_adiquirente)
            )

            // Verifica se há dados retornados
            formasPagamento.dados?.let { dados ->
                if (dados.data.isNotEmpty()) {
                    // Insere as formas de pagamento no banco de dados local
                    dbOperacoes.inserirFormasPagamento(dados.data)
                    true
                } else {
                    // Mostra diálogo informando que não há formas de pagamento cadastradas
                    withContext(Dispatchers.Main) {
                        mostrarDialogoSemFormasPagamento()
                    }
                    false
                }
            } ?: run {
                // Caso os dados sejam nulos, também mostra o diálogo
                withContext(Dispatchers.Main) {
                    mostrarDialogoSemFormasPagamento()
                }
                false
            }
        }
    }

    // Exibe um diálogo informando que não existem formas de pagamento cadastradas
    private fun mostrarDialogoSemFormasPagamento() {
        AlertDialog.Builder(this@LoginActivity)
            .setTitle(getString(R.string.atencao))
            .setMessage(getString(R.string.sem_formas_pagamento_cadastradas))
            .setPositiveButton(getString(R.string.ciente)) { _, _ ->
                // Fecha todas as activities e encerra o app
                finishAffinity()
            }
            .setCancelable(false)
            .show()
    }

    // Realiza a busca das imagens de ícones via API e processa o retorno
    private fun buscarImagens() {
        val apiService = ClienteRetrofit.create(this@LoginActivity)

        // Inicia uma coroutine em background com um SupervisorJob para isolar falhas
        lifecycleScope.launch(Dispatchers.IO + SupervisorJob()) {
            try {
                // Processa a busca das imagens em base64
                val imagensBase64 = Image.processar(apiService, applicationContext)

                // Loga caso nenhuma imagem seja retornada
                if (imagensBase64.isNullOrEmpty()) {
                    Log.e("LoginActivity", "Nenhum icon encontrado...")
                }
            } catch (e: TimeoutCancellationException) {
                // Timeout na requisição
                Log.e("LoginActivity", "Timeout ao buscar imagens: ${e.message}")
            } catch (e: CancellationException) {
                // Coroutine cancelada manualmente
                Log.e("LoginActivity", "A busca de imagens foi cancelada: ${e.message}")
            } catch (e: Exception) {
                // Qualquer outro erro inesperado
                Log.e("LoginActivity", "Erro ao buscar imagens: ${e.message}", e)
            }
        }
    }

    // Exibe um diálogo fixo informando sobre a versão atual do Core
    private fun dialogCienciaVersaoCore() {
        DialogGenerico.exibir(
            contexto = this,
            titulo = getString(R.string.atencao),
            corpo = getString(R.string.build_core),
            permiteFechar = false,
            botoes = listOf(
                BotaoDialogo(getString(R.string.ciente)) {},
            )
        )
    }
}