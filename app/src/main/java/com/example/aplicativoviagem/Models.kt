package com.example.aplicativoviagem.models

import com.google.gson.annotations.SerializedName

data class Viagem(
    val id: String = "",
    val nome: String = "",
    val dataIda: String = "",
    val dataRetorno: String = "",
    val usuarioId: String = "",
    val destinos: Map<String, DestinoSalvo> = emptyMap()
)

data class DestinoSalvo(
    val id: String = "",
    val cidade: String = "",
    val pais: String = "",
    val codigoPais: String = "",
    val estado: String = "",
    val bandeira: String = "",
    val usuarioId: String = "",
    val fusoHorario: String = "",
    val dataIda: String = "",
    val dataRetorno: String = ""
)

// --- CLASSES DE DESPESAS AJUSTADAS ---
data class HotelDespesa(
    var id: String = "",
    var idViagem: String = "",
    var nome: String = "",
    var localizacao: String = "",
    var categoria: String = "",
    var moeda: String = "",
    var valorReal: Double = 0.0,
    var valorOriginal: Double = 0.0,
    var dataEntrada: String = "",
    var dataSaida: String = "",
    var timestamp: Long = 0L,
    var imagemURL: String = "",
    var destinoVinculado: String = ""
)

data class Country(
    @SerializedName("name") val nameData: NameData,
    @SerializedName("translations") val translations: Map<String, Translation>?,
    @SerializedName("flag") val emoji: String?,
    @SerializedName("cca2") val codigoIso: String?
)

data class NameData(val common: String)
data class Translation(val common: String)


data class GastoDetalhado(
    val id: String = "",           // <-- ADICIONADO: Necessário para Delete/Update
    val idViagem: String = "",     // <-- ADICIONADO: Mantém o vínculo com a viagem
    var categoria: String = "",    // <-- AJUSTADO: Agora var para permitir mapeamento dinâmico
    val descricao: String = "",
    val valorOriginal: Double = 0.0,
    val moeda: String = "",
    val valorReal: Double = 0.0,
    val bandeira: String? = null,
    val data: String = "",
    val local: String = "",
    val iconeResource: Int = 0
)

data class GrupoGasto(
    val categoria: String,
    val iconeResource: Int,
    val subGastos: List<GastoDetalhado>,
    val totalCategoria: Double
)

data class ItemRelatorio(
    val titulo: String,
    val valor: String,
    val subInfo: String,
    val valorNumerico: Double
)