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
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore
import android.text.SpannableString
import android.text.Spanned
import android.text.method.LinkMovementMethod
import android.text.style.ClickableSpan
import android.view.View

class LoginPacienteActivity : AppCompatActivity() {
    private lateinit var auth: FirebaseAuth
    private lateinit var firestore: FirebaseFirestore

    private val googleLauncher =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            try {
                val account = task.getResult(ApiException::class.java)
                val idToken = account.idToken
                if (idToken.isNullOrBlank()) {
                    Toast.makeText(this, getString(R.string.msg_falha_token_google), Toast.LENGTH_SHORT).show()
                    return@registerForActivityResult
                }

                val credential = GoogleAuthProvider.getCredential(idToken, null)
                auth.signInWithCredential(credential).addOnCompleteListener { authResult ->
                    if (authResult.isSuccessful) {
                        val user = auth.currentUser
                        val email = user?.email.orEmpty()
                        if (user == null || email.isBlank()) {
                            auth.signOut()
                            Toast.makeText(this, getString(R.string.msg_falha_login), Toast.LENGTH_LONG).show()
                            return@addOnCompleteListener
                        }

                        validarConflitoComAdmins(email) { existeConflito ->
                            if (existeConflito) {
                                auth.signOut()
                                Toast.makeText(
                                    this,
                                    getString(R.string.msg_email_vinculado_admin),
                                    Toast.LENGTH_LONG
                                ).show()
                                return@validarConflitoComAdmins
                            }

                            sincronizarPerfilPaciente(user)
                            startActivity(Intent(this, HomePacienteActivity::class.java))
                            finish()
                        }
                    } else {
                        val msg = authResult.exception?.localizedMessage ?: getString(R.string.msg_falha_autenticar_google)
                        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                    }
                }
            } catch (_: ApiException) {
                Toast.makeText(this, getString(R.string.msg_login_google_cancelado), Toast.LENGTH_SHORT).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemePreference.applySavedTheme(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_login_paciente)
        EdgeToEdgeHelper.apply(this)
        AnalyticsHelper.logScreenView(this, "Login paciente", "LoginPacienteActivity")

        auth = FirebaseAuth.getInstance()
        firestore = FirebaseFirestore.getInstance()
        LogoAssetLoader.loadInto(findViewById<ImageView>(R.id.ivLogoLoginPaciente))
        configurarLinkCadastro(findViewById(R.id.tvCadastroLoginPaciente))
        val etEmailPaciente = findViewById<EditText>(R.id.etEmailPaciente)
        val etSenhaPaciente = findViewById<EditText>(R.id.etSenhaPaciente)

        findViewById<TextView>(R.id.tvEsqueciSenhaPaciente).setOnClickListener {
            auth.enviarEmailRedefinicaoSenha(etEmailPaciente.text.toString(), this)
        }

        findViewById<Button>(R.id.btnEntrarPaciente).setOnClickListener {
            val email = etEmailPaciente.text.toString().trim()
            val senha = etSenhaPaciente.text.toString()

            if (email.isBlank() || senha.isBlank()) {
                Toast.makeText(this, getString(R.string.msg_preencha_email_senha), Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            validarConflitoComAdmins(email) { existeConflito ->
                if (existeConflito) {
                    Toast.makeText(this, getString(R.string.msg_email_vinculado_admin), Toast.LENGTH_LONG).show()
                    return@validarConflitoComAdmins
                }

                auth.signInWithEmailAndPassword(email, senha).addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        auth.currentUser?.let { sincronizarPerfilPaciente(it) }
                        startActivity(Intent(this, HomePacienteActivity::class.java))
                        finish()
                    } else {
                        val msg = task.exception?.localizedMessage ?: getString(R.string.msg_falha_login)
                        Toast.makeText(this, msg, Toast.LENGTH_LONG).show()
                    }
                }
            }
        }

        findViewById<Button>(R.id.btnEntrarGooglePaciente).setOnClickListener {
            val webClientId = getString(R.string.google_web_client_id)

            val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
                .requestIdToken(webClientId)
                .requestEmail()
                .build()

            val googleSignInClient = GoogleSignIn.getClient(this, gso)
            googleLauncher.launch(googleSignInClient.signInIntent)
        }

    }

    private fun configurarLinkCadastro(textView: TextView) {
        val textoCompleto = getString(R.string.text_cadastro_prompt)
        val textoClicavel = getString(R.string.text_cadastre_se_aqui)
        val inicio = textoCompleto.indexOf(textoClicavel)
        if (inicio < 0) {
            textView.text = textoCompleto
            textView.setOnClickListener { startActivity(Intent(this, RegistroPacienteActivity::class.java)) }
            return
        }
        val fim = inicio + textoClicavel.length

        val spannable = SpannableString(textoCompleto)
        spannable.setSpan(object : ClickableSpan() {
            override fun onClick(widget: View) {
                startActivity(Intent(this@LoginPacienteActivity, RegistroPacienteActivity::class.java))
            }
        }, inicio, fim, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        textView.text = spannable
        textView.movementMethod = LinkMovementMethod.getInstance()
        textView.highlightColor = android.graphics.Color.TRANSPARENT
    }

    private fun validarConflitoComAdmins(email: String, onResult: (Boolean) -> Unit) {
        firestore.collection("admins")
            .whereEqualTo("email", email)
            .limit(1)
            .get()
            .addOnSuccessListener { snapshot -> onResult(!snapshot.isEmpty) }
            .addOnFailureListener { onResult(false) }
    }

    private fun sincronizarPerfilPaciente(user: FirebaseUser) {
        val email = user.email.orEmpty()
        if (email.isBlank()) return

        val pacienteMap = mapOf(
            "uid" to user.uid,
            "nome" to (user.displayName ?: email.substringBefore("@")),
            "email" to email,
            "atualizadoEm" to System.currentTimeMillis()
        )

        firestore.collection("pacientes")
            .document(user.uid)
            .set(pacienteMap)
    }
}
