package com.example.aplicativoviagem

import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.text.Html
import android.text.InputType
import android.util.Base64
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import com.example.aplicativoviagem.models.Viagem
import com.github.mikephil.charting.charts.HorizontalBarChart
import com.github.mikephil.charting.components.XAxis
import com.github.mikephil.charting.data.BarData
import com.github.mikephil.charting.data.BarDataSet
import com.github.mikephil.charting.data.BarEntry
import com.github.mikephil.charting.formatter.IndexAxisValueFormatter
import com.github.mikephil.charting.formatter.ValueFormatter
import com.google.android.material.button.MaterialButton
import com.google.android.material.imageview.ShapeableImageView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.*
import java.io.ByteArrayOutputStream

class HomeFragment : Fragment(), OnCotacaoAtualizada {

    private lateinit var dbRef: DatabaseReference
    private var uidLogado: String? = null

    private lateinit var spinnerDestino: Spinner
    private lateinit var graficoCategorias: HorizontalBarChart
    private lateinit var tvDataCotacao: TextView
    private lateinit var tvResumoGastos: TextView
    private lateinit var containerMoedas: GridLayout
    private lateinit var ivFotoPerfil: ShapeableImageView
    private lateinit var tvNomeUsuario: TextView
    private var bitmapFotoAtual: Bitmap? = null

    private val PREFS_NAME = "ConfiguracoesApp"
    private val KEY_ULTIMA_VIAGEM = "ultima_viagem_id"

    private val listaCoresCustom = listOf(
        Color.parseColor("#0088FE"), Color.parseColor("#00C49F"),
        Color.parseColor("#FFBB28"), Color.parseColor("#FF8042"),
        Color.parseColor("#845EC2"), Color.parseColor("#D65DB1"),
        Color.parseColor("#FF6F91"), Color.parseColor("#FF9671")
    )

    private val moedasLista = arrayOf("USD", "EUR", "GBP", "JPY", "ARS", "CAD", "AUD", "CHF", "CNY", "ILS", "BTC", "ETH", "CLP", "COP", "MXN", "PYG", "UYU", "ZAR", "AED", "KRW", "INR", "RUB", "TRY", "NZD", "PEN", "BOB")
    private val moedasNomes = arrayOf("🇺🇸 Dólar (USD)", "🇪🇺 Euro (EUR)", "🇬🇧 Libra (GBP)", "🇯🇵 Iene (JPY)", "🇦🇷 Peso (ARS)", "🇨🇦 Dólar (CAD)", "🇦🇺 Dólar (AUD)", "🇨🇭 Franco (CHF)", "🇨🇳 Yuan (CNY)", "🇮🇱 Shekel (ILS)", "₿ Bitcoin (BTC)", "⟠ Ethereum (ETH)", "🇨🇱 Peso (CLP)", "🇨🇴 Peso (COP)", "🇲🇽 Peso (MXN)", "🇵🇾 Guarani (PYG)", "🇺🇾 Peso (UYU)", "🇿🇦 Rand (ZAR)", "🇦🇪 Dirham (AED)", "🇰🇷 Won (KRW)", "🇮🇳 Rúpia (INR)", "🇷🇺 Rublo (RUB)", "🇹🇷 Lira (TRY)", "🇳🇿 Dólar (NZD)", "🇵🇪 Sol (PEN)", "🇧🇴 Boliviano (BOB)")

    // LANÇADOR DA GALERIA INTEGRADO NO FRAGMENT
    private val pickImageLauncher = registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
        uri?.let {
            salvarFotoNoFirebase(it)
        }
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        return inflater.inflate(R.layout.activity_home, container, false)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        val mae = (activity as? MainActivity)

        spinnerDestino = view.findViewById(R.id.spinnerDestino)
        tvDataCotacao = view.findViewById(R.id.tvDataCotacao)
        tvResumoGastos = view.findViewById(R.id.tvResumoGastos)
        containerMoedas = view.findViewById(R.id.containerMoedasDinamico)
        graficoCategorias = view.findViewById(R.id.graficoCategorias)
        ivFotoPerfil = view.findViewById(R.id.ivFotoPerfil)
        tvNomeUsuario = view.findViewById(R.id.tvNomeUsuario)

