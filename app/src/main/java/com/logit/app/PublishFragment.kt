package com.logit.app

import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.activity.OnBackPressedCallback
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import coil.load
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.logit.app.data.model.Visibility
import com.logit.app.databinding.FragmentPublishBinding
import com.logit.app.databinding.ItemPublishSpotBinding
import com.logit.app.log.LogSession
import com.logit.app.util.Format
import com.logit.app.util.Tags
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.concurrent.TimeUnit

class PublishFragment : Fragment() {

    private var _binding: FragmentPublishBinding? = null
    private val binding get() = _binding!!

    private val viewModel: PublishViewModel by viewModels()
    private lateinit var transportAdapter: TransportSegmentAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentPublishBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                showLeaveDialog()
            }
        })

        binding.btnBack.setOnClickListener {
            showLeaveDialog()
        }

        binding.btnPublishTop.setOnClickListener {
            publishLog()
        }

        binding.btnPublish.setOnClickListener {
            publishLog()
        }

        binding.btnDiscard.setOnClickListener {
            discardLog()
        }

        binding.btnAddSpot.setOnClickListener {
            AddSpotSheet().show(parentFragmentManager, "AddSpotSheet")
        }

        parentFragmentManager.setFragmentResultListener("add_spot_request", viewLifecycleOwner) { _, _ ->
            updateSpotsUI()
        }

        setupVisibilityRows()

        // Restore title and caption
        binding.etTitle.setText(viewModel.title)
        binding.etTitle.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                viewModel.title = s?.toString() ?: ""
            }
        })

        binding.etCaption.setText(viewModel.caption)
        binding.etCaption.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                viewModel.caption = s?.toString() ?: ""
            }
        })

        // Restore tags
        val keys = Tags.ALL_KEYS
        for (i in 0 until binding.chipGroupTags.childCount) {
            val chip = binding.chipGroupTags.getChildAt(i) as? com.google.android.material.chip.Chip
            if (chip != null && i in keys.indices) {
                val key = keys[i]
                chip.tag = key
                Tags.getLabelRes(key)?.let { resId ->
                    chip.text = getString(resId)
                }
                chip.isChecked = viewModel.selectedTags.contains(key)
                chip.setOnCheckedChangeListener { _, isChecked ->
                    if (isChecked) {
                        viewModel.selectedTags.add(key)
                    } else {
                        viewModel.selectedTags.remove(key)
                    }
                }
            }
        }

        val recording = LogSession.finished
        val initialSegments = viewModel.segments.ifEmpty { recording?.segments ?: emptyList() }
        viewModel.segments = initialSegments

        transportAdapter = TransportSegmentAdapter(
            requireContext(),
            viewModel.segments,
            recording?.points ?: emptyList(),
            onModeChanged = { index, mode ->
                viewModel.updateSegmentMode(requireContext(), index, mode)
                transportAdapter.updateData(viewModel.segments)
                updateRoutePreview()
            },
            onMerge = { index ->
                viewModel.mergeSegment(requireContext(), index)
                transportAdapter.updateData(viewModel.segments)
                updateRoutePreview()
            }
        )
        binding.recyclerSegments.layoutManager = androidx.recyclerview.widget.LinearLayoutManager(requireContext())
        binding.recyclerSegments.adapter = transportAdapter

        if (recording != null) {
            updateRoutePreview()

            binding.statDistance.label.text = getString(R.string.stat_distance)
            binding.statDistance.value.text = Format.distance(recording.distanceMeters)
            binding.statDistance.value.setTextAppearance(requireContext(), R.style.TextAppearance_Logit_StatValue_Small)

            binding.statTime.label.text = getString(R.string.stat_time)
            val durationMillis = (recording.finishedAt - recording.startedAt).coerceAtLeast(0L)
            val totalMinutes = TimeUnit.MILLISECONDS.toMinutes(durationMillis).coerceAtLeast(0L)
            val hours = totalMinutes / 60
            val minutes = totalMinutes % 60
            binding.statTime.value.text = String.format(Locale.US, "%dh %02dm", hours, minutes)
            binding.statTime.value.setTextAppearance(requireContext(), R.style.TextAppearance_Logit_StatValue_Small)

            binding.statSpots.label.text = getString(R.string.stat_spots)
            binding.statSpots.value.text = getString(R.string.stat_count_format, recording.spots.size)
            binding.statSpots.value.setTextAppearance(requireContext(), R.style.TextAppearance_Logit_StatValue_Small)
        }

        updateSpotsUI()

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.state.collect { state ->
                    val binding = _binding ?: return@collect
                    when (state) {
                        is PublishUiState.Idle -> {
                            binding.progressBar.visibility = View.GONE
                            binding.btnPublish.isEnabled = true
                            binding.btnPublishTop.isEnabled = true
                            binding.btnPublish.text = getString(R.string.publish_btn_publish)
                        }
                        is PublishUiState.Uploading -> {
                            binding.progressBar.visibility = View.VISIBLE
                            binding.btnPublish.isEnabled = false
                            binding.btnPublishTop.isEnabled = false
                            if (state.total > 0 && state.done in 1..state.total) {
                                binding.btnPublish.text = getString(R.string.publish_uploading_format, state.done, state.total)
                            } else {
                                binding.btnPublish.text = getString(R.string.publish_btn_publish)
                            }
                        }
                        is PublishUiState.Done -> {
                            binding.progressBar.visibility = View.GONE
                            binding.btnPublish.isEnabled = true
                            binding.btnPublishTop.isEnabled = true
                            binding.btnPublish.text = getString(R.string.publish_btn_publish)

                            (requireActivity() as? MainActivity)?.reloadFeed()
                            (requireActivity() as? MainActivity)?.reloadExplore()

                            val fm = requireActivity().supportFragmentManager
                            fm.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)
                            (requireActivity() as? MainActivity)?.selectTab(R.id.tabFeed)

                            val message = if (state.queued) {
                                getString(R.string.profile_saved_offline)
                            } else if (state.photoSkipped) {
                                getString(R.string.publish_photo_skipped)
                            } else {
                                val visibilityName = getString(Format.visibilityRes(viewModel.selectedVisibility))
                                getString(R.string.publish_posted_format, visibilityName)
                            }

                            Snackbar.make(
                                requireActivity().findViewById(android.R.id.content),
                                message,
                                Snackbar.LENGTH_LONG
                            )
                                .setBackgroundTint(ContextCompat.getColor(requireContext(), R.color.navy))
                                .setTextColor(Color.WHITE)
                                .show()

                            viewModel.resetState()
                        }
                        is PublishUiState.Error -> {
                            binding.progressBar.visibility = View.GONE
                            binding.btnPublish.isEnabled = true
                            binding.btnPublishTop.isEnabled = true
                            binding.btnPublish.text = getString(R.string.publish_btn_publish)

                            Snackbar.make(binding.root, getString(state.messageResId), Snackbar.LENGTH_LONG)
                                .setBackgroundTint(ContextCompat.getColor(requireContext(), R.color.navy))
                                .setTextColor(Color.WHITE)
                                .show()

                            viewModel.resetState()
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        updateSpotsUI()
    }

    private fun updateRoutePreview() {
        val recording = LogSession.finished ?: return
        val binding = _binding ?: return
        binding.routePreview.setRoute(recording.points, recording.spots.map { it.location }, viewModel.segments.ifEmpty { recording.segments })
    }

    private fun updateSpotsUI() {
        val recording = LogSession.finished ?: return
        val binding = _binding ?: return
        binding.spotsContainer.removeAllViews()

        binding.statDistance.value.text = Format.distance(recording.distanceMeters)
        binding.statSpots.value.text = getString(R.string.stat_count_format, recording.spots.size)
        updateRoutePreview()

        if (::transportAdapter.isInitialized) {
            transportAdapter.updateData(viewModel.segments.ifEmpty { recording.segments })
        }

        recording.spots.forEachIndexed { index, spot ->
            val spotBinding = ItemPublishSpotBinding.inflate(layoutInflater, binding.spotsContainer, false)
            spotBinding.tvSpotTitle.text = getString(R.string.spot_title_format, index + 1, spot.title)

            val typeStr = spot.type?.let { getString(it.labelRes) } ?: getString(R.string.spot_type_spot)
            val metaStr = if (!spot.note.isNullOrEmpty()) getString(R.string.spot_meta_format, typeStr, spot.note) else typeStr
            spotBinding.tvSpotMeta.text = metaStr

            if (!spot.photoUrl.isNullOrEmpty()) {
                spotBinding.ivSpotPhoto.load(spot.photoUrl) {
                    crossfade(true)
                }
            } else {
                spotBinding.ivSpotPhoto.setImageResource(R.drawable.ic_pin)
                spotBinding.ivSpotPhoto.setColorFilter(ContextCompat.getColor(requireContext(), R.color.navy))
            }

            val btnRemove = com.google.android.material.button.MaterialButton(
                requireContext(),
                null,
                com.google.android.material.R.attr.borderlessButtonStyle
            ).apply {
                text = getString(R.string.remove)
                setTextAppearance(R.style.TextAppearance_Logit_Note)
                setTextColor(ContextCompat.getColor(requireContext(), R.color.navy_muted))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    gravity = Gravity.CENTER_VERTICAL
                }
                setOnClickListener {
                    MaterialAlertDialogBuilder(requireContext())
                        .setTitle(R.string.publish_dialog_remove_spot_title)
                        .setMessage(getString(R.string.publish_dialog_remove_spot_message, spot.title))
                        .setNegativeButton(R.string.cancel) { dialog, _ ->
                            dialog.dismiss()
                        }
                        .setPositiveButton(R.string.remove) { dialog, _ ->
                            dialog.dismiss()
                            LogSession.removeFinishedSpot(requireContext(), index)
                            updateSpotsUI()
                        }
                        .show()
                }
            }
            spotBinding.root.addView(btnRemove)

            binding.spotsContainer.addView(spotBinding.root)
        }
    }

    private fun setupVisibilityRows() {
        val rows = listOf(
            Triple(binding.rowFriends, Visibility.FRIENDS, Triple(getString(R.string.visibility_friends), getString(R.string.visibility_friends_desc), R.drawable.ic_users)),
            Triple(binding.rowFollowers, Visibility.FOLLOWERS, Triple(getString(R.string.visibility_followers), getString(R.string.visibility_followers_desc), R.drawable.ic_user)),
            Triple(binding.rowPublic, Visibility.PUBLIC, Triple(getString(R.string.visibility_public), getString(R.string.visibility_public_desc), R.drawable.ic_globe)),
            Triple(binding.rowOnlyMe, Visibility.ONLY_ME, Triple(getString(R.string.visibility_only_me), getString(R.string.visibility_only_me_desc), R.drawable.ic_lock))
        )

        rows.forEach { (row, visibility, data) ->
            row.tvName.text = data.first
            row.tvDescription.text = data.second
            row.ivIcon.setImageResource(data.third)
            row.ivRadio.isSelected = (visibility == viewModel.selectedVisibility)

            row.root.setOnClickListener {
                viewModel.selectedVisibility = visibility
                rows.forEach { (r, v, _) ->
                    r.ivRadio.isSelected = (v == viewModel.selectedVisibility)
                }
            }
        }
    }

    private fun publishLog() {
        val recording = LogSession.finished
        if (recording == null || recording.points.isEmpty() || recording.distanceMeters <= 0.0) {
            Snackbar.make(binding.root, getString(R.string.publish_error_no_route), Snackbar.LENGTH_SHORT)
                .setBackgroundTint(ContextCompat.getColor(requireContext(), R.color.navy))
                .setTextColor(Color.WHITE)
                .show()
            return
        }

        val title = binding.etTitle.text.toString().trim()
        if (title.isEmpty()) {
            Snackbar.make(binding.root, getString(R.string.publish_error_title_required), Snackbar.LENGTH_SHORT)
                .setBackgroundTint(ContextCompat.getColor(requireContext(), R.color.navy))
                .setTextColor(Color.WHITE)
                .show()
            return
        }

        val caption = binding.etCaption.text.toString().trim()

        val tags = mutableListOf<String>()
        for (i in 0 until binding.chipGroupTags.childCount) {
            val chip = binding.chipGroupTags.getChildAt(i) as? com.google.android.material.chip.Chip
            if (chip?.isChecked == true) {
                (chip.tag as? String)?.let { key ->
                    tags.add(key)
                }
            }
        }

        viewModel.publishLog(title, caption, tags, viewModel.selectedVisibility)
    }

    private fun discardLog() {
        LogSession.clearFinished(requireContext())
        val fm = requireActivity().supportFragmentManager
        fm.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)
        (requireActivity() as? MainActivity)?.selectTab(R.id.tabLog)
    }

    private fun showLeaveDialog() {
        MaterialAlertDialogBuilder(requireContext())
            .setMessage(R.string.publish_dialog_leave_message)
            .setNegativeButton(R.string.publish_dialog_stay) { dialog, _ ->
                dialog.dismiss()
            }
            .setPositiveButton(R.string.publish_dialog_leave) { dialog, _ ->
                dialog.dismiss()
                val fm = requireActivity().supportFragmentManager
                fm.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)
                (requireActivity() as? MainActivity)?.selectTab(R.id.tabLog)
            }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
