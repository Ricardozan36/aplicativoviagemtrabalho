package com.example.aplicativoviagem

import android.content.Intent
import android.os.Bundle
import android.view.*
import android.widget.*
import androidx.appcompat.app.AlertDialog
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.aplicativoviagem.databinding.ActivityDespesasBinding
import com.example.aplicativoviagem.models.HotelDespesa
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.*

class DespesasFragment : Fragment() {
    private var _binding: ActivityDespesasBinding? = null
    private val binding get() = _binding!!
    private lateinit var despesaAdapter: DespesaAdapter

    private val listaCompletaBruta = mutableListOf<HotelDespesa>()
    private val listaNomesViagens = mutableListOf("TODAS")
    private val listaCategorias = mutableListOf("TODAS")

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = ActivityDespesasBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        // ==========================================
        // NOVO: AÇÃO DO BOTÃO VOLTAR
        // ==========================================
        binding.btnVoltar.setOnClickListener {
            (activity as? MainActivity)?.navegarPara(0) // Retorna para a página 0 (Home)
        }
        // ==========================================

        despesaAdapter = DespesaAdapter(
            onEdit = { item -> abrirTelaEdicao(item) },
            onDelete = { item -> mostrarConfirmacaoExclusao(item) }
        )

        binding.rvDespesasSalvas.layoutManager = LinearLayoutManager(requireContext())
        binding.rvDespesasSalvas.adapter = despesaAdapter
        binding.fabAdicionar.setOnClickListener { exibirDialogCategorias() }

