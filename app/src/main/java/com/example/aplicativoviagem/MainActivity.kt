package com.example.aplicativoviagem

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.widget.ImageButton
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.viewpager2.widget.ViewPager2
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.google.firebase.auth.FirebaseAuth
import com.google.gson.Gson
import com.google.gson.JsonObject
import java.io.File
import java.io.FileOutputStream
import java.net.URL
import java.text.SimpleDateFormat
import java.util.*
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

interface OnCotacaoAtualizada {
    fun onAtualizar(usd: Double, eur: Double, data: String)
    fun onAtualizarDinamico(cotacoes: Map<String, Double>, data: String)
}

class MainActivity : AppCompatActivity() {

    private lateinit var viewPager: ViewPager2
    private var backPressedTime: Long = 0
    private val BACK_PRESS_INTERVAL: Long = 2000

    var ultimaDataCotacao: String = ""
    var mapaUltimasCotacoes: Map<String, Double> = mutableMapOf()
    private var idViagemSelecionada: String = ""

    private var tempoUltimoAcesso: Long = 0L

    val carregarFotoLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let { uriSelecionada ->
            val uid = FirebaseAuth.getInstance().currentUser?.uid ?: "default"
            try {
                val inputStream = contentResolver.openInputStream(uriSelecionada)
                val arquivoLocal = File(filesDir, "foto_perfil_$uid.jpg")
                val outputStream = FileOutputStream(arquivoLocal)

                inputStream?.use { input ->
                    outputStream.use { output ->
                        input.copyTo(output)
                    }
                }

                val sharedPrefs = getSharedPreferences("DadosUsuario", Context.MODE_PRIVATE)
                sharedPrefs.edit().putString("fotoPerfilUri", arquivoLocal.absolutePath).apply()

                recreate()
            } catch (e: Exception) {
                e.printStackTrace()
                Toast.makeText(this, "Erro ao guardar foto", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (FirebaseAuth.getInstance().currentUser == null) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        val prefs = getSharedPreferences("ConfiguracoesAppPrefs", Context.MODE_PRIVATE)
        if (prefs.getBoolean("tema_escuro", false)) {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
        } else {
            AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_NO)
        }

        setContentView(R.layout.activity_main)

        val callback = object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                if (backPressedTime + BACK_PRESS_INTERVAL > System.currentTimeMillis()) {
                    finishAffinity()
                } else {
                    Toast.makeText(baseContext, "Clique novamente para sair", Toast.LENGTH_SHORT).show()
                }
                backPressedTime = System.currentTimeMillis()
            }
        }
        onBackPressedDispatcher.addCallback(this, callback)

        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = Color.TRANSPARENT
        val windowInsetsController = WindowCompat.getInsetsController(window, window.decorView)
        windowInsetsController?.isAppearanceLightStatusBars = true

        viewPager = findViewById(R.id.viewPagerPrincipal)
        viewPager.adapter = ViewPagerAdapter(this)
        viewPager.offscreenPageLimit = 2

        configurarCliquesTarja()
        buscarCotacoes()

        solicitarPermissaoNotificacao()
        agendarMonitoramentoDeCotacao()

        val testWorkRequest = OneTimeWorkRequestBuilder<CotacaoWorker>().build()
        WorkManager.getInstance(this).enqueue(testWorkRequest)

