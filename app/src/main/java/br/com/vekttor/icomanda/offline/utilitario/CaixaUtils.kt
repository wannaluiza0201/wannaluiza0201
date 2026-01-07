package br.com.vekttor.icomanda.offline.utilitario

import android.content.Context
import br.com.vekttor.icomanda.offline.dado.sqlite.CRUDCompartilhados
import br.com.vekttor.icomanda.offline.dado.sqlite.DBConstantes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object CaixaUtils {

    suspend fun existeCaixaAberto(crud: CRUDCompartilhados): Boolean = withContext(Dispatchers.IO) {
        val id = crud.buscarInteiroTabela(
            DBConstantes.TABELA_PREFERENCIAS_CAIXA,
            DBConstantes.COLUNA_PREFERENCIAS_CAIXA_CAIXA_ID
        ) ?: 0

        val numero = crud.buscarStringTabela(
            DBConstantes.TABELA_PREFERENCIAS_CAIXA,
            DBConstantes.COLUNA_PREFERENCIAS_CAIXA_NUMERO
        ).orEmpty()

        id > 0 && numero.isNotBlank()
    }


    suspend fun buscarCaixaAtualId(context: Context): Int = withContext(Dispatchers.IO) {
        val crud = CRUDCompartilhados(context)
        crud.buscarInteiroTabela(
            DBConstantes.TABELA_PREFERENCIAS_CAIXA,
            DBConstantes.COLUNA_PREFERENCIAS_CAIXA_CAIXA_ID
        ) ?: 0
    }

    suspend fun buscarCaixaAtualCompleto(context: Context): Map<String, Any?>? = withContext(
        Dispatchers.IO
    ) {
        val crud = CRUDCompartilhados(context)
        val idCaixa = crud.buscarInteiroTabela(
            DBConstantes.TABELA_PREFERENCIAS_CAIXA,
            DBConstantes.COLUNA_PREFERENCIAS_CAIXA_CAIXA_ID
        )

        if (idCaixa != null) {
            crud.buscarLinhaPorId(
                DBConstantes.TABELA_PREFERENCIAS_CAIXA,
                DBConstantes.COLUNA_PREFERENCIAS_CAIXA_CAIXA_ID,
                idCaixa
            )
        } else {
            null
        }
    }
}