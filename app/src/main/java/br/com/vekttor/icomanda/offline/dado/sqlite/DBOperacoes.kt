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

    // Instância do helper para acesso ao banco de dados
    @PublishedApi
    internal val dbHelper = DBHelper(context)

    // Mutex para garantir acesso sincronizado em ambientes concorrentes
    private val dbMutex = Mutex()

    /**
     * Conta o número de registros em uma tabela com ou sem um valor específico de comparação.
     *
     * @param tabelaNome Nome da tabela onde a contagem será feita.
     * @param colunaNome (Opcional) Nome da coluna que será usada na comparação.
     * @param valorComparativo (Opcional) Valor a ser comparado na cláusula WHERE.
     * @return Número de registros que satisfazem a condição (ou total de registros se coluna for nula).
     */
    fun contarRegistrosComOuSemValorComparativo(
        tabelaNome: String, colunaNome: String? = null, valorComparativo: Any? = null
    ): Int {
        var db: SQLiteDatabase? = null
        var cursor: Cursor? = null
        var count = 0

        try {
            db = dbHelper.readableDatabase

            // Monta a query de contagem com filtro
            val countQuery = "SELECT COUNT(*) FROM $tabelaNome WHERE $colunaNome = ?"

            // Executa a query com o valor comparativo, convertendo-o para string se necessário
            cursor = when (valorComparativo) {
                is String -> db.rawQuery(countQuery, arrayOf(valorComparativo))
                else -> db.rawQuery(countQuery, arrayOf(valorComparativo.toString()))
            }

            // Recupera o valor da contagem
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

    /**
     * Conta quantos adicionais existem para um produto específico dentro de um grupo.
     *
     * @param idProduto ID do produto a ser verificado.
     * @param grupoCodigo Código do grupo de adicionais.
     * @return Quantidade de adicionais encontrados.
     */
    fun contarAdicionaisPorIdProdutoGrupoCodigo(idProduto: Int, grupoCodigo: Int): Int {
        var db: SQLiteDatabase? = null
        var cursor: Cursor? = null
        var count = 0

        try {
            db = dbHelper.readableDatabase

            val countQuery = "SELECT COUNT(*) FROM ${DBConstantes.TABELA_ADICIONAL} " +
                    "WHERE ${DBConstantes.COLUNA_ID_PRODUTO} = ? AND " +
                    "${DBConstantes.COLUNA_ADICIONAL_GRUPO_CODIGO} = ?"

            // Executa a query com os parâmetros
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

    /**
     * Deleta todos os registros de múltiplas tabelas fornecidas.
     * Essa operação é feita dentro de uma transação para garantir integridade.
     *
     * @param tabelasParaApagar Lista de nomes de tabelas cujos dados serão apagados.
     */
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

    /**
     * Deleta uma linha específica de uma tabela com base em um valor em uma coluna.
     *
     * @param tabela Nome da tabela.
     * @param coluna Nome da coluna usada para localizar o registro.
     * @param valor Valor correspondente que será usado para deletar a linha.
     */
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

    // Função suspensa para inserir dados de sessão no banco de dados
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
        withContext(Dispatchers.IO) {  // Executa em thread de I/O
            var db: SQLiteDatabase? = null
            try {
                db = dbHelper.writableDatabase  // Abre conexão com banco em modo escrita
                val values = ContentValues().apply {  // Cria mapa de valores para inserção
                    put(DBConstantes.COLUNA_SESSAO_ID, 1)  // ID fixo 1 (só mantém uma sessão)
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

                db.insert(DBConstantes.TABELA_SESSAO, null, values)  // Insere na tabela de sessão
            } catch (e: Exception) {
                e.printStackTrace()  // Loga erro se ocorrer
            } finally {
                if (podeFecharBanco()) {  // Fecha conexão se permitido
                    db?.close()
                }
            }
        }
    }

    // Função suspensa para atualizar dados da sessão existente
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
                val id = 1  // ID fixo 1 (atualiza sempre a mesma sessão)
                db = dbHelper.writableDatabase
                val values = ContentValues().apply {
                    // Usa let para só adicionar valores não nulos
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

                // Atualiza registro com ID 1 na tabela de sessão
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

    // Insere lista de formas de pagamento no banco
    suspend fun inserirFormasPagamento(formasPagamentos: List<FormaPagamento>) {
        withContext(Dispatchers.IO) {
            var db: SQLiteDatabase? = null
            try {
                db = dbHelper.writableDatabase
                formasPagamentos.forEach { formaPagamento ->  // Itera sobre cada forma de pagamento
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

    // Insere mesa/balcão e retorna ID (ou -1 se falhar)
    suspend fun inserirMesaBalcao(mesaBalcaoSqlite: MesaBalcaoSqlite): Int {
        return withContext(Dispatchers.IO) {
            var db: SQLiteDatabase? = null
            var cursor: Cursor? = null
            var idMesaBalcao: Long = -1L
            try {
                db = dbHelper.writableDatabase
                // Verifica se mesa já existe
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

                if (cursor.moveToFirst()) {  // Se existir, pega o ID
                    idMesaBalcao =
                        cursor.getLong(
                            cursor
                                .getColumnIndexOrThrow(DBConstantes.COLUNA_MESA_BALCAO_ID)
                        )
                } else {  // Se não existir, insere nova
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

            if (idMesaBalcao != -1L) idMesaBalcao.toInt() else -1  // Retorna ID ou -1 se falhou
        }
    }

    // Insere comanda e retorna ID (ou -1 se falhar)
    suspend fun inserirComanda(comandaSqlite: ComandaSqlite): Int {
        return withContext(Dispatchers.IO) {
            var db: SQLiteDatabase? = null
            var cursor: Cursor? = null
            var idComanda: Long = -1L
            try {
                db = dbHelper.writableDatabase
                // Verifica se comanda já existe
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

                if (cursor.moveToFirst()) {  // Se existir, pega o ID
                    idComanda = cursor.getLong(
                        cursor.getColumnIndexOrThrow(DBConstantes.COLUNA_COMANDA_ID)
                    )
                } else {  // Se não existir, insere nova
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

            if (idComanda != -1L) idComanda.toInt() else -1  // Retorna ID ou -1 se falhou
        }
    }

    // Insere produto e retorna ID (ou -1 se falhar)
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

            if (idProduto != -1L) idProduto.toInt() else -1  // Retorna ID ou -1 se falhou
        }
    }

    // Insere item adicional (sem retorno)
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

    // Insere preferências do usuário (configurações)
    suspend fun inserirPreferenciasUsuario(tables: Int, groups: Int, products: Int) {
        withContext(Dispatchers.IO) {
            var db: SQLiteDatabase? = null
            try {
                db = dbHelper.writableDatabase

                val values = ContentValues().apply {
                    put(DBConstantes.COLUNA_PREFERENCIAS_USUARIO_ID, 1)  // ID fixo 1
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

    // Insere preferências do sistema (configurações iniciais)
    suspend fun inserirPreferenciasSistema(iniciarDados: IniciarRes) {
        withContext(Dispatchers.IO) {
            var db: SQLiteDatabase? = null
            try {
                db = dbHelper.writableDatabase

                val values = ContentValues().apply {
                    put(DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_ID, 1)  // ID fixo 1
                    // Mapeia todos os campos de configuração do sistema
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

                db.insertWithOnConflict(DBConstantes.TABELA_PREFERENCIAS_SISTEMA, null, values, SQLiteDatabase.CONFLICT_REPLACE)

                val valuesCaixa = ContentValues().apply {
                    put(DBConstantes.COLUNA_PREFERENCIAS_CAIXA_ID, 1)
                    if (iniciarDados.caixa != null) {
                        put(
                            DBConstantes.COLUNA_PREFERENCIAS_CAIXA_CAIXA_ID,
                            iniciarDados.caixa.id
                        )
                        put(
                            DBConstantes.COLUNA_PREFERENCIAS_CAIXA_COBRAR_TAXA,
                            iniciarDados.caixa.cobrarTax
                        )
                        put(
                            DBConstantes.COLUNA_PREFERENCIAS_CAIXA_COUVERT,
                            iniciarDados.caixa.couvert
                        )
                        put(
                            DBConstantes.COLUNA_PREFERENCIAS_CAIXA_MESAS,
                            iniciarDados.caixa.tables
                        )
                        put(
                            DBConstantes.COLUNA_PREFERENCIAS_CAIXA_TIPO_CAIXA,
                            iniciarDados.caixa.tipoCaixa
                        )
                        put(
                            DBConstantes.COLUNA_PREFERENCIAS_CAIXA_TIPO_ATENDIMENTO,
                            iniciarDados.caixa.tipoAtendimento
                        )
                        put(
                            DBConstantes.COLUNA_PREFERENCIAS_CAIXA_TIPO_TURNO,
                            iniciarDados.caixa.tipoTurno
                        )
                        put(
                            DBConstantes.COLUNA_PREFERENCIAS_CAIXA_NUMERO,
                            iniciarDados.caixa.numeroCaixa
                        )
                    } else {
                        put(DBConstantes.COLUNA_PREFERENCIAS_CAIXA_CAIXA_ID, 0)
                        put(DBConstantes.COLUNA_PREFERENCIAS_CAIXA_COBRAR_TAXA, 0)
                        put(DBConstantes.COLUNA_PREFERENCIAS_CAIXA_COUVERT, 0)
                        put(DBConstantes.COLUNA_PREFERENCIAS_CAIXA_MESAS, 0)
                        put(DBConstantes.COLUNA_PREFERENCIAS_CAIXA_TIPO_CAIXA, "")
                        put(
                            DBConstantes.COLUNA_PREFERENCIAS_CAIXA_TIPO_ATENDIMENTO,
                            iniciarDados.usuario.usuarioTipoAtendimento
                        )
                        put(DBConstantes.COLUNA_PREFERENCIAS_CAIXA_TIPO_TURNO, "")
                        put(DBConstantes.COLUNA_PREFERENCIAS_CAIXA_NUMERO, "")
                    }
                }
                db.insertWithOnConflict(DBConstantes.TABELA_PREFERENCIAS_CAIXA, null, valuesCaixa,
                    SQLiteDatabase.CONFLICT_REPLACE)

                val valuesUsuario = ContentValues().apply {
                    put(DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_USUARIO_ID, 1)
                    put(DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_USUARIO_NOME, iniciarDados.usuario.nome)
                    put(DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_USUARIO_PODE_ABRIR_CAIXA, iniciarDados.usuario.podeAbrirCaixa)
                    put(DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_USUARIO_PODE_EDITAR_CAIXA, iniciarDados.usuario.podeEditarCaixa)
                    put(DBConstantes.COLUNA_PREFERENCIAS_SISTEMA_USUARIO_TIPO_ATENDIMENTO, iniciarDados.usuario.usuarioTipoAtendimento)
                }

                db.insertWithOnConflict(DBConstantes.TABELA_PREFERENCIAS_SISTEMA_USUARIO, null, valuesUsuario,
                    SQLiteDatabase.CONFLICT_REPLACE)
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                if (podeFecharBanco()) {
                    db?.close()
                }
            }
        }
    }

    // Função suspensa para inserir um pré-pagamento no banco de dados
    suspend fun inserirPrePagamentoSqlite(prePagamentoId: Int, comandaNumero: Int, adiantamento: Int) {
        withContext(Dispatchers.IO) {  // Executa em thread de I/O
            var db: SQLiteDatabase? = null
            try {
                db = dbHelper.writableDatabase  // Abre conexão com banco em modo escrita

                val values = ContentValues().apply {  // Cria mapa de valores para inserção
                    put(DBConstantes.COLUNA_PRE_PAGAMENTO_ID, 1)
                    put(DBConstantes.COLUNA_PRE_PAGAMENTO_ID_API, prePagamentoId)
                    put(DBConstantes.COLUNA_PRE_PAGAMENTO_COMANDA_ID, comandaNumero)
                    put(DBConstantes.COLUNA_PRE_PAGAMENTO_ADIANTAMENTO, adiantamento)
                }

                db.insert(DBConstantes.TABELA_PRE_PAGAMENTO, null, values)  // Insere na tabela de pré-pagamentos
            } catch (e: Exception) {
                e.printStackTrace()  // Loga erro se ocorrer
            } finally {
                if (podeFecharBanco()) {  // Fecha conexão se permitido
                    db?.close()
                }
            }
        }
    }

    // Função genérica suspensa para buscar um valor específico de uma tabela
    suspend inline fun <reified T> buscarValorTabelaColuna(
        tabela: String,  // Nome da tabela
        coluna: String,  // Nome da coluna
        id: Int? = null  // ID do registro (default = 1)
    ): T? = withContext(Dispatchers.IO) {
        var db: SQLiteDatabase? = null
        var cursor: Cursor? = null
        return@withContext try {
            db = dbHelper.readableDatabase  // Abre conexão em modo leitura
            val setId = id ?: 1  // Usa ID 1 se não for informado

            // Executa query para buscar o valor específico
            cursor = db.rawQuery(
                "SELECT $coluna FROM $tabela WHERE id = ? LIMIT 1",
                arrayOf(setId.toString())
            )

            if (cursor.moveToFirst()) {  // Se encontrou resultado
                // Converte o valor para o tipo genérico esperado
                when (T::class) {
                    String::class -> cursor.getString(0) as T
                    Int::class -> cursor.getInt(0) as T
                    Float::class -> cursor.getFloat(0) as T
                    else -> null  // Retorna null para tipos não suportados
                }
            } else null  // Retorna null se não encontrou resultados

        } catch (e: Exception) {
            e.printStackTrace()
            null  // Retorna null em caso de erro
        } finally {
            cursor?.close()  // Fecha cursor
            if (podeFecharBanco()) {  // Fecha conexão se permitido
                db?.close()
            }
        }
    }

    // Função suspensa para buscar uma mesa/balcão com todas suas comandas
    suspend fun buscarComandaCompleta(): MesaBalcaoSqlite? = withContext(Dispatchers.IO) {
        var db: SQLiteDatabase? = null
        var cursorMesa: Cursor? = null

        return@withContext try {
            db = dbHelper.readableDatabase
            // Busca todas as mesas/balcões
            cursorMesa = db.rawQuery("SELECT * FROM ${DBConstantes.TABELA_MESA_BALCAO}", null)

            if (cursorMesa.moveToFirst()) {  // Se encontrou mesas
                val mesa = MesaBalcaoSqlite(
                    id = cursorMesa.getInt(
                        cursorMesa.getColumnIndexOrThrow(DBConstantes.COLUNA_MESA_BALCAO_ID)
                    ),
                    numero = cursorMesa.getInt(
                        cursorMesa.getColumnIndexOrThrow(DBConstantes.COLUNA_MESA_BALCAO_NUMERO)
                    ),
                    sequencia = cursorMesa.getInt(
                        cursorMesa.getColumnIndexOrThrow(DBConstantes.COLUNA_MESA_BALCAO_SEQUENCIA)
                    ),
                    // Busca comandas associadas a esta mesa
                    comandas = buscarComandasPorMesa(
                        cursorMesa.getInt(
                            cursorMesa.getColumnIndexOrThrow(DBConstantes.COLUNA_MESA_BALCAO_ID)
                        )
                    )
                )
                return@withContext mesa  // Retorna a mesa com comandas
            }
            null  // Retorna null se não encontrou mesas
        } catch (e: Exception) {
            e.printStackTrace()
            null  // Retorna null em caso de erro
        } finally {
            cursorMesa?.close()  // Fecha cursor
            if (podeFecharBanco()) {  // Fecha conexão se permitido
                db?.close()
            }
        }
    }

    // Função para buscar comandas associadas a uma mesa específica
    fun buscarComandasPorMesa(idMesaBalcao: Int): List<ComandaSqlite> {
        var db: SQLiteDatabase? = null
        var cursorComandas: Cursor? = null
        val comandas = mutableListOf<ComandaSqlite>()  // Lista para armazenar comandas

        try {
            db = dbHelper.readableDatabase
            // Busca comandas filtradas pelo ID da mesa
            cursorComandas = db.rawQuery(
                "SELECT * FROM ${DBConstantes.TABELA_COMANDA} " +
                        "WHERE ${DBConstantes.COLUNA_ID_MESA_BALCAO} = ?",
                arrayOf(idMesaBalcao.toString())
            )

            if (cursorComandas.moveToFirst()) {  // Se encontrou comandas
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
                            cursorComandas
                                .getColumnIndexOrThrow(DBConstantes.COLUNA_COMANDA_CLIENTE_NOME)
                        ),
                        dataHoraAlteracao = cursorComandas.getString(
                            cursorComandas
                                .getColumnIndexOrThrow(
                                    DBConstantes
                                        .COLUNA_COMANDA_DATA_HORA_ALTERACAO
                                )
                        ),
                        numPessoas = cursorComandas.getInt(
                            cursorComandas
                                .getColumnIndexOrThrow(DBConstantes.COLUNA_COMANDA_NUMERO_PESSOAS)
                        ),
                        observacao = cursorComandas.getString(
                            cursorComandas
                                .getColumnIndexOrThrow(DBConstantes.COLUNA_COMANDA_OBSERVACAO)
                        ),
                        // Busca produtos associados a esta comanda
                        produtos = buscarProdutosPorComanda(
                            cursorComandas.getInt(
                                cursorComandas.getColumnIndexOrThrow(DBConstantes.COLUNA_COMANDA_ID)
                            )
                        )
                    )
                    comandas.add(comanda)  // Adiciona comanda à lista
                } while (cursorComandas.moveToNext())  // Processa todas as comandas
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            cursorComandas?.close()  // Fecha cursor
            if (podeFecharBanco()) {  // Fecha conexão se permitido
                db?.close()
            }
        }

        return comandas  // Retorna lista de comandas
    }

    // Função para buscar produtos associados a uma comanda específica
    fun buscarProdutosPorComanda(idComanda: Int): List<ProdutoSqlite> {
        var db: SQLiteDatabase? = null
        var cursorProdutos: Cursor? = null
        val produtos = mutableListOf<ProdutoSqlite>()  // Lista para armazenar produtos

        try {
            db = dbHelper.readableDatabase
            // Busca produtos filtrados pelo ID da comanda
            cursorProdutos = db.rawQuery(
                "SELECT * FROM ${DBConstantes.TABELA_PRODUTO} " +
                        "WHERE ${DBConstantes.COLUNA_ID_COMANDA} = ?",
                arrayOf(idComanda.toString())
            )

            if (cursorProdutos.moveToFirst()) {  // Se encontrou produtos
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
                            cursorProdutos
                                .getColumnIndexOrThrow(DBConstantes.COLUNA_PRODUTO_OBSERVACAO)
                        ),
                        // Busca adicionais associados a este produto
                        adicionais = buscarAdicionaisPorProduto(
                            cursorProdutos.getInt(
                                cursorProdutos.getColumnIndexOrThrow(DBConstantes.COLUNA_PRODUTO_ID)
                            )
                        )
                    )
                    produtos.add(produto)  // Adiciona produto à lista
                } while (cursorProdutos.moveToNext())  // Processa todos os produtos
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            cursorProdutos?.close()  // Fecha cursor
            if (podeFecharBanco()) {  // Fecha conexão se permitido
                db?.close()
            }
        }

        return produtos  // Retorna lista de produtos
    }

    // Função para buscar adicionais associados a um produto específico
    fun buscarAdicionaisPorProduto(idProduto: Int): List<AdicionalSqlite> {
        var db: SQLiteDatabase? = null
        var cursorAdicionais: Cursor? = null
        val adicionais = mutableListOf<AdicionalSqlite>()  // Lista para armazenar os adicionais

        try {
            db = dbHelper.readableDatabase  // Abre conexão em modo leitura

            // Query para buscar adicionais filtrados pelo ID do produto
            cursorAdicionais = db.rawQuery(
                "SELECT * FROM ${DBConstantes.TABELA_ADICIONAL} " +
                        "WHERE ${DBConstantes.COLUNA_ID_PRODUTO} = ?",
                arrayOf(idProduto.toString())
            )

            if (cursorAdicionais.moveToFirst()) {  // Se encontrou adicionais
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
                                DBConstantes
                                    .COLUNA_ADICIONAL_GRUPO_CODIGO
                            )
                        ),
                        codigo = cursorAdicionais.getInt(
                            cursorAdicionais.getColumnIndexOrThrow(
                                DBConstantes
                                    .COLUNA_ADICIONAL_CODIGO
                            )
                        ),
                        nome = cursorAdicionais.getString(
                            cursorAdicionais.getColumnIndexOrThrow(
                                DBConstantes
                                    .COLUNA_ADICIONAL_NOME
                            )
                        ),
                        qtd = cursorAdicionais.getDouble(
                            cursorAdicionais.getColumnIndexOrThrow(DBConstantes.COLUNA_ADICIONAL_QTD)
                        ),
                        preco = cursorAdicionais.getFloat(
                            cursorAdicionais.getColumnIndexOrThrow(
                                DBConstantes
                                    .COLUNA_ADICIONAL_PRECO
                            )
                        ),
                        observacao = cursorAdicionais.getString(
                            cursorAdicionais.getColumnIndexOrThrow(
                                DBConstantes
                                    .COLUNA_ADICIONAL_OBSERVACAO
                            )
                        )
                    )
                    adicionais.add(adicional)  // Adiciona à lista
                } while (cursorAdicionais.moveToNext())  // Processa todos os adicionais
            }
        } catch (e: Exception) {
            e.printStackTrace()  // Loga erros
        } finally {
            cursorAdicionais?.close()  // Fecha cursor
            if (podeFecharBanco()) {  // Fecha conexão se permitido
                db?.close()
            }
        }

        return adicionais  // Retorna lista de adicionais
    }

    // Função suspensa para buscar todos os produtos ordenados por ID (decrescente)
    suspend fun buscarProdutosSqlite(): List<ProdutoSqlite> = withContext(Dispatchers.IO) {
        var db: SQLiteDatabase? = null
        var cursor: Cursor? = null
        val data = mutableListOf<ProdutoSqlite>()  // Lista para produtos

        try {
            db = dbHelper.readableDatabase
            // Query para buscar produtos ordenados por ID decrescente
            cursor = db.rawQuery(
                "SELECT * FROM ${DBConstantes.TABELA_PRODUTO} " +
                        "ORDER BY ${DBConstantes.COLUNA_PRODUTO_ID} DESC", null
            )

            if (cursor.moveToFirst()) {  // Se encontrou produtos
                do {
                    // Extrai todos os campos do produto
                    val id =
                        cursor.getInt(cursor.getColumnIndexOrThrow(DBConstantes.COLUNA_PRODUTO_ID))
                    val idComanda =
                        cursor.getInt(cursor.getColumnIndexOrThrow(DBConstantes.COLUNA_ID_COMANDA))
                    val codigo =
                        cursor.getInt(
                            cursor.getColumnIndexOrThrow(
                                DBConstantes
                                    .COLUNA_PRODUTO_CODIGO
                            )
                        )
                    val nome =
                        cursor.getString(
                            cursor.getColumnIndexOrThrow(
                                DBConstantes
                                    .COLUNA_PRODUTO_NOME
                            )
                        )
                    val qtd =
                        cursor.getDouble(
                            cursor.getColumnIndexOrThrow(
                                DBConstantes
                                    .COLUNA_PRODUTO_QTD
                            )
                        )
                    val preco =
                        cursor.getFloat(
                            cursor.getColumnIndexOrThrow(
                                DBConstantes
                                    .COLUNA_PRODUTO_PRECO
                            )
                        )
                    val observacao =
                        cursor.getString(
                            cursor.getColumnIndexOrThrow(
                                DBConstantes
                                    .COLUNA_PRODUTO_OBSERVACAO
                            )
                        )

                    // Cria objeto ProdutoSqlite (sem adicionais para otimização)
                    val item =
                        ProdutoSqlite(id, idComanda, codigo, nome, qtd, preco, observacao, null)
                    data.add(item)
                } while (cursor.moveToNext())  // Processa todos os produtos
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            cursor?.close()
            if (podeFecharBanco()) {
                db?.close()
            }
        }

        data.toList()  // Retorna lista imutável
    }

    // Função suspensa para buscar todos os adicionais ordenados por nome (ascendente)
    suspend fun buscarAdicionaisSqlite(): List<AdicionalSqlite> = withContext(Dispatchers.IO) {
        var db: SQLiteDatabase? = null
        var cursor: Cursor? = null
        val data = mutableListOf<AdicionalSqlite>()  // Lista para adicionais

        try {
            db = dbHelper.readableDatabase

            // Se banco não estiver aberto, abre em modo escrita (fallback)
            if (!db.isOpen) {
                db = dbHelper.writableDatabase
            }

            // Query para buscar adicionais ordenados por nome
            cursor = db.rawQuery(
                "SELECT * FROM ${DBConstantes.TABELA_ADICIONAL} " +
                        "ORDER BY ${DBConstantes.COLUNA_ADICIONAL_NOME} ASC", null
            )

            if (cursor.moveToFirst()) {  // Se encontrou adicionais
                do {
                    // Extrai todos os campos do adicional
                    val id =
                        cursor.getInt(
                            cursor.getColumnIndexOrThrow(
                                DBConstantes
                                    .COLUNA_ADICIONAL_ID
                            )
                        )
                    val idProduto =
                        cursor.getInt(cursor.getColumnIndexOrThrow(DBConstantes.COLUNA_ID_PRODUTO))
                    val grupoCodigo =
                        cursor.getInt(
                            cursor.getColumnIndexOrThrow(
                                DBConstantes
                                    .COLUNA_ADICIONAL_GRUPO_CODIGO
                            )
                        )
                    val codigo =
                        cursor.getInt(
                            cursor.getColumnIndexOrThrow(
                                DBConstantes
                                    .COLUNA_ADICIONAL_CODIGO
                            )
                        )
                    val nome =
                        cursor.getString(
                            cursor.getColumnIndexOrThrow(
                                DBConstantes
                                    .COLUNA_ADICIONAL_NOME
                            )
                        )
                    val qtd =
                        cursor.getDouble(
                            cursor.getColumnIndexOrThrow(
                                DBConstantes
                                    .COLUNA_ADICIONAL_QTD
                            )
                        )
                    val preco =
                        cursor.getFloat(
                            cursor.getColumnIndexOrThrow(
                                DBConstantes
                                    .COLUNA_ADICIONAL_PRECO
                            )
                        )
                    val observacao =
                        cursor.getString(
                            cursor.getColumnIndexOrThrow(
                                DBConstantes
                                    .COLUNA_ADICIONAL_OBSERVACAO
                            )
                        )

                    // Cria objeto AdicionalSqlite
                    val item = AdicionalSqlite(
                        id,
                        idProduto,
                        grupoCodigo,
                        codigo,
                        nome,
                        qtd,
                        preco,
                        observacao
                    )
                    data.add(item)
                } while (cursor.moveToNext())  // Processa todos os adicionais
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            cursor?.close()
            if (podeFecharBanco()) {
                db?.close()
            }
        }

        data.toList()  // Retorna lista imutável
    }

    // Função suspensa para buscar todas as formas de pagamento ordenadas por ID
    suspend fun buscarFormasPagamento(): List<FormaPagamento> = withContext(Dispatchers.IO) {
        val db: SQLiteDatabase?
        var cursor: Cursor? = null
        val data = mutableListOf<FormaPagamento>()  // Lista para formas de pagamento

        try {
            db = dbHelper.readableDatabase
            // Query para buscar formas de pagamento ordenadas por ID
            cursor = db.rawQuery(
                "SELECT * FROM ${DBConstantes.TABELA_FORMAS_PAGAMENTO} " +
                        "ORDER BY ${DBConstantes.COLUNA_FORMAS_PAGAMENTO_ID} ASC", null
            )

            if (cursor.moveToFirst()) {  // Se encontrou formas de pagamento
                do {
                    // Extrai campos da forma de pagamento
                    val id =
                        cursor.getInt(
                            cursor.getColumnIndexOrThrow(
                                DBConstantes
                                    .COLUNA_FORMAS_PAGAMENTO_ID
                            )
                        )
                    val codigo =
                        cursor.getString(
                            cursor.getColumnIndexOrThrow(
                                DBConstantes
                                    .COLUNA_FORMAS_PAGAMENTO_CODIGO
                            )
                        )
                    val nome =
                        cursor.getString(
                            cursor.getColumnIndexOrThrow(
                                DBConstantes
                                    .COLUNA_FORMAS_PAGAMENTO_NOME
                            )
                        )

                    // Cria objeto FormaPagamento com integração
                    val item = FormaPagamento(
                        id,
                        integracaoIntegradora = IntegracaoIntegradora(codigo),
                        nome = nome
                    )
                    data.add(item)
                } while (cursor.moveToNext())  // Processa todas as formas
            }
        } catch (e: Exception) {
            e.printStackTrace()
        } finally {
            cursor?.close()  // Observação: conexão não é fechada aqui (pode ser intencional)
        }
        data.toList()  // Retorna lista imutável
    }

    // Função suspensa para atualizar um valor específico em qualquer tabela
    suspend fun atualizarValorTabela(
        tabelaNome: String,  // Nome da tabela
        id: Int,             // ID do registro
        colunaNome: String,  // Nome da coluna
        novoValor: Any       // Novo valor (suporta String, Int, Float)
    ) {
        withContext(Dispatchers.IO) {
            var db: SQLiteDatabase? = null
            val valores = ContentValues().apply {
                // Adiciona valor de acordo com o tipo
                when (novoValor) {
                    is String -> put(colunaNome, novoValor)
                    is Int -> put(colunaNome, novoValor)
                    is Float -> put(colunaNome, novoValor)
                    else -> throw IllegalArgumentException("Tipo não suportado: ${novoValor::class.java.name}")
                }
            }

            // Configura cláusula WHERE para atualizar registro específico
            val clausuraWhere = "id = ?"
            val argumentoWhere = arrayOf(id.toString())

            try {
                db = dbHelper.writableDatabase  // Abre em modo escrita
                db.update(
                    tabelaNome,
                    valores,
                    clausuraWhere,
                    argumentoWhere
                )  // Executa atualização
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                if (podeFecharBanco()) {
                    db?.close()  // Fecha conexão
                }
            }
        }
    }

    // Função suspensa para atualizar quantidade e preço de um produto
    suspend fun atualizaQtdPrecoProdutoSqlite(
        idComandaSqlite: Int,  // ID do produto a ser atualizado
        adicionaDecrementa: Boolean,  // true para incrementar, false para decrementar
        valorPreco: Float  // Valor unitário do produto
    ) {
        withContext(Dispatchers.IO) {
            var db: SQLiteDatabase? = null
            val operador = if (adicionaDecrementa) "+" else "-"  // Define operador matemático

            try {
                db = dbHelper.writableDatabase

                // 1. Atualiza quantidade e preço do produto principal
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

                // 2. Verifica se precisa remover o produto (quantidade zerada)
                val sqlBuscarQtd = """
                SELECT ${DBConstantes.COLUNA_PRODUTO_ID}, ${DBConstantes.COLUNA_PRODUTO_QTD} 
                FROM ${DBConstantes.TABELA_PRODUTO} 
                WHERE id = ?
            """.trimIndent()

                val cursorProduto = db.rawQuery(sqlBuscarQtd, arrayOf(idComandaSqlite.toString()))
                try {
                    if (cursorProduto.moveToFirst()) {
                        val id = cursorProduto.getInt(0)
                        val quantidade = cursorProduto.getInt(1)

                        if (quantidade == 0) {
                            // Remove produto se quantidade chegar a zero
                            val sqlDelete = """
                            DELETE FROM ${DBConstantes.TABELA_PRODUTO} 
                            WHERE id = ?
                        """.trimIndent()
                            db.execSQL(sqlDelete, arrayOf(idComandaSqlite.toString()))
                        } else {
                            // 3. Atualiza adicionais relacionados (para pizzas, por exemplo)
                            val sqlBuscarAdicionais = """
                            SELECT * FROM ${DBConstantes.TABELA_ADICIONAL} 
                            WHERE ${DBConstantes.COLUNA_ID_PRODUTO} = ?
                        """.trimIndent()
                            val cursorAdicionais = db.rawQuery(
                                sqlBuscarAdicionais, arrayOf(id.toString())
                            )
                            try {
                                if (cursorAdicionais.moveToFirst()) {
                                    val quantidadeAtual = cursorAdicionais.getInt(
                                        cursorAdicionais.getColumnIndexOrThrow(
                                            DBConstantes
                                                .COLUNA_ADICIONAL_QTD
                                        )
                                    )
                                    val precoAtual = cursorAdicionais.getFloat(
                                        cursorAdicionais.getColumnIndexOrThrow(
                                            DBConstantes
                                                .COLUNA_ADICIONAL_PRECO
                                        )
                                    )

                                    // Calcula valor unitário do adicional
                                    val valorUnitarioAdicional = precoAtual / quantidadeAtual

                                    // Atualiza adicional com mesma lógica do produto principal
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

    // Função suspensa para deletar produto por ID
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

    // Função suspensa para remover o último produto inserido com determinado código
    suspend fun removerUltimaLinhaProdutoSqlitePorCodigo(produtoCodigo: Int) {
        withContext(Dispatchers.IO) {
            var db: SQLiteDatabase? = null
            try {
                db = dbHelper.writableDatabase
                // Busca ID do último produto com este código
                val idProduto = buscarUltimoInsertProdutoSqlitePorProdutoCodigo(produtoCodigo)

                if (idProduto != -1) {
                    deletarProdutoPorId(idProduto)  // Remove se encontrado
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

    // Função suspensa para buscar o ID do último produto inserido com determinado código
    suspend fun buscarUltimoInsertProdutoSqlitePorProdutoCodigo(produtoCodigo: Int): Int =
        withContext(Dispatchers.IO) {
            var db: SQLiteDatabase? = null
            var idProduto = -1  // Valor padrão se não encontrar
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
                    idProduto = cursor.getInt(0)  // Pega o ID do último registro
                }
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                cursor?.close()
                if (podeFecharBanco()) {
                    db?.close()
                }
            }

            return@withContext idProduto  // Retorna o ID encontrado ou -1
        }

    // Função suspensa para buscar adicionais de um produto específico (com mutex para thread safety)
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


    // Função suspensa para atualizar sabores de pizza (distribui valores proporcionalmente)
    suspend fun atualizaSaboresPizza(pizzaId: Int, quantidadeSabores: Int) {
        withContext(Dispatchers.IO) {
            var db: SQLiteDatabase? = null
            try {
                db = dbHelper.writableDatabase
                db.beginTransaction()  // Inicia transação para operações atômicas

                if (quantidadeSabores == 0) return@withContext

                val fracao = 1f / quantidadeSabores  // Calcula fração para cada sabor

                // Busca todos os adicionais (sabores) da pizza
                val sqlBuscarAdicionais = """
                SELECT id, ${DBConstantes.COLUNA_ADICIONAL_QTD}, ${
                    DBConstantes
                        .COLUNA_ADICIONAL_PRECO
                }
                FROM ${DBConstantes.TABELA_ADICIONAL}
                WHERE ${DBConstantes.COLUNA_ID_PRODUTO} = ?
            """.trimIndent()

                val cursor = db.rawQuery(sqlBuscarAdicionais, arrayOf(pizzaId.toString()))

                try {
                    while (cursor.moveToNext()) {
                        val adicionalId = cursor.getInt(cursor.getColumnIndexOrThrow("id"))
                        val qtdAtual = cursor.getInt(
                            cursor.getColumnIndexOrThrow(
                                DBConstantes
                                    .COLUNA_ADICIONAL_QTD
                            )
                        )
                        val precoAtual = cursor.getFloat(
                            cursor.getColumnIndexOrThrow(
                                DBConstantes
                                    .COLUNA_ADICIONAL_PRECO
                            )
                        )

                        if (qtdAtual > 0) {
                            // Recalcula valores proporcionalmente
                            val precoUnitario = precoAtual / qtdAtual
                            val novaQtd = fracao
                            val novoPreco = precoUnitario * novaQtd

                            // Atualiza adicional com novos valores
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

                db.setTransactionSuccessful()  // Marca transação como bem-sucedida
            } catch (e: Exception) {
                e.printStackTrace()
            } finally {
                try {
                    db?.endTransaction()  // Finaliza transação (faz rollback se não foi bem-sucedida)
                    if (podeFecharBanco()) db?.close()
                } catch (_: Exception) {
                    // Ignora erros no fechamento
                }
            }
        }
    }

    // Função para atualizar cabeçalho da comanda (não suspensa)
    fun atualizarCabecalhoComanda(comandaIdInterno: Int = 1, clienteNome: String, numPessoas: Int) {
        val db = dbHelper.writableDatabase
        val valores = ContentValues().apply {
            put("cliente_nome", clienteNome)
            put("num_pessoas", numPessoas)
        }

        db.update(
            DBConstantes.TABELA_COMANDA,
            valores,
            "id = ?",  // Atualiza comanda específica
            arrayOf(comandaIdInterno.toString())
        )
    }

    // Função auxiliar para verificar se o banco pode ser fechado
    fun podeFecharBanco(): Boolean {
        return dbHelper.writableDatabase.isOpen
    }

    fun buscarLinhaPorId(tabela: String, colunaId: String, id: Int): Map<String, Any?>? {
        val db = dbHelper.readableDatabase
        val cursor = db.query(
            tabela,
            null,
            "$colunaId = ?",
            arrayOf(id.toString()),
            null,
            null,
            null
        )

        return cursor.use {
            if (it.moveToFirst()) {
                val map = mutableMapOf<String, Any?>()
                for (i in 0 until it.columnCount) {
                    map[it.getColumnName(i)] = when (it.getType(i)) {
                        android.database.Cursor.FIELD_TYPE_INTEGER -> it.getInt(i)
                        android.database.Cursor.FIELD_TYPE_FLOAT -> it.getFloat(i)
                        android.database.Cursor.FIELD_TYPE_STRING -> it.getString(i)
                        else -> null
                    }
                }
                map
            } else null
        }
    }
}