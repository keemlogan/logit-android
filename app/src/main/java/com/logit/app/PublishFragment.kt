package com.logit.app

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import coil.load
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.logit.app.data.model.Visibility
import com.logit.app.databinding.FragmentPublishBinding
import com.logit.app.databinding.ItemPublishSpotBinding
import com.logit.app.log.LogSession
import com.logit.app.util.Format
import java.util.Locale
import java.util.concurrent.TimeUnit

class PublishFragment : Fragment() {

    private var _binding: FragmentPublishBinding? = null
    private val binding get() = _binding!!

    private var selectedVisibility = Visibility.FOLLOWERS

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
                showDiscardDialog()
            }
        })

        binding.btnBack.setOnClickListener {
            showDiscardDialog()
        }

        binding.btnPublishTop.setOnClickListener {
            publishLog()
        }

        binding.btnPublish.setOnClickListener {
            publishLog()
        }

        binding.btnDiscard.setOnClickListener {
            showDiscardDialog()
        }

        binding.btnAddSpot.setOnClickListener {
            AddSpotSheet().show(parentFragmentManager, "AddSpotSheet")
        }

        parentFragmentManager.setFragmentResultListener("add_spot_request", viewLifecycleOwner) { _, _ ->
            updateSpotsUI()
        }

        setupVisibilityRows()

        val recording = LogSession.finished
        if (recording != null) {
            binding.routePreview.setRoute(recording.points, recording.spots.map { it.location })

            binding.statDistance.label.text = "Distance"
            binding.statDistance.value.text = Format.distance(recording.distanceMeters)
            binding.statDistance.value.setTextAppearance(requireContext(), R.style.TextAppearance_Logit_StatValue_Small)

            binding.statTime.label.text = "Time"
            val durationMillis = (recording.finishedAt - recording.startedAt).coerceAtLeast(0L)
            val totalMinutes = TimeUnit.MILLISECONDS.toMinutes(durationMillis).coerceAtLeast(0L)
            val hours = totalMinutes / 60
            val minutes = totalMinutes % 60
            binding.statTime.value.text = String.format(Locale.US, "%dh %02dm", hours, minutes)
            binding.statTime.value.setTextAppearance(requireContext(), R.style.TextAppearance_Logit_StatValue_Small)

            binding.statSpots.label.text = "Spots"
            binding.statSpots.value.text = recording.spots.size.toString()
            binding.statSpots.value.setTextAppearance(requireContext(), R.style.TextAppearance_Logit_StatValue_Small)
        }

        updateSpotsUI()
    }

    override fun onResume() {
        super.onResume()
        updateSpotsUI()
    }

    private fun updateSpotsUI() {
        val recording = LogSession.finished ?: return
        binding.spotsContainer.removeAllViews()

        binding.statDistance.value.text = Format.distance(recording.distanceMeters)
        binding.statSpots.value.text = recording.spots.size.toString()
        binding.routePreview.setRoute(recording.points, recording.spots.map { it.location })

        recording.spots.forEachIndexed { index, spot ->
            val spotBinding = ItemPublishSpotBinding.inflate(layoutInflater, binding.spotsContainer, false)
            spotBinding.tvSpotTitle.text = "${index + 1}. ${spot.title}"

            val typeStr = spot.type?.name?.lowercase()?.replaceFirstChar { it.uppercase() } ?: "Spot"
            val metaStr = if (!spot.note.isNullOrEmpty()) "$typeStr · ${spot.note}" else typeStr
            spotBinding.tvSpotMeta.text = metaStr

            if (!spot.photoUrl.isNullOrEmpty()) {
                spotBinding.ivSpotPhoto.load(spot.photoUrl) {
                    crossfade(true)
                }
            } else {
                spotBinding.ivSpotPhoto.setImageResource(R.drawable.ic_pin)
                spotBinding.ivSpotPhoto.setColorFilter(ContextCompat.getColor(requireContext(), R.color.navy))
            }

            binding.spotsContainer.addView(spotBinding.root)
        }
    }

    private fun setupVisibilityRows() {
        val rows = listOf(
            Triple(binding.rowFriends, Visibility.FRIENDS, Triple("Friends", "People you follow each other with", R.drawable.ic_users)),
            Triple(binding.rowFollowers, Visibility.FOLLOWERS, Triple("Followers", "Anyone who follows you", R.drawable.ic_user)),
            Triple(binding.rowPublic, Visibility.PUBLIC, Triple("Public", "Everyone, and shown in Explore", R.drawable.ic_globe)),
            Triple(binding.rowOnlyMe, Visibility.ONLY_ME, Triple("Only me", "Just you", R.drawable.ic_lock))
        )

        rows.forEach { (row, visibility, data) ->
            row.tvName.text = data.first
            row.tvDescription.text = data.second
            row.ivIcon.setImageResource(data.third)
            row.ivRadio.isSelected = (visibility == selectedVisibility)

            row.root.setOnClickListener {
                selectedVisibility = visibility
                rows.forEach { (r, v, _) ->
                    r.ivRadio.isSelected = (v == selectedVisibility)
                }
            }
        }
    }

    private fun publishLog() {
        LogSession.finished = null
        requireActivity().supportFragmentManager.popBackStack()
    }

    private fun showDiscardDialog() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Discard this log?")
            .setNegativeButton("Keep editing") { dialog, _ ->
                dialog.dismiss()
            }
            .setPositiveButton("Discard") { dialog, _ ->
                dialog.dismiss()
                LogSession.finished = null
                requireActivity().supportFragmentManager.popBackStack()
            }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
