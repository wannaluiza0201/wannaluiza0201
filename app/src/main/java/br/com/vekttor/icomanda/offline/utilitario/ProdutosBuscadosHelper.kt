package br.com.vekttor.icomanda.offline.utilitario

import android.content.Context
import android.view.View
import androidx.lifecycle.LifecycleCoroutineScope
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import br.com.vekttor.icomanda.offline.adaptador.AdaptadorProduto
import br.com.vekttor.icomanda.offline.dado.dto.ComandaSqlite
import br.com.vekttor.icomanda.offline.dado.dto.MesaBalcaoSqlite
import br.com.vekttor.icomanda.offline.dado.dto.ProdutoDadosRes
import br.com.vekttor.icomanda.offline.dado.dto.ProdutoSqlite
import br.com.vekttor.icomanda.offline.dado.sqlite.CRUDCompartilhados
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers

object ProdutosBuscadosHelper {

    /**
     * Exibe uma lista de produtos buscados em um RecyclerView e possibilita inserir produtos ao clicar.
     *
     * @param context Contexto da aplicação ou activity.
     * @param produtos Lista de produtos retornados na busca.
     * @param numeroMesa Número da mesa (pode ser null).
     * @param sequencia Sequência da comanda.
     * @param comandaId Identificador da comanda.
     * @param clienteNome Nome do cliente (pode ser null).
     * @param numPessoas Número de pessoas na mesa, padrão 0.
     * @param comandaInserida Indica se a comanda já foi inserida (não usado diretamente aqui).
     * @param recyclerProdutosBuscados RecyclerView onde os produtos serão exibidos.
     * @param recyclerViewGrupos RecyclerView dos grupos de produtos, que será ocultado.
     * @param qtdColunasProdutos Número de colunas para o GridLayoutManager do RecyclerView de produtos.
     * @param crudCompartilhados Instância da classe que faz operações CRUD no banco SQLite.
     * @param lifecycleScope CoroutineScope vinculado ao lifecycle para lançar coroutines.
     * @return Retorna true se algum produto foi inserido com sucesso, false caso contrário.
     */
    fun exibirProdutosBuscadosInserirNoClick(
        context: Context,
        produtos: List<ProdutoDadosRes>,
        numeroMesa: String?,
        sequencia: Int,
        comandaId: Int,
        clienteNome: String?,
        numPessoas: Int = 0,
        comandaInserida: Boolean,
        recyclerProdutosBuscados: RecyclerView,
        recyclerViewGrupos: RecyclerView,
        qtdColunasProdutos: Int,
        crudCompartilhados: CRUDCompartilhados,
        lifecycleScope: LifecycleCoroutineScope
    ): Boolean {
        // Cria o adaptador para exibir os produtos buscados, com a quantidade de colunas especificada
        val adaptador = AdaptadorProduto(context, produtos, qtdColunasProdutos)

        // Variável para indicar se a inserção no banco foi bem-sucedida
        var insertSucesso = false

        // Define o ouvinte de clique nos itens do adaptador (quando o usuário clicar em um produto)
        adaptador.definirOuvinteClique { productId ->
            // Busca o produto clicado na lista pelo id
            produtos.find { it.id == productId }?.let { produto ->

                // Lança uma coroutine para operações assíncronas (inserção no banco)
                lifecycleScope.launch {
                    // Extrai o número da mesa mesmo que contenha texto ("Mesa 12" → 12)
                    var numeroMesaSemTexto = ValoresUteis.extrairFloatDaString(numeroMesa.toString())

                    // Executa a inserção do produto na base SQLite em uma thread de IO
                    val idComandaSqlite = withContext(Dispatchers.IO) {
                        crudCompartilhados.inserirProdutoSqlite(
                            MesaBalcaoSqlite(
                                id = 0,
                                numero = numeroMesaSemTexto!!.toInt(), // Número da mesa convertido para Int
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
                                numPessoas = numPessoas,
                                observacao = "",
                                null
                            ),
                            ProdutoSqlite(
                                id = 0,
                                idComanda = 0,
                                codigo = produto.id,
                                nome = produto.nome,
                                qtd = 1.0,
                                preco = produto.precoVenda,
                                observacao = "",
                                null
                            )
                        )
                    }

                    // Se a inserção não retornar erro (-1), marca como sucesso
                    if (idComandaSqlite != -1) {
                        insertSucesso = true
                    }
                }
            }
        }

        // Define o ouvinte de toque (long press ou gesto) para deletar o último produto inserido
        adaptador.definirOuvinteToque { productId ->
            produtos.find { it.id == productId }?.let { produto ->
                lifecycleScope.launch {
                    crudCompartilhados.deletarUtimoProdutoInserido(produto.id)
                }
            }
        }

        // Configura o RecyclerView dos produtos buscados para exibir em grid com qtdColunasProdutos colunas
        recyclerProdutosBuscados.layoutManager = GridLayoutManager(context, qtdColunasProdutos)
        recyclerProdutosBuscados.adapter = adaptador
        recyclerProdutosBuscados.visibility = View.VISIBLE  // Exibe o RecyclerView dos produtos buscados
        recyclerViewGrupos.visibility = View.GONE           // Esconde o RecyclerView dos grupos de produtos

        // Retorna se houve sucesso em alguma inserção
        return insertSucesso
    }
}