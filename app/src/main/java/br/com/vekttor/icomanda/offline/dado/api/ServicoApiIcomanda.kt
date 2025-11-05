package br.com.vekttor.icomanda.offline.dado.api

import br.com.vekttor.icomanda.offline.dado.dto.AtualizarPrePagamentoReq
import br.com.vekttor.icomanda.offline.dado.dto.CaixaPostRequest
import br.com.vekttor.icomanda.offline.dado.dto.ComandaPostProcessarPagamento
import br.com.vekttor.icomanda.offline.dado.dto.ComandaPostPut
import br.com.vekttor.icomanda.offline.dado.dto.ComandaRepostaMensagem
import br.com.vekttor.icomanda.offline.dado.dto.FechamentoCaixaPostRequest
import br.com.vekttor.icomanda.offline.dado.dto.Login
import br.com.vekttor.icomanda.offline.dado.dto.TaxaDescontoRequest
import br.com.vekttor.icomanda.offline.dado.dto.TransferirComandaRequest
import br.com.vekttor.icomanda.offline.dado.dto.TransferirComandaResponse
import br.com.vekttor.icomanda.offline.dado.dto.ValorResponse
import com.google.gson.JsonObject
import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Path
import retrofit2.http.Query

interface ServicoApiIcomanda {

    @POST("autenticacao/login")
    suspend fun login(
        @Body loginBody: Login
    ): Response<JsonObject>

    @DELETE("autenticacao/logout")
    suspend fun logout(): Response<JsonObject>

    @GET("maquineta/iniciar")
    suspend fun iniciar(): Response<JsonObject>

    @GET("maquineta/status")
    suspend fun status(
        @Query("data_hora_alteracao") dataHoraAlteracao: String?,
        @Query("precisa") precisa: Int? = 0
    ): Response<JsonObject>

    @GET("maquineta/comanda/{comandaId}")
    suspend fun buscarComanda(
        @Path("comandaId") id: Int
    ): Response<JsonObject>

    @POST("maquineta/comanda")
    suspend fun enviarComanda(
        @Body comanda: ComandaPostPut
    ): Response<ComandaRepostaMensagem>

    @PUT("maquineta/comanda/{comandaId}")
    suspend fun atualizarComanda(
        @Path("comandaId") id: Int,
        @Body comanda: ComandaPostPut
    ): Response<ComandaRepostaMensagem>

    @PUT("maquineta/comanda/{comandaId}/solicitar-conferencia")
    suspend fun solicitarConferencia(
        @Path("comandaId") id: Int
    ): Response<JsonObject>

    @PUT("maquineta/comanda/{comandaId}/imprimir-conferencia")
    suspend fun imprimirConferencia(
        @Path("comandaId") id: Int
    ): Response<JsonObject>

    @PUT("maquineta/comanda/{comandaId}/checkout")
    suspend fun realizarCheckout(
        @Path("comandaId") id: Int,
    ): Response<JsonObject>

    @POST("maquineta/comanda/{comandaId}/processar-pagamento")
    suspend fun processarPagamento(
        @Path("comandaId") id: Int,
        @Body dadosPagamento: ComandaPostProcessarPagamento
    ): Response<JsonObject>

    @GET("maquineta/grupos")
    suspend fun grupos(): Response<JsonObject>

    @GET("maquineta/produtos")
    suspend fun produtos(@Query("nome") nome: String? = ""
    ): Response<JsonObject>

    @GET("maquineta/produtos/buscar-produtos-por-grupo/{grupoId}")
    suspend fun produtosPorGrupo(
        @Path("grupoId") grupoId: Int
    ): Response<JsonObject>

    @GET("maquineta/produtos/buscar-opcionais-por-produto/{produtoId}")
    suspend fun adicionaisPorProduto(
        @Path("produtoId") produtoId: Int
    ): Response<JsonObject>

    @GET("maquineta/itens/{itemId}/detalhes-registro")
    suspend fun detalhesRegistro(
        @Path("itemId") itemId: Int
    ): Response<JsonObject>

    @GET("maquineta/formas-de-pagamento")
    suspend fun formasDePagamento(
        @Query("integradora") integradora: String?
    ): Response<JsonObject>

    @GET("data-hora-servidor")
    suspend fun dataHoraServidor(): Response<JsonObject>

