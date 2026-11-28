package com.logit.app

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.logit.app.data.SavedLogs
import com.logit.app.data.sample.SampleLogRepository
import com.logit.app.data.sample.SampleUsers
import com.logit.app.databinding.FragmentFeedBinding
import com.logit.app.ui.explore.LogCardAdapter
import com.logit.app.ui.explore.LogDetailFragment
import kotlinx.coroutines.launch

class FeedFragment : Fragment() {

    private var _binding: FragmentFeedBinding? = null
    private val binding get() = _binding!!

    private val repository = SampleLogRepository()
    private lateinit var adapter: LogCardAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentFeedBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.list.layoutManager = LinearLayoutManager(requireContext())

        adapter = LogCardAdapter(
            lesserKnownIds = emptySet(),
            savedLogIds = SavedLogs.savedIds.value,
            onSave = { clickedLog ->
                SavedLogs.toggle(clickedLog.id)
            },
            onShare = { clickedLog ->
                val intent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_TEXT, clickedLog.title)
                }
                startActivity(Intent.createChooser(intent, null))
            },
            onItemClick = { clickedLog ->
                val fragment = LogDetailFragment.newInstance(clickedLog.id)
                (requireActivity() as? MainActivity)?.push(fragment)
            }
        ).apply {
            showVisibility = true
            showFooter = true
        }
        binding.list.adapter = adapter

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                SavedLogs.savedIds.collect { ids ->
                    adapter.savedLogIds = ids
                    adapter.notifyDataSetChanged()
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            val feedLogs = repository.feedLogs(SampleUsers.ME.id)
            adapter.submitList(feedLogs)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
