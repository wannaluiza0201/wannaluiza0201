package br.com.vekttor.icomanda.offline.adaptador

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.cardview.widget.CardView
import androidx.recyclerview.widget.RecyclerView
import br.com.vekttor.icomanda.offline.R
import br.com.vekttor.icomanda.offline.modelo.Mesa

class AdaptadorMesaModal(
    private val listaMesas: List<Mesa>,
    private val onSelecionarMesa: (Mesa) -> Unit
) : RecyclerView.Adapter<AdaptadorMesaModal.MesaViewHolder>() {

    private var mesaSelecionada: Mesa? = null
    private var posicaoSelecionada: Int = -1

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): MesaViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.card_table_modal, parent, false)
        return MesaViewHolder(view)
    }

    override fun onBindViewHolder(holder: MesaViewHolder, position: Int) {
        val mesa = listaMesas[position]
        holder.textViewNumeroMesa.text = "${mesa.nome}"
        holder.textViewClienteNome.text = mesa.clienteNome ?: ""

        if (mesa == mesaSelecionada) {
            holder.cardViewMesa.setCardBackgroundColor(Color.parseColor("#4f95d5"))
            holder.textViewNumeroMesa.setTextColor(Color.WHITE)
            holder.textViewClienteNome.setTextColor(Color.WHITE)
        } else {
            holder.cardViewMesa.setCardBackgroundColor(Color.WHITE)
            holder.textViewNumeroMesa.setTextColor(Color.BLACK)
            holder.textViewClienteNome.setTextColor(Color.BLACK)
        }

        holder.itemView.setOnClickListener {
            val atualPosicao = holder.adapterPosition
            if (atualPosicao == RecyclerView.NO_POSITION) return@setOnClickListener

            val anterior = posicaoSelecionada
            posicaoSelecionada = atualPosicao
            mesaSelecionada = listaMesas[atualPosicao]

            if (anterior != -1) notifyItemChanged(anterior)
            notifyItemChanged(posicaoSelecionada)

            onSelecionarMesa(mesaSelecionada!!)
        }
    }

    override fun getItemCount(): Int = listaMesas.size

    inner class MesaViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val cardViewMesa: CardView = itemView.findViewById(R.id.cardViewMesa)
        val textViewNumeroMesa: TextView = itemView.findViewById(R.id.textViewNumeroMesa)
        val textViewClienteNome: TextView = itemView.findViewById(R.id.textViewClienteNome)
    }
}