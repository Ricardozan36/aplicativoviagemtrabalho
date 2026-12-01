package com.example.aplicativoviagem

import android.app.AlertDialog
import android.app.DatePickerDialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.*
import android.widget.*
import androidx.appcompat.view.ContextThemeWrapper
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.aplicativoviagem.models.*
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.*
import com.google.gson.Gson
import com.google.gson.JsonObject
import java.net.URL
import java.text.SimpleDateFormat
import java.util.*
import kotlin.concurrent.thread

class CadastrarViagemFragment : Fragment() {

    private lateinit var adapter: ViagemAdapter
    private val listaViagens = mutableListOf<Viagem>()
    private val database = FirebaseDatabase.getInstance().getReference("usuarios")
    private val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View? {
        val view = inflater.inflate(R.layout.fragment_cadastrar_viagem, container, false)
        val rv = view.findViewById<RecyclerView>(R.id.rvViagens)
        val fab = view.findViewById<FloatingActionButton>(R.id.fabAddViagem)

        // ==========================================
        // NOVO: AÇÃO DO BOTÃO VOLTAR
        // ==========================================
        val btnVoltar = view.findViewById<ImageButton>(R.id.btnVoltar)
        btnVoltar?.setOnClickListener {
            (activity as? MainActivity)?.navegarPara(0) // Retorna para a página 0 (Home)
        }
        // ==========================================

        adapter = ViagemAdapter(
            listaViagens,
            { v -> abrirDialogEditarViagemGeral(v) },
            { v -> confirmarExclusaoCategoria(v) },
            { v -> abrirDialogGenerico(v, null) },
            { v, d -> abrirDialogGenerico(v, d) }
        )

        rv.layoutManager = LinearLayoutManager(context)
        rv.adapter = adapter

        fab.setOnClickListener { abrirDialogGenerico(null, null) }

        escutarFirebase()
        return view
    }

