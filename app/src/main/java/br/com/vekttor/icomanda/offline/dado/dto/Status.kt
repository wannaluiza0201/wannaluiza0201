package br.com.vekttor.icomanda.offline.dado.dto

import com.google.gson.annotations.SerializedName

data class StatusRes(
    val mesas: Map<String, List<MesaBalcaoCheckinCheckoutDados>>,
    val balcao: Map<String, List<MesaBalcaoCheckinCheckoutDados>>,
    val checkin: Map<String, List<MesaBalcaoCheckinCheckoutDados>>,
    val checkout: Map<String, List<MesaBalcaoCheckinCheckoutDados>>
)

data class MesaBalcaoCheckinCheckoutDados(
    val id: Int,
    val sequencia: Int,
    @SerializedName("tipo_comanda") val tipoComanda: String,
    val mesa: Int,
    val status: String,
    @SerializedName("nome_cliente") val nomeCliente: String,
    @SerializedName("data_hora_alteracao") val dataHoraAlteracao: String,
    val cancelada: Int,
    @SerializedName("ultimo_pedido") val ultimoPedido: String,
    val checkout: String?,
    @SerializedName("cor_hex") val corHex: String,
    @SerializedName("tem_pre_pagamento") val temPrePagamento: Boolean
)
