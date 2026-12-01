package com.example.aplicativoviagem

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.gms.common.api.ApiException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.GoogleAuthProvider

class LoginActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var emailField: EditText
    private lateinit var passwordField: EditText
    private lateinit var googleSignInClient: GoogleSignInClient

    private val cadastroLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            val emailCadastrado = result.data?.getStringExtra("EMAIL_CADASTRADO")
            if (!emailCadastrado.isNullOrEmpty()) {
                emailField.setText(emailCadastrado)
                passwordField.requestFocus()
            }
        }
    }

    private val googleSignInLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == RESULT_OK) {
            val task = GoogleSignIn.getSignedInAccountFromIntent(result.data)
            try {
                val account = task.getResult(ApiException::class.java)
                firebaseAuthWithGoogle(account.idToken!!)
            } catch (e: ApiException) {
                Toast.makeText(this, "Erro no login com Google: ${e.message}", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        auth = FirebaseAuth.getInstance()
        val prefs = getSharedPreferences("ConfiguracoesAppPrefs", Context.MODE_PRIVATE)
        val exigeBiometria = prefs.getBoolean("exigir_biometria", false)
        val veioDoBloqueioDeTempo = intent.getBooleanExtra("BLOQUEIO_TEMPO", false)

        // ==========================================================
        // CONTROLE DE ACESSO: Pula o login se tiver liberado
        // ==========================================================
        if (auth.currentUser != null) {
            if (!exigeBiometria && !veioDoBloqueioDeTempo) {
                irParaHome()
                return // Pula direto para a Home sem desenhar a tela
            }
        }

        setContentView(R.layout.activity_login)

        emailField = findViewById(R.id.editTextEmail)
        passwordField = findViewById(R.id.editTextPassword)
        val loginButton = findViewById<Button>(R.id.buttonLogin)
        val btnGoogleLogin = findViewById<Button>(R.id.buttonGoogleLogin)
        val cadastrarText = findViewById<TextView>(R.id.textViewCadastrar)
        val esqueciSenhaText = findViewById<TextView>(R.id.textViewEsqueciSenha)
        val btnBiometria = findViewById<ImageButton>(R.id.btnBiometria)

        carregarEmailSalvo()
        configurarGoogleSignIn()

        // ==========================================================
        // DISPARO AUTOMÁTICO DO PAINEL BIOMÉTRICO
        // ==========================================================
        if (auth.currentUser != null && (exigeBiometria || veioDoBloqueioDeTempo)) {
            exibirPromptBiometrico()
        }

        loginButton.setOnClickListener {
            val email = emailField.text.toString().trim()
            val password = passwordField.text.toString().trim()

            if (email.isNotEmpty() && password.isNotEmpty()) {
                auth.signInWithEmailAndPassword(email, password).addOnCompleteListener(this) { task ->
                    if (task.isSuccessful) {
                        salvarCredenciaisSeguras(email, password)
                        irParaHome()
                    } else {
                        Toast.makeText(this, "E-mail ou senha incorretos!", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }

        btnGoogleLogin.setOnClickListener {
            val signInIntent = googleSignInClient.signInIntent
            googleSignInLauncher.launch(signInIntent)
        }

        cadastrarText.setOnClickListener { cadastroLauncher.launch(Intent(this, CadastroActivity::class.java)) }

        // Disparo manual pelo botão (se a pessoa cancelou a biometria automática e quer tentar de novo)
        btnBiometria.setOnClickListener { exibirPromptBiometrico() }

        esqueciSenhaText.setOnClickListener {
            val email = emailField.text.toString().trim()
            if (email.isNotEmpty()) {
                auth.sendPasswordResetEmail(email).addOnCompleteListener { task ->
                    if (task.isSuccessful) {
                        Toast.makeText(this, "E-mail de redefinição enviado!", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(this, "Erro: ${task.exception?.message}", Toast.LENGTH_LONG).show()
                    }
                }
            } else {
                Toast.makeText(this, "Digite seu e-mail acima", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun configurarGoogleSignIn() {
        val gso = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(getString(R.string.default_web_client_id))
            .requestEmail()
            .build()
        googleSignInClient = GoogleSignIn.getClient(this, gso)
    }

    private fun firebaseAuthWithGoogle(idToken: String) {
        val credential = GoogleAuthProvider.getCredential(idToken, null)
        auth.signInWithCredential(credential)
            .addOnCompleteListener(this) { task ->
                if (task.isSuccessful) {
                    irParaHome()
                } else {
                    Toast.makeText(this, "Falha na autenticação do Firebase.", Toast.LENGTH_SHORT).show()
                }
            }
    }

    private fun salvarCredenciaisSeguras(email: String, senha: String) {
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
                .putString("email_salvo", email)
                .putString("senha_salva", senha)
                .apply()
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun carregarEmailSalvo() {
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
            val email = sharedPrefs.getString("email_salvo", "")
            emailField.setText(email)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    private fun exibirPromptBiometrico() {
        val executor = ContextCompat.getMainExecutor(this)
        val biometricPrompt = BiometricPrompt(this, executor, object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                super.onAuthenticationSucceeded(result)

                // Se o usuário já está com sessão ativa (foi mandado pra cá pelo bloqueio de tempo), só libera a Home
                if (auth.currentUser != null) {
                    irParaHome()
                    return
                }

                // Senão, ele abriu o app totalmente deslogado e está logando pelo botão da digital. Puxa do cofre.
                try {
                    val masterKey = MasterKey.Builder(this@LoginActivity)
                        .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                        .build()

                    val sharedPrefs = EncryptedSharedPreferences.create(
                        this@LoginActivity,
                        "credenciais_viagem",
                        masterKey,
                        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
                    )

                    val email = sharedPrefs.getString("email_salvo", null)
                    val senha = sharedPrefs.getString("senha_salva", null)

                    if (!email.isNullOrEmpty() && !senha.isNullOrEmpty()) {
                        auth.signInWithEmailAndPassword(email, senha).addOnCompleteListener { task ->
                            if (task.isSuccessful) irParaHome()
                            else Toast.makeText(this@LoginActivity, "Sessão expirada. Faça login com a senha.", Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        Toast.makeText(this@LoginActivity, "Faça login manualmente primeiro para usar a digital.", Toast.LENGTH_LONG).show()
                    }
                } catch (e: Exception) {
                    Toast.makeText(this@LoginActivity, "Erro ao acessar cofre seguro.", Toast.LENGTH_SHORT).show()
                }
            }

            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                super.onAuthenticationError(errorCode, errString)
                // Se der erro ou o usuário cancelar, ele apenas fica preso na tela de Login (Seguro!)
            }
        })

        val promptInfo = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Acesso Biométrico")
            .setSubtitle("Use sua digital para continuar")
            .setAllowedAuthenticators(BiometricManager.Authenticators.BIOMETRIC_STRONG or BiometricManager.Authenticators.DEVICE_CREDENTIAL)
            .build()

        biometricPrompt.authenticate(promptInfo)
    }

    private fun irParaHome() {
        startActivity(Intent(this, MainActivity::class.java))
        finish()
    }
}