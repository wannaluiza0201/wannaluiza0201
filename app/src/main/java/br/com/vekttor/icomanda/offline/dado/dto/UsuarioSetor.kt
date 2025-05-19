package br.com.vekttor.icomanda.offline.dado.dto

data class UsuarioSetor(
    val data: List<Setor>
)

data class Setor(
    val id: Int,
    val nome: String,
)