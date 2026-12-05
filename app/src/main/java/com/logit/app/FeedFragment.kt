package com.logit.app

import android.animation.ObjectAnimator
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.google.android.material.snackbar.Snackbar
import com.logit.app.data.SavedLogs
import com.logit.app.data.Repositories
import com.logit.app.data.sample.SampleUsers
import com.logit.app.databinding.FragmentFeedBinding
import com.logit.app.log.LogSession
import com.logit.app.ui.explore.LogCardAdapter
import com.logit.app.ui.explore.LogDetailFragment
import com.logit.app.util.ShareLinks
import com.logit.app.util.showLoadErrorSnackbar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

class FeedFragment : Fragment() {

    private var _binding: FragmentFeedBinding? = null
    private val binding get() = _binding!!

    private var snackbar: Snackbar? = null

    private val repository get() = Repositories.logs
    private lateinit var adapter: LogCardAdapter

    private var peekAnim: ObjectAnimator? = null
    private var peekTimerJob: Job? = null

    var scrollToTopOnNextLoad = false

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
        ).apply {
            showVisibility = true
            showFooter = true
        }
        binding.list.adapter = adapter

        binding.peekBar.setOnClickListener {
            (requireActivity() as? MainActivity)?.selectTab(R.id.tabLog)
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                SavedLogs.savedIds.collect { ids ->
                    adapter.savedLogIds = ids
                    adapter.notifyDataSetChanged()
                }
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                LogSession.recording.collect { recording ->
                    if (recording != null) {
                        binding.peekBar.visibility = View.VISIBLE
                        startPeekAnimation()
                        startPeekTimer(recording.startedAt)
                    } else {
                        stopPeekTimer()
                        stopPeekAnimation()
                        binding.peekBar.visibility = View.GONE
                    }
                }
            }
        }

        loadLogs()
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (hidden) {
            snackbar?.dismiss()
            snackbar = null
        } else {
            loadLogs()
        }
    }

    internal fun loadLogs() {
        snackbar?.dismiss()
        snackbar = null
        _binding?.progressBar?.visibility = View.VISIBLE
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val feedLogs = repository.feedLogs(SampleUsers.ME.id)
                if (_binding == null) return@launch
                _binding?.progressBar?.visibility = View.GONE
                val isEmpty = feedLogs.isEmpty()
                binding.empty.visibility = if (isEmpty) View.VISIBLE else View.GONE
                binding.list.visibility = if (isEmpty) View.GONE else View.VISIBLE
                adapter.submitList(feedLogs) {
                    if (scrollToTopOnNextLoad) {
                        scrollToTopOnNextLoad = false
                        _binding?.list?.scrollToPosition(0)
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _binding?.progressBar?.visibility = View.GONE
                if (_binding == null) return@launch
                binding.empty.visibility = View.GONE
                binding.list.visibility = View.GONE
                adapter.submitList(emptyList())
                if (!isHidden) {
                    _binding?.root?.let { view ->
                        val anchor = activity?.findViewById<View>(R.id.bottomNav)
                        snackbar = showLoadErrorSnackbar(
                            view = view,
                            message = getString(R.string.feed_error_load_failed),
                            anchorView = anchor
                        ) {
                            loadLogs()
                        }
                    }
                }
            }
        }
    }

    private fun startPeekAnimation() {
        if (peekAnim == null) {
            peekAnim = ObjectAnimator.ofFloat(binding.peekDot, View.ALPHA, 1f, 0.3f, 1f).apply {
                duration = 1100L
                repeatCount = ObjectAnimator.INFINITE
            }
        }
        if (peekAnim?.isRunning == false) {
            peekAnim?.start()
        }
    }

    private fun stopPeekAnimation() {
        peekAnim?.cancel()
        _binding?.peekDot?.alpha = 1f
    }

    private fun startPeekTimer(startedAt: Long) {
        peekTimerJob?.cancel()
        peekTimerJob = viewLifecycleOwner.lifecycleScope.launch {
            while (true) {
                val elapsedMillis = System.currentTimeMillis() - startedAt
                _binding?.peekText?.text = getString(R.string.feed_peek_logging, formatHms(elapsedMillis))
                delay(1000L)
            }
        }
    }

    private fun stopPeekTimer() {
        peekTimerJob?.cancel()
        peekTimerJob = null
    }

    private fun formatHms(millis: Long): String {
        val totalSeconds = (millis / 1000).coerceAtLeast(0)
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        stopPeekTimer()
        stopPeekAnimation()
        snackbar?.dismiss()
        snackbar = null
        _binding = null
    }
}
