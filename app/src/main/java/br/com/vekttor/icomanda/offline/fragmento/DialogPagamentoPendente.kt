package br.com.vekttor.icomanda.offline.fragmento

import android.os.Bundle
import androidx.fragment.app.DialogFragment
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import br.com.vekttor.icomanda.offline.R
import br.com.vekttor.icomanda.offline.adaptador.AdaptadorBtnPrePagamento
import br.com.vekttor.icomanda.offline.dado.dto.FormaPagamento
import br.com.vekttor.icomanda.offline.dado.dto.PrePagamentoData


class DialogPagamentoPendente(
    private val listaPrePagamentos: List<PrePagamentoData>,
    private val listaFormasPagamento: List<FormaPagamento>,
    private val onClick: (PrePagamentoData) -> Unit
) : DialogFragment() {

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val view = inflater.inflate(R.layout.dialog_pagamento_pendente, container, false)
        val recyclerView = view.findViewById<RecyclerView>(R.id.recyclerViewPrePagamentos)
        recyclerView.layoutManager = LinearLayoutManager(context)
        recyclerView.adapter =
            AdaptadorBtnPrePagamento(listaPrePagamentos, listaFormasPagamento) {
                onClick(it)
                dismiss()
            }
        return view
    }
}
