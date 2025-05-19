package br.com.vekttor.icomanda.offline.dado.dto

data class PreComandaDTO(
    val id: Int,
    val mesaNumero: Int,
    val balcaoSequencia: Int,
    val comandaId: Int,
    val clienteNome: String,
    val produtoId: Int,
    val produtoNome: String,
    val produtoQtd: Int,
    val produtoPreco: Float,
    val produtoObservacao: String
)

data class ItensAdicionaisDTO(
    val id: Int,
    val preComandaId: Int,
    val grupoId: Int,
    val adicionalId: Int,
    val adicionalNome: String,
    val adicionalQtd: Int,
    val adicionalPreco: Float,
    val adicionalObs: String
)