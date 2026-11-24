package com.logit.app

import android.content.Context
import android.os.Bundle
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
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
    private var selectedTag: String? = null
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
                binding.country.post { binding.country.selectAll() }
            }
        }

        binding.country.setOnClickListener {
            binding.country.selectAll()
        }

        binding.country.setOnItemClickListener { parent, _, position, _ ->
            val country = parent.getItemAtPosition(position) as Country
            currentCountryCode = country.code
            binding.country.clearFocus()
            val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.hideSoftInputFromWindow(binding.country.windowToken, 0)
            selectedTag = null
            loadLogs(currentCountryCode)
        }

        binding.sortChips.setOnCheckedStateChangeListener { _, checkedIds ->
            val checkedId = checkedIds.firstOrNull()
            currentSortOrder = when (checkedId) {
                R.id.chipLatest -> SortOrder.LATEST
                R.id.chipFewestSaves -> SortOrder.FEWEST_SAVES
                R.id.chipMostSaves -> SortOrder.MOST_SAVES
                else -> SortOrder.LESSER_KNOWN
            }
            applySort()
        }

        binding.tagChips.setOnCheckedStateChangeListener { _, checkedIds ->
            val checkedId = checkedIds.firstOrNull()
            selectedTag = if (checkedId != null && checkedId != View.NO_ID) {
                binding.tagChips.findViewById<com.google.android.material.chip.Chip>(checkedId)?.tag as? String
            } else {
                null
            }
            applySort()
        }

        binding.shuffle.setOnClickListener {
            applySort()
        }

        loadLogs(currentCountryCode)
    }

    private fun loadLogs(countryCode: String) {
        viewLifecycleOwner.lifecycleScope.launch {
            allLogs = repository.publicLogs(countryCode)
            binding.empty.text = getString(R.string.no_public_logs_empty)

            // Populate tag chips
            binding.tagChips.removeAllViews()
            val distinctTags = allLogs.flatMap { it.tags }.distinct().sorted()
            for (tag in distinctTags) {
                val chip = com.google.android.material.chip.Chip(ContextThemeWrapper(requireContext(), R.style.Widget_Logit_Chip)).apply {
                    id = View.generateViewId()
                    text = "#$tag"
                    this.tag = tag
                    isCheckable = true
                    isCheckedIconVisible = false
                }
                binding.tagChips.addView(chip)
            }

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
        val filteredLogs = if (selectedTag != null) {
            allLogs.filter { log -> selectedTag in log.tags }
        } else {
            allLogs
        }

        val isEmpty = filteredLogs.isEmpty()
        binding.empty.visibility = if (isEmpty) View.VISIBLE else View.GONE
        binding.list.visibility = if (isEmpty) View.GONE else View.VISIBLE

        val country = Countries.byCode(currentCountryCode)
        val countryName = country?.english ?: currentCountryCode
        val count = filteredLogs.size
        val firstSentence = "$count public logs in $countryName."
        binding.note.text = if (currentSortOrder == SortOrder.LESSER_KNOWN) {
            "$firstSentence Lesser-known logs get 3× the chance to come first, reshuffled every visit."
        } else {
            firstSentence
        }
        binding.shuffle.visibility = if (currentSortOrder == SortOrder.LESSER_KNOWN) View.VISIBLE else View.GONE

        if (isEmpty) {
            if (::adapter.isInitialized) {
                adapter.submitList(emptyList())
            }
            return
        }

        val lesserKnownIds = LogRanker.lesserKnownIds(filteredLogs).toSet()
        if (::adapter.isInitialized) {
            adapter.lesserKnownIds = lesserKnownIds
        }

        val sortedLogs = LogRanker.sort(filteredLogs, currentSortOrder)
        if (::adapter.isInitialized) {
            adapter.submitList(sortedLogs) {
                binding.list.scrollToPosition(0)
            }
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
