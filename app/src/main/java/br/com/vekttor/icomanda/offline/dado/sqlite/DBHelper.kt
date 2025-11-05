package br.com.vekttor.icomanda.offline.dado.sqlite

import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class DBHelper(context: Context) :
    SQLiteOpenHelper(context, DBConstantes.NOME_BANCO, null, DBConstantes.VERSAO_DB) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(DBConstantes.CREATE_TABELA_SESSAO)
        db.execSQL(DBConstantes.CREATE_TABELA_FORMAS_PAGAMENTO)
        db.execSQL(DBConstantes.CREATE_TABELA_PREFERENCIAS_USUARIO)
        db.execSQL(DBConstantes.CREATE_TABELA_PREFERENCIAS_SISTEMA)
        db.execSQL(DBConstantes.CREATE_TABELA_PREFERENCIAS_CAIXA)
        db.execSQL(DBConstantes.CREATE_TABELA_PREFERENCIAS_SISTEMA_USUARIO)
        db.execSQL(DBConstantes.CREATE_TABELA_PRE_PAGAMENTO)
        db.execSQL(DBConstantes.CREATE_TABELA_MESA_BALCAO)
        db.execSQL(DBConstantes.CREATE_TABELA_COMANDA)
        db.execSQL(DBConstantes.CREATE_TABELA_PRODUTO)
        db.execSQL(DBConstantes.CREATE_TABELA_ADICIONAL)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.beginTransaction()
        try {
            db.execSQL("DROP TABLE IF EXISTS ${DBConstantes.TABELA_SESSAO};")
            db.execSQL("DROP TABLE IF EXISTS ${DBConstantes.TABELA_FORMAS_PAGAMENTO};")
            db.execSQL("DROP TABLE IF EXISTS ${DBConstantes.TABELA_PREFERENCIAS_USUARIO};")
            db.execSQL("DROP TABLE IF EXISTS ${DBConstantes.TABELA_PREFERENCIAS_SISTEMA};")
            db.execSQL("DROP TABLE IF EXISTS ${DBConstantes.TABELA_PREFERENCIAS_CAIXA};")
            db.execSQL("DROP TABLE IF EXISTS ${DBConstantes.TABELA_PREFERENCIAS_SISTEMA_USUARIO};")
            db.execSQL("DROP TABLE IF EXISTS ${DBConstantes.TABELA_PRE_PAGAMENTO};")
            db.execSQL("DROP TABLE IF EXISTS ${DBConstantes.TABELA_MESA_BALCAO};")
            db.execSQL("DROP TABLE IF EXISTS ${DBConstantes.TABELA_COMANDA};")
            db.execSQL("DROP TABLE IF EXISTS ${DBConstantes.TABELA_PRODUTO};")
            db.execSQL("DROP TABLE IF EXISTS ${DBConstantes.TABELA_ADICIONAL};")

            onCreate(db)
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    override fun onOpen(db: SQLiteDatabase) {
        super.onOpen(db)
        db.execSQL("PRAGMA foreign_keys = ON;")
    }
}
