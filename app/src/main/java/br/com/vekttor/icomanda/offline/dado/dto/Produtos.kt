package br.com.vekttor.icomanda.offline.dado.dto

import com.google.gson.annotations.SerializedName

data class Produtos(
    val data: List<ProdutoDadosRes>
)

data class ComandaCabecalho(
    val mesa: String,
    val sequencia: Int,
    val comanda: Int,
    val clienteNome: String
)

data class ProdutosPorGrupoIdRes(
    val grupo: GrupoDadosRes,
    val data: List<ProdutoDadosRes>,
    val agrupados: List<OpcionalDados>
)

data class GrupoDadosRes(
    val id: Int,
    val nome: String,
    val cor: String,
    val icon: String,
    @SerializedName("tipo_valor") val tipoValor: String,
    @SerializedName("modalidade_pizza") val modalidadePizza: String? = "maior_valor",
    val condicionado: Boolean,
    @SerializedName("tem_opcionais") val temOpcionais: Boolean
)

data class ProdutoDadosRes(
    val id: Int,
    val nome: String,
    val descricao: String,
    @SerializedName("preco_venda") val precoVenda: Float,
    val tipo: String,
    @SerializedName("sabores_maximo") val saboresMaximo: Int,
    @SerializedName("produto_grupo_id") val produtoGrupoId: Int? = null
)

data class OpcionaisRes(
    val opcionais: List<OpcionalDados>
)

data class OpcionalDados(
    val sequencia: Int,
    val min: Int,
    val max: Int,
    val adicional: String,
    @SerializedName("grupo_id_destino") val grupoIdDestino: Int,
    @SerializedName("grupo_opcional") val grupoOpcional: OpcionalCabecalho,
)

data class OpcionalCabecalho(
    val id: Int,
    val nome: String,
    val produtos: List<OpcionalProdutos>
)

data class OpcionalProdutos(
    @SerializedName("produto_grupo_id") val produtoGrupoId: Int,
    val id: Int,
    val nome: String,
    @SerializedName("preco_venda") val precoVenda: Float,
    @SerializedName("sabores_maximo") val saboresMaximo: Int
)