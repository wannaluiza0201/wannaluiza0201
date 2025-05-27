package br.com.vekttor.icomanda.offline.utilitario

import android.content.Context
import android.util.Log
import br.com.vekttor.icomanda.offline.dado.api.ClienteRetrofit
import br.com.vekttor.icomanda.offline.dado.api.ServicoApiIcomanda
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.URL

object Image {

    suspend fun processar(apiService: ServicoApiIcomanda, context: Context): List<String>? {

        return try {
            val response = apiService.baixarIconesListaImagens()

            if (response.isSuccessful) {
                val listaImagens = response.body()

                if (listaImagens.isNullOrEmpty()) {
                    return null
                }

                listaImagens.mapNotNull { imagem ->
                    verificarOuBaixar(
                        context,
                        apiService,
                        imagem
                    )?.absolutePath  // Pegando apenas o caminho
                }
            } else {
                null
            }
        } catch (e: Exception) {
            Log.e("ImageUtils", "Erro ao processar imagens: ${e.message}", e)
            null
        }
    }

    private fun verificarOuBaixar(
        context: Context,
        apiService: ServicoApiIcomanda,
        imagemPath: String
    ): File? {
        val nomeArquivo = imagemPath.substringAfterLast("/")
        val diretorioDestino = File(context.filesDir, "icones_extraidos") //pasta separada dos icons

        if (!diretorioDestino.exists()) {
            diretorioDestino.mkdirs()
        }

        val imagemFile = File(diretorioDestino, nomeArquivo)

        if (imagemFile.exists()) {
            return imagemFile
        }

        val baseUrl = ClienteRetrofit.getBaseUrl()
        val imagemUrl = if (imagemPath.startsWith("http")) imagemPath else baseUrl + imagemPath

        return try {
            val inputStream = URL(imagemUrl).openStream()
            FileOutputStream(imagemFile).use { outputStream ->
                inputStream.copyTo(outputStream)
            }
            imagemFile
        } catch (e: IOException) {
            Log.e("ImageUtils", "Erro ao baixar imagem de $imagemUrl: ${e.message}", e)
            null
        }
    }
}