package br.com.vekttor.icomanda.offline.dado.sqlite

import android.annotation.SuppressLint
import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.util.Log
import br.com.vekttor.icomanda.offline.dado.dto.AdicionalSqlite
import br.com.vekttor.icomanda.offline.dado.dto.ComandaSqlite
import br.com.vekttor.icomanda.offline.dado.dto.FormaPagamento
import br.com.vekttor.icomanda.offline.dado.dto.IniciarRes
import br.com.vekttor.icomanda.offline.dado.dto.IntegracaoIntegradora
import br.com.vekttor.icomanda.offline.dado.dto.MesaBalcaoSqlite
import br.com.vekttor.icomanda.offline.dado.dto.ProdutoSqlite
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.toString

@SuppressLint("Range")

class DBOperacoes(context: Context) {

    @PublishedApi
    internal val dbHelper = DBHelper(context)
    private val dbMutex = Mutex()

    fun contarRegistrosComOuSemValorComparativo(
        tabelaNome: String, colunaNome: String? = null, valorComparativo: Any? = null
    ): Int {
        var db: SQLiteDatabase? = null
        var cursor: Cursor? = null
        var count = 0

        try {
            db = dbHelper.readableDatabase
            val countQuery = "SELECT COUNT(*) FROM $tabelaNome WHERE $colunaNome = ?"

            cursor = when (valorComparativo) {
                is String -> db.rawQuery(countQuery, arrayOf(valorComparativo))
                else -> db.rawQuery(countQuery, arrayOf(valorComparativo.toString()))
            }

            if (cursor.moveToFirst()) {
                count = cursor.getInt(0)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            cursor?.close()
            if (podeFecharBanco()) {
                db?.close()
            }
        }

        return count
    }

    fun contarAdicionaisPorIdProdutoGrupoCodigo(idProduto: Int, grupoCodigo: Int): Int {
        var db: SQLiteDatabase? = null
        var cursor: Cursor? = null
        var count = 0

        try {
            db = dbHelper.readableDatabase
            val countQuery = "SELECT COUNT(*) FROM ${DBConstantes.TABELA_ADICIONAL} " +
                    "WHERE ${DBConstantes.COLUNA_ID_PRODUTO} = ? AND " +
                    "${DBConstantes.COLUNA_ADICIONAL_GRUPO_CODIGO} = ?"

            cursor = db.rawQuery(countQuery, arrayOf(idProduto.toString(), grupoCodigo.toString()))

            if (cursor.moveToFirst()) {
                count = cursor.getInt(0)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            cursor?.close()
            if (podeFecharBanco()) {
                db?.close()
            }
        }

        return count
    }

    suspend fun deletarTodosDadosTabelas(tabelasParaApagar: List<String>) {
        withContext(Dispatchers.IO) {
            val db = dbHelper.writableDatabase
            db.beginTransaction()

            try {
                for (tabela in tabelasParaApagar) {
                    try {
                        db.delete(tabela, null, null)
                    } catch (e: Exception) {
                        Log.e("sqlite", "Erro ao deletar a tabela: $tabela", e)
                    }
                }
                db.setTransactionSuccessful()

            } catch (e: Exception) {
                Log.e("sqlite", "Erro durante a transação de deletar tabelas", e)
            } finally {
                db.endTransaction()
                db.close()
            }
        }
    }

    suspend fun deletarLinhaTabelaPorValor(tabela: String, coluna: String, valor: String) {
        withContext(Dispatchers.IO) {
            var db: SQLiteDatabase? = null
            try {
                db = dbHelper.writableDatabase
                db.delete(tabela, "$coluna = ?", arrayOf(valor))
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                if (podeFecharBanco()) {
                    db?.close()
                }
            }
        }
    }

    suspend fun inserirSessao(
        url: String,
        nomeFantasia: String,
        razaoSocial: String,
        cnpj: String,
        token: String,
        usuario: String,
        senha: String,
        androidId: String,
        codigoAtivacao: String
    ) {
        withContext(Dispatchers.IO) {
            var db: SQLiteDatabase? = null
            try {
                db = dbHelper.writableDatabase
                val values = ContentValues().apply {
                    put(DBConstantes.COLUNA_SESSAO_ID, 1)
                    put(DBConstantes.COLUNA_SESSAO_URL, url)
                    put(DBConstantes.COLUNA_SESSAO_NOME_FANTASIA, nomeFantasia)
                    put(DBConstantes.COLUNA_SESSAO_RAZAO_SOCIAL, razaoSocial)
                    put(DBConstantes.COLUNA_SESSAO_CNPJ, cnpj)
                    put(DBConstantes.COLUNA_SESSAO_TOKEN, token)
                    put(DBConstantes.COLUNA_SESSAO_USUARIO, usuario)
                    put(DBConstantes.COLUNA_SESSAO_SENHA, senha)
                    put(DBConstantes.COLUNA_SESSAO_ANDROID_ID, androidId)
                    put(DBConstantes.COLUNA_SESSAO_CODIGO_ATIVACAO, codigoAtivacao)
                }

                db.insert(DBConstantes.TABELA_SESSAO, null, values)
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                if (podeFecharBanco()) {
                    db?.close()
                }
            }
        }
    }

    suspend fun atualizarDadosSessao(
        novaUrl: String? = null,
        novoNomeFantasia: String? = null,
        novoRazaoSocial: String? = null,
        novoCnpj: String? = null,
        novoToken: String? = null,
        novoUsuario: String? = null,
        novaSenha: String? = null,
        androidId: String? = null,
        codigoAtivacao: String? = null
    ) {
        withContext(Dispatchers.IO) {
            var db: SQLiteDatabase? = null
            try {
                val id = 1
                db = dbHelper.writableDatabase
                val values = ContentValues().apply {
                    novaUrl?.let { put(DBConstantes.COLUNA_SESSAO_URL, it) }
                    novoNomeFantasia?.let { put(DBConstantes.COLUNA_SESSAO_NOME_FANTASIA, it) }
                    novoRazaoSocial?.let { put(DBConstantes.COLUNA_SESSAO_RAZAO_SOCIAL, it) }
                    novoCnpj?.let { put(DBConstantes.COLUNA_SESSAO_CNPJ, it) }
                    novoToken?.let { put(DBConstantes.COLUNA_SESSAO_TOKEN, it) }
                    novoUsuario?.let { put(DBConstantes.COLUNA_SESSAO_USUARIO, it) }
                    novaSenha?.let { put(DBConstantes.COLUNA_SESSAO_SENHA, it) }
                    androidId?.let { put(DBConstantes.COLUNA_SESSAO_ANDROID_ID, it) }
                    codigoAtivacao?.let { put(DBConstantes.COLUNA_SESSAO_CODIGO_ATIVACAO, it) }
                }

                db.update(
                    DBConstantes.TABELA_SESSAO,
                    values,
                    "${DBConstantes.COLUNA_SESSAO_ID} = ?",
                    arrayOf(id.toString())
                )
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                if (podeFecharBanco()) {
                    db?.close()
                }
            }
        }
    }

    suspend fun inserirFormasPagamento(formasPagamentos: List<FormaPagamento>) {
        withContext(Dispatchers.IO) {
            var db: SQLiteDatabase? = null
            try {
                db = dbHelper.writableDatabase
                formasPagamentos.forEach { formaPagamento ->
                    val values = ContentValues().apply {
                        put(DBConstantes.COLUNA_FORMAS_PAGAMENTO_ID, formaPagamento.id)
                        put(
                            DBConstantes.COLUNA_FORMAS_PAGAMENTO_CODIGO,
                            formaPagamento.integracaoIntegradora.codigo
                        )
                        put(DBConstantes.COLUNA_FORMAS_PAGAMENTO_NOME, formaPagamento.nome)
                    }
                    db.insert(DBConstantes.TABELA_FORMAS_PAGAMENTO, null, values)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                if (podeFecharBanco()) {
                    db?.close()
                }
            }
        }
    }

    suspend fun inserirMesaBalcao(mesaBalcaoSqlite: MesaBalcaoSqlite): Int {
        return withContext(Dispatchers.IO) {
            var db: SQLiteDatabase? = null
            var cursor: Cursor? = null
            var idMesaBalcao: Long = -1L
            try {
                db = dbHelper.writableDatabase
                cursor = db.query(
                    DBConstantes.TABELA_MESA_BALCAO,
                    arrayOf(DBConstantes.COLUNA_MESA_BALCAO_ID),
                    "${DBConstantes.COLUNA_MESA_BALCAO_NUMERO} = ? AND " +
                            "${DBConstantes.COLUNA_MESA_BALCAO_SEQUENCIA} = ?",
                    arrayOf(
                        mesaBalcaoSqlite.numero.toString(),
                        mesaBalcaoSqlite.sequencia.toString()
                    ),
                    null, null, null
                )

                if (cursor.moveToFirst()) {
                    idMesaBalcao =
                        cursor.getLong(cursor.getColumnIndexOrThrow(DBConstantes.COLUNA_MESA_BALCAO_ID))
                } else {
                    val valoresMesaBalcao = ContentValues().apply {
                        put(DBConstantes.COLUNA_MESA_BALCAO_NUMERO, mesaBalcaoSqlite.numero)
                        put(DBConstantes.COLUNA_MESA_BALCAO_SEQUENCIA, mesaBalcaoSqlite.sequencia)
                    }

                    idMesaBalcao = db.insert(
                        DBConstantes.TABELA_MESA_BALCAO, null, valoresMesaBalcao
                    )
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                cursor?.close()
                if (podeFecharBanco()) {
                    db?.close()
                }
            }

            if (idMesaBalcao != -1L) idMesaBalcao.toInt() else -1
        }
    }

    suspend fun inserirComanda(comandaSqlite: ComandaSqlite): Int {
        return withContext(Dispatchers.IO) {
            var db: SQLiteDatabase? = null
            var cursor: Cursor? = null
            var idComanda: Long = -1L
            try {
                db = dbHelper.writableDatabase
                cursor = db.query(
                    DBConstantes.TABELA_COMANDA,
                    arrayOf(DBConstantes.COLUNA_COMANDA_ID),
                    "${DBConstantes.COLUNA_ID_MESA_BALCAO} = ? AND " +
                            "${DBConstantes.COLUNA_COMANDA_NUMERO} = ?",
                    arrayOf(
                        comandaSqlite.idMesasBalcao.toString(),
                        comandaSqlite.numero.toString()
                    ),
                    null, null, null
                )

                if (cursor.moveToFirst()) {
                    idComanda = cursor.getLong(
                        cursor.getColumnIndexOrThrow(DBConstantes.COLUNA_COMANDA_ID)
                    )
                } else {
                    val valoresComanda = ContentValues().apply {
                        put(DBConstantes.COLUNA_ID_MESA_BALCAO, comandaSqlite.idMesasBalcao)
                        put(DBConstantes.COLUNA_COMANDA_NUMERO, comandaSqlite.numero)
                        put(DBConstantes.COLUNA_COMANDA_TIPO, comandaSqlite.tipo)
                        put(DBConstantes.COLUNA_COMANDA_CLIENTE_NOME, comandaSqlite.clienteNome)
                        put(
                            DBConstantes.COLUNA_COMANDA_DATA_HORA_ALTERACAO,
                            comandaSqlite.dataHoraAlteracao
                        )
                        put(DBConstantes.COLUNA_COMANDA_NUMERO_PESSOAS, comandaSqlite.numPessoas)
                        put(DBConstantes.COLUNA_COMANDA_OBSERVACAO, comandaSqlite.observacao)
                    }

                    idComanda = db.insert(
                        DBConstantes.TABELA_COMANDA, null, valoresComanda
                    )
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                cursor?.close()
                if (podeFecharBanco()) {
                    db?.close()
                }
            }

            if (idComanda != -1L) idComanda.toInt() else -1
        }
    }

    suspend fun inserirProduto(produtoSqlite: ProdutoSqlite): Int {
        return withContext(Dispatchers.IO) {
            var db: SQLiteDatabase? = null
            var idProduto: Long = -1L
            try {
                db = dbHelper.writableDatabase

                val valoresProduto = ContentValues().apply {
                    put(DBConstantes.COLUNA_ID_COMANDA, produtoSqlite.idComanda)
                    put(DBConstantes.COLUNA_PRODUTO_CODIGO, produtoSqlite.codigo)
                    put(DBConstantes.COLUNA_PRODUTO_NOME, produtoSqlite.nome)
                    put(DBConstantes.COLUNA_PRODUTO_QTD, produtoSqlite.qtd)
                    put(DBConstantes.COLUNA_PRODUTO_PRECO, produtoSqlite.preco)
                    put(DBConstantes.COLUNA_PRODUTO_OBSERVACAO, produtoSqlite.observacao)
                }

                idProduto = db.insert(
                    DBConstantes.TABELA_PRODUTO, null, valoresProduto
                )
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                if (podeFecharBanco()) {
                    db?.close()
                }
            }

            if (idProduto != -1L) idProduto.toInt() else -1
        }
    }


    suspend fun inserirItemAdicional(adicionalSqlite: AdicionalSqlite) {
        withContext(Dispatchers.IO) {
            var db: SQLiteDatabase? = null
            try {
                db = dbHelper.writableDatabase
                val valoresAdicional = ContentValues().apply {
                    put(DBConstantes.COLUNA_ADICIONAL_ID, adicionalSqlite.id)
                    put(DBConstantes.COLUNA_ID_PRODUTO, adicionalSqlite.idProduto)
                    put(DBConstantes.COLUNA_ADICIONAL_GRUPO_CODIGO, adicionalSqlite.grupoCodigo)
                    put(DBConstantes.COLUNA_ADICIONAL_CODIGO, adicionalSqlite.codigo)
                    put(DBConstantes.COLUNA_ADICIONAL_NOME, adicionalSqlite.nome)
                    put(DBConstantes.COLUNA_ADICIONAL_QTD, adicionalSqlite.qtd)
                    put(DBConstantes.COLUNA_ADICIONAL_PRECO, adicionalSqlite.preco)
                    put(DBConstantes.COLUNA_ADICIONAL_OBSERVACAO, adicionalSqlite.observacao)
                }

                db.insert(DBConstantes.TABELA_ADICIONAL, null, valoresAdicional)
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                if (podeFecharBanco()) {
                    db?.close()
                }
            }
        }
    }

    suspend fun inserirPreferenciasUsuario(tables: Int, groups: Int, products: Int) {
        withContext(Dispatchers.IO) {
            var db: SQLiteDatabase? = null
            try {
                db = dbHelper.writableDatabase

                val values = ContentValues().apply {
                    put(DBConstantes.COLUNA_PREFERENCIAS_USUARIO_ID, 1)
                    put(DBConstantes.COLUNA_PREFERENCIAS_USUARIO_INDICAR_MESAS, tables)
                    put(DBConstantes.COLUNA_PREFERENCIAS_USUARIO_INDICAR_GRUPOS, groups)
                    put(DBConstantes.COLUNA_PREFERENCIAS_USUARIO_INDICAR_PRODUTOS, products)
                }

                db.insert(DBConstantes.TABELA_PREFERENCIAS_USUARIO, null, values)
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                if (podeFecharBanco()) {
                    db?.close()
                }
            }
        }
    }

    suspend fun inserirPreferenciasSistema(iniciarDados: IniciarRes) {
        withContext(Dispatchers.IO) {
            var db: SQLiteDatabase? = null
            try {
                db = dbHelper.writableDatabase

                val values = ContentValues().apply {
                    put(DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_ID, 1)
                    put(
                        DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_CAIXA_ID,
                        iniciarDados.caixa.id
                    )
                    put(
                        DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_COBRAR_TAXA,
                        iniciarDados.caixa.cobrarTax
                    )
                    put(
                        DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_COUVERT,
                        iniciarDados.caixa.couvert
                    )
                    put(
                        DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_MESAS,
                        iniciarDados.caixa.tables
                    )
                    put(
                        DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_TIPO_CAIXA,
                        iniciarDados.caixa.tipoCaixa
                    )
                    put(
                        DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_TIPO_ATENDIMENTO,
                        iniciarDados.caixa.tipoAtendimento
                    )
                    put(
                        DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_BALCAO_TAXA,
                        iniciarDados.configuracao.taxaBalcao
                    )
                    put(
                        DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_PIZZA_MODALIDADE,
                        iniciarDados.configuracao.pizzaModalidade
                    )
                    put(
                        DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_HABILITAR_NFE,
                        iniciarDados.configuracao.habilitarNfe
                    )
                    put(
                        DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_PESSOAS_MESA,
                        iniciarDados.configuracao.exigirPessoasMesa
                    )
                    put(
                        DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_MOSTRAR_VALORES_ZERADOS,
                        iniciarDados.configuracao.mostrarValoresZerados
                    )
                    put(
                        DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_IMPRIMIR_NF,
                        iniciarDados.configuracao.imprimirNF
                    )
                    put(
                        DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_PAGAMENTO_SEM_CAIXA_ABERTO,
                        iniciarDados.configuracao.pagamentoSemCaixaAberto
                    )
                    put(
                        DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_IMPRESSAO_POR_SETOR,
                        iniciarDados.configuracao.impressaoPorSetor
                    )
                    put(
                        DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_FRENTE_CAIXA,
                        iniciarDados.configuracao.moduloFrenteCaixa
                    )
                    put(
                        DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_MODO_ATENDIMENTO,
                        iniciarDados.configuracao.modoAtendimento
                    )
                    put(
                        DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_IMPRESSAO_CONFERENCIA_POR_SETOR,
                        iniciarDados.configuracao.impressaoConferenciaPorSetor
                    )
                    put(
                        DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_AUTORIZA_QUANTIDADE_MESA,
                        iniciarDados.configuracao.autorizaQuantidadeMesa
                    )
                    put(
                        DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_DATA_HORA_ALTERACAO,
                        iniciarDados.configuracao.dataHoraAtual
                    )
                }

                db.insert(DBConstantes.TABELA_PREFERENCIAS_SISTEMA, null, values)
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                if (podeFecharBanco()) {
                    db?.close()
                }
            }
        }
    }

    suspend fun inserirPrePagamentoSqlite(prePagamentoId: Int, comandaNumero: Int) {
        withContext(Dispatchers.IO) {
            var db: SQLiteDatabase? = null
            try {
                db = dbHelper.writableDatabase

                val values = ContentValues().apply {
                    put(DBConstantes.COLUNA_PRE_PAGAMENTO_ID_API, prePagamentoId)
                    put(DBConstantes.COLUNA_PRE_PAGAMENTO_COMANDA_ID, comandaNumero)
                }

                db.insert(DBConstantes.TABELA_PRE_PAGAMENTO, null, values)
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                if (podeFecharBanco()) {
                    db?.close()
                }
            }
        }
    }

    suspend inline fun <reified T> buscarValorTabelaColuna(
        tabela: String, coluna: String, id: Int? = null
    ): T? = withContext(Dispatchers.IO) {
        var db: SQLiteDatabase? = null
        var cursor: Cursor? = null
        return@withContext try {
            db = dbHelper.readableDatabase
            val setId = id ?: 1

            cursor = db.rawQuery(
                "SELECT $coluna FROM $tabela WHERE id = ? LIMIT 1",
                arrayOf(setId.toString())
            )

            if (cursor.moveToFirst()) {
                when (T::class) {
                    String::class -> cursor.getString(0) as T
                    Int::class -> cursor.getInt(0) as T
                    Float::class -> cursor.getFloat(0) as T
                    else -> null
                }
            } else null

        } catch (e: Exception) {
            e.printStackTrace()
            null
        } finally {
            cursor?.close()
            if (podeFecharBanco()) {
                db?.close()
            }
        }
    }

    suspend fun buscarComandaCompleta(): MesaBalcaoSqlite? = withContext(Dispatchers.IO) {
        var db: SQLiteDatabase? = null
        var cursorMesa: Cursor? = null

        return@withContext try {
            db = dbHelper.readableDatabase
            cursorMesa = db.rawQuery("SELECT * FROM ${DBConstantes.TABELA_MESA_BALCAO}", null)

            if (cursorMesa.moveToFirst()) {
                val mesa = MesaBalcaoSqlite(
                    id = cursorMesa.getInt(
                        cursorMesa.getColumnIndexOrThrow(
                            DBConstantes.COLUNA_MESA_BALCAO_ID
                        )
                    ),
                    numero = cursorMesa.getInt(
                        cursorMesa.getColumnIndexOrThrow(
                            DBConstantes.COLUNA_MESA_BALCAO_NUMERO
                        )
                    ),
                    sequencia = cursorMesa.getInt(
                        cursorMesa.getColumnIndexOrThrow(
                            DBConstantes.COLUNA_MESA_BALCAO_SEQUENCIA
                        )
                    ),
                    comandas = buscarComandasPorMesa(
                        cursorMesa.getInt(
                            cursorMesa.getColumnIndexOrThrow(
                                DBConstantes.COLUNA_MESA_BALCAO_ID
                            )
                        )
                    )
                )
                return@withContext mesa
            }
            null
        } catch (e: Exception) {
            e.printStackTrace()
            null
        } finally {
            cursorMesa?.close()
            if (podeFecharBanco()) {
                db?.close()
            }
        }
    }

    fun buscarComandasPorMesa(idMesaBalcao: Int): List<ComandaSqlite> {
        var db: SQLiteDatabase? = null
        var cursorComandas: Cursor? = null
        val comandas = mutableListOf<ComandaSqlite>()

        try {
            db = dbHelper.readableDatabase
            cursorComandas = db.rawQuery(
                "SELECT * FROM ${DBConstantes.TABELA_COMANDA} " +
                        "WHERE ${DBConstantes.COLUNA_ID_MESA_BALCAO} = ?",
                arrayOf(idMesaBalcao.toString())
            )

            if (cursorComandas.moveToFirst()) {
                do {
                    val comanda = ComandaSqlite(
                        id = cursorComandas.getInt(
                            cursorComandas.getColumnIndexOrThrow(DBConstantes.COLUNA_COMANDA_ID)
                        ),
                        idMesasBalcao = cursorComandas.getInt(
                            cursorComandas.getColumnIndexOrThrow(DBConstantes.COLUNA_ID_MESA_BALCAO)
                        ),
                        numero = cursorComandas.getInt(
                            cursorComandas.getColumnIndexOrThrow(DBConstantes.COLUNA_COMANDA_NUMERO)
                        ),
                        tipo = cursorComandas.getString(
                            cursorComandas.getColumnIndexOrThrow(DBConstantes.COLUNA_COMANDA_TIPO)
                        ),
                        clienteNome = cursorComandas.getString(
                            cursorComandas.getColumnIndexOrThrow(
                                DBConstantes.COLUNA_COMANDA_CLIENTE_NOME
                            )
                        ),
                        dataHoraAlteracao = cursorComandas.getString(
                            cursorComandas.getColumnIndexOrThrow(
                                DBConstantes.COLUNA_COMANDA_DATA_HORA_ALTERACAO
                            )
                        ),
                        numPessoas = cursorComandas.getInt(
                            cursorComandas.getColumnIndexOrThrow(
                                DBConstantes.COLUNA_COMANDA_NUMERO_PESSOAS
                            )
                        ),
                        observacao = cursorComandas.getString(
                            cursorComandas.getColumnIndexOrThrow(
                                DBConstantes.COLUNA_COMANDA_OBSERVACAO
                            )
                        ),
                        produtos = buscarProdutosPorComanda(
                            cursorComandas.getInt(
                                cursorComandas.getColumnIndexOrThrow(
                                    DBConstantes.COLUNA_COMANDA_ID
                                )
                            )
                        )
                    )
                    comandas.add(comanda)
                } while (cursorComandas.moveToNext())
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            cursorComandas?.close()
            if (podeFecharBanco()) {
                db?.close()
            }
        }

        return comandas
    }

    fun buscarProdutosPorComanda(idComanda: Int): List<ProdutoSqlite> {
        var db: SQLiteDatabase? = null
        var cursorProdutos: Cursor? = null
        val produtos = mutableListOf<ProdutoSqlite>()

        try {
            db = dbHelper.readableDatabase
            cursorProdutos = db.rawQuery(
                "SELECT * FROM ${DBConstantes.TABELA_PRODUTO} " +
                        "WHERE ${DBConstantes.COLUNA_ID_COMANDA} = ?",
                arrayOf(idComanda.toString())
            )

            if (cursorProdutos.moveToFirst()) {
                do {
                    val produto = ProdutoSqlite(
                        id = cursorProdutos.getInt(
                            cursorProdutos.getColumnIndexOrThrow(DBConstantes.COLUNA_PRODUTO_ID)
                        ),
                        idComanda = cursorProdutos.getInt(
                            cursorProdutos.getColumnIndexOrThrow(DBConstantes.COLUNA_ID_COMANDA)
                        ),
                        codigo = cursorProdutos.getInt(
                            cursorProdutos.getColumnIndexOrThrow(DBConstantes.COLUNA_PRODUTO_CODIGO)
                        ),
                        nome = cursorProdutos.getString(
                            cursorProdutos.getColumnIndexOrThrow(DBConstantes.COLUNA_PRODUTO_NOME)
                        ),
                        qtd = cursorProdutos.getDouble(
                            cursorProdutos.getColumnIndexOrThrow(DBConstantes.COLUNA_PRODUTO_QTD)
                        ),
                        preco = cursorProdutos.getFloat(
                            cursorProdutos.getColumnIndexOrThrow(DBConstantes.COLUNA_PRODUTO_PRECO)
                        ),
                        observacao = cursorProdutos.getString(
                            cursorProdutos.getColumnIndexOrThrow(
                                DBConstantes.COLUNA_PRODUTO_OBSERVACAO
                            )
                        ),
                        adicionais = buscarAdicionaisPorProduto(
                            cursorProdutos.getInt(
                                cursorProdutos.getColumnIndexOrThrow(
                                    DBConstantes.COLUNA_PRODUTO_ID
                                )
                            )
                        )
                    )
                    produtos.add(produto)
                } while (cursorProdutos.moveToNext())
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            cursorProdutos?.close()
            if (podeFecharBanco()) {
                db?.close()
            }
        }

        return produtos
    }

    fun buscarAdicionaisPorProduto(idProduto: Int): List<AdicionalSqlite> {
        var db: SQLiteDatabase? = null
        var cursorAdicionais: Cursor? = null
        val adicionais = mutableListOf<AdicionalSqlite>()

        try {
            db = dbHelper.readableDatabase
            cursorAdicionais = db.rawQuery(
                "SELECT * FROM ${DBConstantes.TABELA_ADICIONAL} " +
                        "WHERE ${DBConstantes.COLUNA_ID_PRODUTO} = ?",
                arrayOf(idProduto.toString())
            )

            if (cursorAdicionais.moveToFirst()) {
                do {
                    val adicional = AdicionalSqlite(
                        id = cursorAdicionais.getInt(
                            cursorAdicionais.getColumnIndexOrThrow(DBConstantes.COLUNA_ADICIONAL_ID)
                        ),
                        idProduto = cursorAdicionais.getInt(
                            cursorAdicionais.getColumnIndexOrThrow(DBConstantes.COLUNA_ID_PRODUTO)
                        ),
                        grupoCodigo = cursorAdicionais.getInt(
                            cursorAdicionais.getColumnIndexOrThrow(
                                DBConstantes.COLUNA_ADICIONAL_GRUPO_CODIGO
                            )
                        ),
                        codigo = cursorAdicionais.getInt(
                            cursorAdicionais.getColumnIndexOrThrow(
                                DBConstantes.COLUNA_ADICIONAL_CODIGO
                            )
                        ),
                        nome = cursorAdicionais.getString(
                            cursorAdicionais.getColumnIndexOrThrow(
                                DBConstantes.COLUNA_ADICIONAL_NOME
                            )
                        ),
                        qtd = cursorAdicionais.getDouble(
                            cursorAdicionais.getColumnIndexOrThrow(
                                DBConstantes.COLUNA_ADICIONAL_QTD
                            )
                        ),
                        preco = cursorAdicionais.getFloat(
                            cursorAdicionais.getColumnIndexOrThrow(
                                DBConstantes.COLUNA_ADICIONAL_PRECO
                            )
                        ),
                        observacao = cursorAdicionais.getString(
                            cursorAdicionais.getColumnIndexOrThrow(
                                DBConstantes.COLUNA_ADICIONAL_OBSERVACAO
                            )
                        )
                    )
                    adicionais.add(adicional)
                } while (cursorAdicionais.moveToNext())
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            cursorAdicionais?.close()
            if (podeFecharBanco()) {
                db?.close()
            }
        }

        return adicionais
    }

    suspend fun buscarProdutosSqlite(): List<ProdutoSqlite> = withContext(Dispatchers.IO) {
        var db: SQLiteDatabase? = null
        var cursor: Cursor? = null
        val data = mutableListOf<ProdutoSqlite>()

        try {
            db = dbHelper.readableDatabase
            cursor = db.rawQuery(
                "SELECT * FROM ${DBConstantes.TABELA_PRODUTO} " +
                        "ORDER BY ${DBConstantes.COLUNA_PRODUTO_ID} DESC", null
            )

            if (cursor.moveToFirst()) {
                do {
                    val id = cursor.getInt(
                        cursor.getColumnIndexOrThrow(DBConstantes.COLUNA_PRODUTO_ID)
                    )
                    val idComanda = cursor.getInt(
                        cursor.getColumnIndexOrThrow(DBConstantes.COLUNA_ID_COMANDA)
                    )
                    val codigo = cursor.getInt(
                        cursor.getColumnIndexOrThrow(DBConstantes.COLUNA_PRODUTO_CODIGO)
                    )
                    val nome = cursor.getString(
                        cursor.getColumnIndexOrThrow(DBConstantes.COLUNA_PRODUTO_NOME)
                    )
                    val qtd = cursor.getDouble(
                        cursor.getColumnIndexOrThrow(DBConstantes.COLUNA_PRODUTO_QTD)
                    )
                    val preco = cursor.getFloat(
                        cursor.getColumnIndexOrThrow(DBConstantes.COLUNA_PRODUTO_PRECO)
                    )
                    val observacao = cursor.getString(
                        cursor.getColumnIndexOrThrow(DBConstantes.COLUNA_PRODUTO_OBSERVACAO)
                    )

                    val item =
                        ProdutoSqlite(id, idComanda, codigo, nome, qtd, preco, observacao, null)
                    data.add(item)
                } while (cursor.moveToNext())
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            cursor?.close()
            if (podeFecharBanco()) {
                db?.close()
            }
        }

        data.toList()
    }

    suspend fun buscarAdicionaisSqlite(): List<AdicionalSqlite> = withContext(Dispatchers.IO) {
        var db: SQLiteDatabase? = null
        var cursor: Cursor? = null
        val data = mutableListOf<AdicionalSqlite>()

        try {
            db = dbHelper.readableDatabase

            if (!db.isOpen) {
                db = dbHelper.writableDatabase
            }

            cursor = db.rawQuery(
                "SELECT * FROM ${DBConstantes.TABELA_ADICIONAL} " +
                        "ORDER BY ${DBConstantes.COLUNA_ADICIONAL_NOME} ASC", null
            )

            if (cursor.moveToFirst()) {
                do {
                    val id = cursor.getInt(
                        cursor.getColumnIndexOrThrow(DBConstantes.COLUNA_ADICIONAL_ID)
                    )
                    val idProduto = cursor.getInt(
                        cursor.getColumnIndexOrThrow(DBConstantes.COLUNA_ID_PRODUTO)
                    )
                    val grupoCodigo = cursor.getInt(
                        cursor.getColumnIndexOrThrow(DBConstantes.COLUNA_ADICIONAL_GRUPO_CODIGO)
                    )
                    val codigo = cursor.getInt(
                        cursor.getColumnIndexOrThrow(DBConstantes.COLUNA_ADICIONAL_CODIGO)
                    )
                    val nome = cursor.getString(
                        cursor.getColumnIndexOrThrow(DBConstantes.COLUNA_ADICIONAL_NOME)
                    )
                    val qtd = cursor.getDouble(
                        cursor.getColumnIndexOrThrow(DBConstantes.COLUNA_ADICIONAL_QTD)
                    )
                    val preco = cursor.getFloat(
                        cursor.getColumnIndexOrThrow(DBConstantes.COLUNA_ADICIONAL_PRECO)
                    )
                    val observacao = cursor.getString(
                        cursor.getColumnIndexOrThrow(DBConstantes.COLUNA_ADICIONAL_OBSERVACAO)
                    )

                    val item = AdicionalSqlite(
                        id, idProduto, grupoCodigo, codigo, nome, qtd, preco, observacao
                    )
                    data.add(item)
                } while (cursor.moveToNext())
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            cursor?.close()
            if (podeFecharBanco()) {
                db?.close()
            }
        }

        data.toList()
    }

    suspend fun buscarFormasPagamento(): List<FormaPagamento> = withContext(Dispatchers.IO) {
        val db: SQLiteDatabase?
        var cursor: Cursor? = null
        val data = mutableListOf<FormaPagamento>()

        try {
            db = dbHelper.readableDatabase
            cursor = db.rawQuery(
                "SELECT * FROM ${DBConstantes.TABELA_FORMAS_PAGAMENTO} " +
                        "ORDER BY ${DBConstantes.COLUNA_FORMAS_PAGAMENTO_ID} ASC", null
            )

            if (cursor.moveToFirst()) {
                do {
                    val id = cursor.getInt(
                        cursor.getColumnIndexOrThrow(DBConstantes.COLUNA_FORMAS_PAGAMENTO_ID)
                    )
                    val codigo = cursor.getString(
                        cursor.getColumnIndexOrThrow(DBConstantes.COLUNA_FORMAS_PAGAMENTO_CODIGO)
                    )
                    val nome = cursor.getString(
                        cursor.getColumnIndexOrThrow(DBConstantes.COLUNA_FORMAS_PAGAMENTO_NOME)
                    )

                    val item =
                        FormaPagamento(
                            id, integracaoIntegradora = IntegracaoIntegradora(codigo), nome = nome
                        )
                    data.add(item)
                } while (cursor.moveToNext())
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            cursor?.close()
        }
        data.toList()
    }

    suspend fun atualizarValorTabela(
        tabelaNome: String, id: Int, colunaNome: String, novoValor: Any
    ) {
        withContext(Dispatchers.IO) {
            var db: SQLiteDatabase? = null
            val valores = ContentValues().apply {
                when (novoValor) {
                    is String -> put(colunaNome, novoValor)
                    is Int -> put(colunaNome, novoValor)
                    is Float -> put(colunaNome, novoValor)
                    else -> throw IllegalArgumentException(
                        "Tipo não suportado: ${novoValor::class.java.name}"
                    )
                }
            }

            val clausuraWhere = "id = ?"
            val argumentoWhere = arrayOf(id.toString())

            try {
                db = dbHelper.writableDatabase
                db.update(tabelaNome, valores, clausuraWhere, argumentoWhere)
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                if (podeFecharBanco()) {
                    db?.close()
                }
            }
        }
    }

    suspend fun atualizaQtdPrecoProdutoSqlite(
        idComandaSqlite: Int, adicionaDecrementa: Boolean, valorPreco: Float
    ) {
        withContext(Dispatchers.IO) {
            var db: SQLiteDatabase? = null
            val operador = if (adicionaDecrementa) "+" else "-"

            try {
                db = dbHelper.writableDatabase
                val sqlUpdateProduto = """
                UPDATE ${DBConstantes.TABELA_PRODUTO}
                SET 
                    ${DBConstantes.COLUNA_PRODUTO_QTD} = 
                    ${DBConstantes.COLUNA_PRODUTO_QTD} $operador 1,
                    ${DBConstantes.COLUNA_PRODUTO_PRECO} = 
                    ${DBConstantes.COLUNA_PRODUTO_PRECO} $operador $valorPreco
                WHERE id = ?
            """.trimIndent()

                db.execSQL(sqlUpdateProduto, arrayOf(idComandaSqlite.toString()))

                val sqlBuscarQtd = """
                SELECT ${DBConstantes.COLUNA_PRODUTO_ID}, ${DBConstantes.COLUNA_PRODUTO_QTD} 
                FROM ${DBConstantes.TABELA_PRODUTO} 
                WHERE id = ?
            """.trimIndent()

                val cursorProduto = db.rawQuery(sqlBuscarQtd, arrayOf(idComandaSqlite.toString()))
                try {
                    if (cursorProduto.moveToFirst()) {
                        val id = cursorProduto.getInt(0)
                        val quantidade =
                            cursorProduto.getInt(1)
                        if (quantidade == 0) {
                            val sqlDelete = """
                            DELETE FROM ${DBConstantes.TABELA_PRODUTO} 
                            WHERE id = ?
                        """.trimIndent()
                            db.execSQL(sqlDelete, arrayOf(idComandaSqlite.toString()))
                        } else {
                            val sqlBuscarAdicionais = """
                            SELECT * FROM ${DBConstantes.TABELA_ADICIONAL} 
                            WHERE ${DBConstantes.COLUNA_ID_PRODUTO} = ?
                        """.trimIndent()
                            val cursorAdicionais =
                                db.rawQuery(sqlBuscarAdicionais, arrayOf(id.toString()))
                            try {
                                if (cursorAdicionais.moveToFirst()) {
                                    val quantidadeAtual = cursorAdicionais.getInt(
                                        cursorAdicionais.getColumnIndexOrThrow(
                                            DBConstantes.COLUNA_ADICIONAL_QTD
                                        )
                                    )
                                    val precoAtual = cursorAdicionais.getFloat(
                                        cursorAdicionais.getColumnIndexOrThrow(
                                            DBConstantes.COLUNA_ADICIONAL_PRECO
                                        )
                                    )

                                    val valorUnitarioAdicional = precoAtual / quantidadeAtual

                                    val sqlUpdateAdicional = """
                                        UPDATE ${DBConstantes.TABELA_ADICIONAL} 
                                        SET 
                                            ${DBConstantes.COLUNA_ADICIONAL_QTD} = 
                                            ${DBConstantes.COLUNA_ADICIONAL_QTD} $operador 1,
                                            ${DBConstantes.COLUNA_ADICIONAL_PRECO} = 
                                            ${DBConstantes.COLUNA_ADICIONAL_PRECO} 
                                            $operador $valorUnitarioAdicional
                                        WHERE ${DBConstantes.COLUNA_ID_PRODUTO} = ?
                                    """.trimIndent()

                                    db.execSQL(sqlUpdateAdicional, arrayOf(id.toString()))
                                }

                            } finally {
                                cursorAdicionais.close()
                            }
                        }
                    }

                } finally {
                    cursorProduto.close()
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                if (podeFecharBanco()) {
                    db?.close()
                }
            }
        }
    }

    suspend fun deletarProdutoPorId(idProdutoSqlite: Int) {
        withContext(Dispatchers.IO) {
            var db: SQLiteDatabase? = null
            try {
                db = dbHelper.writableDatabase
                val sqlDelete = """
                DELETE FROM ${DBConstantes.TABELA_PRODUTO} 
                WHERE id = ?
            """.trimIndent()
                db.execSQL(sqlDelete, arrayOf(idProdutoSqlite))

            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                if (podeFecharBanco()) {
                    db?.close()
                }
            }
        }
    }


    suspend fun removerUltimaLinhaProdutoSqlitePorCodigo(produtoCodigo: Int) {
        withContext(Dispatchers.IO) {
            var db: SQLiteDatabase? = null
            try {
                db = dbHelper.writableDatabase
                val idProduto = buscarUltimoInsertProdutoSqlitePorProdutoCodigo(produtoCodigo)

                if (idProduto != -1) {
                    deletarProdutoPorId(idProduto)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                if (podeFecharBanco()) {
                    db?.close()
                }
            }
        }
    }

    suspend fun buscarUltimoInsertProdutoSqlitePorProdutoCodigo(produtoCodigo: Int): Int =
        withContext(Dispatchers.IO) {
            var db: SQLiteDatabase? = null
            var idProduto = -1
            var cursor: Cursor? = null
            try {
                db = dbHelper.readableDatabase
                cursor = db.rawQuery(
                    "SELECT ${DBConstantes.COLUNA_PRODUTO_ID} FROM " +
                            "${DBConstantes.TABELA_PRODUTO} WHERE " +
                            "${DBConstantes.COLUNA_PRODUTO_CODIGO} = ? " +
                            "ORDER BY ${DBConstantes.COLUNA_PRODUTO_ID} DESC LIMIT 1",
                    arrayOf(produtoCodigo.toString())
                )

                if (cursor.moveToFirst()) {
                    idProduto = cursor.getInt(0)
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                cursor?.close()
                if (podeFecharBanco()) {
                    db?.close()
                }
            }

            return@withContext idProduto
        }

    suspend fun buscarAdicionaisPorProdutoIdSqlite(idProduto: Int): List<AdicionalSqlite> =
        withContext(Dispatchers.IO) {
            val data = mutableListOf<AdicionalSqlite>()

            dbMutex.withLock {
                var db: SQLiteDatabase? = null
                try {
                    db = dbHelper.readableDatabase

                    db.rawQuery(
                        "SELECT * FROM ${DBConstantes.TABELA_ADICIONAL} WHERE ${DBConstantes.COLUNA_ID_PRODUTO} = ?",
                        arrayOf(idProduto.toString())
                    ).use { cursor ->
                        if (cursor.moveToFirst()) {
                            do {
                                val id = cursor.getInt(cursor.getColumnIndexOrThrow(DBConstantes.COLUNA_ADICIONAL_ID))
                                val grupoCodigo = cursor.getInt(cursor.getColumnIndexOrThrow(DBConstantes.COLUNA_ADICIONAL_GRUPO_CODIGO))
                                val codigo = cursor.getInt(cursor.getColumnIndexOrThrow(DBConstantes.COLUNA_ADICIONAL_CODIGO))
                                val nome = cursor.getString(cursor.getColumnIndexOrThrow(DBConstantes.COLUNA_ADICIONAL_NOME))
                                val qtd = cursor.getDouble(cursor.getColumnIndexOrThrow(DBConstantes.COLUNA_ADICIONAL_QTD))
                                val preco = cursor.getFloat(cursor.getColumnIndexOrThrow(DBConstantes.COLUNA_ADICIONAL_PRECO))
                                val observacao = cursor.getString(cursor.getColumnIndexOrThrow(DBConstantes.COLUNA_ADICIONAL_OBSERVACAO))

                                data.add(
                                    AdicionalSqlite(
                                        id,
                                        idProduto,
                                        grupoCodigo,
                                        codigo,
                                        nome,
                                        qtd,
                                        preco,
                                        observacao
                                    )
                                )
                            } while (cursor.moveToNext())
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                } finally {
                    if (podeFecharBanco()) {
                        db?.close()
                    }
                }
            }

            data.toList()
        }


    fun podeFecharBanco(): Boolean {
        return dbHelper.writableDatabase.isOpen
    }

    suspend fun atualizaSaboresPizza(pizzaId: Int, quantidadeSabores: Int) {
        withContext(Dispatchers.IO) {
            var db: SQLiteDatabase? = null
            try {
                db = dbHelper.writableDatabase
                db.beginTransaction()

                if (quantidadeSabores == 0) return@withContext

                val fracao = 1f / quantidadeSabores

                val sqlBuscarAdicionais = """
                SELECT id, ${DBConstantes.COLUNA_ADICIONAL_QTD}, ${DBConstantes.COLUNA_ADICIONAL_PRECO}
                FROM ${DBConstantes.TABELA_ADICIONAL}
                WHERE ${DBConstantes.COLUNA_ID_PRODUTO} = ?
            """.trimIndent()

                val cursor = db.rawQuery(sqlBuscarAdicionais, arrayOf(pizzaId.toString()))

                try {
                    while (cursor.moveToNext()) {
                        val adicionalId = cursor.getInt(cursor.getColumnIndexOrThrow("id"))
                        val qtdAtual = cursor.getInt(cursor.getColumnIndexOrThrow(DBConstantes.COLUNA_ADICIONAL_QTD))
                        val precoAtual = cursor.getFloat(cursor.getColumnIndexOrThrow(DBConstantes.COLUNA_ADICIONAL_PRECO))

                        if (qtdAtual > 0) {
                            val precoUnitario = precoAtual / qtdAtual
                            val novaQtd = fracao
                            val novoPreco = precoUnitario * novaQtd

                            val sqlUpdate = """
                            UPDATE ${DBConstantes.TABELA_ADICIONAL}
                            SET 
                                ${DBConstantes.COLUNA_ADICIONAL_QTD} = ?,
                                ${DBConstantes.COLUNA_ADICIONAL_PRECO} = ?
                            WHERE id = ?
                        """.trimIndent()

                            db.execSQL(
                                sqlUpdate,
                                arrayOf(
                                    novaQtd.toString(),
                                    novoPreco.toString(),
                                    adicionalId.toString()
                                )
                            )
                        }
                    }
                } finally {
                    cursor.close()
                }

                db.setTransactionSuccessful()
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                try {
                    db?.endTransaction()
                    if (podeFecharBanco()) db?.close()
                } catch (_: Exception) {
                }
            }
        }
    }

    fun atualizarCabecalhoComanda(comandaIdInterno: Int = 1, clienteNome: String, numPessoas: Int) {
        val db = dbHelper.writableDatabase
        val valores = ContentValues().apply {
            put("cliente_nome", clienteNome)
            put("num_pessoas", numPessoas)
        }

        db.update(
            DBConstantes.TABELA_COMANDA,
            valores,
            "id = ?",  // Atualizando por ID interno
            arrayOf(comandaIdInterno.toString())
        )
    }
}