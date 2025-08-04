package br.com.vekttor.icomanda.offline.adaptador

import android.content.Context
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import br.com.vekttor.icomanda.offline.R
import br.com.vekttor.icomanda.offline.dado.dto.AdicionalSqlite
import br.com.vekttor.icomanda.offline.dado.dto.ProdutoSqlite
import br.com.vekttor.icomanda.offline.dado.sqlite.CRUDCompartilhados
import br.com.vekttor.icomanda.offline.dado.sqlite.DBConstantes
import br.com.vekttor.icomanda.offline.utilitario.ValoresUteis
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AdaptadorEnviarComanda(
    private var contexto: Context,
    private var listaItensComanda: List<ProdutoSqlite>, // Lista de produtos para exibir
) : RecyclerView.Adapter<AdaptadorEnviarComanda.ViewHolder>() {

    private val crudCompartilhados = CRUDCompartilhados(contexto) // Acesso ao banco local
    private var dadosItensAdicionais: List<AdicionalSqlite>? = null // Lista de adicionais

    // Interface para comunicar ações de incremento/decremento de quantidade
    interface OuvinteAcoesBotoes {
        fun aoAdicionar(idComandaSqlite: Int)
        fun aoRemover(idComandaSqlite: Int)
    }

    // ViewHolder representa um item da RecyclerView
    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val btnRemoverItem: Button = itemView.findViewById(R.id.btnOrderItemRm)
        val btnAdicionarItem: Button = itemView.findViewById(R.id.btnOrderItemPlus)
        val txtNomeItem: TextView = itemView.findViewById(R.id.txtOrderItemName)
        val txtQtdItem: TextView = itemView.findViewById(R.id.txtOrderItemQtd)
        val txtPrecoTotalItem: TextView = itemView.findViewById(R.id.txtOrderItemTotalPrice)
        val editObservacaoItem: EditText = itemView.findViewById(R.id.editOrderItemObservation)
        val recyclerViewItensExtras: RecyclerView =
            itemView.findViewById(R.id.recyclerViewItensAddExtras)
    }

    // Infla o layout do item da RecyclerView
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(
            R.layout.item_enviar_comanda, parent, false
        )
        return ViewHolder(view)
    }

    // Listener para comunicação de ações de clique
    private var ouvinteAcoesBotoes: OuvinteAcoesBotoes? = null
    fun definirOuvinteAcoesBotoes(ouvinte: OuvinteAcoesBotoes) {
        this.ouvinteAcoesBotoes = ouvinte
    }

    // Liga os dados do item com a ViewHolder
    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val itemDados = listaItensComanda[position]

        // Define os valores do produto na tela
        holder.txtNomeItem.text = itemDados.nome
        var qtdItem = itemDados.qtd
        holder.txtQtdItem.text = ValoresUteis.formatarComoIntOuFracao(qtdItem, true).toString()
        var precoItem = itemDados.preco
        holder.txtPrecoTotalItem.text = "R$: ${String.format("%.2f", precoItem)}"
        val observacaoItem = itemDados.observacao

        // Se tiver observação, exibe no campo de texto
        if (observacaoItem.isNotEmpty()) holder.editObservacaoItem.setText(observacaoItem)

        // Exibe os adicionais do produto
        exibirAdicionais(holder, itemDados.id)

        // Listener para alteração de observações
        holder.editObservacaoItem.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}

            override fun afterTextChanged(s: Editable?) {
                val observacaoItem = s.toString()
                if (observacaoItem.isNotEmpty()) {
                    CoroutineScope(Dispatchers.Main).launch {
                        withContext(Dispatchers.IO) {
                            // Atualiza observação do produto no banco local
                            crudCompartilhados.atualizaValorStringTabela(
                                DBConstantes.TABELA_PRODUTO,
                                DBConstantes.COLUNA_PRODUTO_OBSERVACAO,
                                itemDados.id,
                                observacaoItem
                            )
                        }
                    }
                }
            }
        })

        // Clique para adicionar quantidade
        holder.btnAdicionarItem.setOnClickListener {
            qtdItem++
            holder.txtQtdItem.text = qtdItem.toString()
            precoItem += itemDados.preco
            holder.txtPrecoTotalItem.text = "R$: ${String.format("%.2f", precoItem)}"
            ouvinteAcoesBotoes?.aoAdicionar(itemDados.id)
            exibirAdicionais(holder, itemDados.id)
        }

        // Clique para remover quantidade
        holder.btnRemoverItem.setOnClickListener {
            if (qtdItem > 1) {
                qtdItem--
                holder.txtQtdItem.text =
                    ValoresUteis.formatarComoIntOuFracao(qtdItem, true).toString()
                precoItem -= itemDados.preco
                holder.txtPrecoTotalItem.text = "R$: ${String.format("%.2f", precoItem)}"
                ouvinteAcoesBotoes?.aoRemover(itemDados.id)
            } else {
                // Remove o item da lista se for a última unidade
                ouvinteAcoesBotoes?.aoRemover(itemDados.id)
                listaItensComanda = listaItensComanda.toMutableList().also {
                    it.removeAt(holder.adapterPosition)
                }
                notifyItemRemoved(holder.adapterPosition)
            }

            exibirAdicionais(holder, itemDados.id)
        }
    }

    // Retorna o número total de itens
    override fun getItemCount(): Int {
        return listaItensComanda.size
    }

    // Exibe os adicionais relacionados ao produto
    fun exibirAdicionais(holder: ViewHolder, idProduto: Int) {
        CoroutineScope(Dispatchers.Main).launch {
            val itensExtrasFiltrados = withContext(Dispatchers.IO) {
                crudCompartilhados.buscarAdicionaisPorProdutoIdSqlite(idProduto)
            }

            // Se houver adicionais, exibe RecyclerView aninhada
            if (itensExtrasFiltrados.isNotEmpty()) {
                holder.recyclerViewItensExtras.layoutManager =
                    LinearLayoutManager(holder.recyclerViewItensExtras.context)

                // Define o adaptador, ou atualiza se já existir
                if (holder.recyclerViewItensExtras.adapter == null) {
                    val adaptadorItensExtras =
                        AdaptadorAdicional(
                            itensExtrasFiltrados,
                            holder.recyclerViewItensExtras.context
                        )
                    holder.recyclerViewItensExtras.adapter = adaptadorItensExtras
                } else {
                    (holder.recyclerViewItensExtras.adapter as AdaptadorAdicional)
                        .updateData(itensExtrasFiltrados)
                }

                holder.recyclerViewItensExtras.visibility = View.VISIBLE
            } else {
                // Oculta se não houver adicionais
                holder.recyclerViewItensExtras.adapter = null
                holder.recyclerViewItensExtras.visibility = View.GONE
            }
        }
    }
}
