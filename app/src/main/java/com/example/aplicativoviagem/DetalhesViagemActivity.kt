package com.example.aplicativoviagem

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.aplicativoviagem.models.GastoDetalhado
import com.example.aplicativoviagem.models.GrupoGasto
import com.example.aplicativoviagem.models.ItemRelatorio
import com.google.android.material.datepicker.MaterialDatePicker
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.android.material.textfield.TextInputEditText
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.*
import com.google.gson.Gson
import com.google.gson.JsonObject
import java.net.URL
import java.text.SimpleDateFormat
import java.util.*
import kotlin.concurrent.thread

class DetalhesViagemActivity : AppCompatActivity() {

    private lateinit var rvDetalhes: RecyclerView
    private lateinit var tvTotal: TextView
    private lateinit var editFiltroData: TextInputEditText
    private lateinit var btnLimpar: Button
    private lateinit var fabPdf: FloatingActionButton

    private var nomeDaViagemReal: String = "Geral"

    private val listaBrutaGastos = mutableListOf<GastoDetalhado>()
    private var dataFiltroSelecionada: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_detalhes_viagem)

        tvTotal = findViewById(R.id.tvTotalDetalhes)
        rvDetalhes = findViewById(R.id.rvDetalhesGastos)
        editFiltroData = findViewById(R.id.editFiltroData)
        btnLimpar = findViewById(R.id.btnLimparFiltro)
        fabPdf = findViewById(R.id.fabPdf)

        rvDetalhes.layoutManager = LinearLayoutManager(this)

        configurarLogicaFiltro()

        fabPdf.setOnClickListener {
            if (listaBrutaGastos.isEmpty()) {
                Toast.makeText(this, "Sem dados para exportar", Toast.LENGTH_SHORT).show()
            } else {
                gerarPdfProfissional()
            }
        }

        val idViagem = intent.getStringExtra("ID_VIAGEM") ?: return

        val nomeIntent = intent.getStringExtra("NOME_VIAGEM")
        if (!nomeIntent.isNullOrEmpty()) {
            nomeDaViagemReal = nomeIntent
        } else {
            buscarNomeDaViagemNoBanco(idViagem)
        }

        buscarTodosOsGastos(idViagem)
    }

    private fun buscarNomeDaViagemNoBanco(idViagem: String) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        FirebaseDatabase.getInstance().getReference("usuarios")
            .child(uid).child("viagens").child(idViagem).child("nome")
            .addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val nomeBanco = snapshot.getValue(String::class.java)
                    if (!nomeBanco.isNullOrEmpty()) {
                        nomeDaViagemReal = nomeBanco
                    }
                }
                override fun onCancelled(error: DatabaseError) {}
            })
    }

    private fun buscarTodosOsGastos(idViagem: String) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val rootRef = FirebaseDatabase.getInstance().getReference("usuarios").child(uid)

        val caminhos = listOf(
            "hoteis", "refeicoes", "voos", "taxis", "seguros",
            "internet", "passeios", "mercado", "combustivel",
            "pedagios", "vagas", "compras", "maritimo", "presentes", "publico"
        )

        var processados = 0
        listaBrutaGastos.clear()

        for (caminhoOriginal in caminhos) {
            rootRef.child(caminhoOriginal).addListenerForSingleValueEvent(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val categoriaDesteNo = snapshot.key ?: caminhoOriginal

                    for (ds in snapshot.children) {
                        val idViagemDoGasto = ds.child("idViagem").value?.toString()

                        if (idViagemDoGasto == idViagem) {
                            val localInfo = ds.child("localizacao").value?.toString()
                                ?: ds.child("local").value?.toString()
                                ?: ds.child("nomeHotel").value?.toString()
                                ?: ds.child("cidade").value?.toString()
                                ?: "Local não informado"

                            val vReal = ds.child("valorReal").value.toString().toDoubleOrNull() ?: 0.0
                            val dataGasto = ds.child("dataEntrada").value?.toString()
                                ?: ds.child("data").value?.toString() ?: ""

                            listaBrutaGastos.add(GastoDetalhado(
                                id = ds.key ?: "",
                                categoria = categoriaDesteNo,
                                descricao = ds.child("nome").value?.toString() ?: ds.child("descricao").value?.toString() ?: "Gasto",
                                valorOriginal = ds.child("valorOriginal").value.toString().toDoubleOrNull() ?: 0.0,
                                moeda = ds.child("moeda").value?.toString() ?: "BRL",
                                valorReal = vReal,
                                data = dataGasto,
                                local = localInfo,
                                iconeResource = obterIcone(categoriaDesteNo)
                            ))
                        }
                    }
                    processados++
                    if (processados == caminhos.size) {
                        runOnUiThread { renderizarGrupos() }
                    }
                }
                override fun onCancelled(error: DatabaseError) {}
            })
        }
    }

    private fun renderizarGrupos() {
        val listaFiltrada = if (dataFiltroSelecionada != null) {
            listaBrutaGastos.filter { it.data.contains(dataFiltroSelecionada!!) }
        } else listaBrutaGastos

        tvTotal.text = String.format(Locale("pt", "BR"), "R$ %.2f", listaFiltrada.sumOf { it.valorReal })

        val grupos = listaFiltrada.groupBy { it.categoria }.map { (chave, gastos) ->
            GrupoGasto(
                categoria = mapearNomeExibicao(chave),
                iconeResource = obterIcone(chave),
                subGastos = gastos,
                totalCategoria = gastos.sumOf { it.valorReal }
            )
        }.sortedByDescending { it.totalCategoria }

        rvDetalhes.adapter = GrupoGastoAdapter(grupos)
    }

    private fun mapearNomeExibicao(caminho: String): String {
        return when (caminho.lowercase()) {
            "hoteis" -> "Hospedagem"
            "refeicoes" -> "Alimentação"
            "voos" -> "Passagens Aéreas"
            "taxis" -> "Táxi / Uber"
            "publico" -> "Transporte Público"
            "internet" -> "Internet / Chip"
            "passeios" -> "Lazer e Passeios"
            "pedagios" -> "Pedágios"
            "vagas" -> "Estacionamento"
            "mercado" -> "Supermercado"
            "compras" -> "Compras"
            "maritimo" -> "Marítimo / Barcos"
            "seguros" -> "Seguro Viagem"
            "combustivel" -> "Combustível"
            "presentes" -> "Presentes / Lembranças"
            else -> caminho.replaceFirstChar { it.uppercase() }
        }
    }

    private fun obterIcone(cat: String): Int {
        return when (cat.lowercase()) {
            "hoteis" -> R.drawable.ic_hotel
            "refeicoes" -> R.drawable.ic_refeicao
            "voos" -> R.drawable.ic_flight
            "combustivel" -> R.drawable.ic_fuel
            "pedagios" -> R.drawable.ic_toll
            "vagas" -> R.drawable.estacionamento
            "compras" -> R.drawable.ic_compras
            "internet" -> R.drawable.ic_internet
            "maritimo" -> R.drawable.ic_navio
            "taxis" -> R.drawable.ic_taxi
            "publico" -> R.drawable.transporte_publico
            "seguros" -> R.drawable.ic_seguro
            "passeios" -> R.drawable.ic_passeios
            "presentes" -> R.drawable.presentes
            "mercado" -> {
                try { R.drawable.ic_mercado } catch (e: Exception) { R.drawable.ic_refeicao }
            }
            else -> R.drawable.ic_fuel
        }
    }

    private fun obterBandeira(sigla: String): String {
        return when (sigla.uppercase()) {
            "USD" -> "🇺🇸"; "EUR" -> "🇪🇺"; "GBP" -> "🇬🇧"; "JPY" -> "🇯🇵"; "ARS" -> "🇦🇷"
            "CAD" -> "🇨🇦"; "AUD" -> "🇦🇺"; "CHF" -> "🇨🇭"; "CNY" -> "🇨🇳"; "ILS" -> "🇮🇱"
            "BTC" -> "₿"; "ETH" -> "⟠"; "TRY" -> "🇹🇷"; "RUB" -> "🇷🇺"; "AED" -> "🇦🇪"
            "CLP" -> "🇨🇱"; "COP" -> "🇨🇴"; "MXN" -> "🇲🇽"; "PYG" -> "🇵🇾"; "UYU" -> "UYU"
            "KRW" -> "🇰🇷"; "INR" -> "🇮🇳"; "NZD" -> "🇳🇿"; "PEN" -> "🇵🇪"; "BOB" -> "🇧🇴"
            "ZAR" -> "🇿🇦"; "BRL" -> "🇧🇷"
            else -> "🌐"
        }
    }

    private fun configurarLogicaFiltro() {
        val datePicker = MaterialDatePicker.Builder.datePicker().setTitleText("Filtrar por data").build()
        editFiltroData.setOnClickListener { datePicker.show(supportFragmentManager, "DATE_PICKER") }

        datePicker.addOnPositiveButtonClickListener { selection ->
            val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val dataFormatada = sdf.format(Date(selection))
            editFiltroData.setText(dataFormatada)
            dataFiltroSelecionada = dataFormatada
            renderizarGrupos()
        }

        btnLimpar.setOnClickListener {
            editFiltroData.text = null
            dataFiltroSelecionada = null
            renderizarGrupos()
        }
    }

    private fun gerarPdfProfissional() {
        Toast.makeText(this, "Gerando PDF...", Toast.LENGTH_SHORT).show()
        thread {
            try {
                var totalSeFosseHoje = 0.0
                val totalPagoOriginalmente = listaBrutaGastos.sumOf { it.valorReal }
                val moedasEstrangeiras = listaBrutaGastos.map { it.moeda }.distinct().filter { it.uppercase() != "BRL" }
                val cotacoesAtuais = mutableMapOf<String, Double>()

                if (moForeigns(moedasEstrangeiras)) {
                    val query = moedasEstrangeiras.joinToString(",") { "${it.uppercase()}-BRL" }
                    val json = URL("https://economia.awesomeapi.com.br/last/$query").readText()
                    val jsonObject = Gson().fromJson(json, JsonObject::class.java)
                    moedasEstrangeiras.forEach { moeda ->
                        val chave = "${moSample(moeda)}BRL"
                        if (jsonObject.has(chave)) cotacoesAtuais[moeda.uppercase()] = jsonObject.getAsJsonObject(chave).get("bid").asString.toDouble()
                    }
                }

                listaBrutaGastos.forEach {
                    totalSeFosseHoje += if (cotacoesAtuais.containsKey(it.moeda.uppercase()))
                        it.valorOriginal * cotacoesAtuais[it.moeda.uppercase()]!!
                    else it.valorReal
                }

                runOnUiThread {
                    val itensRelatorio = listaBrutaGastos.map {
                        // Cálculo da cotação exata do momento da compra
                        val cotacaoOriginal = if (it.valorOriginal > 0.0) (it.valorReal / it.valorOriginal) else 1.0
                        val bandeira = obterBandeira(it.moeda)

                        val textoMoeda = if (it.moeda.uppercase() == "BRL") {
                            "$bandeira BRL"
                        } else {
                            "$bandeira ${it.moeda.uppercase()} / ${String.format(Locale("pt", "BR"), "%.2f", cotacaoOriginal)}"
                        }

                        // Formatação do valor original na moeda local
                        val valorOrigTxt = String.format(Locale("pt", "BR"), "%.2f", it.valorOriginal)

                        // NOVO PADRÃO: Data | Categoria | Moeda + Cotação + Bandeira | Valor Original
                        ItemRelatorio(
                            it.descricao,
                            String.format(Locale("pt", "BR"), "%.2f", it.valorReal),
                            "${it.data} | ${mapearNomeExibicao(it.categoria)} | $textoMoeda | $valorOrigTxt",
                            it.valorReal
                        )
                    }

                    ExportadorRelatorio(this@DetalhesViagemActivity).gerarECompartilhar(
                        nomeDaViagemReal,
                        String.format(Locale("pt", "BR"), "%.2f", totalPagoOriginalmente),
                        itensRelatorio,
                        totalPagoOriginalmente,
                        totalSeFosseHoje
                    )
                }
            } catch (e: Exception) {
                runOnUiThread { Toast.makeText(this@DetalhesViagemActivity, "Erro ao gerar PDF", Toast.LENGTH_SHORT).show() }
            }
        }
    }

    private fun moForeigns(list: List<String>): Boolean = list.isNotEmpty()
    private fun moSample(m: String): String = m.uppercase()
}