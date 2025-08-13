package br.com.vekttor.icomanda.offline.utilitario

import android.app.Activity
import android.content.Intent
import android.widget.Button
import br.com.vekttor.icomanda.offline.R
import br.com.vekttor.icomanda.offline.activity.EnviarComandaActivity
import br.com.vekttor.icomanda.offline.activity.VerComandaActivity
import br.com.vekttor.icomanda.offline.adiquirente.servico.impressao.SolicitarImpressao
import br.com.vekttor.icomanda.offline.dado.dto.ComandaCabecalho
import br.com.vekttor.icomanda.offline.dado.dto.ProdutoSqlite
import br.com.vekttor.icomanda.offline.dado.sqlite.DBOperacoes
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object BtnsCompartilhadosNavGrupoProduto {

    /**
     ** Configura o listener do botão para imprimir o comprovante maquineta
     ** essa função tem que rodar em todas as adiquirentes, tenha cuidado ao mexer
     */
    fun setarOuvinteImprimir(btn: Button, activity: Activity) {
        btn.setOnClickListener {
            SolicitarImpressao.reimprimirUltimoComprovanteAdiquirente(activity, btn)
        }
    }

    // Configura o listener do botão para abrir a tela de visualização da conta (comanda)
    fun setarOuvinteVerConta(
        btn: Button,
        activity: Activity,
        comandaCabecalho: ComandaCabecalho,
        pediuConta: Boolean
    ) {
        btn.setOnClickListener {
            // Cria um array com dados da comanda (mesa, sequência, número da comanda)
            val comandaExtra = arrayOf(
                comandaCabecalho.mesa,
                comandaCabecalho.sequencia.toString(),
                comandaCabecalho.comanda.toString()
            )
            // Cria uma Intent para abrir a Activity VerComandaActivity
            val intentViewAccount = Intent(activity, VerComandaActivity::class.java)
            // Passa os dados da comanda e se a conta foi pedida como extras na Intent
            intentViewAccount.putExtra("comandaExtra", comandaExtra)
            intentViewAccount.putExtra("pediuConta", pediuConta)
            activity.startActivity(intentViewAccount) // Inicia a Activity
        }
    }

    // Configura o listener do botão para confirmar o envio da comanda
    // Recebe um lambda opcional "antesDeEnviar" para executar algo antes de enviar
    fun setarOuvinteConfirmar(
        button: Button, activity: Activity, antesDeEnviar: suspend () -> Unit = {}
    ) {
        button.setOnClickListener {
            // Usa coroutine para executar operações assíncronas na thread principal
            CoroutineScope(Dispatchers.Main).launch {

                // Executa o código passado no lambda antesDeEnviar (pode ser vazio)
                antesDeEnviar()

                // Busca a lista de produtos do pedido no banco SQLite
                val orderExists = getListDatafromOrder(activity)

                if (orderExists.isEmpty()) {
                    // Se não houver produtos no pedido, mostra um toast informando
                    TextToasts.long(activity.baseContext, R.string.sem_lancamentos)
                } else {
                    // Se houver produtos, abre a Activity EnviarComandaActivity para enviar o pedido
                    val intentOrder = Intent(activity, EnviarComandaActivity::class.java)
                    activity.startActivity(intentOrder)
                }
            }
        }
    }

    // Função auxiliar privada que busca a lista de produtos do pedido no banco SQLite de forma assíncrona
    private suspend fun getListDatafromOrder(activity: Activity): List<ProdutoSqlite> {
        val dbOperacoes = DBOperacoes(activity.baseContext)
        return withContext(Dispatchers.IO) {
            dbOperacoes.buscarProdutosSqlite()  // Busca produtos no banco na thread de IO
        }
    }
}