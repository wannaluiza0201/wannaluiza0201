package br.com.vekttor.icomanda.offline.dado.dto

import com.google.gson.annotations.SerializedName

data class ItemResposta(
    val data: ItemDados
)

data class ItemDados(
    val id: Int,
    @SerializedName("usuario_id") val usuarioId: Int,
    val impressa: String,
    val obs: String,
    @SerializedName("tempo_decorrido") val tempoDecorrido: String,
    val usuario: UsuarioNome
)

data class UsuarioNome(
    val nome: String
)
