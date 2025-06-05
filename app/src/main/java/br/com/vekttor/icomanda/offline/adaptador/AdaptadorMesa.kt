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

// Adaptador personalizado para exibir mesas em um RecyclerView
class AdaptadorMesa(
    private val listaQtdMesas: List<Int>, // Lista contendo o número/sequência de mesas
    private val mesasDados: Map<String, List<MesaBalcaoCheckinCheckoutDados>>, // Mapa com os dados associados a cada mesa
    private val colunasValor: Int, // Número de colunas no layout (usado para definir tamanho dos cards)
) : RecyclerView.Adapter<AdaptadorMesa.MesaViewHolder>() {

    // Listener para cliques nos itens do RecyclerView
    private var onItemClickListener: ((Int, Int?, Int?, String?, Boolean?) -> Unit)? = null

    // Função para configurar o listener de clique
    fun setOnItemClickListener(listener: (Int, Int?, Int?, String?, Boolean?) -> Unit) {
        this.onItemClickListener = listener
    }

    // Criação da ViewHolder a partir do layout XML do card
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MesaViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.mesas, parent, false)
        return MesaViewHolder(view)
    }

    // Função que vincula os dados a cada card (ViewHolder)
    override fun onBindViewHolder(holder: MesaViewHolder, position: Int) {
        // Obtém a sequência da mesa e a converte em string
        val posicaoArrayMesasBalcoes = listaQtdMesas[position]
        val posicaoArrayMesasBalcoesString = posicaoArrayMesasBalcoes.toString()
        var pediuConta = false

        // Define o número da mesa no texto
        holder.txtMesaBalcaoNumero.text = posicaoArrayMesasBalcoesString

        // Se for uma exibição com 3 colunas, redimensiona o card
        if (colunasValor == 3) {
            val layoutParams = holder.cardViewMesaBalcao.layoutParams.apply {
                width = 200
                height = 200
            }
            holder.cardViewMesaBalcao.layoutParams = layoutParams
            holder.txtMesaBalcaoNumero.textSize = 30f
            holder.txtNomesClientes.textSize = 15f
        }

        // Exibe um contador no card se houver mais de uma comanda na mesa
        holder.txtCountNumbersOfTablesDivided.text = ""
        if ((mesasDados[posicaoArrayMesasBalcoesString]?.size ?: 0) > 1) {
            holder.txtCountNumbersOfTablesDivided.visibility = View.VISIBLE
            holder.txtCountNumbersOfTablesDivided.text =
                mesasDados[posicaoArrayMesasBalcoesString]?.size.toString()
        } else holder.txtCountNumbersOfTablesDivided.visibility = View.GONE

        // Exibe até 2 nomes de clientes associados à mesa
        holder.txtNomesClientes.text = ""
        mesasDados[posicaoArrayMesasBalcoesString]?.let { clientes ->
            val nomes = clientes.filter { it.nomeCliente.isNotEmpty() }
                .take(2).joinToString("\n") { it.nomeCliente }
            holder.txtNomesClientes.text = if (nomes.isNotEmpty()) nomes else ""
        }

        // Define cor padrão dos textos e fundo do card
        holder.txtMesaBalcaoNumero.setTextColor(Cores.corPreta)
        holder.txtNomesClientes.setTextColor(Cores.corPreta)
        holder.cardViewMesaBalcao.setCardBackgroundColor(Cores.corBranca)

        // Define cores específicas com base no valor da corHex definida para a comanda
        mesasDados[posicaoArrayMesasBalcoesString]?.firstOrNull { it.corHex.isNotEmpty() }?.let {
            when (it.corHex) {
                "#8e44ad" -> {
                    holder.cardViewMesaBalcao.setCardBackgroundColor(Cores.corAmarela)
                    holder.txtMesaBalcaoNumero.setTextColor(Cores.corPreta)
                    holder.txtNomesClientes.setTextColor(Cores.corPreta)
                }
                "#4f95d5d6" -> {
                    holder.cardViewMesaBalcao.setCardBackgroundColor(Cores.corAzul)
                    holder.txtMesaBalcaoNumero.setTextColor(Cores.corBranca)
                    holder.txtNomesClientes.setTextColor(Cores.corBranca)
                }
                "#46b741c2" -> {
                    holder.cardViewMesaBalcao.setCardBackgroundColor(Cores.corVerde)
                    holder.txtMesaBalcaoNumero.setTextColor(Cores.corBranca)
                    holder.txtNomesClientes.setTextColor(Cores.corBranca)
                }
                "#cc4c39c2" -> {
                    holder.cardViewMesaBalcao.setCardBackgroundColor(Cores.corVermelha)
                    holder.txtMesaBalcaoNumero.setTextColor(Cores.corBranca)
                    holder.txtNomesClientes.setTextColor(Cores.corBranca)
                }
            }
            // Se for cor verde, entende que o cliente já pediu a conta
            if (it.corHex == "#46b741c2") pediuConta = true
        }

        // Define o comportamento ao clicar no card da mesa
        holder.itemView.setOnClickListener {
            // Verifica quantas comandas estão associadas àquela mesa
            val qtdComandasMesmaMesa = mesasDados[posicaoArrayMesasBalcoesString]?.size

            // Pega o nome do cliente (se houver)
            val clienteNome = mesasDados[posicaoArrayMesasBalcoesString]?.let { clientes ->
                clientes.firstOrNull { it.nomeCliente.isNotEmpty() }?.nomeCliente
            }

            // Pega o ID da comanda (se houver apenas uma na mesa)
            val idComanda: Int? =
                if (qtdComandasMesmaMesa != null && qtdComandasMesmaMesa > 1) null
                else mesasDados[posicaoArrayMesasBalcoesString]?.firstOrNull()?.id

            // Dispara o listener passando as informações relevantes
            onItemClickListener?.invoke(
                posicaoArrayMesasBalcoes,
                qtdComandasMesmaMesa,
                idComanda,
                clienteNome,
                pediuConta
            )
        }
    }

    // Retorna o número total de itens (mesas) no RecyclerView
    override fun getItemCount(): Int = listaQtdMesas.size

    // ViewHolder contendo as views de cada card de mesa
    inner class MesaViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val txtMesaBalcaoNumero: TextView = itemView.findViewById(R.id.txtTableSeqId)
        val cardViewMesaBalcao: CardView = itemView.findViewById(R.id.cardViewTablesCounter)
        val txtCountNumbersOfTablesDivided: TextView =
            itemView.findViewById(R.id.txtCountNumbersOfTablesDivided)
        val txtNomesClientes: TextView = itemView.findViewById(R.id.txtFirstClientNameInCardTable)
    }
}