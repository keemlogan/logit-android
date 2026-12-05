package com.logit.app.ui.explore

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import coil.load
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMapOptions
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.material.snackbar.Snackbar
import com.logit.app.MainActivity
import com.logit.app.ProfileFragment
import com.logit.app.R
import com.logit.app.data.Repositories
import com.logit.app.data.SavedLogs
import com.logit.app.data.model.LogEntry
import com.logit.app.data.model.TransportMode
import com.logit.app.data.sample.SampleUsers
import com.logit.app.databinding.FragmentLogDetailBinding
import com.logit.app.databinding.ItemSpotStepBinding
import com.logit.app.ui.common.MapStyle
import com.logit.app.ui.common.TransportStyle
import com.logit.app.util.Format
import com.logit.app.util.ShareLinks
import com.logit.app.util.showLoadErrorSnackbar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

class LogDetailFragment : Fragment() {

    private var _binding: FragmentLogDetailBinding? = null
    private val binding get() = _binding!!

    private var snackbar: Snackbar? = null

    private val repository get() = Repositories.logs
    private val logId: String by lazy { arguments?.getString(ARG_LOG_ID) ?: "" }
    private var cachedLog: LogEntry? = null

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

        binding.btnBackNotAvailable.setOnClickListener {
            requireActivity().supportFragmentManager.popBackStack()
        }

        val mapOptions = GoogleMapOptions().liteMode(true)
        val mapFragment = SupportMapFragment.newInstance(mapOptions)
        childFragmentManager.beginTransaction()
            .replace(R.id.heroMapContainer, mapFragment)
            .commit()

        parentFragmentManager.setFragmentResultListener("edit_log_request", viewLifecycleOwner) { _, _ ->
            loadLog(mapFragment)
        }

