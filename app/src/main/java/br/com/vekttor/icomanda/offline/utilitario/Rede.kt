package br.com.vekttor.icomanda.offline.utilitario

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

object Rede {  // Declara um objeto singleton (única instância) para operações de rede

    /**
     * Função suspensa para verificar se uma URL é válida e acessível
     * @param baseUrl String contendo a URL a ser validada
     * @return Boolean indicando se a URL é válida e responde com sucesso (código 200)
     */
    suspend fun urlEvalida(baseUrl: String): Boolean {
        var urlAjustada = baseUrl  // Cria cópia mutável da URL para ajustes

        // Verifica se a URL começa com protocolo HTTP/HTTPS
        if (urlAjustada.startsWith("http") || urlAjustada.startsWith("https")) {

            // Ajusta a URL se terminar com "/v1.0/" (versão de API)
            if (urlAjustada.endsWith("/v1.0/")) {
                urlAjustada = urlAjustada.removeSuffix("/v1.0/") + "/"
            }

            // Executa a verificação em uma thread de I/O (Dispatchers.IO)
            return withContext(Dispatchers.IO) {
                val cliente = OkHttpClient()  // Cria cliente HTTP

                // Constrói a requisição com a URL ajustada
                val requisicao = Request.Builder()
                    .url(urlAjustada)
                    .build()

                try {
                    // Executa a requisição de forma síncrona (dentro do contexto suspenso)
                    val resposta = cliente.newCall(requisicao).execute()

                    // Retorna true apenas se o código de resposta for 200 (OK)
                    resposta.code == 200

                } catch (e: IOException) {
                    // Loga erros de IO (como falhas de conexão)
                    e.printStackTrace()
                    false  // Retorna false em caso de erro
                } finally {
                    // O OkHttpClient não precisa ser fechado explicitamente
                    // (ele gerencia seu próprio pool de conexões)
                }
            }
        }
        // Retorna false se a URL não começar com http/https
        return false
    }
}