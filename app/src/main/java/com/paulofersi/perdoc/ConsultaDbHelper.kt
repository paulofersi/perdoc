package com.paulofersi.perdoc

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class ConsultaDbHelper(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_CONSULTAS (
                $COL_ID TEXT PRIMARY KEY,
                $COL_MEDICO_ID TEXT NOT NULL,
                $COL_PACIENTE_ID TEXT NOT NULL,
                $COL_DATA TEXT NOT NULL,
                $COL_HORA TEXT NOT NULL,
                $COL_STATUS TEXT NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_CONSULTAS")
        onCreate(db)
    }

    fun salvarOuAtualizar(consulta: Consulta) {
        if (consulta.id.isBlank()) return

        val values = ContentValues().apply {
            put(COL_ID, consulta.id)
            put(COL_MEDICO_ID, consulta.medicoId)
            put(COL_PACIENTE_ID, consulta.pacienteId)
            put(COL_DATA, consulta.data)
            put(COL_HORA, consulta.hora)
            put(COL_STATUS, consulta.status)
        }

        writableDatabase.insertWithOnConflict(
            TABLE_CONSULTAS,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun replaceAll(consultas: List<Consulta>) {
        writableDatabase.beginTransaction()
        try {
            writableDatabase.delete(TABLE_CONSULTAS, null, null)
            consultas.forEach { consulta ->
                if (consulta.id.isBlank()) return@forEach
                salvarOuAtualizar(consulta)
            }
            writableDatabase.setTransactionSuccessful()
        } finally {
            writableDatabase.endTransaction()
        }
    }

    fun listarConsultas(): List<Consulta> {
        val consultas = mutableListOf<Consulta>()
        val cursor = readableDatabase.query(
            TABLE_CONSULTAS,
            arrayOf(COL_ID, COL_MEDICO_ID, COL_PACIENTE_ID, COL_DATA, COL_HORA, COL_STATUS),
            null,
            null,
            null,
            null,
            "$COL_DATA ASC, $COL_HORA ASC"
        )

        cursor.use {
            while (it.moveToNext()) {
                consultas.add(
                    Consulta(
                        id = it.getString(it.getColumnIndexOrThrow(COL_ID)),
                        medicoId = it.getString(it.getColumnIndexOrThrow(COL_MEDICO_ID)),
                        pacienteId = it.getString(it.getColumnIndexOrThrow(COL_PACIENTE_ID)),
                        data = it.getString(it.getColumnIndexOrThrow(COL_DATA)),
                        hora = it.getString(it.getColumnIndexOrThrow(COL_HORA)),
                        status = it.getString(it.getColumnIndexOrThrow(COL_STATUS))
                    )
                )
            }
        }

        return consultas
    }

    companion object {
        private const val DATABASE_NAME = "perdoc_consultas.db"
        private const val DATABASE_VERSION = 1
        private const val TABLE_CONSULTAS = "consultas"

        private const val COL_ID = "id"
        private const val COL_MEDICO_ID = "medico_id"
        private const val COL_PACIENTE_ID = "paciente_id"
        private const val COL_DATA = "data"
        private const val COL_HORA = "hora"
        private const val COL_STATUS = "status"
    }
}
