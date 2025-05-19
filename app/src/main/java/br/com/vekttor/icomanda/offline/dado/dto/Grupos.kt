package br.com.vekttor.icomanda.offline.dado.dto

import com.google.gson.annotations.SerializedName

data class Grupos(
    val data: List<GrupoDados>
)

class GrupoDados(
    val id: Int,
    val nome: String,
    val cor: String,
    val icon: String,
    val pizza: Int
)