    private fun abrirDialogGenerico(viagemPai: Viagem?, destinoExistente: DestinoSalvo?) {
        val v = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_viagem_unificada, null)
        val alerta = AlertDialog.Builder(requireContext()).setView(v).create()
        alerta.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        // CORREÇÃO: Ajusta a janela para o teclado empurrar o diálogo e forçar o dropdown para cima
        alerta.window?.setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)

        val editNome = v.findViewById<EditText>(R.id.editNomeViagemUnificado)
        val editIda = v.findViewById<EditText>(R.id.editIdaUnificado)
        val editVolta = v.findViewById<EditText>(R.id.editVoltaUnificado)
        val autoCPais = v.findViewById<AutoCompleteTextView>(R.id.autoCPaisUnificado)
        val autoCCidade = v.findViewById<AutoCompleteTextView>(R.id.autoCCidadeUnificado)
        val autoCEstado = v.findViewById<AutoCompleteTextView>(R.id.autoCEstadoUnificado)
        val tilEstado = v.findViewById<View>(R.id.tilEstadoUnificado)
        val btnSalvar = v.findViewById<Button>(R.id.btnConfirmarUnificado)

        var paisSelecionado: Country? = null
        configurarDatasInteligentes(editIda, editVolta)

        val repo = LocalDataRepository(requireContext())
        autoCPais.setAdapter(PaisAdapter(requireContext(), repo.carregarPaises()))

        if (destinoExistente != null) {
            editNome.setText(viagemPai?.nome)
            editNome.isEnabled = false
            editIda.setText(destinoExistente.dataIda)
            editVolta.setText(destinoExistente.dataRetorno)
            autoCPais.setText(destinoExistente.pais)
            autoCCidade.setText(destinoExistente.cidade)
            if (destinoExistente.estado.isNotEmpty()) {
                tilEstado.visibility = View.VISIBLE
                autoCEstado.setText(destinoExistente.estado)
            }
        } else if (viagemPai != null) {
            editNome.setText(viagemPai.nome)
            editNome.isEnabled = false
        }

        autoCPais.setOnItemClickListener { parent, _, pos, _ ->
            paisSelecionado = parent.getItemAtPosition(pos) as Country
            val nomeP = paisSelecionado?.translations?.get("por")?.common ?: paisSelecionado?.nameData?.common ?: ""
            autoCCidade.text.clear()
            val isBr = nomeP.lowercase() == "brasil"
            tilEstado.visibility = if (isBr) View.VISIBLE else View.GONE
            if (isBr) configurarAdapterEstados(autoCEstado, autoCCidade)
            else buscarCidadesInternacionais(paisSelecionado!!.nameData.common, autoCCidade)
        }

        btnSalvar.setOnClickListener {
            val nomeCat = editNome.text.toString().trim()
            val cidade = autoCCidade.text.toString().trim()
            val pais = autoCPais.text.toString()
            val estado = autoCEstado.text.toString()
            val ida = editIda.text.toString()
            val volta = editVolta.text.toString()

            if (nomeCat.isNotEmpty() && cidade.isNotEmpty() && pais.isNotEmpty()) {
                val bandeira = paisSelecionado?.emoji ?: destinoExistente?.bandeira ?: "📍"
                val codigo = paisSelecionado?.codigoIso ?: destinoExistente?.codigoPais ?: ""

                salvarDados(viagemPai, destinoExistente, nomeCat, ida, volta, cidade, pais, estado, bandeira, codigo)
                alerta.dismiss()
            } else {
                Toast.makeText(context, "Preencha os campos obrigatórios!", Toast.LENGTH_SHORT).show()
            }
        }
        alerta.show()
    }

    private fun salvarDados(vPai: Viagem?, dExt: DestinoSalvo?, nome: String, ida: String, volta: String, cid: String, pais: String, est: String, band: String, cod: String) {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val ref = database.child(uid).child("viagens")

        // TRAVA DE DUPLICADOS: Verifica se o destino já existe na viagem atual
        if (vPai != null && dExt == null) {
            val duplicado = vPai.destinos.values.any {
                it.cidade.equals(cid, ignoreCase = true) && it.pais.equals(pais, ignoreCase = true)
            }
            if (duplicado) {
                Toast.makeText(context, "Destino $cid já cadastrado!", Toast.LENGTH_LONG).show()
                return
            }
        }

        val vId = vPai?.id ?: ref.push().key ?: return
        val dId = dExt?.id ?: ref.child(vId).child("destinos").push().key ?: return

        val novoD = DestinoSalvo(dId, cid, pais, cod, est, band, uid, "", ida, volta)

        if (vPai == null) {
            val novaV = Viagem(vId, nome, ida, volta, uid)
            ref.child(vId).setValue(novaV).addOnSuccessListener {
                ref.child(vId).child("destinos").child(dId).setValue(novoD)
            }
        } else {
            ref.child(vId).child("destinos").child(dId).setValue(novoD)
        }
    }

    private fun abrirDialogEditarViagemGeral(viagem: Viagem) {
        val v = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_viagem_unificada, null)
        val alerta = AlertDialog.Builder(requireContext()).setView(v).create()
        alerta.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))

        val editNome = v.findViewById<EditText>(R.id.editNomeViagemUnificado)
        val editIda = v.findViewById<EditText>(R.id.editIdaUnificado)
        val editVolta = v.findViewById<EditText>(R.id.editVoltaUnificado)
        val btnSalvar = v.findViewById<Button>(R.id.btnConfirmarUnificado)

        v.findViewById<View>(R.id.tilEstadoUnificado)?.visibility = View.GONE
        v.findViewById<View>(R.id.autoCPaisUnificado)?.parent?.let { (it as View).visibility = View.GONE }
        v.findViewById<View>(R.id.autoCCidadeUnificado)?.parent?.let { (it as View).visibility = View.GONE }

        editNome.setText(viagem.nome)
        editIda.setText(viagem.dataIda)
        editVolta.setText(viagem.dataRetorno)

        configurarDatasInteligentes(editIda, editVolta)

        btnSalvar.setOnClickListener {
            val novoNome = editNome.text.toString().trim()
            if (novoNome.isNotEmpty()) {
                val updates = mapOf("nome" to novoNome, "dataIda" to editIda.text.toString(), "dataRetorno" to editVolta.text.toString())
                database.child(FirebaseAuth.getInstance().currentUser!!.uid).child("viagens").child(viagem.id).updateChildren(updates)
                alerta.dismiss()
            }
        }
        alerta.show()
    }

    private fun configurarDatasInteligentes(etI: EditText, etV: EditText) {
        etI.setOnClickListener { abrirCalendario(etI, etI, etV, false) }
        etV.setOnClickListener {
            if (etI.text.isNotEmpty()) abrirCalendario(etV, etI, etV, true)
            else Toast.makeText(context, "Selecione a ida primeiro", Toast.LENGTH_SHORT).show()
        }
    }

    private fun abrirCalendario(target: EditText, etI: EditText, etV: EditText, isV: Boolean) {
        val cal = Calendar.getInstance()
        if (target.text.isNotEmpty()) {
            try { sdf.parse(target.text.toString())?.let { cal.time = it } } catch (e: Exception) {}
        }
        val wrapper = ContextThemeWrapper(requireContext(), R.style.CalendarioCustom)
        val dpd = DatePickerDialog(wrapper, { _, y, m, d ->
            val result = Calendar.getInstance()
            result.set(y, m, d)
            target.setText(sdf.format(result.time))
            if (!isV) etV.text.clear()
        }, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH), cal.get(Calendar.DAY_OF_MONTH))

        if (isV && etI.text.isNotEmpty()) {
            sdf.parse(etI.text.toString())?.let { dpd.datePicker.minDate = it.time }
        }
        dpd.show()
    }

    private fun buscarCidadesInternacionais(paisIngles: String, autoC: AutoCompleteTextView) {
        thread {
            try {
                val url = URL("https://countriesnow.space/api/v0.1/countries/cities")
                val conn = url.openConnection() as java.net.HttpURLConnection
                conn.requestMethod = "POST"
                conn.setRequestProperty("Content-Type", "application/json")
                conn.doOutput = true
                conn.outputStream.write("{\"country\": \"$paisIngles\"}".toByteArray())
                val res = conn.inputStream.bufferedReader().readText()
                val lista = Gson().fromJson(res, JsonObject::class.java).getAsJsonArray("data").map { it.asString }.sorted()
                activity?.runOnUiThread { autoC.setAdapter(ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, lista)) }
            } catch (e: Exception) {}
        }
    }

    private fun configurarAdapterEstados(autoE: AutoCompleteTextView, autoC: AutoCompleteTextView) {
        val estados = mapOf("Rio Grande do Sul" to "RS", "São Paulo" to "SP", "Santa Catarina" to "SC", "Paraná" to "PR")
        autoE.setAdapter(ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, estados.keys.toList()))
        autoE.setOnItemClickListener { p, _, pos, _ ->
            val sigla = estados[p.getItemAtPosition(pos).toString()] ?: ""
            thread {
                try {
                    val json = URL("https://servicodados.ibge.gov.br/api/v1/localidades/estados/$sigla/municipios").readText()
                    val lista = Gson().fromJson(json, Array<JsonObject>::class.java).map { it.get("nome").asString }.sorted()
                    activity?.runOnUiThread { autoC.setAdapter(ArrayAdapter(requireContext(), android.R.layout.simple_dropdown_item_1line, lista)) }
                } catch (e: Exception) {}
            }
        }
    }

    private fun escutarFirebase() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        database.child(uid).child("viagens").addValueEventListener(object : ValueEventListener {
            override fun onDataChange(s: DataSnapshot) {
                listaViagens.clear()
                for (ds in s.children) {
                    val v = ds.getValue(Viagem::class.java)
                    if (v != null) listaViagens.add(v)
                }
                adapter.notifyDataSetChanged()
            }
            override fun onCancelled(e: DatabaseError) {}
        })
    }

    private fun confirmarExclusaoCategoria(v: Viagem) {
        AlertDialog.Builder(requireContext())
            .setTitle("Excluir Viagem")
            .setMessage("Apagar ${v.nome} e todos os destinos?")
            .setPositiveButton("Sim") { _, _ ->
                database.child(FirebaseAuth.getInstance().currentUser!!.uid).child("viagens").child(v.id).removeValue()
            }.setNegativeButton("Não", null).show()
    }
}