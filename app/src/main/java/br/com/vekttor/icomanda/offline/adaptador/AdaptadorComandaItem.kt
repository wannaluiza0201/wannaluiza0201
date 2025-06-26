package br.com.vekttor.icomanda.offline.adaptador

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import br.com.vekttor.icomanda.offline.R
import br.com.vekttor.icomanda.offline.dado.dto.ComandaResItem
import br.com.vekttor.icomanda.offline.utilitario.ValoresUteis

/**
 * Adaptador responsável por exibir os itens de uma comanda na tela.
 * Agrupa itens semelhantes e trata a lógica de exibição de itens filhos.
 */
class AdaptadorComandaItem(private var listaDeItens: List<ComandaResItem>) :
    RecyclerView.Adapter<AdaptadorComandaItem.ViewHolder>() {

    /**
     * Interface para ouvir eventos de clique em um item.
     */
    interface OuvinteCliqueItem {
        fun aoClicarItem(itemId: Int)
    }

    private var ouvinteClique: OuvinteCliqueItem? = null

    /**
     * Define o listener que será chamado ao clicar em um item da lista.
     */
    fun definirOuvinteClique(listener: OuvinteCliqueItem) {
        this.ouvinteClique = listener
    }

    /**
     * Cria a view de cada item (inflando o layout).
     */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(
            R.layout.item_no_pedido, parent, false
        )
        return ViewHolder(view)
    }

    /**
     * Associa os dados de um item à sua respectiva ViewHolder.
     */
    override fun onBindViewHolder(holder: ViewHolder, posicao: Int) {
        // Agrupa os itens para exibição com base em lógica customizada
        val dadosItens = ValoresUteis.agrupandoItensParaVisualizacao(listaDeItens)
        val itemParaExibir = dadosItens[posicao]

        // Define o nome do item pai no TextView
        holder.txtItemPai.text = itemParaExibir.itemPai

        // Define o texto e visibilidade dos itens filhos, se existirem
        holder.txtItensFilhos.visibility = if (itemParaExibir.itemFilho.isNotEmpty()) {
            holder.txtItensFilhos.text = itemParaExibir.itemFilho
            View.VISIBLE
        } else {
            View.GONE
        }

        // Remove qualquer clique anterior para evitar múltiplos listeners
        holder.itemView.setOnClickListener(null)

        // Regex para extrair o nome do item do texto exibido no itemPai
        val regex = Regex("""\d+\s+(.+)\s+R\$\s+\d+,\d+""")
        val resultadoRegex = regex.find(itemParaExibir.itemPai)

        // Se a regex encontrou um nome de item, tenta localizar o item original na lista
        if (resultadoRegex != null) {
            val nomeItemExtraido = resultadoRegex.groupValues[1]

            val itemCorrespondente = listaDeItens.find { it.produto.nome == nomeItemExtraido }

            // Se encontrou o item, define o clique passando o ID para o listener
            itemCorrespondente?.let { item ->
                holder.itemView.setOnClickListener {
                    ouvinteClique?.aoClicarItem(item.id)
                }
            }
        }
    }

    /**
     * Retorna a quantidade de itens agrupados que serão exibidos na RecyclerView.
     */
    override fun getItemCount(): Int {
        return ValoresUteis.agrupandoItensParaVisualizacao(listaDeItens).size
    }

    /**
     * ViewHolder responsável por manter referências às views de cada item da lista.
     */
    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val txtItemPai: TextView = itemView.findViewById(R.id.txtValueOfItemFatherLaunch)
        val txtItensFilhos: TextView = itemView.findViewById(R.id.txtValuesOfItensChilds)
    }
}