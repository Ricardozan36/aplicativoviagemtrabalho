package com.example.aplicativoviagem

import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.aplicativoviagem.models.DestinoSalvo
import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import java.net.URL
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

class DestinoAdapter(
    private var destinos: List<DestinoSalvo>,
    private val onExcluirClick: (DestinoSalvo) -> Unit,
    private val onEditarClick: (DestinoSalvo) -> Unit
) : RecyclerView.Adapter<DestinoAdapter.ViewHolder>() {

    private val weatherApiKey = "51600eadd2b49bef018855eda2aae619"
    private val mainHandler = Handler(Looper.getMainLooper())
    private val timeOffsets = mutableMapOf<Int, Int>()

    // ESSENCIAL: Função para atualizar a lista quando você editar no Firebase
    fun atualizarLista(novaLista: List<DestinoSalvo>) {
        this.destinos = novaLista
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_destino_mini, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val item = destinos[position]
        holder.tvMiniCidade.text = item.cidade
        holder.tvMiniBandeira.text = item.bandeira

        // LÓGICA DAS DATAS INDIVIDUAIS
        if (!item.dataIda.isNullOrBlank() && !item.dataRetorno.isNullOrBlank()) {
            holder.txtDataDestinoIndividual.text = "${item.dataIda} a ${item.dataRetorno}"
            holder.containerDataIndividual.visibility = View.VISIBLE
        } else {
            holder.containerDataIndividual.visibility = View.GONE
        }

        atualizarDados(position, item, holder.tvMiniClimaHora)

        holder.btnExcluir.setOnClickListener { onExcluirClick(item) }
        holder.btnEditar.setOnClickListener { onEditarClick(item) }
    }

    private fun atualizarDados(position: Int, item: DestinoSalvo, textView: TextView) {
        Thread {
            try {
                val geoRes = URL("https://api.openweathermap.org/geo/1.0/direct?q=${item.cidade},${item.codigoPais}&limit=1&appid=$weatherApiKey").readText()
                val geoJson = Gson().fromJson(geoRes, JsonArray::class.java)

                if (geoJson.size() > 0) {
                    val loc = geoJson[0].asJsonObject
                    val wRes = URL("https://api.openweathermap.org/data/2.5/weather?lat=${loc.get("lat")}&lon=${loc.get("lon")}&appid=$weatherApiKey&units=metric").readText()
                    val wJson = Gson().fromJson(wRes, JsonObject::class.java)

                    val temp = wJson.getAsJsonObject("main").get("temp").asDouble.toInt()
                    val offset = wJson.get("timezone").asInt
                    timeOffsets[position] = offset

                    val hora = OffsetDateTime.now(ZoneOffset.UTC).plusSeconds(offset.toLong()).format(DateTimeFormatter.ofPattern("HH:mm"))

                    mainHandler.post {
                        textView.text = "$temp°C\n$hora"
                    }
                }
            } catch (e: Exception) {
                mainHandler.post { textView.text = "--°C\n--:--" }
            }
        }.start()
    }

    override fun getItemCount() = destinos.size

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvMiniBandeira: TextView = view.findViewById(R.id.tvMiniBandeira)
        val tvMiniCidade: TextView = view.findViewById(R.id.tvMiniCidade)
        val tvMiniClimaHora: TextView = view.findViewById(R.id.tvMiniClimaHora)
        val txtDataDestinoIndividual: TextView = view.findViewById(R.id.txtDataDestinoIndividual)
        val containerDataIndividual: View = view.findViewById(R.id.containerDataIndividual)
        val btnEditar: ImageButton = view.findViewById(R.id.btnEditarDestinoIndividual)
        val btnExcluir: ImageButton = view.findViewById(R.id.btnExcluirDestinoIndividual)
    }
}