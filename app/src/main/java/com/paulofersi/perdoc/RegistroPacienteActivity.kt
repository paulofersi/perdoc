package com.paulofersi.perdoc

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.imageview.ShapeableImageView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import java.io.ByteArrayOutputStream

class RegistroPacienteActivity : AppCompatActivity() {
    private lateinit var auth: FirebaseAuth
    private lateinit var dbHelper: PacienteDbHelper
    private lateinit var firestore: FirebaseFirestore
    private var pacienteIdEdicao: String = ""
    private var isEdicao = false

    private lateinit var layoutConteudo: LinearLayout
    private lateinit var layoutAvatarEdicao: LinearLayout
    private lateinit var ivAvatarEdicao: ShapeableImageView
    private lateinit var fabAlterarFoto: FloatingActionButton

    private var fotoBase64Pendente: String? = null

    private val pickVisualMedia =
        registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri: Uri? ->
            uri?.let { processarUriImagem(it) }
        }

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

        layoutConteudo = findViewById(R.id.layoutConteudoRegistroPaciente)
        layoutAvatarEdicao = findViewById(R.id.layoutAvatarEdicaoPaciente)
        ivAvatarEdicao = findViewById(R.id.ivAvatarEdicaoPaciente)
        fabAlterarFoto = findViewById(R.id.fabAlterarFotoPaciente)

        val etNome = findViewById<EditText>(R.id.etNomeRegistroPaciente)
        val etEmail = findViewById<EditText>(R.id.etEmailRegistroPaciente)
        val etSenha = findViewById<EditText>(R.id.etSenhaRegistroPaciente)
        pacienteIdEdicao = intent.getStringExtra(EXTRA_PACIENTE_ID).orEmpty()
        isEdicao = pacienteIdEdicao.isNotBlank()
        val screenRegistro = if (isEdicao) "Edicao paciente" else "Registro paciente"
        AnalyticsHelper.logScreenView(this, screenRegistro, "RegistroPacienteActivity")

        if (isEdicao) {
            toolbar.title = getString(R.string.title_edicao_paciente)
            etSenha.visibility = View.GONE
            etNome.setText(intent.getStringExtra(EXTRA_PACIENTE_NOME).orEmpty())
            etEmail.setText(intent.getStringExtra(EXTRA_PACIENTE_EMAIL).orEmpty())
            layoutConteudo.gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            layoutAvatarEdicao.visibility = View.VISIBLE
            aplicarPlaceholderAvatar()
            carregarFotoPacienteDoFirestore()
            fabAlterarFoto.setOnClickListener { abrirSeletorDeImagem() }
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

    private fun abrirSeletorDeImagem() {
        pickVisualMedia.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
    }

    private fun processarUriImagem(uri: Uri) {
        runCatching {
            contentResolver.openInputStream(uri)?.use { stream ->
                val raw = BitmapFactory.decodeStream(stream) ?: run {
                    Toast.makeText(this, getString(R.string.msg_erro_processar_imagem), Toast.LENGTH_SHORT).show()
                    return
                }
                val scaled = redimensionarBitmap(raw, AVATAR_MAX_SIDE_PX)
                if (scaled != raw) {
                    raw.recycle()
                }
                val bytes = ByteArrayOutputStream().apply {
                    scaled.compress(Bitmap.CompressFormat.JPEG, AVATAR_JPEG_QUALITY, this)
                }.toByteArray()
                fotoBase64Pendente = Base64.encodeToString(bytes, Base64.NO_WRAP)
                aplicarPaddingAvatarFoto()
                ivAvatarEdicao.imageTintList = null
                ivAvatarEdicao.scaleType = ImageView.ScaleType.CENTER_CROP
                ivAvatarEdicao.setImageBitmap(scaled)
            } ?: Toast.makeText(this, getString(R.string.msg_erro_processar_imagem), Toast.LENGTH_SHORT).show()
        }.onFailure {
            Toast.makeText(this, getString(R.string.msg_erro_processar_imagem), Toast.LENGTH_SHORT).show()
        }
    }

    private fun carregarFotoPacienteDoFirestore() {
        if (pacienteIdEdicao.isBlank()) return
        firestore.collection(COL_PACIENTES)
            .document(pacienteIdEdicao)
            .get()
            .addOnSuccessListener { doc ->
                if (fotoBase64Pendente == null) {
                    exibirAvatarBase64(doc.getString(FIELD_FOTO_BASE64))
                }
            }
            .addOnFailureListener {
                if (fotoBase64Pendente == null) {
                    exibirAvatarBase64(null)
                }
            }
    }

    private fun exibirAvatarBase64(base64: String?) {
        if (base64.isNullOrBlank()) {
            aplicarPlaceholderAvatar()
            return
        }
        runCatching {
            val bytes = Base64.decode(base64, Base64.NO_WRAP)
            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
            if (bmp != null) {
                aplicarPaddingAvatarFoto()
                ivAvatarEdicao.imageTintList = null
                ivAvatarEdicao.scaleType = ImageView.ScaleType.CENTER_CROP
                ivAvatarEdicao.setImageBitmap(bmp)
            } else {
                aplicarPlaceholderAvatar()
            }
        }.onFailure {
            aplicarPlaceholderAvatar()
        }
    }

    private fun aplicarPaddingAvatarFoto() {
        val p = resources.getDimensionPixelSize(R.dimen.avatar_stroke_padding)
        ivAvatarEdicao.setPadding(p, p, p, p)
        ivAvatarEdicao.scaleType = ImageView.ScaleType.CENTER_CROP
    }

    private fun aplicarPlaceholderAvatar() {
        val pad = resources.getDimensionPixelSize(R.dimen.avatar_person_icon_padding)
        ivAvatarEdicao.setPadding(pad, pad, pad, pad)
        ivAvatarEdicao.scaleType = ImageView.ScaleType.CENTER_INSIDE
        ivAvatarEdicao.setImageResource(R.drawable.ic_person_outline)
        ivAvatarEdicao.imageTintList =
            ColorStateList.valueOf(ContextCompat.getColor(this, R.color.blue_light))
    }

    private fun salvarEdicaoPaciente(nome: String, email: String) {
        if (pacienteIdEdicao.isBlank()) {
            Toast.makeText(this, getString(R.string.msg_erro_salvar_paciente), Toast.LENGTH_LONG).show()
            return
        }

        val pacienteMap = mutableMapOf<String, Any>(
            "uid" to pacienteIdEdicao,
            "nome" to nome,
            "email" to email
        )
        val novaFoto = fotoBase64Pendente
        if (novaFoto != null) {
            pacienteMap[FIELD_FOTO_BASE64] = novaFoto
        }

        firestore.collection(COL_PACIENTES)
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

        private const val COL_PACIENTES = "pacientes"
        private const val FIELD_FOTO_BASE64 = "fotoBase64"
        private const val AVATAR_MAX_SIDE_PX = 512
        private const val AVATAR_JPEG_QUALITY = 85
    }

    private fun redimensionarBitmap(bitmap: Bitmap, maxSide: Int): Bitmap {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= maxSide && h <= maxSide) return bitmap
        val ratio = minOf(maxSide.toFloat() / w, maxSide.toFloat() / h)
        val nw = (w * ratio).toInt().coerceAtLeast(1)
        val nh = (h * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, nw, nh, true)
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
