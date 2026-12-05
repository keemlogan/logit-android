package com.logit.app.ui.explore

import android.content.Context
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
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
import com.logit.app.util.Tags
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
    private lateinit var adapter: LogCardAdapter
    private val viewModel: ExploreViewModel by viewModels()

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
                viewModel.currentCountryCode = it
            }
            viewModel.userPickedCountry = bundle.getBoolean(KEY_USER_PICKED_COUNTRY, viewModel.userPickedCountry)
        }

        if (savedInstanceState == null) {
            val savedCode = getSavedCountryCode(requireContext())
            if (savedCode != null) {
                viewModel.currentCountryCode = savedCode
                viewModel.userPickedCountry = true
            } else {
                val defaultRegion = Locale.getDefault().country
                val country = if (defaultRegion.isNotEmpty()) Countries.byCode(defaultRegion) else null
                viewModel.currentCountryCode = country?.code ?: "KR"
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
        binding.country.imeOptions = EditorInfo.IME_ACTION_DONE
        binding.country.isSingleLine = true

        Countries.byCode(viewModel.currentCountryCode)?.let { defaultCountry ->
            binding.country.setText(defaultCountry.toString(), false)
        }

        binding.country.onKeyboardBack = {
            resolveTypedCountry()
        }

        binding.country.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                binding.country.post { _binding?.country?.selectAll() }
            } else {
                resolveTypedCountry()
            }
        }

        binding.country.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE || actionId == EditorInfo.IME_ACTION_GO) {
                resolveTypedCountry()
                binding.country.clearFocus()
                val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
                imm.hideSoftInputFromWindow(binding.country.windowToken, 0)
                true
            } else {
                false
            }
        }

        binding.country.setOnClickListener {
            binding.country.selectAll()
        }

        binding.country.setOnItemClickListener { parent, _, position, _ ->
            val country = parent.getItemAtPosition(position) as Country
            viewModel.userPickedCountry = true
            viewModel.currentCountryCode = country.code
            saveCountryCode(requireContext(), country.code)
            binding.country.clearFocus()
            val imm = requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
            imm.hideSoftInputFromWindow(binding.country.windowToken, 0)
            viewModel.selectedTag = null
            loadLogs(viewModel.currentCountryCode)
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
            viewModel.selectedTag = if (checkedId != null && checkedId != View.NO_ID) {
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

        loadLogs(viewModel.currentCountryCode)

        if (savedInstanceState == null && getSavedCountryCode(requireContext()) == null) {
            viewLifecycleOwner.lifecycleScope.launch {
                val ctx = context ?: return@launch
                val detectedCode = CountryDetector.detect(ctx)
                if (!viewModel.userPickedCountry && _binding != null) {
                    viewModel.currentCountryCode = detectedCode
                    Countries.byCode(detectedCode)?.let { detectedCountry ->
                        binding.country.setText(detectedCountry.toString(), false)
                    }
                    viewModel.selectedTag = null
                    loadLogs(viewModel.currentCountryCode)
                }
            }
        }
    }

    internal fun loadLogs(countryCode: String = viewModel.currentCountryCode) {
        if (_binding == null) return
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
                val distinctTags = allLogs.flatMap { log ->
                    log.tags.map { Tags.normalizeTag(it) }
                }.distinct().sorted()

                for (tag in distinctTags) {
                    val chip = LayoutInflater.from(requireContext()).inflate(R.layout.item_tag_chip, binding.tagChips, false) as Chip
                    chip.id = viewModel.getTagId(tag)
                    val displayLabel = Tags.getDisplayLabel(requireContext(), tag)
                    chip.text = getString(R.string.explore_tag_format, displayLabel)
                    chip.tag = tag
                    chip.isCheckable = true
                    chip.isCheckedIconVisible = false
                    if (tag == viewModel.selectedTag) {
                        chip.isChecked = true
                    }
                    binding.tagChips.addView(chip)
                }

                refreshList()
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _binding?.progressBar?.visibility = View.GONE
                if (_binding == null) return@launch
                binding.empty.visibility = View.GONE
                binding.list.visibility = View.GONE
                adapter.submitList(emptyList())
                binding.note.text = ""
                binding.shuffle.visibility = View.GONE
                if (!isHidden) {
                    _binding?.root?.let { view ->
                        val anchor = activity?.findViewById<View>(R.id.bottomNav)
                        snackbar = showLoadErrorSnackbar(
                            view = view,
                            message = getString(R.string.explore_error_load_failed),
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
        val selected = viewModel.selectedTag ?: return logs
        return logs.filter { log ->
            log.tags.any { tag -> Tags.normalizeTag(tag) == selected }
        }
    }

    private fun updateNote(count: Int) {
        val country = Countries.byCode(viewModel.currentCountryCode)
        val countryName = country?.english ?: viewModel.currentCountryCode
        val countText = resources.getQuantityString(R.plurals.public_logs_count, count, count, countryName)
        binding.note.text = if (currentSortOrder == SortOrder.LESSER_KNOWN) {
            getString(R.string.explore_note_lesser_known, countText)
        } else {
            getString(R.string.explore_note_standard, countText)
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

    private fun getSavedCountryCode(context: Context): String? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getString(KEY_CHOSEN_COUNTRY_CODE, null)
    }

    private fun saveCountryCode(context: Context, code: String) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit().putString(KEY_CHOSEN_COUNTRY_CODE, code).apply()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putString(KEY_COUNTRY_CODE, viewModel.currentCountryCode)
        outState.putBoolean(KEY_USER_PICKED_COUNTRY, viewModel.userPickedCountry)
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (hidden) {
            snackbar?.dismiss()
            snackbar = null
            _binding?.let {
                it.country.clearFocus()
                it.country.dismissDropDown()
                resolveTypedCountry()
            }
        }
    }

    fun reshuffle() {
        if (_binding != null && currentSortOrder == SortOrder.LESSER_KNOWN) {
            refreshList()
        }
    }

    private fun resolveTypedCountry() {
        val raw = binding.country.text.toString()
        val cleaned = raw.substringBefore(" · ").trim()
        val matchedCountry = Countries.all.find {
            it.toString().equals(cleaned, ignoreCase = true) ||
            it.english.equals(cleaned, ignoreCase = true) ||
            it.korean.equals(cleaned, ignoreCase = true) ||
            it.code.equals(cleaned, ignoreCase = true)
        }
        if (matchedCountry != null && matchedCountry.code != viewModel.currentCountryCode) {
            viewModel.userPickedCountry = true
            viewModel.currentCountryCode = matchedCountry.code
            saveCountryCode(requireContext(), viewModel.currentCountryCode)
            binding.country.setText(matchedCountry.toString(), false)
            viewModel.selectedTag = null
            loadLogs(viewModel.currentCountryCode)
        } else {
            Countries.byCode(viewModel.currentCountryCode)?.let { country ->
                binding.country.setText(country.toString(), false)
            }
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
        private const val KEY_USER_PICKED_COUNTRY = "key_user_picked_country"
        private const val PREFS_NAME = "explore_prefs"
        private const val KEY_CHOSEN_COUNTRY_CODE = "key_chosen_country_code"
    }
}
