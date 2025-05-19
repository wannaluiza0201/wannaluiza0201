package br.com.vekttor.icomanda.offline.dado.dto

import com.google.gson.annotations.SerializedName

data class FormasPagamento(
    val data: List<FormaPagamento>
)

data class FormaPagamento(
    val id: Int,
    val nome: String,
    @SerializedName("integracao_integradora") val integracaoIntegradora: IntegracaoIntegradora
)

data class IntegracaoIntegradora(
    val codigo: String,
)