package br.com.vekttor.icomanda.offline.dado.dto

import com.google.gson.annotations.SerializedName
import java.math.BigDecimal

data class ComandaResposta(
    val comanda: ComandaResCabecalho
)

data class ComandaResCabecalho (
    val id: Int,
    val sequencia: Int,
    @SerializedName("tipo_comanda") val tipoComanda: String,
    val mesa: Int,
    val status: Int,
    @SerializedName("nome_cliente") val nomeCliente: String,
    @SerializedName("senha_aleatoria") val senhaAleatoria: String,
    @SerializedName("data_hora_alteracao") val dataHoraAlteracao: String,
    val pessoas: Int,
    val abertura: String,
    val subtotal: Float,
    val tax: Float,
    val couvert: Float,
    val desconto: Float,
    val total: Float,
    val obs: String,
    @SerializedName("total_comanda") val totalComanda: Float,
    @SerializedName("tem_pre_pagamento") val temPrePagamento: Boolean = false,
    val itens: List<ComandaResItem>,
    val usuario: ComandaResUsuario
)

data class ComandaResItem (
    val id: Int,
    val quantidade: Float,
    val obs: String?,
    val produto: ComandaResProduto,
    val valor_t: Float,
    val adicionais: List<ComandaResItem>?
)

data class ComandaResProduto(
    val id: Int,
    val nome: String,
    @SerializedName("preco_venda") val precoVenda: Float
)

data class ComandaResUsuario(
    val id: Int,
    val nome: String
)

data class ComandaPostPut(
    val nMesa: Int?,
    @SerializedName("tipo_comanda") val tipoComanda: String?,
    @SerializedName("nome_cliente") val nomeCliente: String?,
    @SerializedName("obs_comanda") val obsComanda: String?,
    val pessoas: Int?,
    @SerializedName("setor_id") val setorId: Int?,
    val itens: List<ComandaPostProdutos>
)

data class ComandaPostProdutos (
    @SerializedName("produto_id")val produtoId: Int,
    val qtd: Double,
    val obs: String,
    @SerializedName("item_origem_posicao") val itemOrigemPosicao: Int?,
    val adicional: List<Int>?
)

data class ComandaRepostaMensagem(
    @SerializedName("comanda_id") val comandaId: Int,
    val impressao: Boolean,
    val mensagem: String,
    @SerializedName("itens_impressao_producao")
    val itensImpressaoProducao: List<String>? = null

)

data class ComandaPostProcessarPagamento(
    val vlr: Float,
    @SerializedName("forma_id") val formaId: Int,
    val tBand: String,
    @SerializedName("cliente_fornecedor_id") val clienteFornecedorId: String,
    val desconto: String,
    @SerializedName("pago_troco") val pagoTroco: String,
    @SerializedName("caller_id") val callerId: String
)

data class AtualizarPrePagamentoReq(
    val tBand: String,
    @SerializedName("codigo_verificacao") val codigoVerificacao: String = "0",
    val detalhes : String = "Confirmado pela adiquirente"
)

data class PrePagamentoData(
    val id: Int,
    @SerializedName("comanda_id") val comandaId: Int,
    @SerializedName("caller_id") val callerId: String? = "",
    val vlr: Float,
    @SerializedName("forma_id") val formaId: Int,
    val tBand: String,
    @SerializedName("cliente_fornecedor_id") val clienteFornecedorId: String,
    val desconto: String,
    @SerializedName("pago_troco") val pagoTroco: String
)

data class PrePagamentoResposta(
    val data: List<PrePagamentoData>
)

data class PrePagamentoPostResposta(
    val mensagem: String,
    @SerializedName("pre_pagamento_id") val prePagamentoId: Int
)

data class ValorResponse(
    val total: BigDecimal,
    @SerializedName("message")
    val mensagem: String?,
    val taxa: BigDecimal,
    val desconto: BigDecimal
)


data class TaxaDescontoRequest(
    val tax: String,
    val desconto: String,
    @SerializedName("autorizacao_motivo") val autorizacaoMotivo: String = "",
    @SerializedName("autorizacao_id") val autorizacaoId: Int = 0
)

data class TransferirComandaRequest(
    @SerializedName("comanda_id_origem") val comandaIdOrigem: Int,
    @SerializedName("mesa_destino") val mesaDestino: Int
)

data class TransferirComandaResponse(
    val status: String,
    val dados: DadosComandaDestino
)

data class DadosComandaDestino(
    @SerializedName("comanda_tipo_destino") val tipo: String,
    @SerializedName("comanda_mesa_destino") val mesa: Int,
    @SerializedName("comanda_sequencia_destino") val sequencia: Int,
    @SerializedName("comanda_id_destino") val id: Int
)
