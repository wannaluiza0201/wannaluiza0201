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

// Adaptador para exibir checkouts (mesas/balcões finalizados) em um RecyclerView
class AdaptadorCheckout(
    private val checkinsDados: Map<String, List<MesaBalcaoCheckinCheckoutDados>>?, // Mapa com dados de checkout organizados por chave
    private val numeroColunas: Int // Número de colunas a ser usado para definir o layout dos cards
) : RecyclerView.Adapter<AdaptadorCheckout.CheckoutViewHolder>() {

    // Listener que será chamado ao clicar em um item da lista
    private var onItemClickListener: ((Int, Int?, String?, Boolean) -> Unit)? = null

    // Método para definir o comportamento do clique externo
    fun setOnItemClickListener(listener: (Int, Int?, String?, Boolean) -> Unit) {
        this.onItemClickListener = listener
    }

    // Criação do ViewHolder com base no layout XML
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): CheckoutViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.mesas, parent, false)
        return CheckoutViewHolder(view)
    }

    // Método responsável por associar os dados de um item à view correspondente
    override fun onBindViewHolder(holder: CheckoutViewHolder, position: Int) {
        ajustarLayout(holder) // Ajusta tamanho e fonte do card se necessário

        checkinsDados?.let {
            val key = it.keys.elementAtOrNull(position) // Obtém a chave na posição atual
            val checkout =
                key?.let { it1 -> it[it1]?.getOrNull(0) } // Pega o primeiro item da lista para essa chave

            if (checkout != null) {
                // Exibe número da mesa/balcão e nome do cliente
                holder.txtMesaBalcaoNumero.text = checkout.sequencia.toString()
                holder.txtNomesClientes.text = checkout.nomeCliente

                // Define cor de fundo do card com base no código hexadecimal da cor
                checkinsDados[key]?.firstOrNull { it.corHex.isNotEmpty() }?.let {
                    when (it.corHex) {
                        "#4f95d5d6" -> holder.cardViewMesaBalcao
                            .setCardBackgroundColor(Cores.corAzul)

                        "#46b741c2" -> holder.cardViewMesaBalcao
                            .setCardBackgroundColor(Cores.corVerde)

                        "#cc4c39c2" -> holder.cardViewMesaBalcao
                            .setCardBackgroundColor(Cores.corVermelha)

                        "#df913c" -> holder.cardViewMesaBalcao
                            .setCardBackgroundColor(Cores.corLaranja)
                    }
                    // Ajusta cor do texto para branco para melhor contraste
                    holder.txtMesaBalcaoNumero.setTextColor(Cores.corBranca)
                    holder.txtNomesClientes.setTextColor(Cores.corBranca)
                }

                // Define ação ao clicar no item: envia sequência, ID, nome do cliente e se está com cor laranja
                holder.itemView.setOnClickListener {
                    onItemClickListener?.invoke(
                        checkout.sequencia,
                        checkout.id,
                        checkout.nomeCliente,
                        checkout.corHex == "#df913c" // Define flag de atenção (ex: se está aguardando pagamento)
                    )
                }
            } else limparHolder(holder) // Caso não haja dados, limpa visualmente o card
        } ?: run { limparHolder(holder) } // Caso o mapa esteja nulo, também limpa
    }

    // Retorna a quantidade de itens (baseado na quantidade de chaves do mapa)
    override fun getItemCount(): Int = checkinsDados?.size ?: 0

    // Ajusta layout do card se o número de colunas for 3 (ex: grid compacto)
    private fun ajustarLayout(holder: CheckoutViewHolder) {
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

    // Limpa os dados visuais do card (usado para posições vazias ou nulas)
    private fun limparHolder(holder: CheckoutViewHolder) {
        holder.txtMesaBalcaoNumero.text = ""
        holder.txtNomesClientes.text = ""
        holder.cardViewMesaBalcao.setCardBackgroundColor(Cores.corBranca)
    }

    // ViewHolder interno contendo as referências dos elementos visuais do card
    inner class CheckoutViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val txtMesaBalcaoNumero: TextView = itemView.findViewById(R.id.txtTableSeqId)
        val cardViewMesaBalcao: CardView = itemView.findViewById(R.id.cardViewTablesCounter)
        val txtNomesClientes: TextView = itemView.findViewById(R.id.txtFirstClientNameInCardTable)
    }
}