    @GET("usuario-tipo/impressoras-disponiveis")
    suspend fun setoresDisponiveis(): Response<JsonObject>

    @GET("assets/buscar-logo")
    suspend fun buscarLogo(): Response<ResponseBody>

    @GET("assets")
    suspend fun baixarAssetsZip(): Response<ResponseBody>

    @GET("assets/buscar-icones-necessarios")
    suspend fun baixarIconsZip(): Response<ResponseBody>

    @GET("assets/buscar-icones-necessarios-como-links")
    suspend fun baixarIconesListaImagens(): Response<List<String>>

    @GET("maquineta/comanda/{comandaId}/pre-pagamentos")
    suspend fun buscarPrePagamento(
        @Path("comandaId") id: Int
    ): Response<JsonObject>

    @POST("maquineta/comanda/{comandaId}/pre-pagamento")
    suspend fun enviarPrePagamento(
        @Path("comandaId") id: Int,
        @Body comanda: ComandaPostProcessarPagamento
    ): Response<JsonObject>

    @PUT("maquineta/comanda/pre-pagamento/{prePagamentoId}")
    suspend fun atualizarPrePagamento(
        @Path("prePagamentoId") prePagamentoId: Int,
        @Query("manual") manual: String,
        @Body atualizarDeletarPrePagamentoReq: AtualizarPrePagamentoReq
    ): Response<JsonObject>

    @DELETE("maquineta/comanda/pre-pagamento/{prePagamentoId}")
    suspend fun deletarPrePagamento(
        @Path("prePagamentoId") prePagamentoId: Int,
        @Query("manual") manual: String,
        @Query("tBand") tBand: String,
        @Query("codigo_verificacao") codigoVerificacao: String,
        @Query("detalhes") detalhes: String
        //@Body atualizarDeletarPrePagamentoReq: AtualizarDeletarPrePagamentoReq
    ): Response<JsonObject>

    @GET("comanda/{id}/detalhes-especificos")
    suspend fun buscarCamposEspecificosComanda(
        @Path("id") comandaId: Int,
        @Query("campos[]") campos: List<String>
    ): Response<JsonObject>

    @GET
    suspend fun baixarImagemProtegida(
        @retrofit2.http.Url url: String
    ): Response<ResponseBody>

    @PUT("comanda/{comandaId}/atualizar-taxa")
    suspend fun atualizarTaxaOuDesconto(
        @Path("comandaId") comandaId: Int,
        @Body body: TaxaDescontoRequest
    ): Response<ValorResponse>

    @POST("maquineta/comanda/transferencia-mesa")
    suspend fun transferirComanda(
        @Body body: TransferirComandaRequest
    ): Response<TransferirComandaResponse>

    @DELETE("api/comanda/cancelar-comanda/{comandaId}")
    suspend fun deletarComanda(
        @Path("comandaId") comandaId: Int
    ): Response<Void>

    @POST("caixa")
    suspend fun abrirCaixa(
        @Body caixa: CaixaPostRequest
    ): Response<JsonObject>

    @PUT("caixa/{caixaId}")
    suspend fun atualizarCaixa(
        @Path("caixaId") caixaId: Int,
        @Body caixa: CaixaPostRequest
    ): Response<JsonObject>

    @GET("caixa/{id}/infos-fechamento")
    suspend fun buscarInfosFechamentoCaixa(@Path("id") caixaId: Int): Response<JsonObject>

    @PUT("caixa/{caixaId}/fechar")
    suspend fun fecharCaixa(
        @Path("caixaId") caixaId: Int,
        @Body request: FechamentoCaixaPostRequest
    ): Response<JsonObject>

    @GET("maquineta/nota-fiscal/{id}")
    suspend fun buscarNotaFiscalSemCpf(
        @Path("id") comandaNumero: Int
    ): Response<ResponseBody>

    @GET("maquineta/nota-fiscal/{id}/{cpf}")
    suspend fun buscarNotaFiscal(
        @Path("id") comandaNumero: Int,
        @Path("cpf") cpf: String
    ): Response<ResponseBody>

    @GET("maquineta/comanda/{comandaId}/gerar-imagem-conferencia")
    suspend fun buscarImagemConferencia(@Path("comandaId") comandaId: Int): Response<ResponseBody>
}