        tvNomeUsuario.text = "Olá, Viajante"

        configurarGraficoVazio()

        uidLogado = FirebaseAuth.getInstance().currentUser?.uid
        if (uidLogado != null) {
            dbRef = FirebaseDatabase.getInstance().getReference("usuarios").child(uidLogado!!)
            carregarViagensNoSpinner()
            carregarDadosDoUsuarioDoFirebase()
        }

        view.findViewById<TextView>(R.id.btnConfigMoedas)?.setOnClickListener { abrirSeletorMoedas() }
        view.findViewById<ImageButton>(R.id.btnAtualizarHome)?.setOnClickListener { mae?.buscarCotacoes(it) }

        view.findViewById<View>(R.id.containerAdicionarDestino).setOnClickListener { mae?.navegarPara(1) }
        view.findViewById<View>(R.id.containerAdicionarDespesa).setOnClickListener { mae?.navegarPara(2) }

        // MUDANÇA: Abrir a tela de Configurações ao clicar na engrenagem
        view.findViewById<MaterialButton>(R.id.buttonConfig).setOnClickListener {
            startActivity(Intent(context, ConfiguracoesActivity::class.java))
        }

        view.findViewById<ImageView>(R.id.btnCriarAlerta)?.setOnClickListener {
            abrirDialogoDeAlerta()
        }

        ivFotoPerfil.setOnClickListener {
            abrirFotoExpandida()
        }

