package com.example.aplicativoviagem

import android.content.Context

object MoedaPreferences {
    private const val PREFS_NAME = "MoedasPrefs"
    private const val KEY_MOEDAS = "moedas_selecionadas"

    fun salvarMoedas(context: Context, moedas: List<String>) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putStringSet(KEY_MOEDAS, moedas.toSet()).apply()
    }

    fun buscarMoedas(context: Context): List<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        // Por padrão, começa com Dólar e Euro
        return prefs.getStringSet(KEY_MOEDAS, setOf("USD", "EUR"))?.toList() ?: listOf("USD", "EUR")
    }
}