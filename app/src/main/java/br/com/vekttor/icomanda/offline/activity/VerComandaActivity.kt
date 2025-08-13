package br.com.vekttor.icomanda.offline.activity

import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import br.com.vekttor.icomanda.offline.R
import br.com.vekttor.icomanda.offline.adaptador.AdaptadorComandaItem
import br.com.vekttor.icomanda.offline.adiquirente.servico.impressao.SolicitarImpressao
import br.com.vekttor.icomanda.offline.dado.api.BuscarFormatarDadosApi
import br.com.vekttor.icomanda.offline.dado.api.ClienteRetrofit
import br.com.vekttor.icomanda.offline.dado.dto.BotaoDialogo
import br.com.vekttor.icomanda.offline.dado.dto.ComandaPostPut
import br.com.vekttor.icomanda.offline.dado.dto.ComandaResposta
import br.com.vekttor.icomanda.offline.dado.dto.FormaPagamento
import br.com.vekttor.icomanda.offline.dado.dto.PrePagamentoData
import br.com.vekttor.icomanda.offline.dado.sqlite.CRUDCompartilhados
import br.com.vekttor.icomanda.offline.dado.sqlite.DBConstantes
import br.com.vekttor.icomanda.offline.dado.sqlite.DBOperacoes
import br.com.vekttor.icomanda.offline.fragmento.DialogGenerico
import br.com.vekttor.icomanda.offline.fragmento.DialogPagamentoPendente
import br.com.vekttor.icomanda.offline.fragmento.DialogPessoasNaMesa
import br.com.vekttor.icomanda.offline.utilitario.TextToasts
import br.com.vekttor.icomanda.offline.utilitario.ValoresUteis
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

class VerComandaActivity : AppCompatActivity() {
    private lateinit var crudCompartilhados: CRUDCompartilhados
    private lateinit var txtTableCounterViewAccAct: TextView
    private lateinit var txtSubtotalViewAccAct: TextView
    private lateinit var txtServicoViewAccAtc: TextView
    private lateinit var txtCourvetViewAccAct: TextView
    private lateinit var txtDescontoViewAccAct: TextView
    private lateinit var txtTotalViewAccAct: TextView
    private lateinit var txtClientNameInOrder: TextView
    private lateinit var txtObsInOrderSeted: TextView
    private lateinit var recyclerViewItensInOrderView: RecyclerView
    private lateinit var btnPrePagamentosDiag: Button
    private lateinit var progressBarViewAccountAct: ProgressBar
    private lateinit var txtNotLaunchersInOrder: TextView
    private lateinit var btnImprimirComanda: Button
    private lateinit var btnModalPagamento: Button
    private lateinit var modoAtendimento: String

    private var comandaBuscada: ComandaResposta? = null
    private var mesaFloat: Float? = null
    private var sequencia: Int? = null
    private var comandaNumero: Int? = null
    private var comandaTipo: String = "mesa"
    private var logoBitmap: Bitmap? = null
    private var pediuConta: Boolean = false

