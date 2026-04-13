package com.paulofersi.perdoc

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.firestore.FirebaseFirestore

class LoginAdminActivity : AppCompatActivity() {
    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore
    private val googleLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            try {
                val account = task.getResult(ApiException::class.java)
                val emailContaGoogle = account.email.orEmpty().trim()
                if (emailContaGoogle.isBlank()) {
                    Toast.makeText(this, getString(R.string.msg_falha_login), Toast.LENGTH_LONG).show()
                    return@registerForActivityResult
                }
                val idToken = account.idToken
                if (idToken.isNullOrBlank()) {
                    Toast.makeText(this, getString(R.string.msg_falha_token_google), Toast.LENGTH_SHORT).show()
                    return@registerForActivityResult
                }

                adminExistePorEmail(emailContaGoogle) { adminExiste ->
                    if (!adminExiste) {
                        Toast.makeText(this, getString(R.string.msg_admin_nao_autorizado), Toast.LENGTH_LONG).show()
                        return@adminExistePorEmail
                    }

                    validarConflitoComPacientes(emailContaGoogle) { existeConflito ->
                        if (existeConflito) {
                            auth.signOut()
                            Toast.makeText(
                                this,
                                getString(R.string.msg_email_vinculado_paciente),
                                Toast.LENGTH_LONG
                            ).show()
                            return@validarConflitoComPacientes
                        }

                        val credential = GoogleAuthProvider.getCredential(idToken, null)
                        auth.signInWithCredential(credential).addOnCompleteListener { authResult ->
                            if (authResult.isSuccessful) {
                                val emailLogado = auth.currentUser?.email.orEmpty()
                                adminExistePorEmail(emailLogado) { existeAdminPosLogin ->
                                    if (!existeAdminPosLogin) {
                                        auth.signOut()
                                        Toast.makeText(
                                            this,
                                            getString(R.string.msg_admin_nao_autorizado),
                                            Toast.LENGTH_LONG
                                        ).show()
                                        return@adminExistePorEmail
                                    }

                                    startActivity(Intent(this, HomeAdminActivity::class.java))
                                    finish()
                                }
                            } else {
                                val msg = authResult.exception?.localizedMessage ?: getString(R.string.msg_falha_autenticar_google)
                                Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                            }
                        }
                    }
                }
            } catch (_: ApiException) {
                Toast.makeText(this, getString(R.string.msg_login_google_cancelado), Toast.LENGTH_SHORT).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemePreference.applySavedTheme(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login_admin)
        EdgeToEdgeHelper.apply(this)
        AnalyticsHelper.logScreenView(this, "Login admin", "LoginAdminActivity")

        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()
        LogoAssetLoader.loadInto(findViewById<ImageView>(R.id.ivLogoLoginAdmin))
        val etEmailAdmin = findViewById<EditText>(R.id.etEmailAdmin)
        val etSenhaAdmin = findViewById<EditText>(R.id.etSenhaAdmin)

        findViewById<TextView>(R.id.tvEsqueciSenhaAdmin).setOnClickListener {
            val email = etEmailAdmin.text.toString().trim()
            if (email.isNotBlank() && !email.endsWith("@gmail.com", ignoreCase = true)) {
                Toast.makeText(this, getString(R.string.msg_email_gmail_invalido), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (email.isBlank()) {
                auth.enviarEmailRedefinicaoSenha(email, this)
                return@setOnClickListener
            }
            adminExistePorEmail(email) { adminExiste ->
                if (!adminExiste) {
                    Toast.makeText(this, getString(R.string.msg_admin_nao_autorizado), Toast.LENGTH_LONG).show()
                    return@adminExistePorEmail
                }
                auth.enviarEmailRedefinicaoSenha(email, this)
            }
        }

        findViewById<Button>(R.id.btnEntrarAdmin).setOnClickListener {
            val email = etEmailAdmin.text.toString().trim()
            val senha = etSenhaAdmin.text.toString()

            if (email.isBlank() || senha.isBlank()) {
                Toast.makeText(this, getString(R.string.msg_preencha_email_senha), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (!email.endsWith("@gmail.com", ignoreCase = true)) {
                Toast.makeText(this, getString(R.string.msg_email_gmail_invalido), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            adminExistePorEmail(email) { adminExiste ->
                if (!adminExiste) {
                    Toast.makeText(this, getString(R.string.msg_admin_nao_autorizado), Toast.LENGTH_LONG).show()
                    return@adminExistePorEmail
                }

                validarConflitoComPacientes(email) { existeConflito ->
                    if (existeConflito) {
                        Toast.makeText(this, getString(R.string.msg_email_vinculado_paciente), Toast.LENGTH_LONG).show()
                        return@validarConflitoComPacientes
                    }

                    auth.signInWithEmailAndPassword(email, senha)
                        .addOnCompleteListener { task ->
                            if (task.isSuccessful) {
                                val emailLogado = auth.currentUser?.email.orEmpty()
                                adminExistePorEmail(emailLogado) { existeAdminPosLogin ->
                                    if (!existeAdminPosLogin) {
                                        auth.signOut()
                                        Toast.makeText(
                                            this,
                                            getString(R.string.msg_admin_nao_autorizado),
                                            Toast.LENGTH_LONG
                                        ).show()
                                        return@adminExistePorEmail
                                    }

                                    startActivity(Intent(this, HomeAdminActivity::class.java))
                                    finish()
                                }
                            } else {
                                val errorMessage = task.exception?.localizedMessage ?: getString(R.string.msg_falha_login)
                                Toast.makeText(this, errorMessage, Toast.LENGTH_LONG).show()
                            }
                        }
                }
            }
        }

        findViewById<Button>(R.id.btnEntrarGoogleAdmin).setOnClickListener {
            val webClientId = getString(R.string.google_web_client_id)

            val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(webClientId)
                .requestEmail()
                .build()

            val googleSignInClient = GoogleSignIn.getClient(this, gso)
            googleLauncher.launch(googleSignInClient.signInIntent)
        }

    }

    private fun validarConflitoComPacientes(email: String, onResult: (Boolean) -> Unit) {
        firestore.collection("pacientes")
            .whereEqualTo("email", email)
            .limit(1)
            .get()
            .addOnSuccessListener { snapshot -> onResult(!snapshot.isEmpty) }
            .addOnFailureListener { onResult(false) }
    }

    private fun adminExistePorEmail(email: String, onResult: (Boolean) -> Unit) {
        firestore.collection("admins")
            .whereEqualTo("email", email)
            .limit(1)
            .get()
            .addOnSuccessListener { snapshot -> onResult(!snapshot.isEmpty) }
            .addOnFailureListener { onResult(false) }
    }
}
