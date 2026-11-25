package com.logit.app

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.fragment.app.Fragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.logit.app.databinding.FragmentPublishBinding
import com.logit.app.log.LogSession
import com.logit.app.util.Format
import java.util.Locale
import java.util.concurrent.TimeUnit

class PublishFragment : Fragment() {

    private var _binding: FragmentPublishBinding? = null
    private val binding get() = _binding!!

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

        binding.btnPublish.setOnClickListener {
            LogSession.finished = null
            requireActivity().supportFragmentManager.popBackStack()
        }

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
