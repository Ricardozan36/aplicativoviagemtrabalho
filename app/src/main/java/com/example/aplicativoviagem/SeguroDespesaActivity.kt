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

class SeguroDespesaActivity : AppCompatActivity() {

    private lateinit var etNome: EditText
    private lateinit var etDestinoVinculado: AutoCompleteTextView
    private lateinit var etLocal: AutoCompleteTextView
    private lateinit var etData: EditText
    private lateinit var spMoeda: Spinner
    private lateinit var etValor: EditText
    private lateinit var tvTotal: TextView
    private lateinit var btnSalvar: Button

    private var mapaCotacoes = mutableMapOf<String, Double>()
    private val mapaViagensNomesIds = mutableMapOf<String, String>()
    private var idViagemVindaDoFragment: String = ""
    private var idEdicao: String? = null
    private var imagemUrlEdicao: String = "🛡️"
    private val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_seguro_despesa)

        iniciarComponentes()
        capturarExtras()
        configurarInterface()
        carregarOpcoesFiltros()
        buscarCotacoesDinamicas()

        if (!idEdicao.isNullOrEmpty()) carregarDadosParaEdicao()

        findViewById<Button>(R.id.btnVoltar).setOnClickListener { finish() }
        btnSalvar.setOnClickListener { validarESalvar() }
    }

    private fun iniciarComponentes() {
        etNome = findViewById(R.id.etNomeSeguro)
        etDestinoVinculado = findViewById(R.id.etDestinoVinculado)
        etLocal = findViewById(R.id.etLocalSeguro)
        etData = findViewById(R.id.etDataSeguro)
        spMoeda = findViewById(R.id.spMoeda)
        etValor = findViewById(R.id.etValorSeguro)
        tvTotal = findViewById(R.id.tvTotalSeguro)
        btnSalvar = findViewById(R.id.btnSalvarSeguro)
    }

    private fun capturarExtras() {
        idViagemVindaDoFragment = intent.getStringExtra("ID_VIAGEM") ?: ""
        idEdicao = intent.getStringExtra("ID_DESPESA") ?: intent.getStringExtra("ID_SEGURO")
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
            DatePickerDialog(ContextThemeWrapper(this, R.style.CalendarioCustom), { _, y, m, d ->
                val sel = Calendar.getInstance().apply { set(y, m, d) }
                etData.setText(sdf.format(sel.time))
            }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
        }

        etDestinoVinculado.setOnClickListener { etDestinoVinculado.showDropDown() }
        etLocal.setOnClickListener { etLocal.showDropDown() }
    }

    private fun carregarDadosParaEdicao() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val ref = FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("seguros").child(idEdicao!!)
        ref.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val despesa = snapshot.getValue(HotelDespesa::class.java)
                despesa?.let {
                    runOnUiThread {
                        etNome.setText(it.nome)
                        etValor.setText(it.valorOriginal.toString())
                        etData.setText(it.dataEntrada)
                        etDestinoVinculado.setText(it.destinoVinculado, false)
                        etLocal.setText(it.localizacao, false)

                        val adapterMoeda = spMoeda.adapter as? ArrayAdapter<String>
                        val pos = adapterMoeda?.getPosition(it.moeda) ?: -1
                        if (pos >= 0) spMoeda.setSelection(pos)

                        btnSalvar.text = "Atualizar Seguro"
                        calcular()
                    }
                }
            }
            override fun onCancelled(p0: DatabaseError) {}
        })
    }

    private fun validarESalvar() {
        val nomeViagem = etDestinoVinculado.text.toString().trim()
        val localizacao = etLocal.text.toString().trim()

        if (etNome.text.isEmpty() || nomeViagem.isEmpty() || etData.text.isEmpty()) {
            Toast.makeText(this, "Preencha os campos obrigatórios!", Toast.LENGTH_SHORT).show()
            return
        }

        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val db = FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("seguros")
        val id = idEdicao ?: db.push().key ?: ""

        val despesa = HotelDespesa(
            id = id,
            idViagem = mapaViagensNomesIds[nomeViagem] ?: idViagemVindaDoFragment,
            nome = etNome.text.toString(),
            destinoVinculado = nomeViagem,
            localizacao = localizacao,
            categoria = "seguros",
            moeda = spMoeda.selectedItem.toString(),
            valorReal = calcular(),
            valorOriginal = etValor.text.toString().replace(",", ".").toDoubleOrNull() ?: 0.0,
            dataEntrada = etData.text.toString(),
            timestamp = System.currentTimeMillis(),
            imagemURL = imagemUrlEdicao
        )
        db.child(id).setValue(despesa).addOnSuccessListener {
            Toast.makeText(this, "Seguro salvo com sucesso!", Toast.LENGTH_SHORT).show()
            finish()
        }
    }

    private fun carregarOpcoesFiltros() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val ref = FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("viagens")
        ref.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val viagens = mutableListOf<String>(); val locais = mutableListOf<String>()
                for (vDS in snapshot.children) {
                    val nome = vDS.child("nome").getValue(String::class.java) ?: "Viagem"
                    mapaViagensNomesIds[nome] = vDS.key ?: ""
                    viagens.add(nome)
                    vDS.child("destinos").children.forEach { dDS ->
                        val l = "${dDS.child("bandeira").getValue(String::class.java) ?: "📍"} ${dDS.child("cidade").getValue(String::class.java)}, ${dDS.child("pais").getValue(String::class.java)}"
                        if (!locais.contains(l)) locais.add(l)
                    }
                }
                etDestinoVinculado.setAdapter(ArrayAdapter(this@SeguroDespesaActivity, android.R.layout.simple_dropdown_item_1line, viagens))
                etLocal.setAdapter(ArrayAdapter(this@SeguroDespesaActivity, android.R.layout.simple_dropdown_item_1line, locais))

                if (idViagemVindaDoFragment.isNotEmpty()) {
                    val nome = mapaViagensNomesIds.filterValues { it == idViagemVindaDoFragment }.keys.firstOrNull()
                    nome?.let { etDestinoVinculado.setText(it, false) }
                }
            }
            override fun onCancelled(error: DatabaseError) {}
        })
    }

    private fun configurarSpinnerComBandeiras() {
        val moedasUsuario = MoedaPreferences.buscarMoedas(this).toMutableList()
        if (!moedasUsuario.contains("BRL")) moedasUsuario.add(0, "BRL")

        val adapter = object : ArrayAdapter<String>(this, R.layout.item_spinner_moeda, moedasUsuario) {
            override fun getView(pos: Int, conv: View?, parent: ViewGroup) = criarLinha(pos, conv, parent)
            override fun getDropDownView(pos: Int, conv: View?, parent: ViewGroup) = criarLinha(pos, conv, parent)
            private fun criarLinha(pos: Int, conv: View?, parent: ViewGroup): View {
                val v = conv ?: layoutInflater.inflate(R.layout.item_spinner_moeda, parent, false)
                val moeda = getItem(pos) ?: ""
                v.findViewById<TextView>(R.id.tvCodigoMoeda).text = moeda
                v.findViewById<TextView>(R.id.tvEmojiBandeira).text = if (moeda == "EUR") "🇪🇺" else gerarEmojiBandeira(moeda)
                return v
            }
        }
        spMoeda.adapter = adapter
    }

    private fun gerarEmojiBandeira(codigoMoeda: String): String {
        if (codigoMoeda.length < 2) return "🏳️"
        val cod = codigoMoeda.substring(0, 2).uppercase()
        return try {
            val f = Character.codePointAt(cod, 0) - 0x41 + 0x1F1E6
            val s = Character.codePointAt(cod, 1) - 0x41 + 0x1F1E6
            String(Character.toChars(f)) + String(Character.toChars(s))
        } catch (e: Exception) { "🏳️" }
    }

    private fun calcular(): Double {
        val v = etValor.text.toString().replace(",", ".").toDoubleOrNull() ?: 0.0
        val sigla = spMoeda.selectedItem?.toString() ?: "BRL"
        val taxa = if (sigla == "BRL") 1.0 else (mapaCotacoes[sigla] ?: 1.0)
        val total = v * taxa
        tvTotal.text = "Total: R$ ${String.format("%.2f", total)}"
        return total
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