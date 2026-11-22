package com.logit.app

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.PopupMenu
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.logit.app.data.model.LogEntry
import com.logit.app.data.sample.SampleLogRepository
import com.logit.app.databinding.FragmentExploreBinding
import com.logit.app.ui.explore.Countries
import com.logit.app.ui.explore.Country
import com.logit.app.ui.explore.CountryAdapter
import com.logit.app.ui.explore.LogCardAdapter
import com.logit.app.ui.explore.LogRanker
import com.logit.app.ui.explore.SortOrder
import kotlinx.coroutines.launch
import java.util.Locale

class ExploreFragment : Fragment() {

    private var _binding: FragmentExploreBinding? = null
    private val binding get() = _binding!!

    private val repository = SampleLogRepository()
    private var allLogs: List<LogEntry> = emptyList()
    private var currentSortOrder: SortOrder = SortOrder.LESSER_KNOWN
    private lateinit var adapter: LogCardAdapter
    private var currentCountryCode: String = run {
        val defaultRegion = Locale.getDefault().country
        val country = if (defaultRegion.isNotEmpty()) Countries.byCode(defaultRegion) else null
        country?.code ?: "KR"
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentExploreBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.list.layoutManager = LinearLayoutManager(requireContext())

        val countryAdapter = CountryAdapter(requireContext())
        binding.country.setAdapter(countryAdapter)

        Countries.byCode(currentCountryCode)?.let { defaultCountry ->
            binding.country.setText(defaultCountry.toString(), false)
        }

        binding.country.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                binding.country.selectAll()
            }
        }

        binding.country.setOnItemClickListener { parent, _, position, _ ->
            val country = parent.getItemAtPosition(position) as Country
            currentCountryCode = country.code
            binding.country.clearFocus()
            val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.hideSoftInputFromWindow(binding.country.windowToken, 0)
            loadLogs(currentCountryCode)
        }

        binding.sort.setOnClickListener { v ->
            val popup = PopupMenu(requireContext(), v)
            popup.menuInflater.inflate(R.menu.sort_orders, popup.menu)
            popup.setOnMenuItemClickListener { menuItem ->
                when (menuItem.itemId) {
                    R.id.sort_lesser_known -> {
                        currentSortOrder = SortOrder.LESSER_KNOWN
                        binding.sort.text = menuItem.title
                        applySort()
                        true
                    }
                    R.id.sort_latest -> {
                        currentSortOrder = SortOrder.LATEST
                        binding.sort.text = menuItem.title
                        applySort()
                        true
                    }
                    R.id.sort_fewest_saves -> {
                        currentSortOrder = SortOrder.FEWEST_SAVES
                        binding.sort.text = menuItem.title
                        applySort()
                        true
                    }
                    R.id.sort_most_saves -> {
                        currentSortOrder = SortOrder.MOST_SAVES
                        binding.sort.text = menuItem.title
                        applySort()
                        true
                    }
                    else -> false
                }
            }
            popup.show()
        }

        loadLogs(currentCountryCode)
    }

    private fun loadLogs(countryCode: String) {
        viewLifecycleOwner.lifecycleScope.launch {
            allLogs = repository.publicLogs(countryCode)
            val country = Countries.byCode(countryCode)
            val countryName = country?.english ?: countryCode
            binding.empty.text = getString(R.string.no_public_logs, countryName)

            val isEmpty = allLogs.isEmpty()
            binding.empty.visibility = if (isEmpty) View.VISIBLE else View.GONE
            binding.list.visibility = if (isEmpty) View.GONE else View.VISIBLE

            val lesserKnownIds = LogRanker.lesserKnownIds(allLogs).toSet()

            adapter = LogCardAdapter(lesserKnownIds) { clickedLog ->
                Toast.makeText(requireContext(), clickedLog.title, Toast.LENGTH_SHORT).show()
            }
            binding.list.adapter = adapter
            applySort()
        }
    }

    private fun applySort() {
        val isEmpty = allLogs.isEmpty()
        binding.empty.visibility = if (isEmpty) View.VISIBLE else View.GONE
        binding.list.visibility = if (isEmpty) View.GONE else View.VISIBLE

        if (isEmpty) {
            if (::adapter.isInitialized) {
                adapter.submitList(emptyList())
            }
            return
        }
        val sortedLogs = LogRanker.sort(allLogs, currentSortOrder)
        adapter.submitList(sortedLogs) {
            binding.list.scrollToPosition(0)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
