package com.example.aplicativoviagem

import android.content.Context
import com.example.aplicativoviagem.models.Country
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

class LocalDataRepository(private val context: Context) {
    private val gson = Gson()

    fun carregarPaises(): List<Country> {
        return try {
            // Abre o arquivo countries.json da pasta assets
            val jsonString = context.assets.open("countries.json").bufferedReader().use { it.readText() }
            val listType = object : TypeToken<List<Country>>() {}.type
            gson.fromJson(jsonString, listType)
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }
}