package com.paulofersi.perdoc

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.appbar.MaterialToolbar
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

class RegistroPacienteActivity : AppCompatActivity() {
    private lateinit var auth: FirebaseAuth
    private lateinit var dbHelper: PacienteDbHelper
    private lateinit var firestore: FirebaseFirestore
    private var pacienteIdEdicao: String = ""
    private var isEdicao = false

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemePreference.applySavedTheme(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_registro_paciente)
        EdgeToEdgeHelper.apply(this)

        auth = FirebaseAuth.getInstance()
        dbHelper = PacienteDbHelper(this)
        firestore = FirebaseFirestore.getInstance()
        val toolbar = findViewById<MaterialToolbar>(R.id.toolbarRegistroPaciente)
        toolbar.setNavigationOnClickListener {
            finish()
        }

        val etNome = findViewById<EditText>(R.id.etNomeRegistroPaciente)
        val etEmail = findViewById<EditText>(R.id.etEmailRegistroPaciente)
        val etSenha = findViewById<EditText>(R.id.etSenhaRegistroPaciente)
        pacienteIdEdicao = intent.getStringExtra(EXTRA_PACIENTE_ID).orEmpty()
        isEdicao = pacienteIdEdicao.isNotBlank()

        if (isEdicao) {
            toolbar.title = getString(R.string.title_edicao_paciente)
            etSenha.visibility = View.GONE
            etNome.setText(intent.getStringExtra(EXTRA_PACIENTE_NOME).orEmpty())
            etEmail.setText(intent.getStringExtra(EXTRA_PACIENTE_EMAIL).orEmpty())
        }

        findViewById<Button>(R.id.btnSalvarRegistroPaciente).setOnClickListener {
            val nome = etNome.text.toString().trim()
            val email = etEmail.text.toString().trim()
            val senha = etSenha.text.toString()

            if (nome.isBlank() || email.isBlank()) {
                Toast.makeText(this, getString(R.string.msg_preencha_nome_email), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            validarConflitoComAdmins(email) { existeConflito ->
                if (existeConflito) {
                    Toast.makeText(this, getString(R.string.msg_email_vinculado_admin), Toast.LENGTH_LONG).show()
                    return@validarConflitoComAdmins
                }

                if (isEdicao) {
                    salvarEdicaoPaciente(nome, email)
                    return@validarConflitoComAdmins
                }

                if (senha.isBlank()) {
                    Toast.makeText(this, getString(R.string.msg_preencha_nome_email_senha), Toast.LENGTH_SHORT).show()
                    return@validarConflitoComAdmins
                }

                auth.createUserWithEmailAndPassword(email, senha).addOnCompleteListener { task ->
                    if (!task.isSuccessful) {
                        val msg = task.exception?.localizedMessage ?: getString(R.string.msg_falha_criar_usuario)
                        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                        return@addOnCompleteListener
                    }

                    val uid = task.result?.user?.uid
                    if (uid.isNullOrBlank()) {
                        Toast.makeText(this, getString(R.string.msg_usuario_sem_uid), Toast.LENGTH_LONG).show()
                        return@addOnCompleteListener
                    }

                    val pacienteMap = mapOf(
                        "uid" to uid,
                        "nome" to nome,
                        "email" to email,
                        "criadoEm" to System.currentTimeMillis()
                    )

                    firestore.collection("pacientes")
                        .document(uid)
                        .set(pacienteMap)
                        .addOnCompleteListener { dbTask ->
                            if (!dbTask.isSuccessful) {
                                val msg = dbTask.exception?.localizedMessage
                                    ?: getString(R.string.msg_falha_realtime_db)
                                Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                                return@addOnCompleteListener
                            }

                            val insertId = dbHelper.salvarPaciente(uid, nome, email)
                            if (insertId == -1L) {
                                Toast.makeText(this, getString(R.string.msg_falha_sqlite), Toast.LENGTH_LONG).show()
                                return@addOnCompleteListener
                            }

                            Toast.makeText(this, getString(R.string.msg_cadastro_sucesso), Toast.LENGTH_SHORT).show()
                            startActivity(Intent(this, HomePacienteActivity::class.java))
                            finish()
                        }
                }
            }
        }

    }

    private fun salvarEdicaoPaciente(nome: String, email: String) {
        if (pacienteIdEdicao.isBlank()) {
            Toast.makeText(this, getString(R.string.msg_erro_salvar_paciente), Toast.LENGTH_LONG).show()
            return
        }

        val pacienteMap = mapOf(
            "uid" to pacienteIdEdicao,
            "nome" to nome,
            "email" to email
        )

        firestore.collection("pacientes")
            .document(pacienteIdEdicao)
            .set(pacienteMap, SetOptions.merge())
            .addOnSuccessListener {
                val linhas = dbHelper.atualizarPaciente(pacienteIdEdicao, nome, email)
                if (linhas == 0) {
                    dbHelper.salvarPaciente(pacienteIdEdicao, nome, email)
                }
                Toast.makeText(this, getString(R.string.msg_paciente_atualizado_sucesso), Toast.LENGTH_SHORT).show()
                finish()
            }
            .addOnFailureListener { exception ->
                Toast.makeText(
                    this,
                    exception.localizedMessage ?: getString(R.string.msg_erro_salvar_paciente),
                    Toast.LENGTH_LONG
                ).show()
            }
    }

    companion object {
        const val EXTRA_PACIENTE_ID = "extra_paciente_id"
        const val EXTRA_PACIENTE_NOME = "extra_paciente_nome"
        const val EXTRA_PACIENTE_EMAIL = "extra_paciente_email"
    }

    private fun validarConflitoComAdmins(email: String, onResult: (Boolean) -> Unit) {
        firestore.collection("admins")
            .whereEqualTo("email", email)
            .limit(1)
            .get()
            .addOnSuccessListener { snapshot -> onResult(!snapshot.isEmpty) }
            .addOnFailureListener { onResult(false) }
    }
}
