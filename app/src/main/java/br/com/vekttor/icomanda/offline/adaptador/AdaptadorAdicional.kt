package br.com.vekttor.icomanda.offline.adaptador

import android.content.Context
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import br.com.vekttor.icomanda.offline.R
import br.com.vekttor.icomanda.offline.dado.dto.AdicionalSqlite
import br.com.vekttor.icomanda.offline.dado.sqlite.CRUDCompartilhados
import br.com.vekttor.icomanda.offline.dado.sqlite.DBConstantes
import br.com.vekttor.icomanda.offline.utilitario.ValoresUteis
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

// Adaptador para exibir os itens adicionais em uma lista no RecyclerView
class AdaptadorAdicional(
    private var listaAdicionais: List<AdicionalSqlite>, // Lista de itens adicionais a serem exibidos
    contexto: Context
) : RecyclerView.Adapter<AdaptadorAdicional.ViewHolder>() {

    // Instância do CRUD para operações no banco de dados local
    private val crudCompartilhados = CRUDCompartilhados(contexto)

    // ViewHolder interno que representa cada item da lista
    inner class ViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val txtAdicionalNome: TextView = itemView.findViewById(R.id.txtItemExtraName) // Nome do adicional
        val txtAdicionalPreco: TextView = itemView.findViewById(R.id.txtItemExtraPrice) // Preço do adicional
        val editAdicionalObs: EditText = itemView.findViewById(R.id.editObsItemExtra) // Campo de observação
    }

    // Cria e retorna uma nova instância do ViewHolder
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_extra_pre_comanda, parent, false)
        return ViewHolder(view)
    }

    // Liga os dados do item atual às views do ViewHolder
    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val adicionalDados = listaAdicionais[position]

        // Exibe a quantidade e nome formatados do adicional
        holder.txtAdicionalNome.text = "${ValoresUteis.formatarComoIntOuFracao(adicionalDados.qtd)} ${adicionalDados.nome}"

        // Exibe o valor formatado com duas casas decimais
        holder.txtAdicionalPreco.text = "R$: ${String.format("%.2f", adicionalDados.preco)}"

        // Define o hint padrão para o campo de observação
        holder.editAdicionalObs.hint = "Obs adicional"

        // Se o preço for zero, oculta os campos de preço e observação
        if (adicionalDados.preco.toInt() == 0) {
            holder.editAdicionalObs.visibility = View.GONE
            holder.txtAdicionalPreco.visibility = View.GONE
        } else {
            // Se o preço for maior que zero, escuta alterações no campo de observação
            holder.editAdicionalObs.addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(
                    s: CharSequence?, start: Int, count: Int, after: Int
                ) {}

                override fun onTextChanged(
                    s: CharSequence?, start: Int, before: Int, count: Int
                ) {}

                override fun afterTextChanged(s: Editable?) {
                    val observacaoItem = s.toString()
                    // Se o campo não estiver vazio, atualiza a observação no banco de dados
                    if (observacaoItem.isNotEmpty()) {
                        CoroutineScope(Dispatchers.IO).launch {
                            crudCompartilhados.atualizaValorStringTabela(
                                DBConstantes.TABELA_ADICIONAL,
                                DBConstantes.COLUNA_ADICIONAL_OBSERVACAO,
                                adicionalDados.id!!,
                                observacaoItem
                            )
                        }
                    }
                }
            })
        }
    }

    // Retorna a quantidade total de itens na lista
    override fun getItemCount(): Int {
        return listaAdicionais.size
    }

    // Atualiza a lista de itens exibidos e força o RecyclerView a se redesenhar
    fun updateData(novosItens: List<AdicionalSqlite>) {
        this.listaAdicionais = novosItens
        notifyDataSetChanged() // 🚀 Atualiza a interface sem recriar o adaptador
    }
}
