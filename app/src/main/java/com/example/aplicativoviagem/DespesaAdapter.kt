package com.example.aplicativoviagem

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.aplicativoviagem.models.HotelDespesa
import java.util.Locale

class DespesaAdapter(
    private val onEdit: (HotelDespesa) -> Unit,
    private val onDelete: (HotelDespesa) -> Unit
) : RecyclerView.Adapter<DespesaAdapter.GroupViewHolder>() {

    private var mapaAgrupado: Map<String, List<HotelDespesa>> = emptyMap()
    private var categoriasOrdenadas: List<String> = emptyList()

    class GroupViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvTituloGrupo: TextView? = view.findViewById(R.id.tvTituloGrupo)
        val containerItens: LinearLayout? = view.findViewById(R.id.containerItens)
        val ivIconeGrupo: ImageView? = view.findViewById(R.id.ivIconeGrupo)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): GroupViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_grupo_categoria, parent, false)
        return GroupViewHolder(view)
    }

    override fun onBindViewHolder(holder: GroupViewHolder, position: Int) {
        val categoria = categoriasOrdenadas[position]
        val itens = mapaAgrupado[categoria] ?: emptyList()

        holder.tvTituloGrupo?.text = categoria.uppercase()

        val categoriaLimpa = categoria.trim().uppercase()
        val recursoIcone = when {
            categoriaLimpa.contains("HOTEIS") -> R.drawable.ic_hotel
            categoriaLimpa.contains("REFEI") -> R.drawable.ic_refeicao
            categoriaLimpa.contains("TAXI") || categoriaLimpa.contains("UBER") -> R.drawable.ic_taxi
            categoriaLimpa.contains("VOO") -> R.drawable.ic_flight
            categoriaLimpa.contains("SEGURO") -> R.drawable.ic_seguro
            categoriaLimpa.contains("INTERNET") -> R.drawable.ic_internet
            categoriaLimpa.contains("LAZER") || categoriaLimpa.contains("PASSEIO") -> R.drawable.ic_passeios
            categoriaLimpa.contains("MARITIMO") || categoriaLimpa.contains("NAVIO") -> R.drawable.ic_navio
            categoriaLimpa.contains("COMPRA") -> R.drawable.ic_compras
            categoriaLimpa.contains("PUBLICO") || categoriaLimpa.contains("TRANSP") -> R.drawable.transporte_publico
            categoriaLimpa.contains("ESTACIONAMENTO") -> R.drawable.estacionamento
            categoriaLimpa.contains("PRESENTE") -> R.drawable.presentes
            categoriaLimpa.contains("COMBUST") -> R.drawable.ic_fuel
            categoriaLimpa.contains("PEDAGIO") -> R.drawable.ic_toll
            categoriaLimpa.contains("MERCADO") -> R.drawable.ic_mercado
            else -> R.drawable.ic_usuario_placeholder
        }
        holder.ivIconeGrupo?.setImageResource(recursoIcone)

        holder.containerItens?.removeAllViews()
        val inflater = LayoutInflater.from(holder.itemView.context)

        itens.forEach { item ->
            val viewFilho = inflater.inflate(R.layout.item_despesa_filho, holder.containerItens, false)

            val ivIconeItem = viewFilho.findViewById<ImageView>(R.id.ivIconeCategoria)
            val tvNome = viewFilho.findViewById<TextView>(R.id.tvItemNome)
            val tvLocal = viewFilho.findViewById<TextView>(R.id.tvItemLocal)
            val tvData = viewFilho.findViewById<TextView>(R.id.tvItemData)
            val tvValorOrig = viewFilho.findViewById<TextView>(R.id.tvItemValorOriginal)
            val tvValorConv = viewFilho.findViewById<TextView>(R.id.tvItemValorConvertido)
            val btnEdit = viewFilho.findViewById<ImageButton>(R.id.btnEditar)
            val btnDel = viewFilho.findViewById<ImageButton>(R.id.btnDeletar)

            ivIconeItem?.setImageResource(recursoIcone)
            tvNome?.text = item.nome

            tvLocal?.let {
                val localTexto = item.localizacao.trim()
                if (localTexto.isNotEmpty()) {
                    val codigoPais = extrairCodigoPais(localTexto)
                    val bandeira = codigoParaEmojiBandeira(codigoPais)
                    it.text = if (localTexto.contains(Regex("[\\uD83C\\uDDE6-\\uD83C\\uDDFF]{2}"))) {
                        localTexto
                    } else {
                        "$bandeira $localTexto"
                    }
                    it.visibility = View.VISIBLE
                }
            }

            tvData?.text = if (item.dataEntrada.isNotEmpty() && item.dataSaida.isNotEmpty()) {
                "${item.dataEntrada} a ${item.dataSaida}"
            } else item.dataEntrada

            val simbolo = item.moeda.split(" ").firstOrNull() ?: "$"
            tvValorOrig?.text = String.format("%s %.2f", simbolo, item.valorOriginal)
            tvValorConv?.text = String.format(Locale("pt", "BR"), "R$ %.2f", item.valorReal)

            btnEdit?.setOnClickListener { onEdit(item) }
            btnDel?.setOnClickListener { onDelete(item) }

            holder.containerItens?.addView(viewFilho)
        }
    }

    private fun codigoParaEmojiBandeira(codigoPais: String): String {
        if (codigoPais.length != 2) return "📍"
        val firstLetter = Character.codePointAt(codigoPais.uppercase(), 0) - 0x41 + 0x1F1E6
        val secondLetter = Character.codePointAt(codigoPais.uppercase(), 1) - 0x41 + 0x1F1E6
        return String(Character.toChars(firstLetter)) + String(Character.toChars(secondLetter))
    }

    private fun extrairCodigoPais(local: String): String {
        val l = local.lowercase()
        return when {
            l.contains("itália") || l.contains("italia") || l.contains("roma") -> "IT"
            l.contains("brasil") || l.contains("marcos") -> "BR"
            l.contains("turquia") || l.contains("turkey") -> "TR"
            l.contains("grécia") || l.contains("grecia") -> "GR"
            else -> ""
        }
    }

    override fun getItemCount() = categoriasOrdenadas.size

    fun atualizarLista(novaLista: List<HotelDespesa>) {
        this.mapaAgrupado = novaLista.groupBy { it.categoria }
        this.categoriasOrdenadas = mapaAgrupado.keys.toList().sorted()
        notifyDataSetChanged()
    }

    @Deprecated("Use atualizarLista(lista) instead, as filtering is now handled by the Fragment", ReplaceWith("atualizarLista(lista)"))
    fun filtrarEAtualizar(lista: List<HotelDespesa>, idViagem: String = "TODAS", categoria: String = "TODAS") {
        atualizarLista(lista)
    }
}