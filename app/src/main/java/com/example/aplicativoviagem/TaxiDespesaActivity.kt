package com.example.aplicativoviagem

import android.app.DatePickerDialog
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.view.ContextThemeWrapper
import com.example.aplicativoviagem.models.HotelDespesa
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.*
import com.google.gson.Gson
import com.google.gson.JsonObject
import java.net.URL
import java.text.SimpleDateFormat
import java.util.*
import kotlin.concurrent.thread

class TaxiDespesaActivity : AppCompatActivity() {

    private lateinit var etNome: EditText
    private lateinit var etDestinoVinculado: AutoCompleteTextView
    private lateinit var etLocal: AutoCompleteTextView
    private lateinit var etOrigem: EditText
    private lateinit var etDestino: EditText
    private lateinit var etData: EditText
    private lateinit var spMoeda: Spinner
    private lateinit var etValor: EditText
    private lateinit var tvCotacao: TextView
    private lateinit var tvTotal: TextView
    private lateinit var btnSalvar: Button
    private lateinit var btnVoltar: Button

    private var mapaCotacoes = mutableMapOf<String, Double>()
    private val mapaViagensNomesIds = mutableMapOf<String, String>()
    private var idViagemVindaDoFragment: String = ""

    private var idEdicao: String? = null
    private var imagemUrlEdicao: String = "🚕"
    private val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_taxi_despesa)

        iniciarComponentes()
        capturarExtras()
        configurarInterface()
        carregarOpcoesFiltros() // Carrega Viagens e Locais
        buscarCotacoesDinamicas()

        // Se houver ID de edição, busca os dados completos no Firebase
        if (idEdicao != null) carregarDadosParaEdicao()

        btnSalvar.setOnClickListener { validarESalvar() }
        btnVoltar.setOnClickListener { finish() }
    }

    private fun iniciarComponentes() {
        etNome = findViewById(R.id.etNomeTaxi)
        etDestinoVinculado = findViewById(R.id.etDestinoVinculado)
        etLocal = findViewById(R.id.etLocalTaxi)
        etOrigem = findViewById(R.id.etOrigem)
        etDestino = findViewById(R.id.etDestino)
        etData = findViewById(R.id.etDataTaxi)
        spMoeda = findViewById(R.id.spMoeda)
        etValor = findViewById(R.id.etValorTaxi)
        tvCotacao = findViewById(R.id.tvCotacaoDia)
        tvTotal = findViewById(R.id.tvConversaoResultado)
        btnSalvar = findViewById(R.id.btnSalvarTaxi)
        btnVoltar = findViewById(R.id.btnVoltar)
    }

    private fun capturarExtras() {
        idViagemVindaDoFragment = intent.getStringExtra("ID_VIAGEM") ?: ""
        // Aceita ambos os nomes de extra para compatibilidade com os adapters
        idEdicao = intent.getStringExtra("ID_HOTEL") ?: intent.getStringExtra("ID_DESPESA")

        mapaCotacoes["USD"] = intent.getDoubleExtra("COTACAO_DOLAR", 0.0)
        mapaCotacoes["EUR"] = intent.getDoubleExtra("COTACAO_EURO", 0.0)
    }

    private fun carregarDadosParaEdicao() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val ref = FirebaseDatabase.getInstance().getReference("usuarios")
            .child(uid).child("taxis").child(idEdicao!!)

        ref.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val despesa = snapshot.getValue(HotelDespesa::class.java)
                despesa?.let {
                    etNome.setText(it.nome)
                    etValor.setText(it.valorOriginal.toString())
                    etData.setText(it.dataEntrada)
                    etDestinoVinculado.setText(it.destinoVinculado, false)
                    imagemUrlEdicao = it.imagemURL

                    // Trata a string de localização para separar Cidade, Origem e Destino
                    processarLocalizacaoSalva(it.localizacao)

                    // Ajusta Moeda no Spinner
                    val adapter = spMoeda.adapter as ArrayAdapter<String>
                    val pos = adapter.getPosition(it.moeda)
                    if (pos >= 0) spMoeda.setSelection(pos)

                    btnSalvar.text = "Atualizar Corrida"
                }
            }
            override fun onCancelled(error: DatabaseError) {}
        })
    }

    private fun processarLocalizacaoSalva(localizacao: String) {
        if (localizacao.contains(" | ")) {
            val partes = localizacao.split(" | ")
            etLocal.setText(partes[0], false)
            val trajeto = partes[1]
            if (trajeto.contains(" ➔ ")) {
                val tPartes = trajeto.split(" ➔ ")
                etOrigem.setText(tPartes[0])
                etDestino.setText(tPartes.getOrNull(1) ?: "")
            }
        } else if (localizacao.contains(" ➔ ")) {
            val tPartes = localizacao.split(" ➔ ")
            etOrigem.setText(tPartes[0])
            etDestino.setText(tPartes.getOrNull(1) ?: "")
        } else {
            etLocal.setText(localizacao, false)
        }
    }

    private fun configurarInterface() {
        configurarSpinnerComBandeiras()

        etValor.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { calcular() }
            override fun beforeTextChanged(s: CharSequence?, p1: Int, p2: Int, p3: Int) {}
            override fun onTextChanged(s: CharSequence?, p1: Int, p2: Int, p3: Int) {}
        })

        spMoeda.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p0: AdapterView<*>?, p1: View?, p2: Int, p3: Long) { calcular() }
            override fun onNothingSelected(p0: AdapterView<*>?) {}
        }

        etData.setOnClickListener {
            val c = Calendar.getInstance()
            try { if (etData.text.isNotEmpty()) c.time = sdf.parse(etData.text.toString())!! } catch (e: Exception) {}
            DatePickerDialog(ContextThemeWrapper(this, R.style.CalendarioCustom), { _, y, m, d ->
                val sel = Calendar.getInstance().apply { set(y, m, d) }
                etData.setText(sdf.format(sel.time))
            }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
        }

        etDestinoVinculado.setOnClickListener { etDestinoVinculado.showDropDown() }
        etLocal.setOnClickListener { etLocal.showDropDown() }
    }

    private fun configurarSpinnerComBandeiras() {
        val moedasUsuario = MoedaPreferences.buscarMoedas(this).toMutableList()
        if (!moedasUsuario.contains("BRL")) moedasUsuario.add(0, "BRL")

        val adapter = object : ArrayAdapter<String>(this, R.layout.item_spinner_moeda, moedasUsuario) {
            override fun getView(pos: Int, conv: View?, parent: ViewGroup) = criarLinha(pos, conv, parent)
            override fun getDropDownView(pos: Int, conv: View?, parent: ViewGroup) = criarLinha(pos, conv, parent)
            private fun criarLinha(pos: Int, conv: View?, parent: ViewGroup): View {
                val v = conv ?: layoutInflater.inflate(R.layout.item_spinner_moeda, parent, false)
                val m = getItem(pos) ?: ""
                v.findViewById<TextView>(R.id.tvEmojiBandeira).text = if (m == "EUR") "🇪🇺" else gerarEmojiBandeira(m)
                v.findViewById<TextView>(R.id.tvCodigoMoeda).text = m
                return v
            }
        }
        spMoeda.adapter = adapter
    }

    private fun gerarEmojiBandeira(codigoMoeda: String): String {
        if (codigoMoeda.length < 2) return "🏳️"
        val codigoPais = codigoMoeda.substring(0, 2).uppercase()
        return try {
            val firstLetter = Character.codePointAt(codigoPais, 0) - 0x41 + 0x1F1E6
            val secondLetter = Character.codePointAt(codigoPais, 1) - 0x41 + 0x1F1E6
            String(Character.toChars(firstLetter)) + String(Character.toChars(secondLetter))
        } catch (e: Exception) { "🏳️" }
    }

    private fun carregarOpcoesFiltros() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val ref = FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("viagens")

        ref.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val viagens = mutableListOf<String>(); val locais = mutableListOf<String>()
                val mapaBandeiras = mutableMapOf<String, String>()

                for (vDS in snapshot.children) {
                    val nome = vDS.child("nome").getValue(String::class.java) ?: "Viagem"
                    mapaViagensNomesIds[nome] = vDS.key ?: ""
                    viagens.add(nome)
                    vDS.child("destinos").children.forEach { dDS ->
                        val cidade = dDS.child("cidade").getValue(String::class.java) ?: ""
                        val pais = dDS.child("pais").getValue(String::class.java) ?: ""
                        val band = dDS.child("bandeira").getValue(String::class.java) ?: "📍"
                        if (cidade.isNotEmpty()) {
                            val texto = "$band $cidade, $pais"
                            if (!locais.contains(texto)) { locais.add(texto); mapaBandeiras[texto] = band }
                        }
                    }
                }
                etDestinoVinculado.setAdapter(ArrayAdapter(this@TaxiDespesaActivity, android.R.layout.simple_dropdown_item_1line, viagens))
                etLocal.setAdapter(ArrayAdapter(this@TaxiDespesaActivity, android.R.layout.simple_dropdown_item_1line, locais))

                etLocal.setOnItemClickListener { p, _, pos, _ ->
                    imagemUrlEdicao = mapaBandeiras[p.getItemAtPosition(pos) as String] ?: "🚕"
                }

                if (idViagemVindaDoFragment.isNotEmpty()) {
                    val nome = mapaViagensNomesIds.filterValues { it == idViagemVindaDoFragment }.keys.firstOrNull()
                    nome?.let { etDestinoVinculado.setText(it, false) }
                }
            }
            override fun onCancelled(error: DatabaseError) {}
        })
    }

    private fun calcular(): Double {
        val v = etValor.text.toString().replace(",", ".").toDoubleOrNull() ?: 0.0
        val sigla = spMoeda.selectedItem?.toString() ?: "BRL"
        val taxa = if (sigla == "BRL") 1.0 else (mapaCotacoes[sigla] ?: 1.0)
        val total = v * taxa
        tvCotacao.text = if (sigla == "BRL") "Moeda Base: Real" else "Cotação $sigla: R$ ${String.format("%.4f", taxa)}"
        tvTotal.text = "Total: R$ ${String.format("%.2f", total)}"
        return total
    }

    private fun validarESalvar() {
        val nomeViagem = etDestinoVinculado.text.toString().trim()
        val idViagemFinal = mapaViagensNomesIds[nomeViagem] ?: idViagemVindaDoFragment
        val orig = etOrigem.text.toString().trim()
        val dest = etDestino.text.toString().trim()
        val local = etLocal.text.toString().trim()

        if (etNome.text.isEmpty() || nomeViagem.isEmpty() || etData.text.isEmpty() || etValor.text.isEmpty()) {
            Toast.makeText(this, "Preencha os campos obrigatórios!", Toast.LENGTH_SHORT).show()
            return
        }

        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val db = FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("taxis")

        // Se idEdicao existe, atualiza; senão, cria novo ID
        val id = idEdicao ?: db.push().key ?: ""

        val localizacaoFinal = if (orig.isNotEmpty() || dest.isNotEmpty()) {
            if (local.isNotEmpty()) "$local | $orig ➔ $dest" else "$orig ➔ $dest"
        } else local

        val despesa = HotelDespesa(
            id = id,
            idViagem = idViagemFinal,
            nome = etNome.text.toString(),
            destinoVinculado = nomeViagem,
            localizacao = localizacaoFinal,
            categoria = "Taxi/Uber",
            moeda = spMoeda.selectedItem.toString(),
            valorReal = calcular(),
            valorOriginal = etValor.text.toString().replace(",", ".").toDoubleOrNull() ?: 0.0,
            dataEntrada = etData.text.toString(),
            dataSaida = "",
            timestamp = System.currentTimeMillis(),
            imagemURL = imagemUrlEdicao
        )

        db.child(id).setValue(despesa).addOnSuccessListener {
            Toast.makeText(this, "Corrida salva com sucesso!", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun buscarCotacoesDinamicas() {
        thread {
            try {
                val moedas = MoedaPreferences.buscarMoedas(this).filter { it != "BRL" }.joinToString(",") { "$it-BRL" }
                if (moedas.isNotEmpty()) {
                    val json = URL("https://economia.awesomeapi.com.br/last/$moedas").readText()
                    val jsonObject = Gson().fromJson(json, JsonObject::class.java)
                    mapaCotacoes["BRL"] = 1.0
                    MoedaPreferences.buscarMoedas(this).forEach { s ->
                        if (jsonObject.has("${s}BRL")) mapaCotacoes[s] = jsonObject.getAsJsonObject("${s}BRL").get("bid").asString.toDouble()
                    }
                    runOnUiThread { calcular() }
                }
            } catch (e: Exception) {}
        }
    }
}