        loadLog(mapFragment)

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                SavedLogs.savedIds.collect { savedIds ->
                    cachedLog?.let { log ->
                        if (log.authorId != SampleUsers.ME.id) {
                            updateSaveState(log.id in savedIds)
                        }
                    }
                }
            }
        }
    }

    private fun loadLog(mapFragment: SupportMapFragment) {
        snackbar?.dismiss()
        snackbar = null
        _binding?.progressBar?.visibility = View.VISIBLE
        _binding?.tvNotAvailable?.visibility = View.GONE
        _binding?.btnBackNotAvailable?.visibility = View.GONE
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val log = repository.log(logId)
                if (_binding == null) return@launch
                _binding?.progressBar?.visibility = View.GONE
                if (log != null) {
                    cachedLog = log
                    _binding?.heroContainer?.visibility = View.VISIBLE
                    _binding?.layoutAuthor?.visibility = View.VISIBLE
                    _binding?.title?.visibility = View.VISIBLE
                    (_binding?.statDistance?.root?.parent as? View)?.visibility = View.VISIBLE
                    _binding?.spotsContainer?.visibility = View.VISIBLE
                    bindLog(log, mapFragment)
                } else {
                    if (!isHidden) {
                        _binding?.heroContainer?.visibility = View.GONE
                        _binding?.layoutAuthor?.visibility = View.GONE
                        _binding?.title?.visibility = View.GONE
                        _binding?.caption?.visibility = View.GONE
                        (_binding?.statDistance?.root?.parent as? View)?.visibility = View.GONE
                        _binding?.insightBox?.visibility = View.GONE
                        _binding?.btnSave?.visibility = View.GONE
                        _binding?.spotsContainer?.visibility = View.GONE
                        _binding?.tvNoSpots?.visibility = View.GONE

                        _binding?.tvNotAvailable?.visibility = View.VISIBLE
                        _binding?.btnBackNotAvailable?.visibility = View.VISIBLE
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                _binding?.progressBar?.visibility = View.GONE
                if (_binding == null) return@launch
                if (!isHidden) {
                    _binding?.root?.let { view ->
                        val anchor = activity?.findViewById<View>(R.id.bottomNav)
                        snackbar = showLoadErrorSnackbar(
                            view = view,
                            message = getString(R.string.log_detail_error_load_failed),
                            anchorView = anchor
                        ) {
                            loadLog(mapFragment)
                        }
                    }
                }
            }
        }
    }

    private fun bindLog(log: LogEntry, mapFragment: SupportMapFragment) {
        // Map
        mapFragment.getMapAsync { map ->
            map.clear()
            map.uiSettings.isMapToolbarEnabled = false
            map.uiSettings.isZoomControlsEnabled = false
            map.uiSettings.isMyLocationButtonEnabled = false

            if (log.route.isNotEmpty()) {
                TransportStyle.addRoutePolylines(requireContext(), map, log)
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
            ShareLinks.share(requireContext(), log, binding.root)
        }

        // Transport legend
        val modeDistances = mutableMapOf<TransportMode, Double>()
        if (log.segments.isEmpty()) {
            val dist = if (log.distanceMeters > 0.0) log.distanceMeters else {
                var d = 0.0
                for (i in 0 until log.route.size - 1) {
                    d += com.logit.app.util.distanceMeters(log.route[i], log.route[i+1])
                }
                d
            }
            if (dist > 0.0) {
                modeDistances[TransportMode.WALK] = dist
            }
        } else {
            for (seg in log.segments) {
                val dist = com.logit.app.util.segmentLength(seg, log.route)
                if (dist > 0.0) {
                    modeDistances[seg.mode] = (modeDistances[seg.mode] ?: 0.0) + dist
                }
            }
            if (modeDistances.isEmpty() && log.distanceMeters > 0.0) {
                modeDistances[TransportMode.WALK] = log.distanceMeters
            }
        }

        val legendText = modeDistances.entries
            .filter { it.value > 0.0 }
            .map { (mode, dist) ->
                val label = TransportStyle.labelForMode(requireContext(), mode)
                getString(R.string.log_detail_transport_format, label, Format.distance(dist))
            }
            .joinToString(" · ")

        if (legendText.isNotEmpty()) {
            binding.tvTransportLegend.visibility = View.VISIBLE
            binding.tvTransportLegend.text = legendText
        } else {
            binding.tvTransportLegend.visibility = View.GONE
        }

        // Author row
        val initials = log.authorName.split(" ")
            .mapNotNull { it.firstOrNull()?.toString() }
            .take(2)
            .joinToString("")
            .uppercase()
        binding.avatar.text = initials
        binding.authorName.text = log.authorName
        val visibilityStr = Format.visibility(requireContext(), log.visibility)
        binding.authorMeta.text = if (log.area.isNotEmpty()) getString(R.string.log_detail_area_visibility, log.area, visibilityStr) else visibilityStr

        binding.layoutAuthor.setOnClickListener {
            val fragment = ProfileFragment.newInstance(log.authorId)
            (requireActivity() as? MainActivity)?.push(fragment)
        }

        // Title & Caption
        binding.title.text = log.title
        binding.caption.text = log.caption
        binding.caption.visibility = if (log.caption.isEmpty()) View.GONE else View.VISIBLE

        // Stats row
        binding.statDistance.label.text = getString(R.string.stat_distance)
        binding.statDistance.value.text = Format.distance(log.distanceMeters)
        binding.statDistance.value.setTextAppearance(requireContext(), R.style.TextAppearance_Logit_StatValue_Small)

        binding.statTime.label.text = getString(R.string.stat_time)
        binding.statTime.value.text = Format.duration(log.durationMillis)
        binding.statTime.value.setTextAppearance(requireContext(), R.style.TextAppearance_Logit_StatValue_Small)

        binding.statSpots.label.text = getString(R.string.stat_spots)
        binding.statSpots.value.text = getString(R.string.stat_count_format, log.spots.size)
        binding.statSpots.value.setTextAppearance(requireContext(), R.style.TextAppearance_Logit_StatValue_Small)

        // Check if log is mine
        val currentUserId = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: SampleUsers.ME.id
        val isMine = log.authorId == currentUserId || log.authorId == SampleUsers.ME.id
        if (isMine) {
            binding.btnEdit.visibility = View.VISIBLE
            binding.btnEdit.setOnClickListener {
                (requireActivity() as? MainActivity)?.push(com.logit.app.EditLogFragment.newInstance(log.id))
            }
            binding.btnSave.visibility = View.GONE
            binding.insightBox.visibility = View.VISIBLE
            binding.tvSaveCount.text = resources.getQuantityString(R.plurals.save_count, log.saveCount, log.saveCount)
        } else {
            binding.btnEdit.visibility = View.GONE
            binding.insightBox.visibility = View.GONE
            binding.btnSave.visibility = View.VISIBLE
            updateSaveState(SavedLogs.isSaved(log.id))
            binding.btnSave.setOnClickListener {
                SavedLogs.toggle(log.id)
            }
        }

        // Spots timeline
        binding.spotsContainer.removeAllViews()
        if (log.spots.isEmpty()) {
            binding.tvNoSpots.visibility = View.VISIBLE
        } else {
            binding.tvNoSpots.visibility = View.GONE
            log.spots.forEachIndexed { index, spot ->
                val spotBinding = ItemSpotStepBinding.inflate(layoutInflater, binding.spotsContainer, false)
                spotBinding.tvSpotNumber.text = getString(R.string.stat_count_format, index + 1)
                spotBinding.tvSpotTitle.text = spot.title

                val formatter = DateTimeFormatter.ofPattern("h:mm a", Locale.US)
                val timeStr = Instant.ofEpochMilli(spot.time)
                    .atZone(ZoneId.systemDefault())
                    .format(formatter)
                spotBinding.tvSpotTime.text = timeStr

                if (index == log.spots.size - 1) {
                    spotBinding.verticalLine.visibility = View.GONE
                } else {
                    spotBinding.verticalLine.visibility = View.VISIBLE
                }

                if (!spot.photoUrl.isNullOrEmpty()) {
                    spotBinding.cardPhoto.visibility = View.VISIBLE
                    spotBinding.ivSpotPhoto.load(spot.photoUrl) {
                        crossfade(true)
                    }
                } else {
                    spotBinding.cardPhoto.visibility = View.GONE
                }

                if (!spot.note.isNullOrEmpty()) {
                    spotBinding.tvSpotNote.visibility = View.VISIBLE
                    spotBinding.tvSpotNote.text = spot.note
                } else {
                    spotBinding.tvSpotNote.visibility = View.GONE
                }

                binding.spotsContainer.addView(spotBinding.root)
            }
        }
    }

    private fun updateSaveState(isSaved: Boolean) {
        if (isSaved) {
            binding.btnSave.text = getString(R.string.saved)
            binding.btnSave.setIconResource(R.drawable.ic_save_filled)
            binding.btnSave.backgroundTintList = ContextCompat.getColorStateList(requireContext(), R.color.navy)
            binding.btnSave.setTextColor(ContextCompat.getColor(requireContext(), R.color.white))
            binding.btnSave.iconTint = ContextCompat.getColorStateList(requireContext(), R.color.white)
            binding.btnSave.strokeWidth = 0
        } else {
            binding.btnSave.text = getString(R.string.save)
            binding.btnSave.setIconResource(R.drawable.ic_save)
            binding.btnSave.backgroundTintList = ContextCompat.getColorStateList(requireContext(), R.color.white)
            binding.btnSave.setTextColor(ContextCompat.getColor(requireContext(), R.color.navy))
            binding.btnSave.iconTint = ContextCompat.getColorStateList(requireContext(), R.color.navy)
            binding.btnSave.setStrokeColorResource(R.color.line)
            binding.btnSave.strokeWidth = (1 * resources.displayMetrics.density).toInt()
        }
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
        snackbar?.dismiss()
        snackbar = null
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
