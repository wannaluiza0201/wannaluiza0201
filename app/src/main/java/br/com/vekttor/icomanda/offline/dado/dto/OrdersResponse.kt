package br.com.vekttor.icomanda.offline.dado.dto

import com.google.gson.JsonElement
import com.google.gson.annotations.SerializedName

data class ItensParaVizualizarModal (
    val itemId: Int,
    val releasedAt: String,
    val userRelease: String,
    val obs: String,
    val extraObs: String
)

data class ItensAgrupados (
    //val itemId: Int,
    val itemPai: String,
    val itemFilho: String
)

data class OrderDetails (
    val success: Boolean,
    val data: List<OrderDetailsValues>,
    val errors: List<*>
)

data class ItemDetails (
    val success: Boolean,
    val data: List<DataItemDetails>,
    val errors: List<*>
)

data class DataItemDetails (
    val id: Int,
    val hora: String,
    val obs: String,
    val user: UserDetails
)

data class OrderDetailsValues (
    val id: Int,
    val sequencia: Int,
    val mesa: Int,
    val subtotal: Float,
    val total: Float,
    val tax: Float,
    val couvert: Float,
    val desconto: Float,
    @SerializedName("nome_cliente") val nomeCliente: String,
    val obs: String,
    val items: List<ItensInOrderDetails>
)

data class ItensInOrderDetails (
    val id: Int,
    val quantidade: Int,
    @SerializedName("valor_u") val valorUnitario: Float,
    @SerializedName("valor_t") val valorTotal: Float,
    val obs: String,
    @SerializedName("mesa_item") val mesaItem: Int,
    @SerializedName("product_data") val productData: ProductDataValues,
    val additional: JsonElement?
)

data class ProductDataValues (
    val id: Int,
    val nome: String,
    @SerializedName("preco_venda") val precoVenda: Float
)

data class OrdersInit (
    val balcao: Map<String, BalcaoDetails>?,
    val mesa: Map<String, List<MesaDetails>>?,
    val checkin: JsonElement?
)

data class BalcaoDetails (
    val id: Int,
    val sequence: Int,
    val customer_name: String
)

data class MesaDetails (
    val id: Int,
    @SerializedName("table_number") val mesaNumero: Int,
    val sequence: Int,
    @SerializedName("customer_name") val nomeCliente: String,
    val people: Int,
    val total: Double,
    val observations: String,
)