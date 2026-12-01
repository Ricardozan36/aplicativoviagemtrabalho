package com.example.aplicativoviagem

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.ImageView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import coil.ImageLoader
import coil.decode.GifDecoder
import coil.load

class SplashActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        setContentView(R.layout.activity_splash)

        // --- CARREGAR O GIF ---
        val imageView = findViewById<ImageView>(R.id.imgSplashGif)

        // Configura o ImageLoader para suportar GIFs
        val imageLoader = ImageLoader.Builder(this)
            .components {
                add(GifDecoder.Factory())
            }
            .build()

        // Carrega o arquivo da pasta res/drawable
        imageView.load(R.drawable.splash_anim, imageLoader)
        // ----------------------

        Handler(Looper.getMainLooper()).postDelayed({
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }, 3000) // Aumentei para 4s para dar tempo do GIF rodar
    }
}