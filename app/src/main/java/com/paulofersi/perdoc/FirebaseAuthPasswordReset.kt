package com.paulofersi.perdoc

import android.content.Context
import android.util.Patterns
import android.widget.Toast
import com.google.firebase.auth.FirebaseAuth

fun FirebaseAuth.enviarEmailRedefinicaoSenha(email: String, context: Context) {
    val e = email.trim()
    if (e.isBlank()) {
        Toast.makeText(
            context,
            context.getString(R.string.msg_email_necessario_recuperacao),
            Toast.LENGTH_SHORT
        ).show()
        return
    }
    if (!Patterns.EMAIL_ADDRESS.matcher(e).matches()) {
        Toast.makeText(
            context,
            context.getString(R.string.msg_email_invalido_recuperacao),
            Toast.LENGTH_SHORT
        ).show()
        return
    }
    sendPasswordResetEmail(e)
        .addOnSuccessListener {
            Toast.makeText(
                context,
                context.getString(R.string.msg_recuperacao_senha_enviada),
                Toast.LENGTH_LONG
            ).show()
        }
        .addOnFailureListener { ex ->
            val msg = ex.localizedMessage?.takeIf { it.isNotBlank() }
                ?: context.getString(R.string.msg_falha_recuperacao_senha)
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
        }
}
