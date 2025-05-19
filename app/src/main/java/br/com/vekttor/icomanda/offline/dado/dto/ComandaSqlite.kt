package br.com.vekttor.icomanda.offline.dado.dto

data class MesaBalcaoSqlite(
    val id: Int,
    val numero: Int,
    val sequencia: Int,
    val comandas: List<ComandaSqlite>?
)

data class ComandaSqlite(
    val id: Int,
    val idMesasBalcao: Int,
    val numero: Int,
    val tipo: String,
    val clienteNome: String,
    val dataHoraAlteracao: String,
    val numPessoas: Int,
    val observacao: String,
    val produtos: List<ProdutoSqlite>?
)

data class ProdutoSqlite(
    val id: Int,
    val idComanda: Int,
    val codigo: Int,
    val nome: String,
    val qtd: Double,
    val preco: Float,
    val observacao: String,
    val adicionais: List<AdicionalSqlite>?
)

data class AdicionalSqlite(
    val id: Int?,
    val idProduto: Int,
    val grupoCodigo: Int,
    val codigo: Int,
    val nome: String,
    val qtd: Double,
    val preco: Float,
    val observacao: String
)