        configurarFiltros()
        carregarListaDeViagens()
        ouvirFirebaseGlobal()
    }

    private fun configurarFiltros() {
        val listener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                aplicarFiltrosCruzados()
            }
            override fun onNothingSelected(p0: AdapterView<*>?) {}
        }

        binding.spinnerFiltroViagem.onItemSelectedListener = listener
        binding.spinnerFiltroCategoria.onItemSelectedListener = listener
    }

    private fun aplicarFiltrosCruzados() {
        val idViagemSelecionada = binding.spinnerFiltroViagem.selectedItem?.toString() ?: "TODAS"
        val categoriaSelecionada = binding.spinnerFiltroCategoria.selectedItem?.toString() ?: "TODAS"

        var filtrada = if (idViagemSelecionada == "TODAS") {
            listaCompletaBruta
        } else {
            listaCompletaBruta.filter { it.destinoVinculado == idViagemSelecionada }
        }

        filtrada = if (categoriaSelecionada == "TODAS") {
            filtrada
        } else {
            filtrada.filter { it.categoria == categoriaSelecionada }
        }

        binding.tvHistoricoVazio.visibility = if (filtrada.isEmpty()) View.VISIBLE else View.GONE
        despesaAdapter.filtrarEAtualizar(filtrada, "TODAS", "TODAS")
    }

    private fun carregarListaDeViagens() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("viagens")
            .addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    // TRAVA DE SEGURANÇA: Impede que o Firebase tente atualizar se a tela estiver fechada/minimizada
                    if (_binding == null) return

                    val atual = binding.spinnerFiltroViagem.selectedItem?.toString() ?: "TODAS"
                    listaNomesViagens.clear()
                    listaNomesViagens.add("TODAS")
                    for (ds in snapshot.children) {
                        val nome = ds.child("destino").getValue(String::class.java) ?: ds.child("nome").getValue(String::class.java) ?: ds.key
                        nome?.let { listaNomesViagens.add(it) }
                    }
                    val adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_item, listaNomesViagens)
                    adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                    binding.spinnerFiltroViagem.adapter = adapter

                    val pos = listaNomesViagens.indexOf(atual)
                    if (pos != -1) binding.spinnerFiltroViagem.setSelection(pos)
                }
                override fun onCancelled(error: DatabaseError) {}
            })
    }

    private fun ouvirFirebaseGlobal() {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return
        val rootRef = FirebaseDatabase.getInstance().getReference("usuarios").child(uid)
        val caminhos = listOf("hoteis", "refeicoes", "voos", "taxis", "seguros", "internet", "passeios", "maritimo", "compras", "publico", "estacionamento", "presentes", "combustivel", "pedagios", "mercado")

        for (caminho in caminhos) {
            rootRef.child(caminho).addValueEventListener(object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    // TRAVA DE SEGURANÇA: Impede NPE caso o app esteja no painel de biometria
                    if (_binding == null) return

                    val tempLista = mutableListOf<HotelDespesa>()
                    for (ds in snapshot.children) {
                        ds.getValue(HotelDespesa::class.java)?.let {
                            it.id = ds.key ?: ""
                            it.categoria = caminho
                            tempLista.add(it)
                        }
                    }
                    listaCompletaBruta.removeAll { it.categoria == caminho }
                    listaCompletaBruta.addAll(tempLista)

                    atualizarSpinnerCategorias()
                    aplicarFiltrosCruzados()
                }
                override fun onCancelled(p0: DatabaseError) {}
            })
        }
    }

    private fun atualizarSpinnerCategorias() {
        val atual = binding.spinnerFiltroCategoria.selectedItem?.toString() ?: "TODAS"
        val novasCategorias = listaCompletaBruta.map { it.categoria }.distinct().sorted()

        listaCategorias.clear()
        listaCategorias.add("TODAS")
        listaCategorias.addAll(novasCategorias)

        val adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_item, listaCategorias)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        binding.spinnerFiltroCategoria.adapter = adapter

        val pos = listaCategorias.indexOf(atual)
        if (pos != -1) binding.spinnerFiltroCategoria.setSelection(pos)
    }

    private fun exibirDialogCategorias() {
        val view = layoutInflater.inflate(R.layout.dialog_categorias_despesa, null)
        val dialog = AlertDialog.Builder(requireContext()).setView(view).create()
        val mapeamento = mapOf(R.id.btnCatHotel to HotelDespesaActivity::class.java, R.id.btnCatComida to RefeicaoDespesaActivity::class.java, R.id.btnCatTaxi to TaxiDespesaActivity::class.java, R.id.btnCatVoos to VooDespesaActivity::class.java, R.id.btnCatSeguro to SeguroDespesaActivity::class.java, R.id.btnCatNet to InternetDespesaActivity::class.java, R.id.btnCatLazer to LazerDespesaActivity::class.java, R.id.btnCatBarco to MaritimoDespesaActivity::class.java, R.id.btnCatExtra to ComprasDespesaActivity::class.java, R.id.btnCatBus to PublicoDespesaActivity::class.java, R.id.btnCatVaga to EstacionamentoDespesaActivity::class.java, R.id.btnCatPresentes to PresentesDespesaActivity::class.java, R.id.btnCatCombustivel to CombustivelDespesaActivity::class.java, R.id.btnCatPedagio to PedagioDespesaActivity::class.java, R.id.btnCatMercado to MercadoDespesaActivity::class.java)
        mapeamento.forEach { (id, cls) ->
            view.findViewById<LinearLayout>(id)?.setOnClickListener {
                val intent = Intent(context, cls)
                val categoriaNome = when(id) { R.id.btnCatHotel -> "hoteis"; R.id.btnCatComida -> "refeicoes"; R.id.btnCatVoos -> "voos"; R.id.btnCatTaxi -> "taxis"; R.id.btnCatMercado -> "mercado"; R.id.btnCatPresentes -> "presentes"; R.id.btnCatSeguro -> "seguros"; R.id.btnCatNet -> "internet"; R.id.btnCatLazer -> "passeios"; R.id.btnCatBarco -> "maritimo"; R.id.btnCatBus -> "publico"; R.id.btnCatVaga -> "estacionamento"; R.id.btnCatCombustivel -> "combustivel"; R.id.btnCatPedagio -> "pedagios"; else -> "compras" }
                intent.putExtra("CATEGORIA_SELECIONADA", categoriaNome)
                startActivity(intent)
                dialog.dismiss()
            }
        }
        dialog.show()
    }

    private fun abrirTelaEdicao(item: HotelDespesa) {
        val destino = when (item.categoria) { "hoteis" -> HotelDespesaActivity::class.java; "refeicoes" -> RefeicaoDespesaActivity::class.java; "taxis" -> TaxiDespesaActivity::class.java; "voos" -> VooDespesaActivity::class.java; "seguros" -> SeguroDespesaActivity::class.java; "internet" -> InternetDespesaActivity::class.java; "passeios" -> LazerDespesaActivity::class.java; "maritimo" -> MaritimoDespesaActivity::class.java; "compras" -> ComprasDespesaActivity::class.java; "publico" -> PublicoDespesaActivity::class.java; "estacionamento" -> EstacionamentoDespesaActivity::class.java; "presentes" -> PresentesDespesaActivity::class.java; "combustivel" -> CombustivelDespesaActivity::class.java; "pedagios" -> PedagioDespesaActivity::class.java; "mercado" -> MercadoDespesaActivity::class.java; else -> HotelDespesaActivity::class.java }
        val intent = Intent(context, destino)
        intent.putExtra("ID_DESPESA", item.id)
        intent.putExtra("CATEGORIA_SELECIONADA", item.categoria)
        startActivity(intent)
    }

    private fun mostrarConfirmacaoExclusao(item: HotelDespesa) {
        AlertDialog.Builder(requireContext())
            .setTitle("Confirmar Exclusão")
            .setMessage("Deseja excluir '${item.nome}'?")
            .setPositiveButton("Excluir") { _, _ ->
                val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return@setPositiveButton
                FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child(item.categoria).child(item.id).removeValue()
            }
            .setNegativeButton("Cancelar", null).show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}