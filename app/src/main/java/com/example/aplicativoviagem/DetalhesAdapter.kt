package com.example.aplicativoviagem

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.aplicativoviagem.models.GastoDetalhado

class DetalhesAdapter(private val gastos: List<GastoDetalhado>) : RecyclerView.Adapter<DetalhesAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvDesc: TextView = view.findViewById(R.id.tvDescricaoGasto)
        val tvData: TextView = view.findViewById(R.id.tvDataELocal)
        val tvReal: TextView = view.findViewById(R.id.tvValorConvertido)
        val tvOriginal: TextView = view.findViewById(R.id.tvValorOriginal)
        // Mapeado como ImageView para suportar os ícones coloridos
        val ivIcone: ImageView = view.findViewById(R.id.viewCorCategoria)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_gasto_lista, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val gasto = gastos[position]

        // Exibe a categoria e a descrição (ex: Refeições: Almoço no Centro)
        holder.tvDesc.text = "${gasto.categoria}: ${gasto.descricao}"

        // Exibe a data e o local (ex: 27/04/2026 • Roma, IT)
        holder.tvData.text = "${gasto.data} • ${gasto.local}"

        // Exibe o valor convertido para Real
        holder.tvReal.text = "R$ ${String.format("%.2f", gasto.valorReal)}"

        // Exibe o valor na moeda original (ex: USD 50.00)
        holder.tvOriginal.text = "${gasto.moeda} ${String.format("%.2f", gasto.valorOriginal)}"

        // --- CONFIGURAÇÃO DO ÍCONE COLORIDO ---
        if (gasto.iconeResource != 0) {
            // Define a imagem que foi mapeada na Activity
            holder.ivIcone.setImageResource(gasto.iconeResource)

            // Remove qualquer filtro de cor para manter as cores originais do ícone
            holder.ivIcone.clearColorFilter()

            // Remove fundos (círculos azuis) para deixar o ícone limpo
            holder.ivIcone.background = null

            // Garante que o ícone se ajuste bem ao espaço de 48dp
            holder.ivIcone.scaleType = ImageView.ScaleType.CENTER_INSIDE
        } else {
            // Caso não encontre o ícone, usa um padrão (ajuste conforme seu drawable)
            holder.ivIcone.setImageResource(R.drawable.mundo)
            holder.ivIcone.clearColorFilter()
            holder.ivIcone.background = null
        }
    }

    override fun getItemCount() = gastos.size
}