package br.com.vekttor.icomanda.offline.adaptador

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import br.com.vekttor.icomanda.offline.R
import br.com.vekttor.icomanda.offline.dado.dto.AdicionalSqlite
import br.com.vekttor.icomanda.offline.dado.dto.ProdutoDadosRes
import br.com.vekttor.icomanda.offline.dado.sqlite.CRUDCompartilhados
import br.com.vekttor.icomanda.offline.modelo.ItemListaProduto
import br.com.vekttor.icomanda.offline.utilitario.TextToasts
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Adaptador para exibir produtos em uma RecyclerView.
 * Suporta dois tipos de item: produtos e títulos de subgrupos.
 * Pode operar em modo normal ou modo "pizza", que trata seleção de sabores e adicionais.
 */
class AdaptadorProdutos(
    private val contexto: Context,
    val itens: List<Any>, // Pode conter produtos ou títulos de subgrupo
    private val numeroColunas: Int
) : RecyclerView.Adapter<RecyclerView.ViewHolder>() {

    // Ouvintes para clique e toque longo nos itens
    private var ouvinteClique: ((Int) -> Unit)? = null
    private var ouvinteToque: ((Int) -> Unit)? = null

    // Estado de seleção e controle de grupos
    private var idSelecionado: Int? = null
    private var grupoEhPizza: Boolean = false
    private var indicesProdutosPrincipais = setOf<Int>()
    private var produtoSelecionadoPosition: Int? = null

    // Controle de seleção de sabores e adicionais
    private var saboresMaximo: Int? = null
    private val idsSelecionadosSubgrupos = mutableSetOf<Int>()
    private val selecionadosPorSubgrupo =
        mutableMapOf<Int, MutableSet<Int>>() // grupoId -> set de produtoIds
    private val limitesSubgruposAdicionais =
        mutableMapOf<Int, Pair<Int, Int>>() // grupoId -> (min, max)

    // Controle de quantidade de cada produto
    private var idProdutoPrincipal: Int? = null
    private val quantidadePorProduto = mutableMapOf<Int, Int>()

    // Define o comportamento para clique
    fun definirOuvinteClique(ouvinte: (Int) -> Unit) {
        this.ouvinteClique = ouvinte
    }

    // Define o comportamento para toque longo
    fun definirOuvinteToque(ouvinte: (Int) -> Unit) {
        this.ouvinteToque = ouvinte
    }

    // Define o tipo de visualização com base no item: título ou produto
    override fun getItemViewType(position: Int): Int {
        return when (val item = itens[position]) {
            is ItemListaProduto.SubgrupoTitulo -> 1
            else -> 0 // Produto padrão
        }
    }

    // Cria o ViewHolder com base no tipo de item
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        return if (viewType == 1) {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_titulo_subgrupo, parent, false)
            SubgrupoViewHolder(view)
        } else {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.card_produtos, parent, false)
            ProdutoViewHolder(view)
        }
    }

    // Associa os dados ao ViewHolder apropriado
    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        if (holder is ProdutoViewHolder) {
            val produto = when (val item = itens[position]) {
                is ProdutoDadosRes -> item
                is ItemListaProduto.ProdutoItem -> item.produto
                else -> return
            }
            holder.bind(produto)
        } else if (holder is SubgrupoViewHolder) {
            val titulo = (itens[position] as ItemListaProduto.SubgrupoTitulo).nome
            holder.txtTitulo.text = titulo
        }
    }

    override fun getItemCount(): Int = itens.size

    // ViewHolder para produtos
    inner class ProdutoViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val txtNomeProduto: TextView = itemView.findViewById(R.id.txtProdActProductName)
        private val txtQuantidadeProduto: TextView =
            itemView.findViewById(R.id.txtProdActProductQtd)
        private val txtPrecoProduto: TextView = itemView.findViewById(R.id.txtProdActProductPrice)

        private val corPadrao = Color.parseColor("#808080")

        /**
         * Associa os dados do produto à interface e lida com interações (clique e toque longo).
         */
        fun bind(produto: ProdutoDadosRes) {
            var precoProduto = produto.precoVenda
            var quantidadeProduto = 0
            val isPrincipal = grupoEhPizza && adapterPosition in indicesProdutosPrincipais

            // Ajusta tamanho da fonte para exibição em uma única coluna
            if (numeroColunas == 1) {
                val tamanhoFonte = 25
                txtNomeProduto.textSize = tamanhoFonte.toFloat()
                txtPrecoProduto.textSize = tamanhoFonte.toFloat()
                txtQuantidadeProduto.textSize = tamanhoFonte.toFloat()
            }

            // Define textos iniciais
            txtNomeProduto.text = produto.nome
            txtPrecoProduto.text = "R$ ${String.format("%.2f", precoProduto)}"
            txtQuantidadeProduto.text = quantidadeProduto.toString()

            // Clique normal no produto
            itemView.setOnClickListener {
                val isPrincipal = grupoEhPizza && adapterPosition in indicesProdutosPrincipais

                if (grupoEhPizza) {
                    // Modo pizza: selecionar principal ou adicionais
                    if (isPrincipal) {
                        idSelecionado = produto.id
                        produtoSelecionadoPosition = adapterPosition
                        idsSelecionadosSubgrupos.clear()
                        selecionadosPorSubgrupo.clear()
                        saboresMaximo = produto.saboresMaximo ?: 1
                        ouvinteClique?.invoke(produto.id)
                        notifyDataSetChanged()
                    } else {
                        val grupoId = produto.produtoGrupoId ?: return@setOnClickListener
                        val jaSelecionado = idsSelecionadosSubgrupos.contains(produto.id)
                        val ehAdicional = limitesSubgruposAdicionais.containsKey(grupoId)
                        val (min, max) = limitesSubgruposAdicionais[grupoId] ?: (0 to 0)

                        val selecionadosGrupo =
                            selecionadosPorSubgrupo.getOrPut(grupoId) { mutableSetOf() }

                        if (jaSelecionado) {
                            selecionadosGrupo.remove(produto.id)
                            idsSelecionadosSubgrupos.remove(produto.id)
                        } else {
                            val totalSelecionados = if (ehAdicional) selecionadosGrupo.size
                            else idsSelecionadosSubgrupos.size
                            val limite = if (ehAdicional) max else (saboresMaximo ?: 1)

                            if (totalSelecionados >= limite) {
                                val msg = if (ehAdicional)
                                    "Máximo de $max itens neste grupo"
                                else
                                    "Máximo de $limite sabores atingido"
                                TextToasts.long(contexto, 0, msg)
                                return@setOnClickListener
                            }

                            selecionadosGrupo.add(produto.id)
                            idsSelecionadosSubgrupos.add(produto.id)

                            // Salva adicional no SQLite
                            idProdutoPrincipal?.let { idPrincipal ->
                                val adicional = AdicionalSqlite(
                                    id = null,
                                    idProduto = idPrincipal,
                                    grupoCodigo = grupoId,
                                    codigo = produto.id,
                                    nome = produto.nome,
                                    qtd = 1.0,
                                    preco = produto.precoVenda,
                                    observacao = ""
                                )

                                CoroutineScope(Dispatchers.IO).launch {
                                    CRUDCompartilhados(contexto).inserirItemAdicional(adicional)
                                }
                            }
                        }

                        selecionadosPorSubgrupo[grupoId] = selecionadosGrupo
                        notifyItemChanged(adapterPosition)
                    }
                } else {
                    // Modo padrão (fora da pizza): incrementa quantidade
                    val atual = quantidadePorProduto[produto.id] ?: 0
                    val novaQtd = atual + 1
                    quantidadePorProduto[produto.id] = novaQtd
                    val precoTotal = novaQtd * produto.precoVenda
                    txtQuantidadeProduto.text = novaQtd.toString()
                    txtPrecoProduto.text = "R$ ${String.format("%.2f", precoTotal)}"
                    mudarCor()
                    ouvinteClique?.invoke(produto.id)
                }
            }

            // Toque longo: decrementa quantidade (modo padrão)
            itemView.setOnLongClickListener {
                if (grupoEhPizza) return@setOnLongClickListener false

                val atual = quantidadePorProduto[produto.id] ?: 0
                if (atual > 0) {
                    val novaQtd = atual - 1
                    if (novaQtd > 0) {
                        quantidadePorProduto[produto.id] = novaQtd
                        txtPrecoProduto.text =
                            "R$ ${String.format("%.2f", novaQtd * produto.precoVenda)}"
                        txtQuantidadeProduto.text = novaQtd.toString()
                    } else {
                        quantidadePorProduto.remove(produto.id)
                        txtPrecoProduto.text = "R$ ${String.format("%.2f", produto.precoVenda)}"
                        txtQuantidadeProduto.text = "0"
                        limparCor()
                    }
                    ouvinteToque?.invoke(produto.id)
                    true
                } else false
            }

            // Atualiza visual com base na seleção
            if (grupoEhPizza) {
                val isPrincipal = produto.produtoGrupoId == null
                val selecionado = if (isPrincipal) idSelecionado != null
                        && produto.id == idSelecionado
                else idsSelecionadosSubgrupos.contains(produto.id)

                if (selecionado) {
                    mudarCor()
                    txtQuantidadeProduto.text = "1"
                } else {
                    limparCor()
                    txtQuantidadeProduto.text = "0"
                }

                txtPrecoProduto.text = "R$ ${String.format("%.2f", produto.precoVenda)}"
            } else {
                val quantidade = quantidadePorProduto[produto.id] ?: 0
                val precoTotal = quantidade * produto.precoVenda

                if (quantidade > 0) {
                    mudarCor()
                    txtQuantidadeProduto.text = quantidade.toString()
                    txtPrecoProduto.text = "R$ ${String.format("%.2f", precoTotal)}"
                } else {
                    limparCor()
                    txtQuantidadeProduto.text = "0"
                    txtPrecoProduto.text = "R$ ${String.format("%.2f", produto.precoVenda)}"
                }
            }
        }

        // Muda a cor dos textos para indicar seleção
        private fun mudarCor() {
            val corIcomanda = ContextCompat.getColor(contexto, R.color.AzulIcomanda)
            txtNomeProduto.setTextColor(corIcomanda)
            txtPrecoProduto.setTextColor(corIcomanda)
            txtQuantidadeProduto.setTextColor(corIcomanda)
        }

        // Restaura a cor padrão dos textos
        private fun limparCor() {
            txtNomeProduto.setTextColor(corPadrao)
            txtPrecoProduto.setTextColor(corPadrao)
            txtQuantidadeProduto.setTextColor(corPadrao)
        }
    }

    // ViewHolder para títulos de subgrupo
    inner class SubgrupoViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val txtTitulo: TextView = itemView.findViewById(R.id.txtTituloSubgrupo)
    }

    /**
     * Configura o adaptador para modo pizza, definindo os grupos principais,
     * número máximo de sabores e regras de adicionais.
     */
    fun configurarModoPizza(
        ehPizza: Boolean,
        indicesPrincipais: Set<Int>,
        saboresMax: Int?,
        subgruposAdicionais: Map<Int, Pair<Int, Int>>
    ) {
        grupoEhPizza = ehPizza
        indicesProdutosPrincipais = indicesPrincipais
        saboresMaximo = saboresMax
        idsSelecionadosSubgrupos.clear()
        selecionadosPorSubgrupo.clear()
        limitesSubgruposAdicionais.clear()
        limitesSubgruposAdicionais.putAll(subgruposAdicionais)
    }

    fun definirProdutoPrincipalSqliteId(id: Int) {
        idProdutoPrincipal = id
    }

    /**
     * Retorna os nomes dos sabores ou adicionais selecionados.
     */
    fun obterSaboresSelecionados(filtrarAdicionais: Boolean = true): List<String> {
        return itens.filterIsInstance<ItemListaProduto.ProdutoItem>()
            .map { it.produto }
            .filter { produto ->
                val grupoId = produto.produtoGrupoId
                val ehAdicional = grupoId != null && limitesSubgruposAdicionais.containsKey(grupoId)
                val foiSelecionado = idsSelecionadosSubgrupos.contains(produto.id)

                if (filtrarAdicionais) !ehAdicional && foiSelecionado
                else ehAdicional && foiSelecionado
            }
            .map { it.nome }
    }

    // Retorna o nome do produto principal selecionado, caso exista
    fun obterNomeProdutoPrincipal(): String? {
        val principal = itens
            .filterIsInstance<ItemListaProduto.ProdutoItem>() // Filtra apenas os itens que são produtos
            .map { it.produto } // Mapeia para o objeto Produto
            .find { it.id == idSelecionado } // Encontra o produto com o ID selecionado

        return principal?.nome // Retorna o nome do produto ou null
    }

    // Retorna uma lista com os nomes dos subgrupos que não respeitam a quantidade mínima de seleção
    fun obterSubgruposComMinimosNaoRespeitados(): List<String> {
        val nomes = mutableListOf<String>()

        for ((grupoId, limites) in limitesSubgruposAdicionais) {
            val (min, _) = limites // Desestruturação para obter o mínimo exigido
            val selecionados =
                selecionadosPorSubgrupo[grupoId]?.size ?: 0 // Quantidade selecionada para o grupo

            if (selecionados < min) {
                val titulo = obterTituloSubgrupoPorId(grupoId) // Tenta obter o título do subgrupo
                nomes.add(titulo ?: "Grupo $grupoId") // Adiciona o nome ou um fallback
            }
        }

        return nomes
    }

    // Tenta obter o nome do subgrupo baseado no seu ID
    private fun obterTituloSubgrupoPorId(id: Int): String? {
        return itens
            .filterIsInstance<ItemListaProduto.SubgrupoTitulo>() // Filtra os títulos de subgrupo
            .map { it.nome } // Mapeia para o nome
            .find { it.contains(id.toString()) } // Verifica se o nome contém o ID (ajuste se necessário)
    }

    // Define qual é o produto principal selecionado e atualiza a lista
    fun definirProdutoPrincipalSelecionado(id: Int?) {
        idSelecionado = id // Atualiza o ID do produto selecionado
        notifyDataSetChanged() // Notifica que os dados mudaram para atualizar a interface
    }
}
