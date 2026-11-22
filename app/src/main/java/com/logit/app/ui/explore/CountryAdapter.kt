package com.logit.app.ui.explore

import android.content.Context
import android.widget.ArrayAdapter
import android.widget.Filter
import android.widget.Filterable

class CountryAdapter(
    context: Context,
    countries: List<Country> = Countries.all
) : ArrayAdapter<Country>(context, android.R.layout.simple_list_item_1, countries.toMutableList()), Filterable {

    private val allCountries = Countries.all

    private val countryFilter = object : Filter() {
        override fun performFiltering(constraint: CharSequence?): FilterResults {
            val query = constraint?.toString() ?: ""
            val filtered = Countries.search(query, allCountries)
            return FilterResults().apply {
                values = filtered
                count = filtered.size
            }
        }

        @Suppress("UNCHECKED_CAST")
        override fun publishResults(constraint: CharSequence?, results: FilterResults?) {
            val filtered = results?.values as? List<Country> ?: emptyList()
            clear()
            addAll(filtered)
            notifyDataSetChanged()
        }

        override fun convertResultToString(resultValue: Any?): CharSequence {
            return (resultValue as? Country)?.toString() ?: super.convertResultToString(resultValue)
        }
    }

    override fun getFilter(): Filter {
        return countryFilter
    }
}
