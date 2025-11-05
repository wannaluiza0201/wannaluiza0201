package br.com.vekttor.icomanda.offline.dado.dto

import com.google.gson.JsonElement
import com.google.gson.annotations.SerializedName

data class IniciarRes(
    val caixa: CaixaData?,
    val configuracao: ConfiguracaoData,
    val usuario: UsuarioData
)

data class CaixaData(
    val id: Int,
    @SerializedName("cobrar_tax") val cobrarTax: Int,
    val couvert: Int,
    val tables: Int,
    @SerializedName("tipo_caixa") val tipoCaixa: String,
    @SerializedName("tipo_atendimento") val tipoAtendimento: String,
    @SerializedName("tipo_turno") val tipoTurno: String,
    @SerializedName("numero") val numeroCaixa: Int = 0,
)

data class UsuarioData(
    val nome: String?,
    @SerializedName("pode_abrir_caixa") val podeAbrirCaixa: Boolean,
    @SerializedName("pode_editar_caixa") val podeEditarCaixa: Boolean,
    @SerializedName("usuario_tipo_atendimento") val usuarioTipoAtendimento: String,
)

data class ConfiguracaoData(
    @SerializedName("taxa_balcao") val taxaBalcao: String,
    @SerializedName("pizza_modalidade") val pizzaModalidade: String,
    @SerializedName("habilitar_mfe") val habilitarNfe: String,
    @SerializedName("pagamento_sem_caixa_aberto") val pagamentoSemCaixaAberto: String,
    @SerializedName("exigir_pessoas_mesa") val exigirPessoasMesa: String,
    val imprimirNF: String,
    @SerializedName("mostrar_valores_zerados") val mostrarValoresZerados: String,
    @SerializedName("impressao_por_setor") val impressaoPorSetor: String,
    @SerializedName("modulo_frente_caixa") val moduloFrenteCaixa: Int = 0,
    @SerializedName("modo_atendimento") val modoAtendimento: String = "mesa",
    @SerializedName("impressao_conferencia_por_setor") val impressaoConferenciaPorSetor: String,
    @SerializedName("autoriza_quantidade_mesa") val autorizaQuantidadeMesa: String,
    @SerializedName("data_hora_atual") val dataHoraAtual: String,
    @SerializedName("caixa_editar_taxa_servico") val caixaEditarTaxaServico: Int
)

data class InitData(
    val user: Any,
    val menu: GroupsInit,
    val sectors: List<String>,
    val cashier: CashierInit,
    val configuration: ConfgsInit
)

data class GroupsInit (
    val groups: List<GroupsDetails>,
    @SerializedName("pizza_prices") val pizzaPrices: List<String>,
    @SerializedName("additional_prices") val additionalPrices: List<String>
)

data class GroupsDetails (
    val id: Int,
    val nome: String,
    val cor: String,
    val icon: String,
    val products: List<ProductsGroup>,
    @SerializedName("optional_groups") val optionalGroups: JsonElement?
)

data class OptionalGroupsDetails (
    val id: Int,
    val max: Int,
    val adicional: String,
    val groups: GroupsDetails
)

data class ProductsGroup (
    val id: Int,
    val nome: String,
    @SerializedName("preco_venda") val precoVenda: Float,
    val ordem: Int
)

data class CashierInit(
    val id: Int,
    @SerializedName("open_at") val openAt: String?,
    @SerializedName("close_at") val closeAt: String?,
    val type: String,
    val status: String,
    @SerializedName("initial_checkin") val initialCheckin: Int,
    @SerializedName("final_checkin") val finalCheckin: Int,
    val couvert: Int,
    @SerializedName("service_type") val serviceType: String,
    @SerializedName("shift_type") val shiftType: String,
    val tables: Int,
    val time: String
)

data class ConfgsInit(
    val mesas: Int,
    val tax: Int
)

data class UserDetails(
    val id: Int,
    val nome: String
)