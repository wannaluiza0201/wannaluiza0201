package br.com.vekttor.icomanda.offline.dado.sqlite

import android.content.Context
import br.com.vekttor.icomanda.offline.dado.dto.AdicionalSqlite
import br.com.vekttor.icomanda.offline.dado.dto.ComandaSqlite
import br.com.vekttor.icomanda.offline.dado.dto.MesaBalcaoSqlite
import br.com.vekttor.icomanda.offline.dado.dto.ProdutoSqlite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class CRUDCompartilhados(context: Context) {
    var dbOperacoes = DBOperacoes(context)

    suspend fun deletarTodosDadosDasTabelas(tabelas: List<String>) {
        withContext(Dispatchers.IO) {
            dbOperacoes.deletarTodosDadosTabelas(tabelas)
        }
    }

    suspend fun deletarUtimoProdutoInserido(produtoCodigo: Int) {
        withContext(Dispatchers.IO) {
            dbOperacoes.removerUltimaLinhaProdutoSqlitePorCodigo(produtoCodigo)
        }
    }

    suspend fun buscarInteiroTabela(tabela: String, coluna: String): Int? {
        return withContext(Dispatchers.IO) {
            dbOperacoes.buscarValorTabelaColuna<Int>(tabela, coluna)
        }
    }

    suspend fun buscarStringTabela(tabela: String, coluna: String): String? {
        return withContext(Dispatchers.IO) {
            dbOperacoes.buscarValorTabelaColuna<String>(tabela, coluna)
        }
    }

    suspend fun buscarRealTabela(tabela: String, coluna: String): Float? {
        return withContext(Dispatchers.IO) {
            dbOperacoes.buscarValorTabelaColuna<Float>(tabela, coluna)
        }
    }

    suspend fun buscarComandaCompleta(): MesaBalcaoSqlite? {
        return withContext(Dispatchers.IO) {
            dbOperacoes.buscarComandaCompleta()
        }
    }

    suspend fun buscarProdutosSqlite(): List<ProdutoSqlite> {
        return withContext(Dispatchers.IO) {
            dbOperacoes.buscarProdutosSqlite()
        }
    }

    suspend fun buscarAdicionaisSqlite(): List<AdicionalSqlite> {
        return withContext(Dispatchers.IO) {
            dbOperacoes.buscarAdicionaisSqlite()
        }
    }

    suspend fun buscarAdicionaisPorProdutoIdSqlite(idProduto: Int): List<AdicionalSqlite> {
        return withContext(Dispatchers.IO) {
            dbOperacoes.buscarAdicionaisPorProdutoIdSqlite(idProduto)  // Passando o idProduto corretamente
        }
    }

    suspend fun adicionaQtdPrecoItem(preComandaId: Int, itemPrice: Float) {
        withContext(Dispatchers.IO) {
            dbOperacoes.atualizaQtdPrecoProdutoSqlite(preComandaId, true, itemPrice)
        }
    }

    suspend fun deduzirQtdPrecoItem(preComandaId: Int, itemPrice: Float) {
        withContext(Dispatchers.IO) {
            dbOperacoes.atualizaQtdPrecoProdutoSqlite(preComandaId, false, itemPrice)
        }
    }

    suspend fun atualizaValorStringTabela(
        tabela: String, coluna: String, idLinha: Int, novaString: String
    ) {
        withContext(Dispatchers.IO) {
            dbOperacoes.atualizarValorTabela(tabela, idLinha, coluna, novaString)
        }
    }

    suspend fun atualizaValorIntTabela(
        tabela: String, coluna: String, idLinha: Int, novoInteiro: Int
    ) {
        withContext(Dispatchers.IO) {
            dbOperacoes.atualizarValorTabela(tabela, idLinha, coluna, novoInteiro)
        }
    }

    suspend fun contarLinhasTabelaAdicionaisPorProduto(adicionalCodigo: Int): Int {
        return withContext(Dispatchers.IO) {
            dbOperacoes.contarRegistrosComOuSemValorComparativo(
                DBConstantes.TABELA_ADICIONAL,
                DBConstantes.COLUNA_ADICIONAL_CODIGO,
                adicionalCodigo
            )
        }
    }

    suspend fun contarAdicionaisPorIdProdutoGrupoCodigo(idProduto: Int, grupoCodigo: Int): Int {
        return withContext(Dispatchers.IO) {
            dbOperacoes.contarAdicionaisPorIdProdutoGrupoCodigo(idProduto, grupoCodigo)
        }
    }

    suspend fun contarLinhasTabelaAdicionaisPorGrupo(grupoCodigo: Int): Int {
        return withContext(Dispatchers.IO) {
            dbOperacoes.contarRegistrosComOuSemValorComparativo(
                DBConstantes.TABELA_ADICIONAL,
                DBConstantes.COLUNA_ADICIONAL_GRUPO_CODIGO,
                grupoCodigo
            )
        }
    }

    suspend fun inserirProdutoSqlite(
        mesaBalcaoSqlite: MesaBalcaoSqlite,
        comandaSqlite: ComandaSqlite,
        produtoSqlite: ProdutoSqlite
    ): Int {
        return withContext(Dispatchers.IO) {
            val mesaExistente = buscarInteiroTabela(
                DBConstantes.TABELA_MESA_BALCAO,
                DBConstantes.COLUNA_MESA_BALCAO_ID,
            )
            val idMesaBalcao = mesaExistente ?: dbOperacoes.inserirMesaBalcao(mesaBalcaoSqlite)

            if (idMesaBalcao == -1) {
                return@withContext -1
            }

            val comandaExistente = buscarInteiroTabela(
                DBConstantes.TABELA_COMANDA,
                DBConstantes.COLUNA_COMANDA_ID,
            )
            val idComanda = comandaExistente ?: dbOperacoes.inserirComanda(
                ComandaSqlite(
                    id = 0,
                    idMesasBalcao = idMesaBalcao,
                    numero = comandaSqlite.numero,
                    tipo = comandaSqlite.tipo,
                    clienteNome = comandaSqlite.clienteNome,
                    dataHoraAlteracao = comandaSqlite.dataHoraAlteracao,
                    numPessoas = comandaSqlite.numPessoas,
                    observacao = comandaSqlite.observacao,
                    produtos = null
                )
            )

            if (idComanda == -1) {
                return@withContext -1
            }

            val idProduto = dbOperacoes.inserirProduto(
                ProdutoSqlite(
                    id = 0,
                    idComanda = idComanda,
                    codigo = produtoSqlite.codigo,
                    nome = produtoSqlite.nome,
                    qtd = produtoSqlite.qtd,
                    preco = produtoSqlite.preco,
                    observacao = produtoSqlite.observacao,
                    adicionais = null
                )
            )

            return@withContext if (idProduto == -1) -1 else idProduto
        }
    }

    suspend fun inserirItemAdicional(adicionalSqlite: AdicionalSqlite) {
        withContext(Dispatchers.IO) {
            dbOperacoes.inserirItemAdicional(adicionalSqlite)
        }
    }

    suspend fun deletarProdutoPorId(produtoId: Int) {
        withContext(Dispatchers.IO) {
            dbOperacoes.deletarProdutoPorId(produtoId)
        }
    }

    suspend fun atualizaSaboresPizza(produtoPrincipalId: Int,quantidadeSabores: Int) {
        withContext(Dispatchers.IO) {
            dbOperacoes.atualizaSaboresPizza(produtoPrincipalId, quantidadeSabores)
        }
    }

    suspend fun atualizarCabecalhoComanda(comandaId: Int, clienteNome: String, numPessoas: Int) {
        withContext(Dispatchers.IO) {
            dbOperacoes.atualizarCabecalhoComanda(comandaId, clienteNome, numPessoas)
        }
    }

    suspend fun buscarLinhaPorId(tabela: String, colunaId: String, id: Int): Map<String, Any?>? {
        return withContext(Dispatchers.IO) {
            dbOperacoes.buscarLinhaPorId(tabela, colunaId, id)
        }
    }
}