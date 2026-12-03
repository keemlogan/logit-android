package com.logit.app.ui.explore

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.chip.Chip
import com.google.android.material.snackbar.Snackbar
import com.logit.app.MainActivity
import com.logit.app.ProfileFragment
import com.logit.app.R
import com.logit.app.data.SavedLogs
import com.logit.app.data.Repositories
import com.logit.app.data.model.LogEntry
import com.logit.app.databinding.FragmentExploreBinding
import com.logit.app.util.ShareLinks
import com.logit.app.util.showLoadErrorSnackbar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.Locale

class ExploreFragment : Fragment() {

    private var _binding: FragmentExploreBinding? = null
    private val binding get() = _binding!!

    private var snackbar: Snackbar? = null
    private var loadJob: Job? = null

    private val repository get() = Repositories.logs
    private var allLogs: List<LogEntry> = emptyList()
    private var currentSortOrder: SortOrder = SortOrder.LESSER_KNOWN
    private var selectedTag: String? = null
    private lateinit var adapter: LogCardAdapter
    private var userPickedCountry = false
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

        savedInstanceState?.let { bundle ->
            bundle.getString(KEY_COUNTRY_CODE)?.let {
                currentCountryCode = it
            }
        }

        binding.list.layoutManager = LinearLayoutManager(requireContext())

        adapter = LogCardAdapter(
            emptySet(),
            SavedLogs.savedIds.value,
            onSave = { clickedLog ->
                SavedLogs.toggle(clickedLog.id)
            },
            onShare = { clickedLog ->
                ShareLinks.share(requireContext(), clickedLog, binding.root)
            },
            onItemClick = { clickedLog ->
                val fragment = LogDetailFragment.newInstance(clickedLog.id)
                (requireActivity() as? MainActivity)?.push(fragment)
            },
            onAuthorClick = { clickedLog ->
                val fragment = ProfileFragment.newInstance(clickedLog.authorId)
                (requireActivity() as? MainActivity)?.push(fragment)
            }
        )
        binding.list.adapter = adapter

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                SavedLogs.savedIds.collect { ids ->
                    adapter.savedLogIds = ids
                    adapter.notifyDataSetChanged()
                }
            }
        }

        val countryAdapter = CountryAdapter(requireContext())
        binding.country.setAdapter(countryAdapter)

        Countries.byCode(currentCountryCode)?.let { defaultCountry ->
            binding.country.setText(defaultCountry.toString(), false)
        }

        binding.country.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                binding.country.post { _binding?.country?.selectAll() }
            }
        }

        binding.country.setOnClickListener {
            binding.country.selectAll()
        }

        binding.country.setOnItemClickListener { parent, _, position, _ ->
            val country = parent.getItemAtPosition(position) as Country
            userPickedCountry = true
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
            refreshList()
        }

        binding.tagChips.setOnCheckedStateChangeListener { _, checkedIds ->
            val checkedId = checkedIds.firstOrNull()
            selectedTag = if (checkedId != null && checkedId != View.NO_ID) {
                binding.tagChips.findViewById<Chip>(checkedId)?.tag as? String
            } else {
                null
            }
            refreshList()
        }

        // Shuffle calls refreshList; reshuffles because LogRanker's Lesser-known sort is random.
        binding.shuffle.setOnClickListener {
            refreshList()
        }

        loadLogs(currentCountryCode)

        if (savedInstanceState == null) {
            viewLifecycleOwner.lifecycleScope.launch {
                val ctx = context ?: return@launch
                val detectedCode = CountryDetector.detect(ctx)
                if (!userPickedCountry && _binding != null) {
                    currentCountryCode = detectedCode
                    Countries.byCode(detectedCode)?.let { detectedCountry ->
                        binding.country.setText(detectedCountry.toString(), false)
                    }
                    selectedTag = null
                    loadLogs(currentCountryCode)
                }
            }
        }
    }

    private fun loadLogs(countryCode: String) {
        loadJob?.cancel()
        snackbar?.dismiss()
        snackbar = null
        _binding?.progressBar?.visibility = View.VISIBLE
        loadJob = viewLifecycleOwner.lifecycleScope.launch {
            try {
                allLogs = repository.publicLogs(countryCode)
                if (_binding == null) return@launch
                _binding?.progressBar?.visibility = View.GONE
                binding.empty.text = getString(R.string.no_public_logs_empty)

                // Populate tag chips
                binding.tagChips.removeAllViews()
                val distinctTags = allLogs.flatMap { it.tags }.distinct().sorted()
                for (tag in distinctTags) {
                    val chip = LayoutInflater.from(requireContext()).inflate(R.layout.item_tag_chip, binding.tagChips, false) as Chip
                    chip.id = View.generateViewId()
                    chip.text = "#$tag"
                    chip.tag = tag
                    chip.isCheckable = true
                    chip.isCheckedIconVisible = false
                    binding.tagChips.addView(chip)
                }

                refreshList()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _binding?.progressBar?.visibility = View.GONE
                if (_binding == null) return@launch
                binding.empty.text = getString(R.string.no_public_logs_empty)
                showLogs(emptyList())
                if (!isHidden) {
                    _binding?.root?.let { view ->
                        val anchor = activity?.findViewById<View>(R.id.bottomNav)
                        snackbar = showLoadErrorSnackbar(
                            view = view,
                            message = "Couldn't load logs. Check your connection.",
                            anchorView = anchor
                        ) {
                            loadLogs(countryCode)
                        }
                    }
                }
            }
        }
    }

    private fun refreshList() {
        val filtered = filterByTag(allLogs)
        updateNote(filtered.size)
        showLogs(filtered)
    }

    private fun filterByTag(logs: List<LogEntry>): List<LogEntry> {
        return if (selectedTag != null) {
            logs.filter { log -> selectedTag in log.tags }
        } else {
            logs
        }
    }

    private fun updateNote(count: Int) {
        val country = Countries.byCode(currentCountryCode)
        val countryName = country?.english ?: currentCountryCode
        val countText = resources.getQuantityString(R.plurals.public_logs_count, count, count, countryName)
        binding.note.text = if (currentSortOrder == SortOrder.LESSER_KNOWN) {
            countText + getString(R.string.lesser_known_note_suffix)
        } else {
            "$countText."
        }
        binding.shuffle.visibility = if (currentSortOrder == SortOrder.LESSER_KNOWN) View.VISIBLE else View.GONE
    }

    private fun showLogs(logs: List<LogEntry>) {
        val isEmpty = logs.isEmpty()
        binding.empty.visibility = if (isEmpty) View.VISIBLE else View.GONE
        binding.list.visibility = if (isEmpty) View.GONE else View.VISIBLE

        if (isEmpty) {
            adapter.submitList(emptyList())
            return
        }

        adapter.lesserKnownIds = LogRanker.lesserKnownIds(logs).toSet()
        adapter.savedLogIds = SavedLogs.savedIds.value

        val sortedLogs = LogRanker.sort(logs, currentSortOrder)
        adapter.submitList(sortedLogs) {
            binding.list.scrollToPosition(0)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_COUNTRY_CODE, currentCountryCode)
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (hidden) {
            snackbar?.dismiss()
            snackbar = null
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        loadJob?.cancel()
        loadJob = null
        snackbar?.dismiss()
        snackbar = null
        _binding = null
    }

    companion object {
        private const val KEY_COUNTRY_CODE = "key_country_code"
    }
}
