package com.paulofersi.perdoc

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class AppDatabaseHelper(context: Context) :
    SQLiteOpenHelper(context, DATABASE_NAME, null, DATABASE_VERSION) {

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_USUARIOS (
                $COL_USUARIO_ID TEXT PRIMARY KEY,
                $COL_USUARIO_NOME TEXT NOT NULL,
                $COL_USUARIO_EMAIL TEXT NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE $TABLE_MEDICOS (
                $COL_MEDICO_ID TEXT PRIMARY KEY,
                $COL_MEDICO_NOME TEXT NOT NULL,
                $COL_MEDICO_ESPECIALIDADE TEXT NOT NULL
            )
            """.trimIndent()
        )

        db.execSQL(
            """
            CREATE TABLE $TABLE_CONSULTAS (
                $COL_CONSULTA_ID TEXT PRIMARY KEY,
                $COL_CONSULTA_MEDICO_ID TEXT NOT NULL,
                $COL_CONSULTA_PACIENTE_ID TEXT NOT NULL,
                $COL_CONSULTA_DATA TEXT NOT NULL,
                $COL_CONSULTA_HORA TEXT NOT NULL,
                $COL_CONSULTA_STATUS TEXT NOT NULL
            )
            """.trimIndent()
        )
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        db.execSQL("DROP TABLE IF EXISTS $TABLE_CONSULTAS")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_MEDICOS")
        db.execSQL("DROP TABLE IF EXISTS $TABLE_USUARIOS")
        onCreate(db)
    }

    fun insertUsuario(usuario: Usuario): Long {
        val values = ContentValues().apply {
            put(COL_USUARIO_ID, usuario.id)
            put(COL_USUARIO_NOME, usuario.nome)
            put(COL_USUARIO_EMAIL, usuario.email)
        }
        return writableDatabase.insertWithOnConflict(
            TABLE_USUARIOS,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun updateUsuario(usuario: Usuario): Int {
        val values = ContentValues().apply {
            put(COL_USUARIO_NOME, usuario.nome)
            put(COL_USUARIO_EMAIL, usuario.email)
        }
        return writableDatabase.update(
            TABLE_USUARIOS,
            values,
            "$COL_USUARIO_ID = ?",
            arrayOf(usuario.id)
        )
    }

    fun selectUsuarios(): List<Usuario> {
        val usuarios = mutableListOf<Usuario>()
        val cursor = readableDatabase.query(
            TABLE_USUARIOS,
            arrayOf(COL_USUARIO_ID, COL_USUARIO_NOME, COL_USUARIO_EMAIL),
            null,
            null,
            null,
            null,
            "$COL_USUARIO_NOME ASC"
        )

        cursor.use {
            while (it.moveToNext()) {
                usuarios.add(
                    Usuario(
                        id = it.getString(it.getColumnIndexOrThrow(COL_USUARIO_ID)),
                        nome = it.getString(it.getColumnIndexOrThrow(COL_USUARIO_NOME)),
                        email = it.getString(it.getColumnIndexOrThrow(COL_USUARIO_EMAIL))
                    )
                )
            }
        }
        return usuarios
    }

    fun insertMedico(medico: Medico): Long {
        val values = ContentValues().apply {
            put(COL_MEDICO_ID, medico.id)
            put(COL_MEDICO_NOME, medico.nome)
            put(COL_MEDICO_ESPECIALIDADE, medico.especialidade)
        }
        return writableDatabase.insertWithOnConflict(
            TABLE_MEDICOS,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun updateMedico(medico: Medico): Int {
        val values = ContentValues().apply {
            put(COL_MEDICO_NOME, medico.nome)
            put(COL_MEDICO_ESPECIALIDADE, medico.especialidade)
        }
        return writableDatabase.update(
            TABLE_MEDICOS,
            values,
            "$COL_MEDICO_ID = ?",
            arrayOf(medico.id)
        )
    }

    fun selectMedicos(): List<Medico> {
        val medicos = mutableListOf<Medico>()
        val cursor = readableDatabase.query(
            TABLE_MEDICOS,
            arrayOf(COL_MEDICO_ID, COL_MEDICO_NOME, COL_MEDICO_ESPECIALIDADE),
            null,
            null,
            null,
            null,
            "$COL_MEDICO_NOME ASC"
        )

        cursor.use {
            while (it.moveToNext()) {
                medicos.add(
                    Medico(
                        id = it.getString(it.getColumnIndexOrThrow(COL_MEDICO_ID)),
                        nome = it.getString(it.getColumnIndexOrThrow(COL_MEDICO_NOME)),
                        especialidade = it.getString(it.getColumnIndexOrThrow(COL_MEDICO_ESPECIALIDADE))
                    )
                )
            }
        }
        return medicos
    }

    fun insertConsulta(consulta: Consulta): Long {
        val values = ContentValues().apply {
            put(COL_CONSULTA_ID, consulta.id)
            put(COL_CONSULTA_MEDICO_ID, consulta.medicoId)
            put(COL_CONSULTA_PACIENTE_ID, consulta.pacienteId)
            put(COL_CONSULTA_DATA, consulta.data)
            put(COL_CONSULTA_HORA, consulta.hora)
            put(COL_CONSULTA_STATUS, consulta.status)
        }
        return writableDatabase.insertWithOnConflict(
            TABLE_CONSULTAS,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    fun updateConsulta(consulta: Consulta): Int {
        val values = ContentValues().apply {
            put(COL_CONSULTA_MEDICO_ID, consulta.medicoId)
            put(COL_CONSULTA_PACIENTE_ID, consulta.pacienteId)
            put(COL_CONSULTA_DATA, consulta.data)
            put(COL_CONSULTA_HORA, consulta.hora)
            put(COL_CONSULTA_STATUS, consulta.status)
        }
        return writableDatabase.update(
            TABLE_CONSULTAS,
            values,
            "$COL_CONSULTA_ID = ?",
            arrayOf(consulta.id)
        )
    }

    fun selectConsultas(): List<Consulta> {
        val consultas = mutableListOf<Consulta>()
        val cursor = readableDatabase.query(
            TABLE_CONSULTAS,
            arrayOf(
                COL_CONSULTA_ID,
                COL_CONSULTA_MEDICO_ID,
                COL_CONSULTA_PACIENTE_ID,
                COL_CONSULTA_DATA,
                COL_CONSULTA_HORA,
                COL_CONSULTA_STATUS
            ),
            null,
            null,
            null,
            null,
            "$COL_CONSULTA_DATA ASC, $COL_CONSULTA_HORA ASC"
        )

        cursor.use {
            while (it.moveToNext()) {
                consultas.add(
                    Consulta(
                        id = it.getString(it.getColumnIndexOrThrow(COL_CONSULTA_ID)),
                        medicoId = it.getString(it.getColumnIndexOrThrow(COL_CONSULTA_MEDICO_ID)),
                        pacienteId = it.getString(it.getColumnIndexOrThrow(COL_CONSULTA_PACIENTE_ID)),
                        data = it.getString(it.getColumnIndexOrThrow(COL_CONSULTA_DATA)),
                        hora = it.getString(it.getColumnIndexOrThrow(COL_CONSULTA_HORA)),
                        status = it.getString(it.getColumnIndexOrThrow(COL_CONSULTA_STATUS))
                    )
                )
            }
        }
        return consultas
    }

    companion object {
        private const val DATABASE_NAME = "perdoc_app.db"
        private const val DATABASE_VERSION = 1

        private const val TABLE_USUARIOS = "usuarios"
        private const val TABLE_MEDICOS = "medicos"
        private const val TABLE_CONSULTAS = "consultas"

        private const val COL_USUARIO_ID = "id"
        private const val COL_USUARIO_NOME = "nome"
        private const val COL_USUARIO_EMAIL = "email"

        private const val COL_MEDICO_ID = "id"
        private const val COL_MEDICO_NOME = "nome"
        private const val COL_MEDICO_ESPECIALIDADE = "especialidade"

        private const val COL_CONSULTA_ID = "id"
        private const val COL_CONSULTA_MEDICO_ID = "medico_id"
        private const val COL_CONSULTA_PACIENTE_ID = "paciente_id"
        private const val COL_CONSULTA_DATA = "data"
        private const val COL_CONSULTA_HORA = "hora"
        private const val COL_CONSULTA_STATUS = "status"
    }
}
