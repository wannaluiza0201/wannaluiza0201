package br.com.vekttor.icomanda.offline.dado.dto

import com.google.gson.annotations.SerializedName

data class CaixaPostRequest(
    val suprimento: String,
    val mesas: String,
    @SerializedName("checkin_inicial") val checkinInicial: Int,
    @SerializedName("checkin_final") val checkinFinal: Int,
    @SerializedName("cobrar_tax") val cobrarTax: String,
    val couvert: String,
    @SerializedName("tipo_atendimento") val tipoAtendimento: String,
    @SerializedName("tipo_turno") val tipoTurno: String
)

data class InfosFechamentoRes(
    val caixa: CaixaValores
)

data class CaixaValores(
    val valores: List<ValorCaixaItem>
)

data class ValorCaixaItem(
    val nome: String,
    val forma_id: Int,
    val automatico: String,
    val sugerido: Double
)

data class FechamentoCaixaPostRequest(
    @SerializedName("retiradaSuprimento")
    val retiradaSuprimento: String,

    @SerializedName("fechamento_desc")
    val fechamentoDesc: String,

    @SerializedName("formaConferencia")
    val formaConferencia: Map<Int, String>
)

data class FechamentoCaixaResponse(
    val id: Int = 0,
    val url_impressao: String?
)