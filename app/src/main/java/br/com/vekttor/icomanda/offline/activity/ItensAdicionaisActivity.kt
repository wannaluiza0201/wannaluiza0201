package br.com.vekttor.icomanda.offline.activity

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import br.com.vekttor.icomanda.offline.R
import br.com.vekttor.icomanda.offline.adaptador.AdaptadorProduto
import br.com.vekttor.icomanda.offline.dado.api.BuscarFormatarDadosApi
import br.com.vekttor.icomanda.offline.dado.dto.AdicionalSqlite
import br.com.vekttor.icomanda.offline.dado.dto.OpcionaisRes
import br.com.vekttor.icomanda.offline.dado.dto.OpcionalDados
import br.com.vekttor.icomanda.offline.dado.dto.ProdutoDadosRes
import br.com.vekttor.icomanda.offline.dado.sqlite.CRUDCompartilhados
import br.com.vekttor.icomanda.offline.dado.sqlite.DBConstantes
import br.com.vekttor.icomanda.offline.utilitario.TextToasts
import kotlinx.coroutines.launch
import kotlin.properties.Delegates

class ItensAdicionaisActivity : AppCompatActivity() {
    private lateinit var crudCompartilhados: CRUDCompartilhados
    private lateinit var recyclerViewItensAdicionais: RecyclerView
    private lateinit var progressBarItensAdicionais: ProgressBar
    private lateinit var txtNomeGrupoAdicionais: TextView
    private lateinit var btnAnterior: Button
    private lateinit var btnProximo: Button

    private var idProdutoSqlite by Delegates.notNull<Int>()
    private var produtoId by Delegates.notNull<Int>()
    private var spanCountProdutos: Int = 2
    private var ultimoGrupo = false
    private var indiceGrupoAtual = 0