    // Função chamada ao criar a Activity
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_ver_comanda) // Define o layout da tela
        initializeViews() // Inicializa os elementos da interface

        crudCompartilhados = CRUDCompartilhados(this) // Inicializa o helper para acesso ao banco
        val comandaExtra = intent.getStringArrayExtra("comandaExtra") // Recupera dados extras da intent
        pediuConta = intent.getBooleanExtra("pediuConta", false) // Verifica se o cliente pediu a conta
        comandaNumero = intent.getIntExtra("comandaNumero", 0) // Recupera o número da comanda

        // Se houver dados extras na intent, realiza o carregamento inicial da comanda
        if (!comandaExtra.isNullOrEmpty()) {
            val mesaComNomeCliente = comandaExtra[0]
            val numeroMesa = mesaComNomeCliente.split(" ")[0] // Extrai o número da mesa
            mesaFloat = ValoresUteis.extrairFloatDaString(mesaComNomeCliente) // Converte número da mesa em float
            sequencia = comandaExtra[1].toInt() // Sequência da comanda
            comandaNumero = comandaExtra[2].toInt() // Número da comanda

            // Lança corrotina para buscar dados e renderizar a tela
            lifecycleScope.launch {
                buscarComanda()
                buscarModoAtendimento()
                renderizarComanda()
                consultarPagamento()

                // Exibe o tipo de comanda (checkin, balcão, mesa)
                when (comandaBuscada?.comanda?.tipoComanda) {
                    "checkin" -> txtTableCounterViewAccAct.text = "Itens checkin: $numeroMesa"
                    "balcao" -> txtTableCounterViewAccAct.text = "Itens balcão: $sequencia"
                    else -> txtTableCounterViewAccAct.text = "Itens mesa: $numeroMesa"
                }
            }
        }

        // Ação de clique no botão de imprimir comanda
        btnImprimirComanda.setOnClickListener {
            DialogGenerico.exibir(
                contexto = this,
                titulo = getString(R.string.reimprimir_comanda),
                corpo = "",
                permiteFechar = true,
                botoes = listOf(
                    BotaoDialogo(getString(R.string.nao)), // botão para cancelar
                    BotaoDialogo(getString(R.string.sim)) { // botão que executa a reimpressão
                        pediuConta = true

                        lifecycleScope.launch {
                            val podeContinuar = verificarExigirPessoasNaMesa()
                            if (!podeContinuar) return@launch

                            try {
                                if (comandaNumero != null && comandaNumero!! > 0) {
//                                    val serviceRetrofit =
//                                        ClienteRetrofit.create(this@VerComandaActivity)
//
//                                    val logoBuscada = serviceRetrofit.buscarLogo()
//                                    logoBitmap =
//                                        if (logoBuscada.isSuccessful && logoBuscada.body() != null) {
//                                            BitmapFactory.decodeStream(
//                                                logoBuscada.body()!!.byteStream()
//                                            )
//                                        } else null
//
//                                    val imgImpressao = ImpressaoConferencia.processarArquivo(
//                                        this@VerComandaActivity,
//                                        buscarEmpresa(),
//                                        logoBitmap,
//                                        comandaBuscada!!,
//                                        buscarImprimeZerado()
//                                    )

                                    //a partir daqui tem que enviar a impressão conforme a adiquirente
                                    //GerenciadorImpressao.imprimirImagem(imgImpressao)
                                    SolicitarImpressao.processarArquivo(
                                        this@VerComandaActivity, comandaNumero!!
                                    )

//                                    val respostaImprimir =
//                                        serviceRetrofit.solicitarConferencia(comandaNumero!!)
//                                    if (respostaImprimir.code() == 200) {
//                                        TextToasts.short(
//                                            this@VerComandaActivity,
//                                            R.string.nao_imprime_pelo_core
//                                        )
//                                    } else {
//                                        TextToasts.long(
//                                            this@VerComandaActivity,
//                                            R.string.erro_ao_imprimir
//                                        )
//                                    }
                                }
                            } catch (e: Exception) {
                                TextToasts.long(
                                    this@VerComandaActivity,
                                    R.string.erro_ao_imprimir,
                                    e.message.toString()
                                )
                                e.printStackTrace()
                            }
                        }
                    }
                )
            )
        }

    }

    // Função chamada sempre que a Activity é retomada (volta para o foco)
    override fun onResume() {
        super.onResume()
        lifecycleScope.launch {
            initializeViews() // Re-inicializa os elementos da tela (pode ser redundante)
            buscarComanda() // Busca os dados atualizados da comanda
            buscarModoAtendimento() // Verifica o modo atual de atendimento
            renderizarComanda() // Atualiza a tela com os dados da comanda
            consultarPagamento() // Verifica se existem pagamentos vinculados
        }
    }

    // Função chamada ao pressionar o botão "voltar"
    override fun onBackPressed() {
        lifecycleScope.launch {
            // Busca o modo de atendimento no banco local
            val modoAtendimento = crudCompartilhados.buscarStringTabela(
                DBConstantes.TABELA_PREFERENCIAS_SISTEMA,
                DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_MODO_ATENDIMENTO
            )

            // Se estiver no modo "frente de caixa", mostra alerta
            if (modoAtendimento == "frente") {
                AlertDialog.Builder(this@VerComandaActivity)
                    .setMessage(getString(R.string.lancamento_pendente))
                    .setPositiveButton("Sim") { dialog, _ -> dialog.dismiss() }
                    .setNegativeButton("Não") { dialog, _ ->
                        // Volta para a tela inicial se o usuário não quiser continuar
                        startActivity(Intent(
                                this@VerComandaActivity, HomeActivity::class.java
                            ))
                        finish()
                    }
                    .create()
                    .show()
            } else {
                // Caso contrário, comportamento padrão de voltar
                super.onBackPressed()
            }
        }
    }

    // Função responsável por associar os elementos da interface com os IDs do layout
    private fun initializeViews() {
        txtNotLaunchersInOrder = findViewById(R.id.txtNotLaunchersInOrder)
        txtTableCounterViewAccAct = findViewById(R.id.txtTableCounterViewAccAct)
        txtSubtotalViewAccAct = findViewById(R.id.txtSubtotalViewAccAct)
        txtServicoViewAccAtc = findViewById(R.id.txtServicoViewAccAtc)
        txtCourvetViewAccAct = findViewById(R.id.txtCourvetViewAccAct)
        txtDescontoViewAccAct = findViewById(R.id.txtDescontoViewAccAct)
        txtTotalViewAccAct = findViewById(R.id.txtTotalViewAccAct)
        txtClientNameInOrder = findViewById(R.id.txtClientNameInOrder)
        txtObsInOrderSeted = findViewById(R.id.txtObsInOrderSeted)
        recyclerViewItensInOrderView = findViewById(R.id.recyclerViewItensInOrderView)
        btnPrePagamentosDiag = findViewById(R.id.btnPrePagamentosDiag)
        progressBarViewAccountAct = findViewById(R.id.progressBarViewAccountAct)
        btnImprimirComanda = findViewById(R.id.btnPrintViewAccountAct)
        btnModalPagamento = findViewById(R.id.btnModalPagamento)
    }

    private suspend fun verificarExigirPessoasNaMesa(): Boolean {
        // Busca o valor da configuração se exige pessoas na mesa
        val pessoasNaMesa = crudCompartilhados.buscarStringTabela(
            DBConstantes.TABELA_PREFERENCIAS_SISTEMA,
            DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_PESSOAS_MESA
        ) ?: "0"

        // Verifica se o sistema permite alterar a quantidade de pessoas
        val autorizaPessoasMesa = crudCompartilhados.buscarStringTabela(
            DBConstantes.TABELA_PREFERENCIAS_SISTEMA,
            DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_AUTORIZA_QUANTIDADE_MESA
        )?.toIntOrNull() ?: 1

        // Verifica se é necessário mostrar o diálogo para informar o número de pessoas
        return if ((pessoasNaMesa == "2" || pessoasNaMesa == "4") &&
            autorizaPessoasMesa != 1 && comandaTipo == "mesa"
        ) {
            // Exibe o diálogo solicitando a quantidade de pessoas na mesa
            suspendCancellableCoroutine { continuation ->
                val dialog = DialogPessoasNaMesa(
                    onConfirm = { quantidade ->
                        lifecycleScope.launch {
                            if (quantidade > 0) {
                                // Atualiza a comanda com a quantidade informada
                                val atualizou = atualizarComanda(
                                    comandaNumero,
                                    ComandaPostPut(
                                        null, null, null,
                                        null, quantidade, null, emptyList()
                                    )
                                )
                                if (atualizou) {
                                    buscarComanda() // Atualiza os dados da comanda
                                    continuation.resume(true)
                                } else {
                                    TextToasts.short(
                                        this@VerComandaActivity,
                                        R.string.impossivel_atualizar
                                    )
                                    continuation.resume(false)
                                }
                            }
                        }
                    },
                    exibirBotaoCancelar = (pessoasNaMesa == "4"),
                    onCancel = {
                        // Se o usuário cancelar, ainda assim continua o fluxo
                        if (continuation.isActive) continuation.resume(true)
                    }
                )

                dialog.show(supportFragmentManager, "DialogPessoasNaMesa")
            }
        } else true
    }

    private suspend fun buscarComanda() {
        // Faz a chamada para buscar os dados atualizados da comanda
        val respostaComanda = BuscarFormatarDadosApi.buscarComanda(this, comandaNumero!!)

        // Armazena os dados recebidos
        comandaBuscada = respostaComanda.dados

        // Valida o status da comanda para continuar ou voltar
        validarStatusComandaOuVoltar()
    }

    private suspend fun atualizarComanda(comandaNumero: Int?, comandaPut: ComandaPostPut): Boolean {
        // Validação básica do número da comanda
        if (comandaNumero == null || comandaNumero <= 0) return false

        // Chamada à API para atualizar a comanda
        val servicoRetrofit = ClienteRetrofit.create(this@VerComandaActivity)
        val respostaAtualizacao = servicoRetrofit.atualizarComanda(comandaNumero, comandaPut)

        // Retorna verdadeiro se o status HTTP for 200 (sucesso)
        return respostaAtualizacao.code() == 200
    }

    private suspend fun consultarPagamento() {
        // Chamada à API para buscar os pré-pagamentos da comanda
        val respostaPrePagamento = BuscarFormatarDadosApi.buscarPrePagamento(
            this, comandaNumero!!
        )

        if (respostaPrePagamento.statusCode == 200) {
            val listaPrePagamentos = respostaPrePagamento.dados?.data.orEmpty()

            if (listaPrePagamentos.isNotEmpty()) {
                // Exibe o botão para abrir os pré-pagamentos
                btnPrePagamentosDiag.visibility = View.VISIBLE

                // Define ação de clique para mostrar o diálogo de pré-pagamentos
                btnPrePagamentosDiag.setOnClickListener {
                    lifecycleScope.launch {
                        // Busca as formas de pagamento cadastradas no banco local
                        val formasPagamentoBuscadas = buscarFormasPagamentoDB()

                        // Exibe o diálogo de pré-pagamentos com callback
                        val dialog = DialogPagamentoPendente(
                            listaPrePagamentos,
                            formasPagamentoBuscadas
                        ) { prePagamento ->
                            // Valida o callerId antes de iniciar o processo
                            if (prePagamento.callerId.isNullOrBlank()) {
                                TextToasts.long(
                                    this@VerComandaActivity, R.string.sem_caller_id
                                )
                            } else processarPagamento(prePagamento)
                        }
                        dialog.show(supportFragmentManager, "DialogPrePagamentos")
                    }
                }
            }
        }
    }

    private fun processarPagamento(prePagamento: PrePagamentoData) {
//        // Mostra mensagem de "aguarde"
//        TextToasts.short(this, R.string.aguarde)
//
//        // Cria intent para abrir a tela de consulta de pagamento
//        val intentConsultaPagamento = Intent(
//            this, ConsultaPagamentoGetNet::class.java
//        ).apply {
//            putExtra("comandaNumero", comandaNumero)
//            putExtra("prePagamentoId", prePagamento.id)
//            putExtra("callerId", prePagamento.callerId)
//        }
//
//        // Inicia a nova activity
//        startActivity(intentConsultaPagamento)
    }

    // Busca a razão social da empresa salva na tabela de sessão do banco local
    private suspend fun buscarEmpresa(): String {
        return crudCompartilhados.buscarStringTabela(
            DBConstantes.TABELA_SESSAO, DBConstantes.COLUNA_SESSAO_RAZAO_SOCIAL
        ).toString()
    }

    // Verifica se o sistema está configurado para imprimir itens com valor zerado
    private suspend fun buscarImprimeZerado(): Boolean {
        val imprimeZerado = crudCompartilhados.buscarStringTabela(
            DBConstantes.TABELA_PREFERENCIAS_SISTEMA,
            DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_MOSTRAR_VALORES_ZERADOS
        )
        return imprimeZerado == "1"
    }

    // Busca e define o modo de atendimento (ex: mesa, balcão) a partir das preferências do sistema
    private suspend fun buscarModoAtendimento() {
        modoAtendimento = crudCompartilhados.buscarStringTabela(
            DBConstantes.TABELA_PREFERENCIAS_SISTEMA,
            DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_MODO_ATENDIMENTO
        ) ?: "mesa"
    }

    // Busca as formas de pagamento cadastradas no banco de dados local
    private suspend fun buscarFormasPagamentoDB(): List<FormaPagamento> {
        return DBOperacoes(this).buscarFormasPagamento()
    }

    // Renderiza na tela os dados da comanda: subtotal, taxas, itens, etc.
    private suspend fun renderizarComanda() {
        comandaBuscada?.let {
            // Exibe subtotal formatado
            val subTotao = comandaBuscada!!.comanda.subtotal
            txtSubtotalViewAccAct.text = "Subtotal\nR$ ${"%.2f".format(subTotao)}"

            // Exibe taxa de serviço formatada
            val servico = comandaBuscada!!.comanda.tax
            txtServicoViewAccAtc.text = "Serviço\nR$ ${"%.2f".format(servico)}"

            // Exibe valor de couvert formatado
            val couvert = comandaBuscada!!.comanda.couvert.toFloat()
            txtCourvetViewAccAct.text = "Couvert\nR$ ${"%.2f".format(couvert)}"

            // Exibe desconto formatado
            val desconto = comandaBuscada!!.comanda.desconto
            txtDescontoViewAccAct.text = "Desconto\nR$ ${"%.2f".format(desconto)}"

            // Exibe valor total formatado
            val total = comandaBuscada!!.comanda.total
            txtTotalViewAccAct.text = "Total\nR$ ${"%.2f".format(total)}"

            // Armazena o tipo da comanda (mesa ou balcão)
            comandaTipo = comandaBuscada!!.comanda.tipoComanda

            // Se for balcão, desativa o botão de impressão
            if (comandaTipo == "balcao") {
                btnImprimirComanda.isEnabled = false
                btnImprimirComanda.alpha = 0.5f
            }

            // Configura o botão que abre o diálogo de pagamento
            btnModalPagamento.run {
                isEnabled = total > 0
                alpha = if (total > 0) 1f else 0.5f

                setOnClickListener {
                    lifecycleScope.launch {
                        // Se não pediu a conta ainda, verifica se precisa pedir número de pessoas
                        if (!pediuConta) {
                            val podeContinuar = verificarExigirPessoasNaMesa()
                            if (!podeContinuar) return@launch
                        }
                        processarDialogPagamento(total)
                    }
                }
            }

            // Esconde a progress bar após o carregamento dos dados
            progressBarViewAccountAct.visibility = View.GONE

            // Prepara os itens da comanda para exibição no RecyclerView
            val listaDeItens = comandaBuscada!!.comanda.itens
            val adaptadorComandaItens = AdaptadorComandaItem(listaDeItens)

            // Define ação de clique para cada item da comanda
            adaptadorComandaItens.definirOuvinteClique(object :
                AdaptadorComandaItem.OuvinteCliqueItem {

                override fun aoClicarItem(itemId: Int) {
                    progressBarViewAccountAct.visibility = View.VISIBLE

                    lifecycleScope.launch {
                        try {
                            // Busca os detalhes do item selecionado em background
                            val detalheItem = withContext(Dispatchers.IO) {
                                BuscarFormatarDadosApi.buscarItemDetalhes(
                                    this@VerComandaActivity,
                                    itemId
                                )
                            }

                            withContext(Dispatchers.Main) {
                                progressBarViewAccountAct.visibility = View.GONE

                                // Formata e exibe os detalhes do item num AlertDialog
                                val dialogTexto = if (detalheItem.dados == null) {
                                    "Sem detalhes para esse lançamento"
                                } else {
                                    "lançado há ${detalheItem.dados.data.tempoDecorrido}\n\n" +
                                            "por: ${detalheItem.dados.data.usuario.nome}\n\n" +
                                            "Observações: '${detalheItem.dados.data.obs}'"
                                }

                                AlertDialog.Builder(this@VerComandaActivity)
                                    .setMessage(dialogTexto)
                                    .setPositiveButton("OK", null)
                                    .show()
                            }
                        } catch (e: Exception) {
                            // Em caso de erro, exibe mensagem ao usuário
                            e.printStackTrace()
                            withContext(Dispatchers.Main) {
                                progressBarViewAccountAct.visibility = View.GONE
                                TextToasts.long(
                                    this@VerComandaActivity,
                                    R.string.erro_buscar_detalhes
                                )
                            }
                        }
                    }
                }
            })

            // Configura o RecyclerView com os itens da comanda
            recyclerViewItensInOrderView.apply {
                layoutManager = LinearLayoutManager(this@VerComandaActivity)
                setHasFixedSize(true)
                adapter = adaptadorComandaItens
            }

        } ?: run {
            // Caso a comanda não seja encontrada, exibe aviso e oculta a progress bar
            progressBarViewAccountAct.visibility = View.GONE
            txtNotLaunchersInOrder.visibility = View.VISIBLE
        }
    }

    // Exibe um diálogo para o usuário escolher a forma de pagamento
    private fun processarDialogPagamento(valorTotal: Float) {
        // Cria o AlertDialog com o valor total da comanda como título
        val builder = AlertDialog.Builder(this)
            .setTitle("R$ $valorTotal")

        // Botão para pagamento completo da comanda
        builder.setPositiveButton(getString(R.string.pagar)) { dialog, _ ->
            // Cria a intent para ir até a tela de escolha do tipo de pagamento
            val intentOpcoesPagamento = Intent(this, TipoPagamentoActivity::class.java).apply {
                putExtra("valorMaximo", valorTotal)
                putExtra("comandaCodigo", comandaNumero)
                putExtra("comandaTipo", comandaTipo)
            }
            startActivity(intentOpcoesPagamento)
            dialog.dismiss() // Fecha o diálogo
        }

        // Se o modo de atendimento não for "frente", permite adiantamento parcial
        if (modoAtendimento != "frente") {
            builder.setNegativeButton(getString(R.string.adiantar_valor)) { dialog, _ ->
                // Cria a intent para adiantamento de valor
                val intentOpcoesPagamento = Intent(this, TipoPagamentoActivity::class.java).apply {
                    putExtra("valorMaximo", valorTotal)
                    putExtra("adiantamento", true) // Define que é adiantamento
                    putExtra("comandaCodigo", comandaNumero)
                    putExtra("comandaTipo", comandaTipo)
                }
                startActivity(intentOpcoesPagamento)
                dialog.dismiss() // Fecha o diálogo
            }
        }

        // Botão para cancelar e fechar o diálogo sem fazer nada
        builder.setNeutralButton(getString(R.string.cancelar)) { dialog, _ ->
            dialog.dismiss()
        }

        // Exibe o diálogo na tela
        builder.create().show()
    }

    // Verifica o status atual da comanda e volta para a Home se estiver encerrada ou inválida
    private fun validarStatusComandaOuVoltar() {
        // Se a comanda não estiver disponível (status diferente de 0)
        if (comandaBuscada?.comanda?.status != 0) {
            // Exibe mensagem de comanda indisponível
            TextToasts.short(this, R.string.comanda_indisponivel)

            // Redireciona para a tela inicial (Home) e encerra esta tela
            startActivity(Intent(this, HomeActivity::class.java))
            finish()
        }
    }
}