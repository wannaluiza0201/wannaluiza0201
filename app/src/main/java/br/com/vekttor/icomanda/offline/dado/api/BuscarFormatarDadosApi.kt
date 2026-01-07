package br.com.vekttor.icomanda.offline.dado.api

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import br.com.vekttor.icomanda.offline.R
import br.com.vekttor.icomanda.offline.activity.LoginActivity
import br.com.vekttor.icomanda.offline.activity.VerComandaActivity
import br.com.vekttor.icomanda.offline.dado.dto.AtualizarPrePagamentoReq
import br.com.vekttor.icomanda.offline.dado.dto.CaixaPostRequest
import br.com.vekttor.icomanda.offline.dado.dto.ComandaPostProcessarPagamento
import br.com.vekttor.icomanda.offline.dado.dto.ComandaResposta
import br.com.vekttor.icomanda.offline.dado.dto.DataHoraResposta
import br.com.vekttor.icomanda.offline.dado.dto.FechamentoCaixaPostRequest
import br.com.vekttor.icomanda.offline.dado.dto.FechamentoCaixaResponse
import br.com.vekttor.icomanda.offline.dado.dto.FormasPagamento
import br.com.vekttor.icomanda.offline.dado.dto.Grupos
import br.com.vekttor.icomanda.offline.dado.dto.InfosFechamentoRes
import br.com.vekttor.icomanda.offline.dado.dto.IniciarRes
import br.com.vekttor.icomanda.offline.dado.dto.ItemResposta
import br.com.vekttor.icomanda.offline.dado.dto.OpcionaisRes
import br.com.vekttor.icomanda.offline.dado.dto.PrePagamentoPostResposta
import br.com.vekttor.icomanda.offline.dado.dto.PrePagamentoResposta
import br.com.vekttor.icomanda.offline.dado.dto.Produtos
import br.com.vekttor.icomanda.offline.dado.dto.ProdutosPorGrupoIdRes
import br.com.vekttor.icomanda.offline.dado.dto.UsuarioSetor
import br.com.vekttor.icomanda.offline.utilitario.CaixaUtils
import br.com.vekttor.icomanda.offline.utilitario.TextToasts
import br.com.vekttor.icomanda.offline.utilitario.RequisitarTokenAutenticacao
import com.google.gson.Gson
import com.google.gson.JsonObject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ResponseBody
import retrofit2.Response

object BuscarFormatarDadosApi {

    // Classe genérica que representa a resposta de uma chamada à API
    data class RespostaApi<T>(
        val statusCode: Int,  // Código de status HTTP da resposta
        val dados: T?         // Dados da resposta convertidos para o tipo especificado
    )

    /**
     * Função genérica para tratar chamadas de API, convertendo a resposta JSON para um tipo específico.
     *
     * @param context Contexto da aplicação, necessário para exibir mensagens e redirecionar.
     * @param chamadaApi Função suspensa que realiza a chamada Retrofit.
     * @param classeResposta Classe usada para deserializar o JSON da resposta.
     * @param logout Se verdadeiro, redireciona para tela de login em caso de 404.
     * @return Uma instância de RespostaApi contendo o código de status e os dados convertidos.
     */
    private suspend fun <T> tratarResposta(
        context: Context,
        chamadaApi: suspend () -> Response<JsonObject>,
        classeResposta: Class<T>,
        logout: Boolean = true
    ): RespostaApi<T?> {
        return withContext(Dispatchers.IO) {
            val resposta = try {
                chamadaApi() // Tenta executar a chamada Retrofit
            } catch (e: ClienteRetrofit.NoConnectivityException) {
                // Sem conexão com a internet
                withContext(Dispatchers.Main) {
                    TextToasts.long(context, R.string.sem_conexao)
                }
                return@withContext RespostaApi(-1, null)
            } catch (e: Exception) {
                // Erro inesperado
                e.printStackTrace()
                return@withContext RespostaApi(-2, null)
            }

            val statusCode = resposta.code() // Código de status HTTP

            // Trata a resposta com base no código HTTP
            val dados = when (statusCode) {
                200, 201 -> Gson().fromJson(resposta.body(), classeResposta) // Sucesso: converte JSON para o tipo esperado
                400 -> null // Erro de requisição
                401 -> {
                    // Token expirado ou inválido: tenta obter novo token e refaz a requisição
                    RequisitarTokenAutenticacao(context).novoToken()
                    tratarResposta(context, chamadaApi, classeResposta).dados
                }
                404 -> {
                    // Recurso não encontrado
                    if (logout) {
                        recursoNaoEncontrado(context)
                    }
                    null
                }
                409 -> {
                    // Conflito de dados
                    exibirConflito(context)
                    null
                }
                else -> null // Outros códigos não tratados
            }

            RespostaApi(statusCode, dados) // Retorna a resposta tratada
        }
    }

