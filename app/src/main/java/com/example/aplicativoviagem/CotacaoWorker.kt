package com.example.aplicativoviagem

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.URL

class CotacaoWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val uid = FirebaseAuth.getInstance().currentUser?.uid ?: return Result.success()
        val dbRef = FirebaseDatabase.getInstance().getReference("usuarios").child(uid).child("alertas")

        try {
            // 1. Busca os alertas salvos do usuário
            val snapshot = dbRef.get().await()
            if (!snapshot.exists()) return Result.success()

            // 1.1 Descobre quais moedas precisamos buscar na API para não gastar dados à toa
            val moedasParaBuscar = mutableSetOf<String>()
            for (alerta in snapshot.children) {
                val ativo = alerta.child("ativo").getValue(Boolean::class.java) ?: false
                if (ativo) {
                    val moeda = alerta.child("moeda").getValue(String::class.java)
                    if (moeda != null) moedasParaBuscar.add(moeda)
                }
            }

            // 2. CHAMA A API REAL com as moedas que você tem alerta
            val cotacoesAtuais = buscarCotacoesDaApi(moedasParaBuscar)

            // 3. Compara os valores
            for (alerta in snapshot.children) {
                val ativo = alerta.child("ativo").getValue(Boolean::class.java) ?: false
                if (!ativo) continue

                val moeda = alerta.child("moeda").getValue(String::class.java) ?: continue
                val valorAlvo = alerta.child("valorAlvo").getValue(Double::class.java) ?: continue

                val cotacaoAtual = cotacoesAtuais[moeda]

                // Lógica original preservada (com o ajuste visual dos decimais já feito)
                if (cotacaoAtual != null && cotacaoAtual <= valorAlvo) {
                    dispararNotificacao(
                        moeda,
                        "Hora de comprar $moeda!",
                        "A cotação atingiu R$ ${String.format("%.2f", cotacaoAtual)} (Seu alvo era R$ ${String.format("%.2f", valorAlvo)})."
                    )

                    // alerta.ref.child("ativo").setValue(false)
                }
            }
            return Result.success()

        } catch (e: Exception) {
            Log.e("CotacaoWorker", "Erro ao processar alertas", e)
            return Result.retry()
        }
    }

    // 👇 NOVA FUNÇÃO QUE ACESSA A API PÚBLICA DE VERDADE
    private suspend fun buscarCotacoesDaApi(moedas: Set<String>): Map<String, Double> {
        val mapaCotacoes = mutableMapOf<String, Double>()
        if (moedas.isEmpty()) return mapaCotacoes

        // Rodamos o acesso à internet em uma thread paralela segura
        return withContext(Dispatchers.IO) {
            try {
                // Formata a URL (Ex: "USD-BRL,EUR-BRL")
                val moedasParam = moedas.joinToString(",") { "$it-BRL" }
                val url = "https://economia.awesomeapi.com.br/last/$moedasParam"

                // Acessa a API e lê o texto do JSON
                val jsonString = URL(url).readText()
                val jsonObject = JSONObject(jsonString)

                // Extrai o valor "ask" (venda) de cada moeda
                for (moeda in moedas) {
                    val chaveApi = "${moeda}BRL"
                    if (jsonObject.has(chaveApi)) {
                        val cotacaoObj = jsonObject.getJSONObject(chaveApi)
                        val valorAsk = cotacaoObj.getString("ask").toDouble()
                        mapaCotacoes[moeda] = valorAsk
                    }
                }
            } catch (e: Exception) {
                Log.e("CotacaoWorker", "Falha na requisição da AwesomeAPI", e)
            }
            mapaCotacoes
        }
    }

    private fun dispararNotificacao(idNotificacao: String, titulo: String, mensagem: String) {
        val channelId = "alerta_cotacao_channel"
        val notificationManager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                channelId,
                "Alertas de Moeda",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Notificações de cotações atingidas"
            }
            notificationManager.createNotificationChannel(channel)
        }

        val notification = NotificationCompat.Builder(applicationContext, channelId)
            .setSmallIcon(R.drawable.ic_notificacao)
            .setContentTitle(titulo)
            .setContentText(mensagem)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(false)
            .setOngoing(true)
            .build()

        notificationManager.notify(idNotificacao.hashCode(), notification)
    }
}