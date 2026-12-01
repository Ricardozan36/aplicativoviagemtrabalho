package com.example.aplicativoviagem

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

data class ViagemRegistro(
    val id: Long,
    val destino: String,
    val data: String,
    val observacao: String
)

object ViagemTrabalhoStorage {
    private const val PREFS_NAME = "viagens_trabalho_prefs"
    private const val KEY_LISTA = "lista_viagens_json"

    fun salvarViagens(context: Context, lista: List<ViagemRegistro>) {
        val jsonArray = JSONArray()
        lista.forEach { viagem ->
            val obj = JSONObject().apply {
                put("id", viagem.id)
                put("destino", viagem.destino)
                put("data", viagem.data)
                put("observacao", viagem.observacao)
            }
            jsonArray.put(obj)
        }
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_LISTA, jsonArray.toString()).apply()
    }

    fun carregarViagens(context: Context): List<ViagemRegistro> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val jsonString = prefs.getString(KEY_LISTA, null) ?: return emptyList()
        val resultado = mutableListOf<ViagemRegistro>()
        val jsonArray = JSONArray(jsonString)

        for (i in 0 until jsonArray.length()) {
            val obj = jsonArray.getJSONObject(i)
            resultado.add(
                ViagemRegistro(
                    id = obj.optLong("id", System.currentTimeMillis()),
                    destino = obj.optString("destino", ""),
                    data = obj.optString("data", ""),
                    observacao = obj.optString("observacao", "")
                )
            )
        }
        return resultado
    }
}