    /**
     * Exibe mensagem de conflito e redireciona para a tela de login.
     */
    suspend fun exibirConflito(context: Context) {
        withContext(Dispatchers.Main) {
            TextToasts.long(context, R.string.conflito_usuario)
            if (context is Activity) {
                val intentLogin = Intent(context, LoginActivity::class.java)
                context.startActivity(intentLogin)
                context.finish()
            }
        }
    }

    /**
     * Exibe mensagem de recurso não encontrado e redireciona para a tela de login,
     * exceto se estiver na tela VerComanda.
     */
    private suspend fun recursoNaoEncontrado(context: Context) {
        withContext(Dispatchers.Main) {
            if (context is Activity && context::class.java != VerComandaActivity::class.java) {
                TextToasts.long(context, R.string.recurso_nao_encontrado)
                val intentLogin = Intent(context, LoginActivity::class.java)
                context.startActivity(intentLogin)
                context.finish()
            }
        }
    }

    /**
     * Cria uma instância do serviço da API usando Retrofit.
     */
    private fun criarServicoRetrofit(context: Context): ServicoApiIcomanda {
        return ClienteRetrofit.create(context)
    }

    /**
     * Busca os dados iniciais da API.
     */
    suspend fun buscarDadosIniciar(context: Context): RespostaApi<IniciarRes?> {
        return tratarResposta(
            context,
            { criarServicoRetrofit(context).iniciar() },
            IniciarRes::class.java
        )
    }

    /**
     * Busca os grupos de produtos.
     */
    suspend fun buscarGrupos(context: Context): RespostaApi<Grupos?> {
        return tratarResposta(
            context,
            { criarServicoRetrofit(context).grupos() },
            Grupos::class.java
        )
    }

    /**
     * Busca os produtos por grupo.
     */
    suspend fun buscarProdutosPorGrupoId(
        context: Context, idGrupo: Int
    ): RespostaApi<ProdutosPorGrupoIdRes?> {
        return tratarResposta(
            context,
            { criarServicoRetrofit(context).produtosPorGrupo(idGrupo) },
            ProdutosPorGrupoIdRes::class.java
        )
    }

    /**
     * Busca os opcionais (adicionais) de um produto específico.
     */
    suspend fun buscarOpcionaisPorProdutoId(
        context: Context, produtoId: Int
    ): RespostaApi<OpcionaisRes?> {
        return tratarResposta(
            context,
            { criarServicoRetrofit(context).adicionaisPorProduto(produtoId) },
            OpcionaisRes::class.java
        )
    }

    /**
     * Busca todos os produtos disponíveis.
     */
    suspend fun buscarProdutos(context: Context): RespostaApi<Produtos?> {
        return tratarResposta(
            context,
            { criarServicoRetrofit(context).produtos() },
            Produtos::class.java
        )
    }

    /**
     * Busca produtos por nome.
     */
    suspend fun buscarProdutosPorNome(context: Context, nome: String): RespostaApi<Produtos?> {
        return tratarResposta(
            context,
            { criarServicoRetrofit(context).produtos(nome)},
            Produtos::class.java,
            false // Não força logout se der erro 404
        )
    }

    /**
     * Busca os dados completos de uma comanda pelo ID
     */
    suspend fun buscarComanda(context: Context, comandaId: Int): RespostaApi<ComandaResposta?> {
        return tratarResposta(
            context,
            { criarServicoRetrofit(context).buscarComanda(comandaId) },
            ComandaResposta::class.java
        )
    }

    /**
     * Busca os detalhes de um item específico (por ID)
     */
    suspend fun buscarItemDetalhes(context: Context, itemId: Int): RespostaApi<ItemResposta?> {
        return tratarResposta(
            context,
            { criarServicoRetrofit(context).detalhesRegistro(itemId) },
            ItemResposta::class.java
        )
    }

    /**
     * Retorna as formas de pagamento disponíveis (opcionalmente filtradas por integradora)
     */
    suspend fun buscarFormasPagamento(
        context: Context, integradora: String?
    ): RespostaApi<FormasPagamento?> {
        return tratarResposta(
            context,
            { criarServicoRetrofit(context).formasDePagamento(integradora) },
            FormasPagamento::class.java
        )
    }

    /**
     * Retorna a data e hora atual do servidor
     */
    suspend fun buscarDataHoraServidor(context: Context): RespostaApi<DataHoraResposta?> {
        return tratarResposta(
            context,
            { criarServicoRetrofit(context).dataHoraServidor() },
            DataHoraResposta::class.java
        )
    }

    /**
     * Busca os setores que o usuário pode acessar
     */
    suspend fun buscarSetoresDisponiveis(context: Context): RespostaApi<UsuarioSetor?> {
        return tratarResposta(
            context,
            { criarServicoRetrofit(context).setoresDisponiveis() },
            UsuarioSetor::class.java
        )
    }

    /**
     * Consulta o pré-pagamento vinculado a uma comanda
     */
    suspend fun buscarPrePagamento(
        context: Context, comandaId: Int
    ): RespostaApi<PrePagamentoResposta?> {
        return tratarResposta(
            context,
            { criarServicoRetrofit(context).buscarPrePagamento(comandaId) },
            PrePagamentoResposta::class.java
        )
    }

