package br.com.vekttor.icomanda.offline.dado.dto

import com.google.gson.annotations.SerializedName;

data class QrcodeServidor(
    val nome: String,
    @SerializedName("nome_fantasia") val nomeFantasia: String,
    @SerializedName("ip_servidor")  val ipServidor: String
)