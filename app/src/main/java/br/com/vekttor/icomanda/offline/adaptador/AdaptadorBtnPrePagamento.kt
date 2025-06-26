package br.com.vekttor.icomanda.offline.adaptador

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import androidx.recyclerview.widget.RecyclerView
import br.com.vekttor.icomanda.offline.R
import br.com.vekttor.icomanda.offline.dado.dto.FormaPagamento
import br.com.vekttor.icomanda.offline.dado.dto.PrePagamentoData

/**
 * Adaptador para exibir botões representando os pré-pagamentos realizados,
 * associando cada item a uma forma de pagamento.
 */
class AdaptadorBtnPrePagamento (
    private val listaPrePagamentos: List<PrePagamentoData>,              // Lista de pré-pagamentos realizados
    private val listaFormasPagamentos: List<FormaPagamento>,             // Lista de formas de pagamento disponíveis
    private val onClick: (PrePagamentoData) -> Unit                      // Callback executado ao clicar no botão
) : RecyclerView.Adapter<AdaptadorBtnPrePagamento.BotaoViewHolder>() {

    /**
     * ViewHolder interno responsável por associar os dados a cada botão exibido.
     */
    inner class BotaoViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        private val botao: Button = itemView.findViewById(R.id.btnBgAmarelo) // Referência ao botão no layout

        /**
         * Associa os dados do pré-pagamento ao botão.
         */
        fun bind(prePagamento: PrePagamentoData) {
            val formaId = prePagamento.formaId

            // Procura o nome da forma de pagamento com base no ID
            val nomeFormaPagamento = listaFormasPagamentos.find { pagamento ->
                pagamento.id == formaId
            }?.nome ?: "Desconhecido"

            val valor = prePagamento.vlr

            // Formata o texto do botão como: "FormaPagamento - R$ XX,XX"
            val textoBotao = "$nomeFormaPagamento - R$ %.2f".format(valor)

            botao.text = textoBotao

            // Define o clique do botão chamando a função passada como parâmetro
            botao.setOnClickListener { onClick(prePagamento) }
        }
    }

    /**
     * Cria e infla o layout para cada item (botão) da RecyclerView.
     */
    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): BotaoViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_btn_bg_amarelo, parent, false)
        return BotaoViewHolder(view)
    }

    /**
     * Associa os dados do item à posição atual da lista no ViewHolder.
     */
    override fun onBindViewHolder(holder: BotaoViewHolder, position: Int) {
        holder.bind(listaPrePagamentos[position])
    }

    /**
     * Retorna o total de itens (botões) a serem exibidos.
     */
    override fun getItemCount(): Int = listaPrePagamentos.size
}