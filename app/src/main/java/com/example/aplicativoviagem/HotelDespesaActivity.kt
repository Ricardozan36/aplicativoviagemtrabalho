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

class HotelDespesaActivity : AppCompatActivity() {

    private lateinit var etNome: EditText
    private lateinit var etDestinoVinculado: AutoCompleteTextView
    private lateinit var etLocal: AutoCompleteTextView
    private lateinit var etDataEntrada: EditText
    private lateinit var etDataSaida: EditText
    private lateinit var spMoeda: Spinner
    private lateinit var etValor: EditText
    private lateinit var tvCotacaoDia: TextView
    private lateinit var tvConversaoResultado: TextView
    private lateinit var btnSalvar: Button

    private var mapaCotacoes = mutableMapOf<String, Double>()
    private val mapaViagensNomesIds = mutableMapOf<String, String>()
    private var idViagemVindaDoFragment: String = ""
    private var idEdicao: String? = null
    private var categoria: String = "Hotel"
    private var imagemUrlEdicao: String = "📍"

    private var calendarEntrada: Calendar? = null
    private var calendarSaida: Calendar? = null
    private val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_hotel_despesa)

        iniciarComponentes()
        capturarExtras()
        configurarInterface()
        carregarOpcoesFiltros()
        buscarCotacoesDinamicas()

        // Se houver ID de edição, busca os dados completos no Firebase
        if (!idEdicao.isNullOrEmpty()) {
            carregarDadosParaEdicao()
        }

        findViewById<Button>(R.id.btnVoltar).setOnClickListener { finish() }
        btnSalvar.setOnClickListener { salvarNoFirebase() }
    }

    private fun iniciarComponentes() {
        etNome = findViewById(R.id.etNomeHotel)
        etDestinoVinculado = findViewById(R.id.etDestinoVinculado)
        etLocal = findViewById(R.id.etLocalHotel)
        etDataEntrada = findViewById(R.id.etDataEntrada)
        etDataSaida = findViewById(R.id.etDataSaida)
        spMoeda = findViewById(R.id.spMoeda)
        etValor = findViewById(R.id.etValorReal)
        tvCotacaoDia = findViewById(R.id.tvCotacaoDia)
        tvConversaoResultado = findViewById(R.id.tvConversaoResultado)
        btnSalvar = findViewById(R.id.btnSalvarHotel)
    }

    private fun capturarExtras() {
        idViagemVindaDoFragment = intent.getStringExtra("ID_VIAGEM") ?: ""
        categoria = intent.getStringExtra("CATEGORIA_SELECIONADA") ?: "Hotel"
        // Alinhamento de chaves para aceitar o que vier do Fragment/Adapter
        idEdicao = intent.getStringExtra("ID_HOTEL") ?: intent.getStringExtra("ID_DESPESA")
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

        etDataEntrada.setOnClickListener { abrirCalendario(etDataEntrada, true) }
        etDataSaida.setOnClickListener { abrirCalendario(etDataSaida, false) }

        etDestinoVinculado.setOnClickListener { etDestinoVinculado.showDropDown() }
        etLocal.setOnClickListener { etLocal.showDropDown() }
    }

    private fun carregarDadosParaEdicao() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        // No hotel, o caminho no Firebase é sempre "hoteis"
        val ref = FirebaseDatabase.getInstance().getReference("usuarios")
            .child(uid).child("hoteis").child(idEdicao!!)

        ref.addListenerForSingleValueEvent(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val despesa = snapshot.getValue(HotelDespesa::class.java)
                despesa?.let {
                    runOnUiThread {
                        etNome.setText(it.nome)
                        etValor.setText(it.valorOriginal.toString())
                        etLocal.setText(it.localizacao, false)
                        etDestinoVinculado.setText(it.destinoVinculado, false)
                        etDataEntrada.setText(it.dataEntrada)
                        etDataSaida.setText(it.dataSaida)
                        imagemUrlEdicao = it.imagemURL

                        // Sincroniza Moeda
                        val adapter = spMoeda.adapter as? ArrayAdapter<String>
                        val pos = adapter?.getPosition(it.moeda) ?: -1
                        if (pos >= 0) spMoeda.setSelection(pos)

                        // Sincroniza Calendários Internos
                        try {
                            if (!it.dataEntrada.isNullOrEmpty()) {
                                calendarEntrada = Calendar.getInstance().apply { time = sdf.parse(it.dataEntrada)!! }
                            }
                            if (!it.dataSaida.isNullOrEmpty()) {
                                calendarSaida = Calendar.getInstance().apply { time = sdf.parse(it.dataSaida)!! }
                            }
                        } catch (e: Exception) {}

                        btnSalvar.text = "Atualizar"
                        calcular()
                    }
                }
            }
            override fun onCancelled(error: DatabaseError) {
                Toast.makeText(this@HotelDespesaActivity, "Erro ao carregar dados", Toast.LENGTH_SHORT).show()
            }
        })
    }

    private fun salvarNoFirebase() {
        val nomeViagem = etDestinoVinculado.text.toString()
        val idViagemFinal = mapaViagensNomesIds[nomeViagem] ?: idViagemVindaDoFragment

        // Validação de campos vazios
        if (etNome.text.isEmpty() || nomeViagem.isEmpty() || etDataEntrada.text.isEmpty()) {
            Toast.makeText(this, "Preencha os campos obrigatórios", Toast.LENGTH_SHORT).show()
            return
        }

        // VALIDAÇÃO DE DATA: Impede salvar se a saída for antes da entrada
        if (calendarEntrada != null && calendarSaida != null) {
            if (calendarSaida!!.before(calendarEntrada)) {
                Toast.makeText(this, "A data de saída deve ser após a entrada!", Toast.LENGTH_SHORT).show()
                return
            }
        }

        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val db = FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("hoteis")

        val id = idEdicao ?: db.push().key ?: ""

        // Criando o objeto com as datas capturadas dos EditTexts
        val despesa = HotelDespesa(
            id = id,
            idViagem = idViagemFinal,
            nome = etNome.text.toString(),
            destinoVinculado = nomeViagem,
            localizacao = etLocal.text.toString(),
            categoria = "Hotel", // Força a categoria como Hotel
            moeda = spMoeda.selectedItem.toString(),
            valorReal = calcular(), // Pega o valor já convertido
            valorOriginal = etValor.text.toString().replace(",", ".").toDoubleOrNull() ?: 0.0,
            dataEntrada = etDataEntrada.text.toString(), // Salva "dd/MM/yyyy"
            dataSaida = etDataSaida.text.toString(),   // Salva "dd/MM/yyyy"
            timestamp = System.currentTimeMillis(),
            imagemURL = imagemUrlEdicao
        )

        db.child(id).setValue(despesa).addOnSuccessListener {
            Toast.makeText(this, "Despesa salva com sucesso!", Toast.LENGTH_SHORT).show()
            finish()
        }.addOnFailureListener {
            Toast.makeText(this, "Erro ao salvar: ${it.message}", Toast.LENGTH_SHORT).show()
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
                        val local = "${dDS.child("bandeira").getValue(String::class.java) ?: "📍"} ${dDS.child("cidade").getValue(String::class.java)}, ${dDS.child("pais").getValue(String::class.java)}"
                        if (!locais.contains(local)) locais.add(local)
                    }
                }
                etDestinoVinculado.setAdapter(ArrayAdapter(this@HotelDespesaActivity, android.R.layout.simple_dropdown_item_1line, viagens))
                etLocal.setAdapter(ArrayAdapter(this@HotelDespesaActivity, android.R.layout.simple_dropdown_item_1line, locais))

                if (idViagemVindaDoFragment.isNotEmpty()) {
                    val nome = mapaViagensNomesIds.filterValues { it == idViagemVindaDoFragment }.keys.firstOrNull()
                    nome?.let { etDestinoVinculado.setText(it, false) }
                }
            }
            override fun onCancelled(p0: DatabaseError) {}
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
                v.findViewById<TextView>(R.id.tvEmojiBandeira).text = if (moeda == "EUR") "🇪🇺" else gerarEmojiBandeira(moeda)
                v.findViewById<TextView>(R.id.tvCodigoMoeda).text = moeda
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

    private fun abrirCalendario(ed: EditText, isEntrada: Boolean) {
        // 1. Define qual data mostrar ao abrir o seletor
        val c = if (isEntrada) {
            calendarEntrada ?: Calendar.getInstance()
        } else {
            calendarSaida ?: calendarEntrada ?: Calendar.getInstance()
        }

        val dialog = DatePickerDialog(ContextThemeWrapper(this, R.style.CalendarioCustom), { _, y, m, d ->
            val sel = Calendar.getInstance().apply {
                set(Calendar.YEAR, y)
                set(Calendar.MONTH, m)
                set(Calendar.DAY_OF_MONTH, d)
                // Zera horas/minutos para comparação precisa de dias
                set(Calendar.HOUR_OF_DAY, 0)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }

            if (isEntrada) {
                calendarEntrada = sel
                ed.setText(sdf.format(sel.time))

                // Se a nova entrada for maior que a saída já existente, limpa a saída para forçar nova escolha
                calendarSaida?.let {
                    if (sel.after(it)) {
                        calendarSaida = null
                        etDataSaida.setText("")
                    }
                }
            } else {
                calendarSaida = sel
                ed.setText(sdf.format(sel.time))
            }
            calcular()
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH))

        // 2. A MÁGICA: Impede selecionar datas anteriores no calendário
        if (!isEntrada && calendarEntrada != null) {
            dialog.datePicker.minDate = calendarEntrada!!.timeInMillis
        } else if (isEntrada) {
            // Opcional: Impede selecionar datas passadas para entrada (check-in)
            // dialog.datePicker.minDate = System.currentTimeMillis()
        }

        dialog.show()
    }

    private fun buscarCotacoesDinamicas() {
        thread {
            try {
                val moedas = MoedaPreferences.buscarMoedas(this).joinToString(",") { "$it-BRL" }
                if (moedas.isNotEmpty()) {
                    val json = URL("https://economia.awesomeapi.com.br/last/$moedas").readText()
                    val jsonObject = Gson().fromJson(json, JsonObject::class.java)
                    mapaCotacoes["BRL"] = 1.0
                    jsonObject.keySet().forEach { key ->
                        val code = key.substring(0, 3)
                        mapaCotacoes[code] = jsonObject.getAsJsonObject(key).get("bid").asString.toDouble()
                    }
                    runOnUiThread { calcular() }
                }
            } catch (e: Exception) {}
        }
    }

    private fun calcular(): Double {
        val v = etValor.text.toString().replace(",", ".").toDoubleOrNull() ?: 0.0
        val sigla = spMoeda.selectedItem?.toString() ?: "BRL"
        val taxa = mapaCotacoes[sigla] ?: 1.0
        val total = v * taxa
        tvConversaoResultado.text = "Total: R$ ${String.format("%.2f", total)}"
        return total
    }
}