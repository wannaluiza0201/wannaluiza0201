package br.com.vekttor.icomanda.offline.adaptador
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.cardview.widget.CardView
import androidx.recyclerview.widget.RecyclerView
import br.com.vekttor.icomanda.offline.R
import br.com.vekttor.icomanda.offline.utilitario.Cores
import br.com.vekttor.icomanda.offline.dado.dto.MesaBalcaoCheckinCheckoutDados

// Adaptador para exibir os balcões em um RecyclerView
class AdaptadorBalcao(
    private val balcoesDados: Map<String, List<MesaBalcaoCheckinCheckoutDados>>?, // Mapa de dados dos balcões, onde a chave é o identificador do balcão
    private val numeroColunas: Int // Número de colunas do layout (influencia o tamanho visual dos itens)
) : RecyclerView.Adapter<AdaptadorBalcao.BalcaoViewHolder>() {

    // Listener para capturar cliques nos itens (parâmetros: sequencia, id da comanda, nome do cliente)
    private var onItemClickListener: ((Int, Int?, String?) -> Unit)? = null

    // Método para atribuir o listener de clique
    fun setOnItemClickListener(listener: (Int, Int?, String?) -> Unit) {
        this.onItemClickListener = listener
    }

    // Cria uma nova instância do ViewHolder inflando o layout XML
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BalcaoViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.mesas, parent, false)
        return BalcaoViewHolder(view)
    }

    // Liga os dados ao ViewHolder conforme a posição
    override fun onBindViewHolder(holder: BalcaoViewHolder, position: Int) {
        // Se o layout tiver 3 colunas, aplica tamanhos personalizados
        if (numeroColunas == 3) {
            val layoutParams = holder.cardViewMesaBalcao.layoutParams.apply {
                width = 200
                height = 200
            }
            holder.cardViewMesaBalcao.layoutParams = layoutParams
            holder.txtMesaBalcaoNumero.textSize = 30f
            holder.txtNomesClientes.textSize = 15f
        }

        // Se for a primeira posição (posição 0), é o botão de adicionar novo balcão
        if (position == 0) {
            holder.txtMesaBalcaoNumero.text = "+" // Mostra o símbolo "+"
            holder.txtNomesClientes.text = "" // Sem nome de cliente
            holder.cardViewMesaBalcao.setCardBackgroundColor(Cores.corBranca) // Cor padrão
            holder.itemView.setOnClickListener {
                onItemClickListener?.invoke(0, null, null) // Chama o clique com valores nulos
            }
        } else {
            // Se houver dados nos balcões
            balcoesDados?.let {
                val key = it.keys.elementAtOrNull(position - 1) // Obtém a chave correspondente à posição (descontando o botão "+")
                val clienteNome: String? = it[key]?.get(0)?.nomeCliente // Pega o nome do primeiro cliente, se houver
                val balcao = key?.let { it1 -> it[it1]?.get(0) } // Pega o primeiro objeto do balcão correspondente

                if (balcao != null) {
                    // Se houver dados válidos, preenche os textos
                    holder.txtMesaBalcaoNumero.text = key
                    holder.txtNomesClientes.text = balcao.nomeCliente
                    // Define clique passando sequencia, id e nome do cliente
                    holder.itemView.setOnClickListener {
                        onItemClickListener?.invoke(
                            balcao.sequencia, balcao.id, clienteNome,
                        )
                    }
                } else {
                    // Caso não haja dados válidos, limpa o item
                    holder.txtMesaBalcaoNumero.text = ""
                    holder.txtNomesClientes.text = ""
                    holder.cardViewMesaBalcao.setCardBackgroundColor(Cores.corBranca)
                }
            } ?: run {
                // Se o mapa estiver nulo, limpa o item
                holder.txtMesaBalcaoNumero.text = ""
                holder.txtNomesClientes.text = ""
                holder.cardViewMesaBalcao.setCardBackgroundColor(Cores.corBranca)
            }
        }
    }

    // Retorna a quantidade total de itens (incluindo o botão "+")
    override fun getItemCount(): Int {
        return if (balcoesDados == null) 1 else balcoesDados.size + 1
    }

    // ViewHolder que armazena as referências dos componentes do layout do item
    inner class BalcaoViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val txtMesaBalcaoNumero: TextView = itemView.findViewById(R.id.txtTableSeqId)
        val cardViewMesaBalcao: CardView = itemView.findViewById(R.id.cardViewTablesCounter)
        val txtNomesClientes: TextView = itemView.findViewById(R.id.txtFirstClientNameInCardTable)
    }
}
