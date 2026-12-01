package com.example.aplicativoviagem

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

class SobreActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_sobre)

        // Referências do Card do PIX
        val txtChavePix = findViewById<TextView>(R.id.txtChavePix)
        val btnCopiarTotal = findViewById<Button>(R.id.btnCopiarTotal)

        // Referências do Card de Feedback (E-mail)
        val btnEnviarEmail = findViewById<Button>(R.id.btnEnviarEmail)

        // Botão Voltar
        val btnVoltar = findViewById<Button>(R.id.btnFecharSobre)

        // Lógica para copiar a chave PIX
        btnCopiarTotal.setOnClickListener {
            val chave = txtChavePix.text.toString()
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = ClipData.newPlainText("Chave PIX", chave)
            clipboard.setPrimaryClip(clip)

            Toast.makeText(this, "Chave Pix copiada para doação! ❤️", Toast.LENGTH_SHORT).show()
        }

        // Lógica para abrir o app de e-mail
        btnEnviarEmail.setOnClickListener {
            val emailIntent = Intent(Intent.ACTION_SENDTO).apply {
                data = Uri.parse("mailto:") // Garante que apenas apps de e-mail respondam
                putExtra(Intent.EXTRA_EMAIL, arrayOf("ricardozan@outlook.com.br"))
                putExtra(Intent.EXTRA_SUBJECT, "Sugestões e Feedback - Aplicativo de Viagem")
                putExtra(Intent.EXTRA_TEXT, "Olá Ricardo,\n\nMinha sugestão/crítica é:")
            }

            try {
                startActivity(Intent.createChooser(emailIntent, "Enviar e-mail com..."))
            } catch (e: Exception) {
                Toast.makeText(this, "Não foi possível abrir um app de e-mail.", Toast.LENGTH_SHORT).show()
            }
        }

        // Botão voltar
        btnVoltar.setOnClickListener {
            finish()
        }
    }
}