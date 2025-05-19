package br.com.vekttor.icomanda.offline.utilitario

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

object Rede {
    suspend fun urlEvalida(baseUrl: String): Boolean {
        var urlAjustada = baseUrl

        if (urlAjustada.startsWith("http") || urlAjustada.startsWith("https")) {

            if (urlAjustada.endsWith("/v1.0/")) {
                urlAjustada = urlAjustada.removeSuffix("/v1.0/") + "/"
            }

            return withContext(Dispatchers.IO) {
                val cliente = OkHttpClient()

                val requisicao = Request.Builder()
                    .url(urlAjustada)
                    .build()

                try {
                    val resposta = cliente.newCall(requisicao).execute()
                    resposta.code == 200

                } catch (e: IOException) {
                    e.printStackTrace()
                    false
                }
            }
        }
        return false
    }
}