        tempoUltimoAcesso = System.currentTimeMillis()
    }

    override fun onPause() {
        super.onPause()
        tempoUltimoAcesso = System.currentTimeMillis()
    }

    override fun onResume() {
        super.onResume()
        val prefs = getSharedPreferences("ConfiguracoesAppPrefs", Context.MODE_PRIVATE)
        if (!prefs.getBoolean("exigir_biometria", false)) return

        val tempoAusente = System.currentTimeMillis() - tempoUltimoAcesso

        // Se ficou fora por mais de 10 segundos, expulsa de volta pro Login!
        if (tempoUltimoAcesso != 0L && tempoAusente > 10000) {
            val intent = Intent(this, LoginActivity::class.java)
            intent.putExtra("BLOQUEIO_TEMPO", true)
            startActivity(intent)
            finish()
        }
    }

    private fun agendarMonitoramentoDeCotacao() {
        val workRequest = PeriodicWorkRequestBuilder<CotacaoWorker>(2, TimeUnit.HOURS)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork("MonitorarCotacao", ExistingPeriodicWorkPolicy.KEEP, workRequest)
    }

    private fun solicitarPermissaoNotificacao() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (ContextCompat.checkSelfPermission(this, android.Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                ActivityCompat.requestPermissions(this, arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 101)
            }
        }
    }

    fun atualizarIdViagemSelecionada(id: String) { this.idViagemSelecionada = id }
    fun obterIdViagemSelecionada(): String { return idViagemSelecionada }

    fun obterNomeUsuario(): String {
        val sharedPrefs = getSharedPreferences("DadosUsuario", Context.MODE_PRIVATE)
        return sharedPrefs.getString("nomeSalvo", null) ?:
        FirebaseAuth.getInstance().currentUser?.displayName?.split(" ")?.firstOrNull() ?: "Viajante"
    }

    fun buscarCotacoes(viewAnimacao: View? = null) {
        viewAnimacao?.animate()?.rotationBy(360f)?.setDuration(600)?.start()
        thread {
            try {
                val moedasParaBuscar = MoedaPreferences.buscarMoedas(this@MainActivity)

                if (moedasParaBuscar.isEmpty()) {
                    runOnUiThread {
                        supportFragmentManager.fragments.forEach { fragment ->
                            if (fragment is OnCotacaoAtualizada) {
                                fragment.onAtualizarDinamico(emptyMap(), "Sem moedas")
                            }
                        }
                    }
                    return@thread
                }

                val novosResultados = mutableMapOf<String, Double>()

                moedasParaBuscar.filter { it != "BRL" }.forEach { sigla ->
                    try {
                        val url = "https://economia.awesomeapi.com.br/last/$sigla-BRL"
                        val json = URL(url).readText()
                        val jsonObject = Gson().fromJson(json, JsonObject::class.java)
                        val chave = "${sigla}BRL"
                        if (jsonObject.has(chave)) {
                            novosResultados[sigla] = jsonObject.getAsJsonObject(chave).get("bid").asString.toDouble()
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }

                mapaUltimasCotacoes = novosResultados
                ultimaDataCotacao = SimpleDateFormat("dd/MM HH:mm", Locale.getDefault()).format(Date())

                runOnUiThread {
                    supportFragmentManager.fragments.forEach { fragment ->
                        if (fragment is OnCotacaoAtualizada) {
                            fragment.onAtualizarDinamico(mapaUltimasCotacoes, ultimaDataCotacao)
                        }
                    }
                    if (novosResultados.isEmpty() && moedasParaBuscar.isNotEmpty()) {
                        Toast.makeText(this@MainActivity, "Serviço de cotações indisponível no momento.", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }
    }

    private fun configurarCliquesTarja() {
        findViewById<ImageButton>(R.id.btnHomeTarja)?.setOnClickListener { viewPager.currentItem = 0 }
        findViewById<ImageButton>(R.id.btnMapaTarja)?.setOnClickListener { abrirGoogleMapsNoLocalAtual() }
        findViewById<ImageButton>(R.id.btnTempoTarja)?.setOnClickListener {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com/search?q=previsao+do+tempo+atual")))
        }
        findViewById<ImageButton>(R.id.btnCalculadoraTarja)?.setOnClickListener {
            startActivity(Intent(this, CalculadoraActivity::class.java))
        }
        findViewById<ImageButton>(R.id.btnPesquisaTarja)?.setOnClickListener {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://www.google.com")))
        }
        findViewById<ImageButton>(R.id.btnSobreTarja)?.setOnClickListener {
            startActivity(Intent(this, SobreActivity::class.java))
        }
    }

    private fun abrirGoogleMapsNoLocalAtual() {
        val mapIntent = Intent(Intent.ACTION_VIEW, Uri.parse("geo:0,0"))
        mapIntent.setPackage("com.google.android.apps.maps")
        try { startActivity(mapIntent) } catch (e: Exception) {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("http://google.com/maps")))
        }
    }

    fun realizarSair() {
        val auth = FirebaseAuth.getInstance()
        val usuarioAtual = auth.currentUser

        if (usuarioAtual != null && !usuarioAtual.email.isNullOrEmpty()) {
            val prefs = getSharedPreferences("ConfiguracoesApp", Context.MODE_PRIVATE)
            prefs.edit().putString("ULTIMO_EMAIL_LOGADO", usuarioAtual.email).apply()
        }
        auth.signOut()

        val intent = Intent(this, LoginActivity::class.java)
        intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        startActivity(intent)
        finish()
    }

    fun navegarPara(posicao: Int) { viewPager.currentItem = posicao }
}