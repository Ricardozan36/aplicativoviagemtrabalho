package com.example.aplicativoviagem

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.aplicativoviagem.models.GastoDetalhado
import com.example.aplicativoviagem.models.GrupoGasto
import java.util.Locale

class GrupoGastoAdapter(
    private val grupos: List<GrupoGasto>
) : RecyclerView.Adapter<GrupoGastoAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val ivIcone: ImageView = view.findViewById(R.id.ivIconeGrupo)
        val tvCategoria: TextView = view.findViewById(R.id.tvNomeCategoria)
        val tvTotal: TextView = view.findViewById(R.id.tvTotalCategoria)
        val containerSubItens: LinearLayout = view.findViewById(R.id.containerSubItens)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_grupo_gasto, parent, false)
        return ViewHolder(v)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val grupo = grupos[position]

        // --- CORREÇÃO PARA O SCROLL ---
        // Limpa as visualizações antigas antes de adicionar os itens do novo grupo
        holder.containerSubItens.removeAllViews()

        holder.tvCategoria.text = grupo.categoria

        // Lógica de ícones baseada no mapeamento
        val catNome = grupo.categoria.uppercase()
        val icone = when {
            catNome.contains("HOTEL") || catNome.contains("HOSPEDAGEM") -> R.drawable.ic_hotel
            catNome.contains("REFEI") || catNome.contains("ALIMENTA") -> R.drawable.ic_refeicao
            catNome.contains("VOO") || catNome.contains("AÉRE") -> R.drawable.ic_flight
            catNome.contains("TAXI") || catNome.contains("UBER") || catNome.contains("TRANSPORTE") -> R.drawable.ic_taxi
            catNome.contains("ESTACIONAMENTO") || catNome.contains("VAGAS") -> R.drawable.estacionamento
            catNome.contains("COMBUST") -> R.drawable.ic_fuel
            catNome.contains("MERCADO") -> R.drawable.ic_mercado
            catNome.contains("COMPRA") -> R.drawable.ic_compras
            catNome.contains("INTERNET") -> R.drawable.ic_internet
            catNome.contains("MARÍTIMO") || catNome.contains("NAVIO") -> R.drawable.ic_navio
            catNome.contains("SEGURO") -> R.drawable.ic_seguro
            catNome.contains("LAZER") || catNome.contains("PASSEIO") -> R.drawable.ic_passeios
            catNome.contains("PRESENTE") -> R.drawable.presentes
            else -> grupo.iconeResource
        }
        holder.ivIcone.setImageResource(icone)

        holder.tvTotal.text = String.format("R$ %.2f", grupo.totalCategoria)

        // Adiciona cada gasto individualmente no container linear
        grupo.subGastos.forEach { gasto ->
            val subView = LayoutInflater.from(holder.itemView.context)
                .inflate(R.layout.sub_item_gasto, holder.containerSubItens, false)

            subView.findViewById<TextView>(R.id.tvSubDescricao).text = gasto.descricao

            val localInfo = if (gasto.local.isNullOrBlank()) "Local não informado" else gasto.local
            subView.findViewById<TextView>(R.id.tvSubLocal).text = localInfo

            subView.findViewById<TextView>(R.id.tvSubData).text = gasto.data ?: "--/--/----"

            subView.findViewById<TextView>(R.id.tvSubValorReal).text =
                String.format(Locale("pt", "BR"), "R$ %.2f", gasto.valorReal)

            val moedaLabel = gasto.moeda.split(" ").firstOrNull() ?: ""
            subView.findViewById<TextView>(R.id.tvSubValorOriginal).text =
                String.format(Locale.US, "%.2f %s", gasto.valorOriginal, moedaLabel)

            holder.containerSubItens.addView(subView)
        }
    }

    override fun getItemCount(): Int = grupos.size
}