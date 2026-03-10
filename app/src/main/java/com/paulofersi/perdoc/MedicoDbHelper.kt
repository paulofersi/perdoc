package com.paulofersi.perdoc

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class MedicoDbHelper(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_MEDICOS (
                $COL_ID TEXT PRIMARY KEY,
                $COL_NOME TEXT NOT NULL,
                $COL_ESPECIALIDADE TEXT NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_MEDICOS")
        onCreate(db)
    }

    fun replaceAll(medicos: List<Medico>) {
        writableDatabase.beginTransaction()
        try {
            writableDatabase.delete(TABLE_MEDICOS, null, null)
            medicos.forEach { medico ->
                if (medico.id.isBlank()) return@forEach
                val values = ContentValues().apply {
                    put(COL_ID, medico.id)
                    put(COL_NOME, medico.nome)
                    put(COL_ESPECIALIDADE, medico.especialidade)
                }
                writableDatabase.insert(TABLE_MEDICOS, null, values)
            }
            writableDatabase.setTransactionSuccessful()
        } finally {
            writableDatabase.endTransaction()
        }
    }

    fun salvarOuAtualizar(medico: Medico) {
        if (medico.id.isBlank()) return

        val values = ContentValues().apply {
            put(COL_ID, medico.id)
            put(COL_NOME, medico.nome)
            put(COL_ESPECIALIDADE, medico.especialidade)
        }

        writableDatabase.insertWithOnConflict(
            TABLE_MEDICOS,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun listarMedicos(): List<Medico> {
        val medicos = mutableListOf<Medico>()
        val cursor = readableDatabase.query(
            TABLE_MEDICOS,
            arrayOf(COL_ID, COL_NOME, COL_ESPECIALIDADE),
            null,
            null,
            null,
            null,
            "$COL_NOME ASC"
        )

        cursor.use {
            while (it.moveToNext()) {
                val id = it.getString(it.getColumnIndexOrThrow(COL_ID))
                val nome = it.getString(it.getColumnIndexOrThrow(COL_NOME))
                val especialidade = it.getString(it.getColumnIndexOrThrow(COL_ESPECIALIDADE))
                medicos.add(Medico(id = id, nome = nome, especialidade = especialidade))
            }
        }
        return medicos
    }

    companion object {
        private const val DATABASE_NAME = "perdoc_medicos.db"
        private const val DATABASE_VERSION = 1
        private const val TABLE_MEDICOS = "medicos"

        private const val COL_ID = "id"
        private const val COL_NOME = "nome"
        private const val COL_ESPECIALIDADE = "especialidade"
    }
}
