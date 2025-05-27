package br.com.vekttor.icomanda.offline.dado.api

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import br.com.vekttor.icomanda.offline.dado.sqlite.DBOperacoes
import br.com.vekttor.icomanda.offline.dado.sqlite.DBConstantes
import br.com.vekttor.icomanda.offline.R
import okhttp3.Interceptor
import okhttp3.OkHttpClient
import okhttp3.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.io.IOException

// Objeto singleton responsável por configurar e fornecer uma instância do Retrofit com autenticação
object ClienteRetrofit {

    // Variáveis privadas para armazenar URL base da API e token de autenticação
    private var url: String? = null
    private var token: String? = null

    // Função suspensa para buscar a URL e o token salvos no banco local (SQLite)
    private suspend fun buscarDadosNoBanco(context: Context) {
        val dbOperacoes = DBOperacoes(context)

        // Executa a consulta no dispatcher de IO para não travar a thread principal
        withContext(Dispatchers.IO) {
            url = dbOperacoes.buscarValorTabelaColuna(
                DBConstantes.TABELA_SESSAO,
                DBConstantes.COLUNA_SESSAO_URL
            )
            token = dbOperacoes.buscarValorTabelaColuna(
                DBConstantes.TABELA_SESSAO,
                DBConstantes.COLUNA_SESSAO_TOKEN
            )
        }
    }

    // Cria e retorna uma instância do serviço da API, já configurado com Retrofit e autenticação
    fun create(context: Context): ServicoApiIcomanda {
        // Executa a função suspensa de forma bloqueante (necessária porque estamos fora de uma coroutine)
        runBlocking { buscarDadosNoBanco(context) }

        // Verifica se os dados foram carregados corretamente
        if (url == null || token == null) {
            throw Exception(context.getString(R.string.url_ou_token_n_encontrado))
        }

        // Configura o cliente HTTP (OkHttpClient) com interceptadores
        val client = OkHttpClient.Builder()
            .addInterceptor(InterceptadorAutenticacao()) // adiciona o token no cabeçalho
            .addInterceptor(ErrorInterceptor())          // trata erros de conexão
            .connectTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
            .readTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
            .writeTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
            .build()

        // Instancia o Retrofit com a URL da API, conversor Gson e o cliente configurado
        val retrofit = Retrofit.Builder()
            .baseUrl(url!!) // (!!) forçado porque já foi validado acima
            .addConverterFactory(GsonConverterFactory.create())
            .client(client)
            .build()

        // Retorna a interface da API implementada automaticamente pelo Retrofit
        return retrofit.create(ServicoApiIcomanda::class.java)
    }

    // Interceptador que adiciona o token de autenticação no cabeçalho da requisição
    class InterceptadorAutenticacao : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            val request = chain.request().newBuilder()
                .addHeader("Authorization", "Bearer $token") // adiciona cabeçalho Authorization
                .build()
            return chain.proceed(request)
        }
    }

    // Interceptador que detecta falhas de conexão e lança uma exceção customizada
    class ErrorInterceptor : Interceptor {
        override fun intercept(chain: Interceptor.Chain): Response {
            return try {
                chain.proceed(chain.request())
            } catch (e: IOException) {
                // Em caso de erro de rede, lança uma exceção customizada
                throw NoConnectivityException()
            }
        }
    }

    // Exceção customizada usada para indicar falha de conectividade
    class NoConnectivityException : IOException() {
        override val message: String
            get() = "Failed to connect"
    }

    // Retorna a URL base atual (caso necessário em outros pontos do app)
    fun getBaseUrl(): String? {
        return url
    }
}
