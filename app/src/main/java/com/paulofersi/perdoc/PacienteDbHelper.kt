package com.paulofersi.perdoc

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class PacienteDbHelper(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_PACIENTES (
                $COL_ID INTEGER PRIMARY KEY AUTOINCREMENT,
                $COL_UID TEXT NOT NULL,
                $COL_NOME TEXT NOT NULL,
                $COL_EMAIL TEXT NOT NULL,
                $COL_CRIADO_EM INTEGER NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_PACIENTES")
        onCreate(db)
    }

    fun salvarPaciente(uid: String, nome: String, email: String): Long {
        val values = ContentValues().apply {
            put(COL_UID, uid)
            put(COL_NOME, nome)
            put(COL_EMAIL, email)
            put(COL_CRIADO_EM, System.currentTimeMillis())
        }
        return writableDatabase.insert(TABLE_PACIENTES, null, values)
    }

    fun atualizarPaciente(uid: String, nome: String, email: String): Int {
        val values = ContentValues().apply {
            put(COL_NOME, nome)
            put(COL_EMAIL, email)
        }
        return writableDatabase.update(
            TABLE_PACIENTES,
            values,
            "$COL_UID = ?",
            arrayOf(uid)
        )
    }

    companion object {
        private const val DATABASE_NAME = "perdoc.db"
        private const val DATABASE_VERSION = 1
        private const val TABLE_PACIENTES = "pacientes"

        private const val COL_ID = "id"
        private const val COL_UID = "uid"
        private const val COL_NOME = "nome"
        private const val COL_EMAIL = "email"
        private const val COL_CRIADO_EM = "criado_em"
    }
}