        view.findViewById<Button>(R.id.btnVerDetalhes).setOnClickListener {
            val idViagem = mae?.obterIdViagemSelecionada()
            if (!idViagem.isNullOrEmpty()) {
                val intent = Intent(context, DetalhesViagemActivity::class.java)
                intent.putExtra("ID_VIAGEM", idViagem)
                startActivity(intent)
            } else {
                Toast.makeText(context, "Selecione uma viagem primeiro", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private fun abrirDialogoDeAlerta() {
        val moedasSalvas = MoedaPreferences.buscarMoedas(requireContext())
        if (moedasSalvas.isEmpty()) {
            Toast.makeText(context, "Selecione moedas primeiro.", Toast.LENGTH_SHORT).show()
            return
        }

        val mae = (activity as? MainActivity)
        val cotacoesAtuais = mae?.mapaUltimasCotacoes ?: emptyMap()

        val scrollView = ScrollView(requireContext())
        val containerPrincipal = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(50, 40, 50, 40)
        }
        scrollView.addView(containerPrincipal)

        containerPrincipal.addView(TextView(requireContext()).apply {
            text = "CRIAR / EDITAR ALERTA"
            typeface = Typeface.DEFAULT_BOLD
            textSize = 14f
            setTextColor(Color.parseColor("#1976D2"))
            setPadding(0, 0, 0, 10)
        })

        val linhaMoeda = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val spinnerMoeda = Spinner(requireContext()).apply {
            adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_dropdown_item, moedasSalvas)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        val tvValorAtual = TextView(requireContext()).apply {
            text = "Atual: R$ --"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#4CAF50"))
            setPadding(16, 0, 0, 0)
        }

        linhaMoeda.addView(spinnerMoeda)
        linhaMoeda.addView(tvValorAtual)
        containerPrincipal.addView(linhaMoeda)

        spinnerMoeda.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                val moedaSelecionada = moedasSalvas[position]
                val valor = cotacoesAtuais[moedaSelecionada]
                if (valor != null) {
                    tvValorAtual.text = "Atual: R$ ${String.format("%.2f", valor)}"
                } else {
                    tvValorAtual.text = "Atual: R$ --"
                }
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        val inputValor = EditText(requireContext()).apply {
            inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_FLAG_DECIMAL
            hint = "Avisar se for menor ou igual a (R$)"
            setPadding(0, 20, 0, 20)
        }
        containerPrincipal.addView(inputValor)

        val btnAdicionarAlerta = Button(requireContext()).apply {
            text = "Ativar Alerta"
            setBackgroundColor(Color.parseColor("#1976D2"))
            setTextColor(Color.WHITE)
        }
        containerPrincipal.addView(btnAdicionarAlerta)

        containerPrincipal.addView(View(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 2).apply {
                topMargin = 40
                bottomMargin = 40
            }
            setBackgroundColor(Color.LTGRAY)
        })

        containerPrincipal.addView(TextView(requireContext()).apply {
            text = "ALERTAS ATIVOS"
            typeface = Typeface.DEFAULT_BOLD
            textSize = 14f
            setTextColor(Color.parseColor("#1976D2"))
            setPadding(0, 0, 0, 20)
        })

        val containerLista = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
        }
        containerPrincipal.addView(containerLista)

        val uid = uidLogado ?: return
        val alertasRef = FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("alertas")

        val alertasListener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                containerLista.removeAllViews()
                var possuiAlertasAtivos = false

                for (ds in snapshot.children) {
                    val ativo = ds.child("ativo").getValue(Boolean::class.java) ?: false
                    if (!ativo) continue

                    possuiAlertasAtivos = true
                    val moeda = ds.child("moeda").getValue(String::class.java) ?: ""
                    val valorAlvo = ds.child("valorAlvo").getValue(Double::class.java) ?: 0.0

                    val row = LinearLayout(requireContext()).apply {
                        orientation = LinearLayout.HORIZONTAL
                        gravity = Gravity.CENTER_VERTICAL
                        setPadding(0, 15, 0, 15)
                    }

                    val tvInfo = TextView(requireContext()).apply {
                        text = "${obterBandeira(moeda)} $moeda: R$ ${String.format("%.2f", valorAlvo)}"
                        textSize = 15f
                        typeface = Typeface.DEFAULT_BOLD
                        setTextColor(Color.parseColor("#333333"))
                        layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                    }

                    val btnEditar = ImageButton(requireContext()).apply {
                        setImageResource(android.R.drawable.ic_menu_edit)
                        setBackgroundColor(Color.TRANSPARENT)
                        setColorFilter(Color.parseColor("#1976D2"))
                        setOnClickListener {
                            val posicao = moedasSalvas.indexOf(moeda)
                            if (posicao >= 0) {
                                spinnerMoeda.setSelection(posicao)
                            }
                            inputValor.setText(valorAlvo.toString())
                            btnAdicionarAlerta.text = "Atualizar Alerta"
                        }
                    }

                    val btnExcluir = ImageButton(requireContext()).apply {
                        setImageResource(android.R.drawable.ic_menu_delete)
                        setBackgroundColor(Color.TRANSPARENT)
                        setColorFilter(Color.parseColor("#D32F2F"))
                        val params = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
                        params.marginStart = 16
                        layoutParams = params
                        setOnClickListener {
                            ds.ref.removeValue()
                            Toast.makeText(context, "Alerta de $moeda excluído!", Toast.LENGTH_SHORT).show()
                        }
                    }

                    row.addView(tvInfo)
                    row.addView(btnEditar)
                    row.addView(btnExcluir)
                    containerLista.addView(row)
                }

                if (!possuiAlertasAtivos) {
                    containerLista.addView(TextView(requireContext()).apply {
                        text = "Nenhum alerta ativo no momento."
                        textSize = 13f
                        setTextColor(Color.GRAY)
                        gravity = Gravity.CENTER
                    })
                }
            }

