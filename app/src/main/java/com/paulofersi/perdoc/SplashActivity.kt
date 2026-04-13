package com.paulofersi.perdoc

import android.content.Intent
import android.os.Bundle
import android.widget.ImageView
import androidx.appcompat.app.AppCompatActivity

class SplashActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        ThemePreference.applySavedTheme(this)
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_splash)
        EdgeToEdgeHelper.apply(this)

        AnalyticsHelper.logScreenView(this, "Splash", "SplashActivity")

        val ivLogo = findViewById<ImageView>(R.id.ivLogoSplash)
        LogoAssetLoader.loadInto(ivLogo)

        ivLogo.postDelayed({
            startActivity(Intent(this, TelaInicialActivity::class.java))
            finish()
        }, 1200)
    }
}