    /**
     * Envia os dados para criação de um novo pré-pagamento
     */
    suspend fun criarPrePagamento(
        context: Context, comandaId: Int, comandaDados: ComandaPostProcessarPagamento
    ): RespostaApi<PrePagamentoPostResposta?> {
        val resposta = tratarResposta(
            context,
            { criarServicoRetrofit(context).enviarPrePagamento(comandaId, comandaDados) },
            PrePagamentoPostResposta::class.java
        )
        return resposta
    }

    /**
     * Atualiza um pré-pagamento existente
     */
    suspend fun atualizarPrePagamento(
        context: Context,
        prePagamentoId: Int,
        manual: String,
        dadosAtualizarDeletarPrePagamento: AtualizarPrePagamentoReq
    ): RespostaApi<JsonObject?> {
        return tratarResposta(
            context,
            {
                criarServicoRetrofit(context).atualizarPrePagamento(
                    prePagamentoId,
                    manual,
                    dadosAtualizarDeletarPrePagamento
                )
            },
            JsonObject::class.java
        )
    }

    /**
     *     Deleta um pré-pagamento, passando os dados de verificação e detalhes
     */
    suspend fun deletarPrePagamento(
        context: Context,
        prePagamentoId: Int,
        manual: String,
        dadosAtualizarDeletarPrePagamento: AtualizarPrePagamentoReq
    ): RespostaApi<JsonObject?> {
        return tratarResposta(
            context,
            {
                criarServicoRetrofit(context).deletarPrePagamento(
                    prePagamentoId,
                    manual,
                    dadosAtualizarDeletarPrePagamento.tBand,
                    dadosAtualizarDeletarPrePagamento.codigoVerificacao,
                    dadosAtualizarDeletarPrePagamento.detalhes
                )
            },
            JsonObject::class.java
        )
    }

    /**
     *     Busca apenas campos específicos da comanda (ex: total, nome cliente etc.)
     */
    suspend fun buscarCamposEspecificosComanda(
        context: Context,
        comandaId: Int,
        campos: List<String>
    ): RespostaApi<JsonObject?> {
        return tratarResposta(
            context,
            { criarServicoRetrofit(context).buscarCamposEspecificosComanda(comandaId, campos) },
            JsonObject::class.java,
            false // Não redireciona para login se comanda não for encontrada
        )
    }

    /**
     *     Faz o download de uma imagem protegida da API e converte para Bitmap
     */
    suspend fun baixarImagemProtegida(
        context: Context,
        url: String
    ): Bitmap? {
        return withContext(Dispatchers.IO) {
            try {
                val servico = criarServicoRetrofit(context)
                val resposta: Response<ResponseBody> = servico.baixarImagemProtegida(url)

                if (resposta.isSuccessful) {
                    resposta.body()?.byteStream()?.use { inputStream ->
                        BitmapFactory.decodeStream(inputStream)
                    }
                } else {
                    null
                }
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        }
    }

    suspend fun abrirOuAtualizarCaixa(
        context: Context,
        dadosCaixa: CaixaPostRequest,
        modoEdicao: Boolean
    ): RespostaApi<JsonObject?> {
        return if (modoEdicao) {
            val caixaId = CaixaUtils.buscarCaixaAtualId(context)
            tratarResposta(
                context,
                { criarServicoRetrofit(context).atualizarCaixa(caixaId, dadosCaixa) },
                JsonObject::class.java
            )
        } else {
            tratarResposta(
                context,
                { criarServicoRetrofit(context).abrirCaixa(dadosCaixa) },
                JsonObject::class.java
            )
        }
    }

    suspend fun buscarValoresFechamentoCaixa(
        context: Context,
        caixaId: Int
    ): RespostaApi<InfosFechamentoRes?> {
        return tratarResposta(
            context,
            { criarServicoRetrofit(context).buscarInfosFechamentoCaixa(caixaId) },
            InfosFechamentoRes::class.java
        )
    }

    suspend fun fecharCaixa(
        context: Context,
        caixaId: Int,
        request: FechamentoCaixaPostRequest
    ): RespostaApi<FechamentoCaixaResponse?> {
        return tratarResposta(
            context,
            { criarServicoRetrofit(context).fecharCaixa(caixaId, request) },
            FechamentoCaixaResponse::class.java
        )
    }

    suspend fun buscarImagemConferencia(
        context: Context,
        comandaId: Int
    ): Bitmap? {
        return withContext(Dispatchers.IO) {
            try {
                val servico = criarServicoRetrofit(context)
                val resposta: Response<ResponseBody> = servico.buscarImagemConferencia(comandaId)

                if (resposta.isSuccessful) {
                    resposta.body()?.byteStream()?.use { inputStream ->
                        BitmapFactory.decodeStream(inputStream)
                    }
                } else {
                    null
                }
            } catch (e: Exception) {
                e.printStackTrace()
                null
            }
        }
    }
}
