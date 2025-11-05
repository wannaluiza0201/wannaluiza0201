package br.com.vekttor.icomanda.offline.utilitario

import android.content.Context
import br.com.vekttor.icomanda.offline.dado.api.BuscarFormatarDadosApi
import br.com.vekttor.icomanda.offline.dado.sqlite.DBOperacoes
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

object Iniciar {

    object PreferenciasLocker {
        val mutex = Mutex()
    }

    suspend fun bsucarEAtualizar(
        contexto: Context,
        dbOperacoes: DBOperacoes
    ): Boolean {
        val iniciarDados = BuscarFormatarDadosApi.buscarDadosIniciar(contexto)
        return iniciarDados.dados?.let { dados ->
            try {
                PreferenciasLocker.mutex.withLock {
                    dbOperacoes.inserirPreferenciasSistema(dados)
                }
                true
            } catch (e: Exception) {
                e.printStackTrace()
                false
            }
        } ?: false
    }
}