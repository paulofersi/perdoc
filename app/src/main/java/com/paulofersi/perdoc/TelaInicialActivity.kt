package com.paulofersi.perdoc

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Button
import android.widget.ImageView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat

class TelaInicialActivity : AppCompatActivity() {

    private val solicitarPermissaoNotificacao =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { }

    override fun onCreate(savedInstanceState: Bundle?) {
        ThemePreference.applySavedTheme(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_tela_inicial)
        EdgeToEdgeHelper.apply(this)

        AnalyticsHelper.logScreenView(this, "Tela inicial", "TelaInicialActivity")

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val ok = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!ok) {
                solicitarPermissaoNotificacao.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }

        LogoAssetLoader.loadInto(findViewById<ImageView>(R.id.ivLogoTelaInicial))

        findViewById<Button>(R.id.btnLoginAdmin).setOnClickListener {
            startActivity(Intent(this, LoginAdminActivity::class.java))
        }

        findViewById<Button>(R.id.btnLoginPaciente).setOnClickListener {
            startActivity(Intent(this, LoginPacienteActivity::class.java))
        }
    }
}
