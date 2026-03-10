package com.paulofersi.perdoc

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.ImageView
import androidx.appcompat.app.AppCompatActivity

class TelaInicialActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        ThemePreference.applySavedTheme(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_tela_inicial)
        EdgeToEdgeHelper.apply(this)
        LogoAssetLoader.loadInto(findViewById<ImageView>(R.id.ivLogoTelaInicial))

        findViewById<Button>(R.id.btnLoginAdmin).setOnClickListener {
            startActivity(Intent(this, LoginAdminActivity::class.java))
        }

        findViewById<Button>(R.id.btnLoginPaciente).setOnClickListener {
            startActivity(Intent(this, LoginPacienteActivity::class.java))
        }
    }
}
