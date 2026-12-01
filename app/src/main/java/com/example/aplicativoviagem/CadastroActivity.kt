package com.example.aplicativoviagem

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.util.Base64
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.google.android.material.button.MaterialButton // NOVO IMPORT
import com.google.android.material.imageview.ShapeableImageView
import com.google.android.material.textfield.TextInputEditText // NOVO IMPORT
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.database.FirebaseDatabase
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream

class CadastroActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private var imageUri: Uri? = null

    // Seletor de Imagem
    private val pickImage = registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        uri?.let {
            imageUri = it
            findViewById<ShapeableImageView>(R.id.ivFotoCadastro).setImageURI(it)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_cadastro)

        auth = FirebaseAuth.getInstance()

        val ivFoto = findViewById<ShapeableImageView>(R.id.ivFotoCadastro)
        val tvAlterar = findViewById<TextView>(R.id.tvAlterarFoto)

        // Mapeamento atualizado para os componentes do Material Design
        val etNome = findViewById<TextInputEditText>(R.id.etNomeCadastro)
        val etEmail = findViewById<TextInputEditText>(R.id.etEmailCadastro)
        val etTelefone = findViewById<TextInputEditText>(R.id.etTelefoneCadastro)
        val etSenha = findViewById<TextInputEditText>(R.id.etSenhaCadastro)
        val etConfirmar = findViewById<TextInputEditText>(R.id.etConfirmarSenhaCadastro)
        val btnCadastrar = findViewById<MaterialButton>(R.id.btnCadastrar)

        // Configuração da Foto
        ivFoto.setOnClickListener { pickImage.launch("image/*") }
        tvAlterar.setOnClickListener { pickImage.launch("image/*") }

        // Máscara de Telefone
        etTelefone.addTextChangedListener(PhoneMaskWatcher(etTelefone))

        btnCadastrar.setOnClickListener {
            var nome = etNome.text.toString().trim()
            var email = etEmail.text.toString().trim()
            val telComMascara = etTelefone.text.toString().trim()
            val senha = etSenha.text.toString().trim()
            val confirmar = etConfirmar.text.toString().trim()
            val telApenasNumeros = telComMascara.replace("[^\\d]".toRegex(), "")

            // CORREÇÃO DINÂMICA: Se o usuário trocou a ordem dos campos no XML
            if (!email.contains("@") && nome.contains("@")) {
                val temp = email
                email = nome
                nome = temp
            }

            // Validações
            if (nome.isEmpty() || email.isEmpty() || senha.isEmpty()) {
                Toast.makeText(this, "Preencha todos os campos!", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (!email.contains("@") || !email.contains(".")) {
                Toast.makeText(this, "Erro: O campo e-mail contém '$email' e é inválido.", Toast.LENGTH_LONG).show()
                return@setOnClickListener
            }

            if (telApenasNumeros.length != 11) {
                Toast.makeText(this, "Telefone inválido (DDD + 9 dígitos)", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (senha != confirmar) {
                Toast.makeText(this, "As senhas não coincidem", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // Iniciar Registro no Firebase Auth
            auth.createUserWithEmailAndPassword(email, senha).addOnCompleteListener { task ->
                if (task.isSuccessful) {
                    val uid = auth.currentUser?.uid ?: ""

                    // Converte a foto para Base64 se ela existir
                    var fotoBase64 = ""
                    if (imageUri != null) {
                        fotoBase64 = converterUriParaBase64(imageUri!!)
                    }

                    // Salva tudo no Realtime Database e passa a senha para salvar no cofre seguro depois
                    salvarDadosNoBanco(uid, nome, email, telComMascara, fotoBase64, senha)

                } else {
                    if (task.exception is FirebaseAuthUserCollisionException) {
                        Toast.makeText(this, "E-mail já cadastrado.", Toast.LENGTH_SHORT).show()
                    } else {
                        Toast.makeText(this, "Erro Firebase: ${task.exception?.message}", Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
    }

    // Função interna para converter a imagem selecionada em uma String de texto
    private fun converterUriParaBase64(uri: Uri): String {
        return try {
            val imageStream: InputStream? = contentResolver.openInputStream(uri)
            val selectedImage = BitmapFactory.decodeStream(imageStream)

            // Comprime a imagem para não estourar o limite de tamanho do nó do banco
            val baos = ByteArrayOutputStream()
            selectedImage.compress(Bitmap.CompressFormat.JPEG, 70, baos)
            val b = baos.toByteArray()

            Base64.encodeToString(b, Base64.DEFAULT)
        } catch (e: Exception) {
            e.printStackTrace()
            ""
        }
    }

    // Função de persistência no Realtime Database
    private fun salvarDadosNoBanco(uid: String, nome: String, email: String, tel: String, fotoBase64: String, senhaParaCofre: String) {
        val usuarioMap = mapOf(
            "nome" to nome,
            "email" to email,
            "telefone" to tel,
            "fotoUrl" to fotoBase64
        )

        FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("perfil").setValue(usuarioMap)
            .addOnSuccessListener {
                Toast.makeText(this, "Cadastro finalizado com sucesso!", Toast.LENGTH_SHORT).show()

                // Salva as credenciais no cofre seguro AGORA, pois o cadastro deu certo
                salvarCredenciaisSeguras(email, senhaParaCofre)

                // PREPARA O E-MAIL PARA ENVIAR DE VOLTA À TELA DE LOGIN
                val intentRetorno = Intent()
                intentRetorno.putExtra("EMAIL_CADASTRADO", email)
                setResult(RESULT_OK, intentRetorno)

                finish() // Encerra o cadastro e volta para a tela de Login
            }
            .addOnFailureListener { e ->
                Toast.makeText(this, "Erro ao salvar dados: ${e.message}", Toast.LENGTH_LONG).show()
            }
    }

    // Função atualizada para salvar no cofre seguro com prevenção de quebra de chaves
    private fun salvarCredenciaisSeguras(email: String, senha: String) {
        try {
            val masterKey = MasterKey.Builder(this)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()

            val sharedPreferences = EncryptedSharedPreferences.create(
                this,
                "credenciais_viagem",
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
            )

            sharedPreferences.edit()
                .putString("email_salvo", email)
                .putString("senha_salva", senha)
                .apply()

        } catch (e: Exception) {
            e.printStackTrace()
            // Caso ocorra o erro de segurança, deletamos o arquivo corrompido e tentamos novamente
            val sharedPrefsFile = File(applicationContext.filesDir.parent + "/shared_prefs/credenciais_viagem.xml")
            if (sharedPrefsFile.exists()) {
                sharedPrefsFile.delete()
                // Chama a função novamente após limpar o arquivo problemático
                salvarCredenciaisSeguras(email, senha)
            } else {
                Toast.makeText(this, "Aviso: Não foi possível salvar credenciais no cofre seguro.", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // Classe da Máscara de Telefone
    private class PhoneMaskWatcher(private val editText: EditText) : TextWatcher {
        private var isUpdating = false
        override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
        override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
        override fun afterTextChanged(s: Editable?) {
            if (isUpdating) return
            isUpdating = true
            val str = s.toString().replace("[^\\d]".toRegex(), "")
            val formatted = StringBuilder()
            if (str.isNotEmpty()) {
                formatted.append("(")
                if (str.length > 2) {
                    formatted.append(str.substring(0, 2)).append(") ")
                    if (str.length > 7) {
                        formatted.append(str.substring(2, 7)).append("-").append(str.substring(7, minOf(str.length, 11)))
                    } else {
                        formatted.append(str.substring(2))
                    }
                } else {
                    formatted.append(str)
                }
            }
            editText.setText(formatted.toString())
            editText.setSelection(formatted.length)
            isUpdating = false
        }
    }
}