package br.com.vekttor.icomanda.offline.adaptador

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.cardview.widget.CardView
import androidx.recyclerview.widget.RecyclerView
import br.com.vekttor.icomanda.offline.R
import br.com.vekttor.icomanda.offline.dado.dto.MesaBalcaoCheckinCheckoutDados
import br.com.vekttor.icomanda.offline.utilitario.Cores

// Adapter responsável por exibir os check-ins em forma de cartões em um RecyclerView
class AdaptadorCheckin(
    private val checkinsDados: Map<String, List<MesaBalcaoCheckinCheckoutDados>>?, // Dados mapeados por chave (ex: número da mesa)
    private val numeroColunas: Int // Número de colunas que será usado para ajustar o layout
) : RecyclerView.Adapter<AdaptadorCheckin.CheckinViewHolder>() {

    // Listener de clique externo, que será chamado ao clicar em um item
    private var onItemClickListener: ((Int, Int?, String?) -> Unit)? = null

    // Método para registrar o listener de clique
    fun setOnItemClickListener(listener: (Int, Int?, String?) -> Unit) {
        this.onItemClickListener = listener
    }

    // Criação do ViewHolder e vinculação do layout XML
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CheckinViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.mesas, parent, false)
        return CheckinViewHolder(view)
    }

    // Lógica de vinculação dos dados a cada item do RecyclerView
    override fun onBindViewHolder(holder: CheckinViewHolder, position: Int) {
        ajustarLayout(holder) // Ajusta tamanho e texto dos itens se necessário

        checkinsDados?.let {
            val key = it.keys.elementAtOrNull(position) // Pega a chave correspondente à posição atual
            val checkin = key?.let { it1 -> it[it1]?.getOrNull(0) } // Pega o primeiro item associado à chave

            if (checkin != null) {
                // Define o número da mesa/balcão e o nome do cliente no cartão
                holder.txtMesaBalcaoNumero.text = checkin.sequencia.toString()
                holder.txtNomesClientes.text = checkin.nomeCliente

                // Aplica uma cor de fundo com base na cor hex do checkin
                checkinsDados[key]?.firstOrNull { it.corHex.isNotEmpty() }?.let {
                    when (it.corHex) {
                        "#4f95d5d6" -> { // Azul
                            holder.cardViewMesaBalcao.setCardBackgroundColor(Cores.corAzul)
                            holder.txtMesaBalcaoNumero.setTextColor(Cores.corBranca)
                            holder.txtNomesClientes.setTextColor(Cores.corBranca)
                        }
                        "#46b741c2" -> { // Verde
                            holder.cardViewMesaBalcao.setCardBackgroundColor(Cores.corVerde)
                            holder.txtMesaBalcaoNumero.setTextColor(Cores.corBranca)
                            holder.txtNomesClientes.setTextColor(Cores.corBranca)
                        }
                        "#cc4c39c2" -> { // Vermelho
                            holder.cardViewMesaBalcao.setCardBackgroundColor(Cores.corVermelha)
                            holder.txtMesaBalcaoNumero.setTextColor(Cores.corBranca)
                            holder.txtNomesClientes.setTextColor(Cores.corBranca)
                        }
                        "#df913c" -> { // Laranja
                            holder.cardViewMesaBalcao.setCardBackgroundColor(Cores.corLaranja)
                            holder.txtMesaBalcaoNumero.setTextColor(Cores.corBranca)
                            holder.txtNomesClientes.setTextColor(Cores.corBranca)
                        }
                        else -> { // Cor padrão (branca)
                            holder.cardViewMesaBalcao.setCardBackgroundColor(Cores.corBranca)
                            holder.txtMesaBalcaoNumero.setTextColor(Cores.corPreta)
                            holder.txtNomesClientes.setTextColor(Cores.corPreta)
                        }
                    }
                } ?: run {
                    // Caso não tenha `corHex`, define cor padrão
                    holder.cardViewMesaBalcao.setCardBackgroundColor(Cores.corBranca)
                    holder.txtMesaBalcaoNumero.setTextColor(Cores.corPreta)
                    holder.txtNomesClientes.setTextColor(Cores.corPreta)
                }

                // Define o clique no item, passando os dados relevantes
                holder.itemView.setOnClickListener {
                    onItemClickListener?.invoke(checkin.sequencia, checkin.id, checkin.nomeCliente)
                }
            } else {
                // Caso não tenha dados válidos, limpa o item
                limparHolder(holder)
            }
        }
    }

    // Retorna a quantidade de itens no RecyclerView (baseado no tamanho do map)
    override fun getItemCount(): Int = checkinsDados?.size ?: 0

    // Ajusta o tamanho do item e o tamanho da fonte caso sejam 3 colunas
    private fun ajustarLayout(holder: CheckinViewHolder) {
        if (numeroColunas == 3) {
            val layoutParams = holder.cardViewMesaBalcao.layoutParams.apply {
                width = 200
                height = 200
            }
            holder.cardViewMesaBalcao.layoutParams = layoutParams
            holder.txtMesaBalcaoNumero.textSize = 30f
            holder.txtNomesClientes.textSize = 15f
        }
    }

    // Limpa o conteúdo do item (ex: para casos em que o dado não está presente)
    private fun limparHolder(holder: CheckinViewHolder) {
        holder.txtMesaBalcaoNumero.text = ""
        holder.txtNomesClientes.text = ""
        holder.cardViewMesaBalcao.setCardBackgroundColor(Cores.corBranca)
    }

    // ViewHolder interno que mantém as referências dos componentes de UI
    inner class CheckinViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val txtMesaBalcaoNumero: TextView = itemView.findViewById(R.id.txtTableSeqId)
        val cardViewMesaBalcao: CardView = itemView.findViewById(R.id.cardViewTablesCounter)
        val txtNomesClientes: TextView = itemView.findViewById(R.id.txtFirstClientNameInCardTable)
    }
}
