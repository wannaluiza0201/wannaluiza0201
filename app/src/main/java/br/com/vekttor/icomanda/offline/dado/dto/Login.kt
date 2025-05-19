package br.com.vekttor.icomanda.offline.dado.dto

import com.google.gson.annotations.SerializedName

data class Login(
    val login: String,
    val senha: String,
    @SerializedName("dispositivo_id") val dispositivoId: String
)

data class LoginRespostaOk(
    val id: Int,
    val nome: String,
    val token: String,
    val validade: String
)
