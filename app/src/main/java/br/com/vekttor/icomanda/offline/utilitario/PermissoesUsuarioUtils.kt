package br.com.vekttor.icomanda.offline.utilitario

import androidx.fragment.app.FragmentActivity
import br.com.vekttor.icomanda.offline.dado.sqlite.CRUDCompartilhados
import br.com.vekttor.icomanda.offline.dado.sqlite.DBConstantes
import br.com.vekttor.icomanda.offline.fragmento.DIalogPermissaoCaixa
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object PermissoesUsuarioUtils {

    suspend fun buscarUsuario(crud: CRUDCompartilhados): Map<String, Any?>? {
        return crud.buscarLinhaPorId(
            DBConstantes.TABELA_PREFERENCIAS_SISTEMA_USUARIO,
            DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_USUARIO_ID,
            1
        )
    }

    suspend fun podeAbrirCaixa(crud: CRUDCompartilhados): Boolean {
        return withContext(Dispatchers.IO) {
            val valor = crud.buscarInteiroTabela(
                DBConstantes.TABELA_PREFERENCIAS_SISTEMA_USUARIO,
                DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_USUARIO_PODE_ABRIR_CAIXA
            )
            valor == 1
        }
    }

    suspend fun podeEditarCaixa(crud: CRUDCompartilhados): Boolean {
        return withContext(Dispatchers.IO) {
            val valor = crud.buscarInteiroTabela(
                DBConstantes.TABELA_PREFERENCIAS_SISTEMA_USUARIO,
                DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_USUARIO_PODE_EDITAR_CAIXA
            )
            valor == 1
        }
    }

    fun verificarPermissaoDeCaixaOuFinalizar(
        activity: FragmentActivity,
        temCaixa: Boolean,
        podeAbrirCaixa: Boolean,
        acaoComCaixa: () -> Unit,
        acaoSemCaixaMasPodeAbrir: () -> Unit,
        acaoAoRecusar: () -> Unit
    ) {
        when {
            temCaixa -> {
                acaoComCaixa()
            }
            !temCaixa && podeAbrirCaixa -> {
                acaoSemCaixaMasPodeAbrir()
            }
            else -> {
                DIalogPermissaoCaixa(
                    onConfirm = { acaoAoRecusar() }
                ).show(activity.supportFragmentManager, "DialogPermissaoCaixa")
            }
        }
    }
}