    // Função chamada quando a Activity é criada
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_item_adicional)

        // Inicializa o repositório de acesso aos dados locais
        crudCompartilhados = CRUDCompartilhados(this)

        // Inicializa os componentes da interface
        inicializarComponentesUI()

        // Recupera os dados passados pela Intent
        recuperarDadosIntent()

        // Lança uma coroutine para buscar o valor de spanCount e carregar os itens adicionais
        lifecycleScope.launch {
            val spanCount = crudCompartilhados.buscarInteiroTabela(
                DBConstantes.TABELA_PREFERENCIAS_USUARIO,
                DBConstantes.COLUNA_PREFERENCIAS_USUARIO_INDICAR_PRODUTOS
            )

            // Se encontrou valor salvo na base local, atualiza o número de colunas do grid
            if (spanCount != null) spanCountProdutos = spanCount

            // Chama a função que renderiza os itens adicionais (recyclerView)
            renderizarItensAdicionais()
        }
    }

    // Função para vincular os componentes da UI com as variáveis
    private fun inicializarComponentesUI() {
        progressBarItensAdicionais = findViewById(R.id.progressBarAddItensAct)
        recyclerViewItensAdicionais = findViewById(R.id.recyclerViewAdditionalItens)
        txtNomeGrupoAdicionais = findViewById(R.id.txtGroupItensAddName)
        btnAnterior = findViewById(R.id.btnPreviousAdditionalItens)
        btnProximo = findViewById(R.id.btnNextAdditionalItens)
    }

    // Recupera os dados enviados pela Intent, como o ID do produto e ID no SQLite
    private fun recuperarDadosIntent() {
        produtoId = intent.getIntExtra("produtoId", 0)
        idProdutoSqlite = intent.getIntExtra("idProdutoSqlite", 0)
    }

    // Função responsável por buscar da API os itens opcionais e renderizá-los
    private suspend fun renderizarItensAdicionais() {
        val opcionaisProduto = BuscarFormatarDadosApi.buscarOpcionaisPorProdutoId(
            this, produtoId
        )

        // Quando os dados forem obtidos, esconde a progress bar e exibe os itens
        opcionaisProduto.let {
            progressBarItensAdicionais.visibility = View.GONE
            exibirGrupoDeItens(opcionaisProduto.dados!!, opcionaisProduto.dados.opcionais.size)
        }
    }

    // Exibe os dados de um grupo de opcionais na interface
    private fun exibirGrupoDeItens(opcionaisProduto: OpcionaisRes, totalGrupos: Int) {
        // Seleciona o grupo atual de opcionais com base no índice
        val opcionalAtual = opcionaisProduto.opcionais[indiceGrupoAtual]

        // Atualiza o texto com o nome do grupo, limites de seleção e posição atual
        txtNomeGrupoAdicionais.text =
            "${opcionalAtual.grupoOpcional.nome}\n" +
                    "Seleção mínima: ${opcionalAtual.min}\n" +
                    "Seleção máxima: ${opcionalAtual.max}\n" +
                    "Grupo: ${indiceGrupoAtual + 1} de $totalGrupos"

        // Configura os botões de navegação (anterior/próximo grupo)
        configurarBotoesDeNavegacao(opcionaisProduto)

        // Configura o adaptador da RecyclerView para exibir os itens do grupo atual
        configurarAdaptadorProdutos(opcionalAtual, opcionaisProduto)
    }

    // Função responsável por configurar o comportamento dos botões "Anterior" e "Próximo/Finalizar"
    private fun configurarBotoesDeNavegacao(opcionaisProduto: OpcionaisRes) {
        val opcionalAtual = opcionaisProduto.opcionais[indiceGrupoAtual]
        var contarInseridos = 0

        // Lógica inicial para definir se o botão será "PRÓXIMO" ou "FINALIZAR"
        lifecycleScope.launch {
            contarInseridos = contarItensAdicionaisPorGrupo(opcionalAtual.grupoIdDestino)

            // Se estamos no último grupo e a seleção mínima foi atendida, o botão mostra "FINALIZAR"
            if (indiceGrupoAtual == opcionaisProduto.opcionais.size - 1 &&
                contarInseridos >= opcionalAtual.min && contarInseridos <= opcionalAtual.max
            ) {
                btnProximo.text = "FINALIZAR"
                ultimoGrupo = true
            } else {
                btnProximo.text = "PRÓXIMO"
                ultimoGrupo = false
            }
        }

        // Ação ao clicar no botão "PRÓXIMO" ou "FINALIZAR"
        btnProximo.setOnClickListener {
            lifecycleScope.launch {
                contarInseridos = contarItensAdicionaisPorGrupo(opcionalAtual.grupoIdDestino)

                if (ultimoGrupo) {
                    // Se estamos no último grupo, finaliza e abre a tela de envio da comanda
                    val intentEnviarComanda = Intent(
                        this@ItensAdicionaisActivity,
                        EnviarComandaActivity::class.java
                    )
                    startActivity(intentEnviarComanda)
                    finish()
                    return@launch
                }

                // Valida se o usuário selecionou no mínimo o exigido
                if (contarInseridos < opcionalAtual.min) {
                    Toast.makeText(
                        this@ItensAdicionaisActivity,
                        "Selecione no mínimo ${opcionalAtual.min}",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@launch
                }

                // Avança para o próximo grupo
                if (indiceGrupoAtual < opcionaisProduto.opcionais.size - 1) {
                    indiceGrupoAtual++
                    exibirGrupoDeItens(opcionaisProduto, opcionaisProduto.opcionais.size)
                }
            }
        }

        // Configuração do botão "ANTERIOR"
        if (indiceGrupoAtual == 0) {
            // Desabilita o botão se estiver no primeiro grupo
            btnAnterior.isEnabled = false
            btnAnterior.alpha = 0.5f
        } else {
            // Habilita o botão e permite voltar ao grupo anterior
            btnAnterior.isEnabled = true
            btnAnterior.alpha = 1.0f
            btnAnterior.setOnClickListener {
                if (indiceGrupoAtual > 0) {
                    indiceGrupoAtual--
                    exibirGrupoDeItens(opcionaisProduto, opcionaisProduto.opcionais.size)
                }
            }
        }
    }

    // Função responsável por configurar o adaptador que exibe os produtos adicionais do grupo atual
    private fun configurarAdaptadorProdutos(
        opcionalAtual: OpcionalDados, opcionaisProduto: OpcionaisRes
    ) {
        // Mapeia os produtos adicionais para o modelo de dados que será usado pelo adaptador
        val produtosAdicionais = opcionalAtual.grupoOpcional.produtos.map { adicional ->
            ProdutoDadosRes(
                id = adicional.id,
                nome = adicional.nome,
                descricao = "",
                precoVenda = adicional.precoVenda,
                tipo = "",
                saboresMaximo = adicional.saboresMaximo
            )
        }

        // Define o layout do RecyclerView como um grid, com base na quantidade de colunas configurada
        recyclerViewItensAdicionais.layoutManager =
            GridLayoutManager(this, spanCountProdutos)

        // Cria e configura o adaptador com os produtos adicionais
        val adaptador = AdaptadorProduto(this, produtosAdicionais, spanCountProdutos)

        // Define os ouvintes de clique e toque (click curto e longo)
        configurarListenersDoAdaptador(adaptador, opcionalAtual, opcionaisProduto)

        // Atribui o adaptador ao RecyclerView
        recyclerViewItensAdicionais.adapter = adaptador
    }

    // Função que define os ouvintes de clique e toque nos itens do adaptador
    private fun configurarListenersDoAdaptador(
        adaptador: AdaptadorProduto, opcionalAtual: OpcionalDados, opcionaisProduto: OpcionaisRes
    ) {
        // Ouvinte de clique: insere o item adicional na comanda
        adaptador.definirOuvinteClique { adicionalId ->
            opcionalAtual.grupoOpcional.produtos.find { it.id == adicionalId }?.let { adicional ->
                val adicionalDados = AdicionalSqlite(
                    id = null,
                    idProduto = idProdutoSqlite,
                    grupoCodigo = adicional.produtoGrupoId,
                    codigo = adicional.id,
                    nome = adicional.nome,
                    qtd = 1.0,
                    preco = adicional.precoVenda,
                    observacao = ""
                )

                // Insere o item adicional no banco SQLite
                lifecycleScope.launch {
                    inserirItemAdicionalNaConta(
                        adicionalDados, opcionalAtual.max, opcionaisProduto
                    )
                }
            }
        }

        // Ouvinte de toque (por exemplo, long press): remove o último item adicional adicionado
        adaptador.definirOuvinteToque { adicionalId ->
            lifecycleScope.launch {
                excluirUltimoItemAdicional(adicionalId)
            }
        }
    }

    // Função que retorna a quantidade de itens adicionais inseridos para um determinado grupo
    private suspend fun contarItensAdicionaisPorGrupo(grupoCodigo: Int): Int {
        return crudCompartilhados.contarLinhasTabelaAdicionaisPorGrupo(grupoCodigo)
    }

    // Função que exclui o último item adicional inserido com o ID fornecido
    private suspend fun excluirUltimoItemAdicional(adicionalId: Int) {
        crudCompartilhados.deletarUtimoProdutoInserido(adicionalId)
    }


    // Função responsável por inserir um item adicional na comanda, respeitando o limite máximo permitido
    private suspend fun inserirItemAdicionalNaConta(
        adicional: AdicionalSqlite,
        maximo: Int,
        opcionaisProduto: OpcionaisRes
    ) {
        // Conta quantos itens já foram inseridos para o mesmo produto e grupo
        val count = crudCompartilhados.contarAdicionaisPorIdProdutoGrupoCodigo(
            adicional.idProduto,
            adicional.grupoCodigo
        )

        // Se ainda não atingiu o limite máximo, insere o adicional
        if (count < maximo) {
            crudCompartilhados.inserirItemAdicional(adicional)

            // Reconta os itens para verificar se atingiu o máximo após a inserção
            val count = crudCompartilhados.contarAdicionaisPorIdProdutoGrupoCodigo(
                adicional.idProduto,
                adicional.grupoCodigo
            )

            // Se atingiu o máximo, avança automaticamente para o próximo grupo ou finaliza
            if (count >= maximo) {
                avancarOuFinalizar(opcionaisProduto)
            }
        } else {
            // Exibe mensagem informando que o máximo de itens foi atingido
            TextToasts.long(this@ItensAdicionaisActivity, R.string.max_items_group)

            // Mesmo com o excesso, permite o avanço ou finalização
            avancarOuFinalizar(opcionaisProduto)
        }
    }

    // Função que decide se deve avançar para o próximo grupo de itens ou finalizar o processo
    private fun avancarOuFinalizar(opcionaisProduto: OpcionaisRes) {

        // Se ainda houver grupos de adicionais para mostrar
        if (indiceGrupoAtual < opcionaisProduto.opcionais.size - 1) {
            indiceGrupoAtual++
            exibirGrupoDeItens(opcionaisProduto, opcionaisProduto.opcionais.size)
        } else {
            // Caso contrário, finaliza e vai para a tela de envio da comanda
            val intentEnviarComanda = Intent(
                this@ItensAdicionaisActivity, EnviarComandaActivity::class.java
            )
            startActivity(intentEnviarComanda)
            finish()
        }
    }
}