package com.example.aplicativoviagem

import android.app.AlertDialog
import android.os.Handler
import android.os.Looper
import android.view.*
import android.widget.*
import androidx.recyclerview.widget.RecyclerView
import com.example.aplicativoviagem.models.DestinoSalvo
import com.example.aplicativoviagem.models.Viagem
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import java.text.SimpleDateFormat
import java.util.*
import kotlin.concurrent.thread
import org.json.JSONObject
import java.net.URL

class ViagemAdapter(
    private val lista: List<Viagem>,
    private val onEditarCategoria: (Viagem) -> Unit,
    private val onExcluirCategoria: (Viagem) -> Unit,
    private val onAddDestino: (Viagem) -> Unit,
    private val onEditarDestino: (Viagem, DestinoSalvo) -> Unit
) : RecyclerView.Adapter<ViagemAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val tvNome: TextView = view.findViewById(R.id.tvNomeViagem)
        val tvDatas: TextView = view.findViewById(R.id.tvDatasViagem)
        val btnAdd: ImageButton = view.findViewById(R.id.btnAddNovoDestino)
        val btnExcluir: ImageButton = view.findViewById(R.id.btnExcluirViagem)

        // NOVO: Referência para o botão de editar que colocamos no rodapé do XML
        val btnEditarGeral: ImageButton = view.findViewById(R.id.btnEditarViagemGeral)

        val container: LinearLayout = view.findViewById(R.id.containerDestinos)
        val handler = Handler(Looper.getMainLooper())
        val runnables = mutableMapOf<TextView, Runnable>()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        ViewHolder(LayoutInflater.from(parent.context).inflate(R.layout.item_viagem, parent, false))

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val viagem = lista[position]
        holder.tvNome.text = viagem.nome
        holder.tvDatas.text = "${viagem.dataIda} a ${viagem.dataRetorno}"

        limparTudo(holder)

        viagem.destinos.values.forEach { destino ->
            val vD = LayoutInflater.from(holder.itemView.context).inflate(R.layout.item_destino_mini, holder.container, false)

            vD.findViewById<TextView>(R.id.tvMiniBandeira).text = destino.bandeira
            vD.findViewById<TextView>(R.id.tvMiniCidade).text = "${destino.cidade}, ${destino.pais}"

            // --- NOVA PARTE: EXIBIR DATA DO DESTINO INDIVIDUAL ---
            val tvDataIndiv = vD.findViewById<TextView>(R.id.txtDataDestinoIndividual)
            val containerDataIndiv = vD.findViewById<View>(R.id.containerDataIndividual)

            if (!destino.dataIda.isNullOrEmpty()) {
                tvDataIndiv.text = "${destino.dataIda} a ${destino.dataRetorno}"
                containerDataIndiv?.visibility = View.VISIBLE
            } else {
                containerDataIndiv?.visibility = View.GONE
            }
            // ----------------------------------------------------

            val tvCH = vD.findViewById<TextView>(R.id.tvMiniClimaHora)
            val btnEditIndiv = vD.findViewById<ImageButton>(R.id.btnEditarDestinoIndividual)
            val btnExcluirIndiv = vD.findViewById<ImageButton>(R.id.btnExcluirDestinoIndividual)

            btnEditIndiv.setOnClickListener { onEditarDestino(viagem, destino) }

            btnExcluirIndiv.setOnClickListener {
                AlertDialog.Builder(holder.itemView.context)
                    .setTitle("Excluir Destino")
                    .setMessage("Remover ${destino.cidade}?")
                    .setPositiveButton("Sim") { _, _ ->
                        val uid = FirebaseAuth.getInstance().currentUser?.uid
                        if (uid != null) {
                            FirebaseDatabase.getInstance().getReference("usuarios")
                                .child(uid).child("viagens").child(viagem.id)
                                .child("destinos").child(destino.id).removeValue()
                        }
                    }.setNegativeButton("Não", null).show()
            }

            iniciarClimaEHora(destino.cidade, destino.codigoPais, tvCH, holder)
            holder.container.addView(vD)
        }

        // --- CLIQUES CORRIGIDOS ---

        // 1. Removemos o clique do itemView (card inteiro) para parar de abrir em qualquer lugar
        holder.itemView.setOnClickListener(null)

        // 2. Agora o clique de editar é APENAS no botão do lápis no rodapé
        holder.btnEditarGeral.setOnClickListener { onEditarCategoria(viagem) }

        holder.btnAdd.setOnClickListener { onAddDestino(viagem) }
        holder.btnExcluir.setOnClickListener { onExcluirCategoria(viagem) }
    }

    private fun iniciarClimaEHora(cidade: String, cod: String, tv: TextView, holder: ViewHolder) {
        thread {
            try {
                val res = URL("https://api.openweathermap.org/data/2.5/weather?q=$cidade,$cod&units=metric&appid=51600eadd2b49bef018855eda2aae619").readText()
                val json = JSONObject(res)
                val temp = json.getJSONObject("main").getInt("temp").toString()
                val offset = json.getLong("timezone")

                holder.handler.post {
                    val run = object : Runnable {
                        override fun run() {
                            val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
                            cal.add(Calendar.SECOND, offset.toInt())
                            val hora = SimpleDateFormat("HH:mm", Locale.getDefault()).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(cal.time)
                            tv.text = "$temp°C\n$hora"
                            holder.handler.postDelayed(this, 30000)
                        }
                    }
                    holder.runnables[tv] = run
                    holder.handler.post(run)
                }
            } catch (e: Exception) { holder.handler.post { tv.text = "--°C" } }
        }
    }

    private fun limparTudo(h: ViewHolder) {
        h.runnables.values.forEach { h.handler.removeCallbacks(it) }
        h.runnables.clear()
        h.container.removeAllViews()
    }

    override fun getItemCount() = lista.size
}