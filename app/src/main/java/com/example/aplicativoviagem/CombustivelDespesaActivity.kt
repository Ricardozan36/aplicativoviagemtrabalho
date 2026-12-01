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

class CombustivelDespesaActivity : AppCompatActivity() {

    private lateinit var etNome: EditText
    private lateinit var etDestinoVinculado: AutoCompleteTextView
    private lateinit var etLocal: AutoCompleteTextView
    private lateinit var etData: EditText
    private lateinit var etKm: EditText
    private lateinit var spMoeda: Spinner
    private lateinit var etValor: EditText
    private lateinit var tvTotal: TextView
    private lateinit var tvCotacao: TextView

    private var mapaCotacoes = mutableMapOf<String, Double>()
    private val mapaViagensNomesIds = mutableMapOf<String, String>()
    private var idEdicao: String? = null
    private var imagemUrlEdicao: String = "⛽"
    private val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_cadastro_combustivel)

        // Captura ID para modo edição
        idEdicao = intent.getStringExtra("ID_DESPESA") ?: intent.getStringExtra("ID_COMBUSTIVEL")

        iniciarComponentes()
        configurarInterface()
        carregarOpcoesFiltros()
        buscarCotacoesDinamicas()

        if (!idEdicao.isNullOrEmpty()) carregarDadosParaEdicao()
    }

    private fun iniciarComponentes() {
        etNome = findViewById(R.id.etNomeCombustivel)
        etDestinoVinculado = findViewById(R.id.etDestinoVinculadoCombustivel)
        etLocal = findViewById(R.id.etLocalCombustivel)
        etData = findViewById(R.id.etDataCombustivel)
        etKm = findViewById(R.id.etKmCombustivel)
        spMoeda = findViewById(R.id.spMoedaCombustivel)
        etValor = findViewById(R.id.etValorCombustivel)
        tvTotal = findViewById(R.id.tvConversaoResultadoCombustivel)
        tvCotacao = findViewById(R.id.tvCotacaoDiaCombustivel)

        findViewById<Button>(R.id.btnVoltarCombustivel).setOnClickListener { finish() }
        findViewById<Button>(R.id.btnSalvarCombustivel).setOnClickListener { validarESalvar() }
    }

    private fun configurarInterface() {
        configurarSpinnerComBandeiras()

        val watcher = object : TextWatcher {
            override fun afterTextChanged(s: Editable?) { calcular() }
            override fun beforeTextChanged(s: CharSequence?, p1: Int, p2: Int, p3: Int) {}
            override fun onTextChanged(s: CharSequence?, p1: Int, p2: Int, p3: Int) {}
        }
        etValor.addTextChangedListener(watcher)

        spMoeda.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(p0: AdapterView<*>?, p1: View?, p2: Int, p3: Long) { calcular() }
            override fun onNothingSelected(p0: AdapterView<*>?) {}
        }

        etData.setOnClickListener { mostrarCalendario() }
        etDestinoVinculado.setOnClickListener { etDestinoVinculado.showDropDown() }
        etLocal.setOnClickListener { etLocal.showDropDown() }
    }

    private fun carregarDadosParaEdicao() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("combustivel").child(idEdicao!!)
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val despesa = snapshot.getValue(HotelDespesa::class.java)
                    despesa?.let {
                        etNome.setText(it.nome)
                        etValor.setText(it.valorOriginal.toString())
                        etData.setText(it.dataEntrada)
                        etDestinoVinculado.setText(it.destinoVinculado, false)
                        etLocal.setText(it.localizacao, false)
                        etKm.setText(it.dataSaida) // KM armazenado em dataSaida

                        // Sincronizar Moeda
                        val adapter = spMoeda.adapter as? ArrayAdapter<String>
                        val pos = adapter?.getPosition(it.moeda) ?: -1
                        if (pos >= 0) spMoeda.setSelection(pos)

                        findViewById<Button>(R.id.btnSalvarCombustivel).text = "Atualizar"
                        calcular()
                    }
                }
                override fun onCancelled(p0: DatabaseError) {}
            })
    }

    private fun validarESalvar() {
        val nomeViagem = etDestinoVinculado.text.toString().trim()
        val posto = etNome.text.toString().trim()
        val local = etLocal.text.toString().trim()
        val data = etData.text.toString().trim()
        val valorStr = etValor.text.toString().trim()
        val km = etKm.text.toString().trim()

        if (posto.isEmpty() || data.isEmpty() || valorStr.isEmpty() || nomeViagem.isEmpty()) {
            Toast.makeText(this, "Preencha os campos obrigatórios", Toast.LENGTH_SHORT).show()
            return
        }

        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val db = FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("combustivel")
        val id = idEdicao ?: db.push().key ?: ""

        val despesa = HotelDespesa(
            id = id,
            idViagem = mapaViagensNomesIds[nomeViagem] ?: "",
            nome = posto,
            destinoVinculado = nomeViagem,
            localizacao = local,
            categoria = "combustivel",
            moeda = spMoeda.selectedItem.toString(),
            valorReal = calcular(),
            valorOriginal = valorStr.replace(",", ".").toDoubleOrNull() ?: 0.0,
            dataEntrada = data,
            dataSaida = km, // KM salvo aqui
            timestamp = System.currentTimeMillis(),
            imagemURL = imagemUrlEdicao
        )

        db.child(id).setValue(despesa).addOnSuccessListener {
            Toast.makeText(this, "Salvo com sucesso!", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun carregarOpcoesFiltros() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("viagens")
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val viagens = mutableListOf<String>(); val locais = mutableListOf<String>()
                    for (ds in snapshot.children) {
                        val nome = ds.child("nome").getValue(String::class.java) ?: ""
                        mapaViagensNomesIds[nome] = ds.key ?: ""
                        viagens.add(nome)
                        ds.child("destinos").children.forEach { dDS ->
                            val l = "${dDS.child("bandeira").getValue(String::class.java) ?: "📍"} ${dDS.child("cidade").getValue(String::class.java)}, ${dDS.child("pais").getValue(String::class.java)}"
                            if (!locais.contains(l)) locais.add(l)
                        }
                    }
                    etDestinoVinculado.setAdapter(ArrayAdapter(this@CombustivelDespesaActivity, android.R.layout.simple_dropdown_item_1line, viagens))
                    etLocal.setAdapter(ArrayAdapter(this@CombustivelDespesaActivity, android.R.layout.simple_dropdown_item_1line, locais))
                }
                override fun onCancelled(p0: DatabaseError) {}
            })
    }

    private fun calcular(): Double {
        val v = etValor.text.toString().replace(",", ".").toDoubleOrNull() ?: 0.0
        val sigla = spMoeda.selectedItem?.toString() ?: "BRL"
        val taxa = if (sigla == "BRL") 1.0 else (mapaCotacoes[sigla] ?: 1.0)
        val total = v * taxa
        tvCotacao.text = if(sigla == "BRL") "Moeda local" else "Câmbio: 1 $sigla = R$ ${String.format("%.2f", taxa)}"
        tvTotal.text = "Total: R$ ${String.format("%.2f", total)}"
        return total
    }

    private fun mostrarCalendario() {
        val c = Calendar.getInstance()
        DatePickerDialog(ContextThemeWrapper(this, R.style.CalendarioCustom), { _, y, m, d ->
            val sel = Calendar.getInstance().apply { set(y, m, d) }
            etData.setText(sdf.format(sel.time))
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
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
                        val key = "${s}BRL"
                        if (jsonObject.has(key)) mapaCotacoes[s] = jsonObject.getAsJsonObject(key).get("bid").asString.toDouble()
                    }
                    runOnUiThread { calcular() }
                }
            } catch (e: Exception) {}
        }
    }

    private fun configurarSpinnerComBandeiras() {
        val moedas = MoedaPreferences.buscarMoedas(this).toMutableList()
        if (!moedas.contains("BRL")) moedas.add(0, "BRL")
        val adapter = object : ArrayAdapter<String>(this, R.layout.item_spinner_moeda, moedas) {
            override fun getView(pos: Int, conv: View?, parent: ViewGroup) = criarLinha(pos, conv, parent)
            override fun getDropDownView(pos: Int, conv: View?, parent: ViewGroup) = criarLinha(pos, conv, parent)
            private fun criarLinha(pos: Int, conv: View?, parent: ViewGroup): View {
                val v = conv ?: layoutInflater.inflate(R.layout.item_spinner_moeda, parent, false)
                val m = getItem(pos) ?: ""
                v.findViewById<TextView>(R.id.tvCodigoMoeda).text = m
                v.findViewById<TextView>(R.id.tvEmojiBandeira).text = if (m == "EUR") "🇪🇺" else gerarEmojiBandeira(m)
                return v
            }
        }
        spMoeda.adapter = adapter
    }

    private fun gerarEmojiBandeira(c: String): String {
        if (c.length < 2) return "🏳️"
        val cod = c.substring(0, 2).uppercase()
        return String(Character.toChars(Character.codePointAt(cod, 0) - 0x41 + 0x1F1E6)) +
                String(Character.toChars(Character.codePointAt(cod, 1) - 0x41 + 0x1F1E6))
    }
}