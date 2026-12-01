package com.example.aplicativoviagem

import android.content.Context
import android.view.*
import android.widget.*
import com.example.aplicativoviagem.models.Country

class PaisAdapter(context: Context, private val allCountries: List<Country>) :
    ArrayAdapter<Country>(context, android.R.layout.simple_dropdown_item_1line, allCountries) {

    private var filteredCountries = allCountries

    override fun getCount() = filteredCountries.size
    override fun getItem(position: Int) = filteredCountries[position]

    override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
        val view = convertView ?: LayoutInflater.from(context).inflate(android.R.layout.simple_dropdown_item_1line, parent, false)
        val c = getItem(position)
        val text = view.findViewById<TextView>(android.R.id.text1)
        val nome = c?.translations?.get("por")?.common ?: c?.nameData?.common ?: ""
        text.text = "${c?.emoji ?: ""} $nome"
        return view
    }

    override fun getFilter() = object : Filter() {
        override fun performFiltering(constraint: CharSequence?): FilterResults {
            val search = constraint?.toString()?.lowercase() ?: ""
            filteredCountries = if (search.isEmpty()) allCountries else {
                allCountries.filter {
                    (it.translations?.get("por")?.common?.lowercase()?.contains(search) == true) ||
                            (it.nameData.common.lowercase().contains(search))
                }
            }
            return FilterResults().apply { values = filteredCountries }
        }
        override fun publishResults(constraint: CharSequence?, results: FilterResults?) {
            filteredCountries = results?.values as List<Country>
            notifyDataSetChanged()
        }
        override fun convertResultToString(resultValue: Any?) = (resultValue as Country).translations?.get("por")?.common ?: (resultValue as Country).nameData.common
    }
}