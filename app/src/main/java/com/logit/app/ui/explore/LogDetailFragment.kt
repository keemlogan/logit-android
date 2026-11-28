package com.logit.app.ui.explore

import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import coil.load
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMapOptions
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.logit.app.R
import com.logit.app.data.model.LogEntry
import com.logit.app.data.sample.SampleLogRepository
import com.logit.app.databinding.FragmentLogDetailBinding
import com.logit.app.databinding.ItemPublishSpotBinding
import com.logit.app.ui.common.MapStyle
import com.logit.app.util.Format
import kotlinx.coroutines.launch

class LogDetailFragment : Fragment() {

    private var _binding: FragmentLogDetailBinding? = null
    private val binding get() = _binding!!

    private val repository = SampleLogRepository()
    private val logId: String by lazy { arguments?.getString(ARG_LOG_ID) ?: "" }
    private var isSaved = false

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentLogDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnBack.setOnClickListener {
            requireActivity().supportFragmentManager.popBackStack()
        }

        val mapOptions = GoogleMapOptions().liteMode(true)
        val mapFragment = SupportMapFragment.newInstance(mapOptions)
        childFragmentManager.beginTransaction()
            .replace(R.id.heroMapContainer, mapFragment)
            .commit()

        viewLifecycleOwner.lifecycleScope.launch {
            val log = repository.log(logId) ?: return@launch
            bindLog(log, mapFragment)
        }
    }

    private fun bindLog(log: LogEntry, mapFragment: SupportMapFragment) {
        // Map
        mapFragment.getMapAsync { map ->
            map.uiSettings.isMapToolbarEnabled = false
            map.uiSettings.isZoomControlsEnabled = false
            map.uiSettings.isMyLocationButtonEnabled = false

            if (log.route.isNotEmpty()) {
                map.addPolyline(MapStyle.routeLine(requireContext(), log.route))
            }
            log.spots.forEachIndexed { index, spot ->
                map.addMarker(
                    com.google.android.gms.maps.model.MarkerOptions()
                        .position(LatLng(spot.location.lat, spot.location.lng))
                        .icon(MapStyle.spotPin(requireContext(), index + 1))
                        .anchor(0.5f, 0.5f)
                )
            }

            val builder = LatLngBounds.Builder()
            var hasPoints = false
            for (pt in log.route) {
                builder.include(LatLng(pt.lat, pt.lng))
                hasPoints = true
            }
            for (spot in log.spots) {
                builder.include(LatLng(spot.location.lat, spot.location.lng))
                hasPoints = true
            }
            if (hasPoints) {
                val bounds = builder.build()
                val density = resources.displayMetrics.density
                val paddingPx = (40 * density).toInt()
                map.setOnMapLoadedCallback {
                    try {
                        map.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds, paddingPx))
                    } catch (_: Exception) {
                        binding.heroMapContainer.post {
                            try {
                                map.moveCamera(CameraUpdateFactory.newLatLngBounds(bounds, paddingPx))
                            } catch (_: Exception) {}
                        }
                    }
                }
            }
        }

        // Share button
        binding.btnShare.setOnClickListener {
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, "${log.title}\n${log.caption}")
            }
            startActivity(Intent.createChooser(intent, null))
        }

        // Author row
        val initials = log.authorName.split(" ")
            .mapNotNull { it.firstOrNull()?.toString() }
            .take(2)
            .joinToString("")
            .uppercase()
        binding.avatar.text = initials
        binding.authorName.text = log.authorName
        val visibilityStr = log.visibility.name.lowercase().replaceFirstChar { it.uppercase() }
        binding.authorMeta.text = if (log.area.isNotEmpty()) "${log.area} · $visibilityStr" else visibilityStr

        // Title & Caption
        binding.title.text = log.title
        binding.caption.text = log.caption
        binding.caption.visibility = if (log.caption.isEmpty()) View.GONE else View.VISIBLE

        // Stats row
        binding.statDistance.label.text = "Distance"
        binding.statDistance.value.text = Format.distance(log.distanceMeters)
        binding.statDistance.value.setTextAppearance(requireContext(), R.style.TextAppearance_Logit_StatValue_Small)

        binding.statTime.label.text = "Time"
        binding.statTime.value.text = Format.duration(log.durationMillis)
        binding.statTime.value.setTextAppearance(requireContext(), R.style.TextAppearance_Logit_StatValue_Small)

        binding.statSpots.label.text = "Spots"
        binding.statSpots.value.text = log.spots.size.toString()
        binding.statSpots.value.setTextAppearance(requireContext(), R.style.TextAppearance_Logit_StatValue_Small)

        // Save button
        updateSaveButton()
        binding.btnSave.setOnClickListener {
            isSaved = !isSaved
            updateSaveButton()
        }

        // Spots timeline
        binding.spotsContainer.removeAllViews()
        log.spots.forEachIndexed { index, spot ->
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

    private fun updateSaveButton() {
        if (isSaved) {
            binding.btnSave.text = getString(R.string.saved)
            binding.btnSave.setIconResource(R.drawable.ic_save_filled)
        } else {
            binding.btnSave.text = getString(R.string.save)
            binding.btnSave.setIconResource(R.drawable.ic_save)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ARG_LOG_ID = "log_id"

        fun newInstance(logId: String): LogDetailFragment {
            return LogDetailFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_LOG_ID, logId)
                }
            }
        }
    }
}