            override fun onCancelled(error: DatabaseError) {}
        }

        alertasRef.addValueEventListener(alertasListener)

        val dialog = AlertDialog.Builder(requireContext())
            .setView(scrollView)
            .setPositiveButton("Fechar", null)
            .create()

        btnAdicionarAlerta.setOnClickListener {
            val moedaSelecionada = spinnerMoeda.selectedItem.toString()
            val valorTexto = inputValor.text.toString().replace(",", ".")
            val valorAlvo = valorTexto.toDoubleOrNull()

            if (valorAlvo != null && valorAlvo > 0) {
                val alertaData = hashMapOf(
                    "moeda" to moedaSelecionada,
                    "valorAlvo" to valorAlvo,
                    "ativo" to true
                )
                alertasRef.child(moedaSelecionada).setValue(alertaData)
                    .addOnSuccessListener {
                        Toast.makeText(context, "Alerta para $moedaSelecionada salvo!", Toast.LENGTH_SHORT).show()
                        inputValor.text.clear()
                        btnAdicionarAlerta.text = "Ativar Alerta"
                    }
            } else {
                Toast.makeText(context, "Por favor, insira um valor válido.", Toast.LENGTH_SHORT).show()
            }
        }

        dialog.setOnDismissListener {
            alertasRef.removeEventListener(alertasListener)
        }

        dialog.show()
    }

    private fun carregarViagensNoSpinner() {
        dbRef.child("viagens").addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!isAdded) return
                val nomes = mutableListOf<String>()
                val ids = mutableListOf<String>()

                for (ds in snapshot.children) {
                    val v = ds.getValue(Viagem::class.java)
                    v?.let { nomes.add(it.nome); ids.add(it.id) }
                }

                if (nomes.isEmpty()) {
                    nomes.add("Crie uma viagem")
                    ids.add("")
                }

                val adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_item, nomes)
                adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                spinnerDestino.adapter = adapter

                val prefs = requireContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                val ultimoId = prefs.getString(KEY_ULTIMA_VIAGEM, "")

                if (!ultimoId.isNullOrEmpty()) {
                    val posicaoSalva = ids.indexOf(ultimoId)
                    if (posicaoSalva != -1) {
                        spinnerDestino.setSelection(posicaoSalva)
                    }
                }

                spinnerDestino.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
                    override fun onItemSelected(p: AdapterView<*>?, v: View?, pos: Int, id: Long) {
                        val idV = ids[pos]
                        if (idV.isNotEmpty()) {
                            prefs.edit().putString(KEY_ULTIMA_VIAGEM, idV).apply()
                            (activity as? MainActivity)?.atualizarIdViagemSelecionada(idV)
                            buscarDespesasFiltradas(idV)
                        }
                    }
                    override fun onNothingSelected(p0: AdapterView<*>?) {}
                }
            }
            override fun onCancelled(error: DatabaseError) {}
        })
    }

    // LOGICA PARA PEGAR NOME DO GOOGLE QUANDO VAZIO
    private fun carregarDadosDoUsuarioDoFirebase() {
        dbRef.addValueEventListener(object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                if (!isAdded || view == null) return

                var nomeCadastrado = snapshot.child("perfil").child("nome").getValue(String::class.java) ?: ""
                val userAuth = FirebaseAuth.getInstance().currentUser

                // Puxa o nome da conta Google se o banco estiver vazio
                if (nomeCadastrado.isEmpty() && userAuth?.displayName != null) {
                    nomeCadastrado = userAuth.displayName!!
                    dbRef.child("perfil").child("nome").setValue(nomeCadastrado)
                }

                // Ajuste feito: Agora exibe o nome completo sem cortar
                if (nomeCadastrado.isNotEmpty()) {
                    tvNomeUsuario.text = "Olá, $nomeCadastrado"
                } else {
                    tvNomeUsuario.text = "Olá, Viajante"
                }

                var fotoBase64 = snapshot.child("perfil").child("fotoUrl").getValue(String::class.java) ?: ""
                if (fotoBase64.isNotEmpty()) {
                    try {
                        if (fotoBase64.contains(",")) {
                            fotoBase64 = fotoBase64.substringAfter(",")
                        }

                        val decodedString = Base64.decode(fotoBase64, Base64.DEFAULT)
                        val decodedByte = BitmapFactory.decodeByteArray(decodedString, 0, decodedString.size)

                        if (decodedByte != null) {
                            bitmapFotoAtual = decodedByte
                            ivFotoPerfil.setImageBitmap(decodedByte)
                        }
                    } catch (e: Exception) {
                        e.printStackTrace()
                    }
                }
            }

            override fun onCancelled(error: DatabaseError) {}
        })
    }

    // SALVA A FOTO DIRETAMENTE NO FRAGMENTO
    private fun salvarFotoNoFirebase(uri: Uri) {
        val uid = uidLogado ?: return
        try {
            val imageStream = requireContext().contentResolver.openInputStream(uri)
            val selectedImage = BitmapFactory.decodeStream(imageStream)

            val baos = ByteArrayOutputStream()
            selectedImage.compress(Bitmap.CompressFormat.JPEG, 70, baos)
            val b = baos.toByteArray()
            val fotoBase64 = Base64.encodeToString(b, Base64.DEFAULT)

            dbRef.child("perfil").child("fotoUrl").setValue(fotoBase64)
                .addOnSuccessListener {
                    Toast.makeText(context, "Foto atualizada com sucesso!", Toast.LENGTH_SHORT).show()
                }
        } catch (e: Exception) {
            e.printStackTrace()
            Toast.makeText(context, "Erro ao processar a imagem.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun abrirFotoExpandida() {
        val linerLayout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(30, 30, 30, 30)
            setBackgroundColor(Color.parseColor("#FFFFFF"))
        }

        val fotoGrande = ImageView(requireContext()).apply {
            val displayMetrics = resources.displayMetrics
            val tamanhoQuadrado = (minOf(displayMetrics.widthPixels, displayMetrics.heightPixels) * 0.75).toInt()

            layoutParams = LinearLayout.LayoutParams(tamanhoQuadrado, tamanhoQuadrado).apply {
                bottomMargin = (20 * displayMetrics.density).toInt()
            }

            if (bitmapFotoAtual != null) {
                setImageBitmap(bitmapFotoAtual)
            } else {
                setImageResource(R.drawable.ic_usuario_placeholder)
            }
            scaleType = ImageView.ScaleType.CENTER_CROP
        }

        val btnAlterar = MaterialButton(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            text = "Alterar Foto"
            cornerRadius = (20 * resources.displayMetrics.density).toInt()
            setBackgroundColor(Color.parseColor("#0088FE"))
            setTextColor(Color.WHITE)
        }

        linerLayout.addView(fotoGrande)
        linerLayout.addView(btnAlterar)

        val dialog = AlertDialog.Builder(requireContext())
            .setView(linerLayout)
            .create()

        btnAlterar.setOnClickListener {
            dialog.dismiss()
            pickImageLauncher.launch("image/*")
        }

        dialog.show()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
    }

    private fun configurarGraficoVazio() {
        graficoCategorias.description.isEnabled = false
        graficoCategorias.setNoDataText("Sem dados disponíveis")
        graficoCategorias.invalidate()
    }

    private fun buscarDespesasFiltradas(idViagemSelecionada: String) {
        val uid = uidLogado ?: return
        val rootRef = FirebaseDatabase.getInstance().getReference("usuarios").child(uid)
        val caminhos = listOf("hoteis", "refeicoes", "voos", "taxis", "seguros", "internet", "passeios", "maritimo", "diversos", "publico", "estacionamento", "presentes", "combustivel", "pedagios", "mercado")
        val somaCategorias = HashMap<String, Float>()
        var caminhosProcessados = 0

        for (caminho in caminhos) {
            rootRef.child(caminho).addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    val nomeCat = mapearCaminhoParaCategoria(caminho)
                    var somaTrecho = 0f
                    for (ds in snapshot.children) {
                        if (ds.child("idViagem").getValue(String::class.java) == idViagemSelecionada) {
                            somaTrecho += ds.child("valorReal").value.toString().toFloatOrNull() ?: 0f
                        }
                    }
                    somaCategorias[nomeCat] = (somaCategorias[nomeCat] ?: 0f) + somaTrecho
                    caminhosProcessados++

                    if (caminhosProcessados >= caminhos.size) {
                        val totalGeral = somaCategorias.values.sum()
                        desenharGrafico(somaCategorias, totalGeral)
                        atualizarLegendaColorida(somaCategorias, totalGeral)
                    }
                }
                override fun onCancelled(error: DatabaseError) {}
            })
        }
    }

    private fun atualizarLegendaColorida(dados: Map<String, Float>, totalGasto: Float) {
        val resumoTexto = StringBuilder()

        resumoTexto.append("<h3><b>TOTAL: R$ ${String.format("%.2f", totalGasto)}</b></h3><br/>")

        dados.entries.filter { it.value > 0 }.sortedByDescending { it.value }.forEach { (cat, valor) ->

            val iconeId = obterIdDrawableCategoria(cat)

            resumoTexto.append(
                "<img src='$iconeId'>&nbsp;&nbsp;" +
                        "<font size='4'><b>$cat:</b> R$ ${String.format("%.2f", valor)}</font><br/><br/>"
            )
        }

        if (resumoTexto.isEmpty()) {
            tvResumoGastos.text = "Nenhum gasto registrado."
        } else {
            val imageGetter = Html.ImageGetter { source ->
                try {
                    val id = source.toInt()
                    val drawable = androidx.core.content.ContextCompat.getDrawable(requireContext(), id)
                    val tamanho = (28 * resources.displayMetrics.density).toInt()
                    drawable?.setBounds(0, 0, tamanho, tamanho)
                    drawable
                } catch (e: Exception) {
                    null
                }
            }

            tvResumoGastos.text = Html.fromHtml(resumoTexto.toString(), Html.FROM_HTML_MODE_LEGACY, imageGetter, null)
        }
    }

    private fun obterIdDrawableCategoria(categoria: String): Int {
        return when (categoria) {
            "Hotel" -> R.drawable.ic_hotel
            "Refeições" -> R.drawable.ic_refeicao
            "Vôos" -> R.drawable.ic_flight
            "Taxi/Uber" -> R.drawable.ic_taxi
            "Seguros" -> R.drawable.ic_seguro
            "Internet" -> R.drawable.ic_internet
            "Passeios" -> R.drawable.ic_passeios
            "Marítimo" -> R.drawable.ic_navio
            "Diversos" -> R.drawable.ic_compras
            "T. Público" -> R.drawable.transporte_publico
            "Estacionam." -> R.drawable.estacionamento
            "Presentes" -> R.drawable.presentes
            "Combustível" -> R.drawable.ic_fuel
            "Pedágios" -> R.drawable.ic_toll
            "Mercado" -> R.drawable.ic_mercado
            else -> R.drawable.despesas
        }
    }

    private fun desenharGrafico(dados: Map<String, Float>, totalGasto: Float) {
        if (!isAdded || view == null) return
        val dadosOrdenados = dados.entries.filter { it.value > 0 }.sortedBy { it.value }

        val quantidadeItens = dadosOrdenados.size
        val alturaPorItem = (50 * resources.displayMetrics.density).toInt()
        val alturaMinima = (300 * resources.displayMetrics.density).toInt()
        val novaAltura = (quantidadeItens * alturaPorItem).coerceAtLeast(alturaMinima)
        val params = graficoCategorias.layoutParams
        params.height = novaAltura
        graficoCategorias.layoutParams = params

        val entries = ArrayList<BarEntry>()
        val labels = ArrayList<String>()
        dadosOrdenados.forEachIndexed { index, entry ->
            entries.add(BarEntry(index.toFloat(), entry.value))
            labels.add(entry.key)
        }

        if (entries.isEmpty()) { graficoCategorias.clear(); return }

        val dataSet = BarDataSet(entries, "").apply {
            colors = listaCoresCustom
            valueTextColor = Color.DKGRAY
            valueTextSize = 12f
            valueTypeface = Typeface.DEFAULT_BOLD
            valueFormatter = object : ValueFormatter() { override fun getFormattedValue(value: Float): String = "R$ ${String.format("%.2f", value)}" }
        }

        graficoCategorias.data = BarData(dataSet).apply { barWidth = 0.6f }
        graficoCategorias.apply {
            description.isEnabled = false
            legend.isEnabled = false
            setDrawValueAboveBar(true)
            setFitBars(true)
            setDragEnabled(false)
            setScaleEnabled(false)
            setDoubleTapToZoomEnabled(false)
            setExtraOffsets(45f, 0f, 80f, 0f)
            xAxis.apply {
                position = XAxis.XAxisPosition.BOTTOM
                setDrawGridLines(false)
                granularity = 1f
                labelCount = labels.size
                valueFormatter = IndexAxisValueFormatter(labels)
                textSize = 11f
                typeface = Typeface.DEFAULT_BOLD
                textColor = Color.DKGRAY
            }
            axisLeft.apply { setDrawLabels(false); setDrawGridLines(false); axisMinimum = 0f }
            axisRight.apply { setDrawLabels(false); setDrawGridLines(false) }
            animateY(800)
            invalidate()
        }
    }

    private fun mapearCaminhoParaCategoria(caminho: String) = when(caminho) {
        "hoteis" -> "Hotel"; "refeicoes" -> "Refeições"; "voos" -> "Vôos"
        "taxis" -> "Taxi/Uber"; "seguros" -> "Seguros"; "internet" -> "Internet"
        "passeios" -> "Passeios"; "maritimo" -> "Marítimo"; "diversos" -> "Diversos"
        "publico" -> "T. Público"; "estacionamento" -> "Estacionam."; "presentes" -> "Presentes"
        "combustivel" -> "Combustível"; "pedagios" -> "Pedágios"; "mercado" -> "Mercado"
        else -> "Outros"
    }

    override fun onAtualizarDinamico(cotacoes: Map<String, Double>, data: String) {
        if (!isAdded) return
        containerMoedas.removeAllViews()
        tvDataCotacao.text = "Cotação: $data"
        cotacoes.forEach { (sigla, valor) ->
            val tv = TextView(context).apply {
                text = "${obterBandeira(sigla)} $sigla: R$ ${String.format("%.2f", valor)}"
                textSize = 14f
                setPadding(10, 5, 10, 5)
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#333333"))
            }
            containerMoedas.addView(tv)
        }
    }

    private fun abrirSeletorMoedas() {
        val moedasSalvas = MoedaPreferences.buscarMoedas(requireContext())
        val checados = BooleanArray(moedasLista.size) { i -> moedasSalvas.contains(moedasLista[i]) }
        val temporario = moedasSalvas.toMutableList()
        AlertDialog.Builder(requireContext())
            .setTitle("Escolha as moedas")
            .setMultiChoiceItems(moedasNomes, checados) { d, index, isChecked ->
                val moeda = moedasLista[index]
                if (isChecked) {
                    if (temporario.size < 4) temporario.add(moeda)
                    else {
                        Toast.makeText(context, "Máximo 4", Toast.LENGTH_SHORT).show()
                        (d as AlertDialog).listView.setItemChecked(index, false)
                    }
                } else temporario.remove(moeda)
            }
            .setPositiveButton("OK") { _, _ ->
                MoedaPreferences.salvarMoedas(requireContext(), temporario)
                this@HomeFragment.view?.findViewById<ImageButton>(R.id.btnAtualizarHome)?.performClick()
            }
            .setNegativeButton("Cancelar") { dialog, _ -> dialog.dismiss() }
            .show()
    }

    private fun obterBandeira(sigla: String): String {
        return when (sigla) {
            "USD" -> "🇺🇸"; "EUR" -> "🇪🇺"; "GBP" -> "🇬🇧"; "JPY" -> "🇯🇵"; "ARS" -> "🇦🇷"
            "CAD" -> "🇨🇦"; "AUD" -> "🇦🇺"; "CHF" -> "🇨🇭"; "CNY" -> "🇨🇳"; "ILS" -> "🇮🇱"
            "BTC" -> "₿"; "ETH" -> "⟠"; "TRY" -> "🇹🇷"; "RUB" -> "🇷🇺"; "AED" -> "🇦🇪"
            "CLP" -> "🇨🇱"; "COP" -> "🇨🇴"; "MXN" -> "🇲🇽"; "PYG" -> "🇵🇾"; "UYU" -> "UYU"
            "KRW" -> "🇰🇷"; "INR" -> "🇮🇳"; "NZD" -> "🇳🇿"; "PEN" -> "🇵🇪"; "BOB" -> "🇧🇴"
            "ZAR" -> "🇿🇦"; else -> "🌐"
        }
    }

    override fun onAtualizar(usd: Double, eur: Double, data: String) {
        // Implementação vazia se não utilizada
    }
}