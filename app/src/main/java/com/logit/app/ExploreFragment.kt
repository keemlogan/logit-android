package com.logit.app

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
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

        viewLifecycleOwner.lifecycleScope.launch {
            val logs = repository.publicLogs("KR")
            val lesserKnownIds = LogRanker.lesserKnownIds(logs).toSet()
            val sortedLogs = LogRanker.sort(logs, SortOrder.LESSER_KNOWN)

            val adapter = LogCardAdapter(lesserKnownIds) { clickedLog ->
                Toast.makeText(requireContext(), clickedLog.title, Toast.LENGTH_SHORT).show()
            }
            binding.list.adapter = adapter
            adapter.submitList(sortedLogs)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
