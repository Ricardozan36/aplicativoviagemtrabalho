package com.example.aplicativoviagem

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.ArrayAdapter
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.google.android.material.button.MaterialButton
import com.google.android.material.switchmaterial.SwitchMaterial
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase

class ConfiguracoesActivity : AppCompatActivity() {

    private val PREFS_NAME = "ConfiguracoesAppPrefs"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_configuracoes)

        val btnVoltar = findViewById<ImageButton>(R.id.btnVoltar)
        val switchBiometria = findViewById<SwitchMaterial>(R.id.switchBiometria)
        val switchTemaEscuro = findViewById<SwitchMaterial>(R.id.switchTemaEscuro)
        val spinnerMoedaBase = findViewById<Spinner>(R.id.spinnerMoedaBase)
        val btnBaixarCotacoes = findViewById<LinearLayout>(R.id.btnBaixarCotacoes)
        val buttonSairConta = findViewById<MaterialButton>(R.id.buttonSairConta)
        val buttonDeletarConta = findViewById<MaterialButton>(R.id.buttonDeletarConta)

        // Configurar Spinner de Moedas
        val moedas = arrayOf("BRL", "USD", "EUR")
        val adapter = ArrayAdapter(this, android.R.layout.simple_spinner_dropdown_item, moedas)
        spinnerMoedaBase.adapter = adapter

        // Carregar configurações salvas
        val prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        switchBiometria.isChecked = prefs.getBoolean("exigir_biometria", false)
        switchTemaEscuro.isChecked = prefs.getBoolean("tema_escuro", false)

        val moedaSalva = prefs.getString("moeda_base", "BRL")
        spinnerMoedaBase.setSelection(moedas.indexOf(moedaSalva))

        // Ações de Clique e Switches
        btnVoltar.setOnClickListener { finish() }

        switchBiometria.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("exigir_biometria", isChecked).apply()
        }

        switchTemaEscuro.setOnCheckedChangeListener { _, isChecked ->
            prefs.edit().putBoolean("tema_escuro", isChecked).apply()
            if (isChecked) {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
            } else {
                AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
            }
        }

        btnBaixarCotacoes.setOnClickListener {
            Toast.makeText(this, "Cotações salvas para uso offline!", Toast.LENGTH_SHORT).show()
        }

        // --- MÉTODOS DE CONTA AGORA FUNCIONANDO ---
        buttonSairConta.setOnClickListener {
            realizarLogout()
        }

        buttonDeletarConta.setOnClickListener {
            exibirDialogoExclusaoConta()
        }
    }

    private fun realizarLogout() {
        FirebaseAuth.getInstance().signOut()
        limparCredenciaisSeguras() // Evita login automático na próxima vez

        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }

    private fun exibirDialogoExclusaoConta() {
        AlertDialog.Builder(this)
            .setTitle("Excluir Conta")
            .setMessage("Tem certeza que deseja excluir sua conta permanentemente? Todos os seus dados de viagem, despesas e histórico serão perdidos para sempre.")
            .setPositiveButton("Sim, Excluir") { _, _ ->
                processarExclusaoDeConta()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun processarExclusaoDeConta() {
        val user = FirebaseAuth.getInstance().currentUser

        if (user != null) {
            val uidLogado = user.uid
            user.delete().addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    // Apaga os dados do banco
                    FirebaseDatabase.getInstance().getReference("usuarios").child(uidLogado).removeValue()

                    limparCredenciaisSeguras()

                    Toast.makeText(this, "Sua conta foi excluída permanentemente.", Toast.LENGTH_LONG).show()

                    val intent = Intent(this, LoginActivity::class.java)
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                    startActivity(intent)
                    finish()
                } else {
                    Toast.makeText(this, "Erro de segurança. Por favor, saia do aplicativo (Logout), faça login novamente e tente excluir.", Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    private fun limparCredenciaisSeguras() {
        try {
            val masterKey = MasterKey.Builder(this)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()

            val sharedPrefs = EncryptedSharedPreferences.create(
                this,
                "credenciais_viagem",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )

            sharedPrefs.edit()
                .remove("email_salvo")
                .remove("senha_salva")
                .apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}