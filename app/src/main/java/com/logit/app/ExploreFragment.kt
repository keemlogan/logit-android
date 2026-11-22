package com.logit.app

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.PopupMenu
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.logit.app.data.model.LogEntry
import com.logit.app.data.sample.SampleLogRepository
import com.logit.app.databinding.FragmentExploreBinding
import com.logit.app.ui.explore.LogCardAdapter
import com.logit.app.ui.explore.LogRanker
import com.logit.app.ui.explore.SortOrder
import kotlinx.coroutines.launch

class ExploreFragment : Fragment() {

    private var _binding: FragmentExploreBinding? = null
    private val binding get() = _binding!!

    private val repository = SampleLogRepository()
    private var allLogs: List<LogEntry> = emptyList()
    private var lesserKnownIds: Set<String> = emptySet()
    private var currentSortOrder: SortOrder = SortOrder.LESSER_KNOWN
    private lateinit var adapter: LogCardAdapter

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

        adapter = LogCardAdapter(emptySet()) { clickedLog ->
            Toast.makeText(requireContext(), clickedLog.title, Toast.LENGTH_SHORT).show()
        }
        binding.list.adapter = adapter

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

        viewLifecycleOwner.lifecycleScope.launch {
            allLogs = repository.publicLogs("KR")
            lesserKnownIds = LogRanker.lesserKnownIds(allLogs).toSet()
            adapter = LogCardAdapter(lesserKnownIds) { clickedLog ->
                Toast.makeText(requireContext(), clickedLog.title, Toast.LENGTH_SHORT).show()
            }
            binding.list.adapter = adapter
            applySort()
        }
    }

    private fun applySort() {
        if (allLogs.isEmpty()) return
        val sortedLogs = LogRanker.sort(allLogs, currentSortOrder)
        adapter.submitList(sortedLogs)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
