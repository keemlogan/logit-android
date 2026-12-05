package com.logit.app

import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.activity.OnBackPressedCallback
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import coil.load
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.storage.FirebaseStorage
import com.logit.app.data.Repositories
import com.logit.app.data.model.GeoPoint
import com.logit.app.data.model.LogEntry
import com.logit.app.data.model.Segment
import com.logit.app.data.model.Spot
import com.logit.app.data.model.SpotType
import com.logit.app.data.model.TransportMode
import com.logit.app.data.model.Visibility
import com.logit.app.data.sample.SampleUsers
import com.logit.app.databinding.FragmentEditLogBinding
import com.logit.app.databinding.ItemPublishSpotBinding
import com.logit.app.util.Format
import com.logit.app.util.PhotoCompressor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit

class EditLogFragment : Fragment() {

    private var _binding: FragmentEditLogBinding? = null
    private val binding get() = _binding!!

    private val logId: String by lazy { arguments?.getString(ARG_LOG_ID) ?: "" }
    private var loadedLog: LogEntry? = null

    private var selectedVisibility: Visibility = Visibility.FOLLOWERS
    private var segments: MutableList<Segment> = mutableListOf()
    private var spots: MutableList<Spot> = mutableListOf()
    private val selectedTags = mutableSetOf<String>()

    private var initialTitle: String = ""
    private var initialCaption: String = ""
    private var initialVisibility: Visibility = Visibility.FOLLOWERS
    private var initialTags: Set<String> = emptySet()
    private var initialSegments: List<Segment> = emptyList()
    private var initialSpots: List<Spot> = emptyList()

    private var isSaving = false
    private lateinit var transportAdapter: TransportSegmentAdapter

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentEditLogBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                checkLeave()
            }
        })

        binding.btnBack.setOnClickListener {
            checkLeave()
        }

        binding.btnDiscard.setOnClickListener {
            checkLeave()
        }

        binding.btnSaveTop.setOnClickListener {
            saveLog()
        }

        binding.btnSave.setOnClickListener {
            saveLog()
        }

        binding.btnAddSpot.setOnClickListener {
            openAddSpotSheet()
        }

        parentFragmentManager.setFragmentResultListener("edit_log_spot_request", viewLifecycleOwner) { _, bundle ->
            val id = bundle.getString("spot_id") ?: UUID.randomUUID().toString()
            val title = bundle.getString("spot_title") ?: ""
            val lat = bundle.getDouble("spot_lat")
            val lng = bundle.getDouble("spot_lng")
            val time = bundle.getLong("spot_time", System.currentTimeMillis())
            val photoUrl = bundle.getString("spot_photo_url")
            val typeStr = bundle.getString("spot_type")
            val type = typeStr?.let { runCatching { SpotType.valueOf(it) }.getOrNull() }
            val note = bundle.getString("spot_note")
            val newSpot = Spot(id, title, GeoPoint(lat, lng), time, photoUrl, type, note)

            val existingIndex = spots.indexOfFirst { it.id == newSpot.id }
            if (existingIndex >= 0) {
                spots[existingIndex] = newSpot
            } else {
                spots.add(newSpot)
            }
            updateSpotsUI()
        }

        loadLog()
    }

    private fun loadLog() {
        binding.progressBar.visibility = View.VISIBLE
        viewLifecycleOwner.lifecycleScope.launch {
            try {
                val log = Repositories.logs.log(logId)
                if (_binding == null) return@launch
                binding.progressBar.visibility = View.GONE
                if (log != null) {
                    loadedLog = log
                    initData(log)
                } else {
                    Snackbar.make(binding.root, getString(R.string.edit_log_error_not_found), Snackbar.LENGTH_SHORT).show()
                    requireActivity().supportFragmentManager.popBackStack()
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (_binding == null) return@launch
                binding.progressBar.visibility = View.GONE
                Snackbar.make(binding.root, getString(R.string.edit_log_error_load_failed), Snackbar.LENGTH_SHORT).show()
                requireActivity().supportFragmentManager.popBackStack()
            }
        }
    }

    private fun initData(log: LogEntry) {
        initialTitle = log.title
        initialCaption = log.caption
        initialVisibility = log.visibility
        initialTags = log.tags.toSet()
        initialSegments = log.segments.toList()
        initialSpots = log.spots.toList()

        selectedVisibility = log.visibility
        selectedTags.clear()
        selectedTags.addAll(log.tags)
        segments = log.segments.toMutableList()
        spots = log.spots.toMutableList()

        binding.etTitle.setText(log.title)
        binding.etCaption.setText(log.caption)

        // Setup tags
        for (i in 0 until binding.chipGroupTags.childCount) {
            val chip = binding.chipGroupTags.getChildAt(i) as? com.google.android.material.chip.Chip
            if (chip != null) {
                chip.isChecked = selectedTags.contains(chip.text.toString())
                chip.setOnCheckedChangeListener { _, isChecked ->
                    if (isChecked) {
                        selectedTags.add(chip.text.toString())
                    } else {
                        selectedTags.remove(chip.text.toString())
                    }
                }
            }
        }

        setupVisibilityRows()

        // Setup transport adapter
        transportAdapter = TransportSegmentAdapter(
            requireContext(),
            segments,
            log.route,
            onModeChanged = { index, mode ->
                updateSegmentMode(index, mode)
                transportAdapter.updateData(segments)
                updateRoutePreview()
            },
            onMerge = { index ->
                mergeSegment(index)
                transportAdapter.updateData(segments)
                updateRoutePreview()
            }
        )
        binding.recyclerSegments.layoutManager = LinearLayoutManager(requireContext())
        binding.recyclerSegments.adapter = transportAdapter

        // Stats
        binding.statDistance.label.text = getString(R.string.stat_distance)
        binding.statDistance.value.text = Format.distance(log.distanceMeters)
        binding.statDistance.value.setTextAppearance(requireContext(), R.style.TextAppearance_Logit_StatValue_Small)

        binding.statTime.label.text = getString(R.string.stat_time)
        val durationMillis = (log.endedAt - log.startedAt).coerceAtLeast(0L)
        val totalMinutes = TimeUnit.MILLISECONDS.toMinutes(durationMillis).coerceAtLeast(0L)
        val hours = totalMinutes / 60
        val minutes = totalMinutes % 60
        binding.statTime.value.text = getString(R.string.duration_hours_minutes, hours, minutes)
        binding.statTime.value.setTextAppearance(requireContext(), R.style.TextAppearance_Logit_StatValue_Small)

        binding.statSpots.label.text = getString(R.string.stat_spots)
        binding.statSpots.value.text = getString(R.string.stat_count_format, spots.size)
        binding.statSpots.value.setTextAppearance(requireContext(), R.style.TextAppearance_Logit_StatValue_Small)

        updateRoutePreview()
        updateSpotsUI()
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

    private fun updateSegmentMode(index: Int, mode: TransportMode) {
        val currentSegments = segments.toMutableList()
        if (index in currentSegments.indices) {
            currentSegments[index] = currentSegments[index].copy(mode = mode)
            segments = mergeAdjacent(currentSegments).toMutableList()
        }
    }

    private fun mergeSegment(index: Int) {
        if (index <= 0 || index >= segments.size) return
        val prev = segments[index - 1]
        val curr = segments[index]
        segments[index - 1] = prev.copy(to = curr.to)
        segments.removeAt(index)
        segments = mergeAdjacent(segments).toMutableList()
    }

    private fun mergeAdjacent(segs: List<Segment>): List<Segment> {
        if (segs.isEmpty()) return emptyList()
        val result = mutableListOf<Segment>()
        for (seg in segs) {
            if (result.isEmpty()) {
                result.add(seg)
            } else {
                val last = result.last()
                if (last.mode == seg.mode) {
                    result[result.size - 1] = last.copy(to = seg.to)
                } else {
                    result.add(seg)
                }
            }
        }
        return result
    }

    private fun updateRoutePreview() {
        val log = loadedLog ?: return
        val binding = _binding ?: return
        binding.routePreview.setRoute(log.route, spots.map { it.location }, segments.ifEmpty { log.segments })
    }

    private fun updateSpotsUI() {
        val log = loadedLog ?: return
        val binding = _binding ?: return
        binding.spotsContainer.removeAllViews()

        binding.statDistance.value.text = Format.distance(log.distanceMeters)
        binding.statSpots.value.text = getString(R.string.stat_count_format, spots.size)
        updateRoutePreview()

        if (::transportAdapter.isInitialized) {
            transportAdapter.updateData(segments.ifEmpty { log.segments })
        }

        spots.forEachIndexed { index, spot ->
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

            val btnEditSpot = com.google.android.material.button.MaterialButton(
                requireContext(),
                null,
                com.google.android.material.R.attr.borderlessButtonStyle
            ).apply {
                text = getString(R.string.edit)
                setTextAppearance(R.style.TextAppearance_Logit_Note)
                setTextColor(ContextCompat.getColor(requireContext(), R.color.navy_muted))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    gravity = Gravity.CENTER_VERTICAL
                }
                setOnClickListener {
                    AddSpotSheet.newInstanceForEdit(
                        lat = spot.location.lat,
                        lng = spot.location.lng,
                        spot = spot,
                        requestKey = "edit_log_spot_request"
                    ).show(parentFragmentManager, "AddSpotSheet")
                }
            }

            val btnDeleteSpot = com.google.android.material.button.MaterialButton(
                requireContext(),
                null,
                com.google.android.material.R.attr.borderlessButtonStyle
            ).apply {
                text = getString(R.string.delete)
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
                            spots.removeAt(index)
                            updateSpotsUI()
                        }
                        .show()
                }
            }

            spotBinding.root.addView(btnEditSpot)
            spotBinding.root.addView(btnDeleteSpot)

            binding.spotsContainer.addView(spotBinding.root)
        }
    }

    private fun openAddSpotSheet() {
        val log = loadedLog ?: return
        val pinLoc = log.route.lastOrNull() ?: log.route.firstOrNull() ?: GeoPoint(37.6254, 127.0731)

        val spotTime = if (log.route.isNotEmpty()) {
            val nearestIndex = log.route.indices.minByOrNull { i ->
                com.logit.app.util.distanceMeters(log.route[i], pinLoc)
            } ?: 0
            if (log.route.size <= 1) {
                log.endedAt
            } else {
                val fraction = nearestIndex.toDouble() / (log.route.size - 1)
                log.startedAt + ((log.endedAt - log.startedAt) * fraction).toLong()
            }
        } else {
            log.endedAt
        }

        AddSpotSheet.newInstanceForEdit(
            lat = pinLoc.lat,
            lng = pinLoc.lng,
            requestKey = "edit_log_spot_request",
            spotTime = spotTime
        ).show(parentFragmentManager, "AddSpotSheet")
    }

    private fun saveLog() {
        val log = loadedLog ?: return
        if (isSaving) return

        val newTitle = binding.etTitle.text.toString().trim()
        if (newTitle.isEmpty()) {
            Snackbar.make(binding.root, getString(R.string.publish_error_title_required), Snackbar.LENGTH_SHORT)
                .setBackgroundTint(ContextCompat.getColor(requireContext(), R.color.navy))
                .setTextColor(Color.WHITE)
                .show()
            return
        }

        val newCaption = binding.etCaption.text.toString().trim()

        val newTags = mutableListOf<String>()
        for (i in 0 until binding.chipGroupTags.childCount) {
            val chip = binding.chipGroupTags.getChildAt(i) as? com.google.android.material.chip.Chip
            if (chip?.isChecked == true) {
                newTags.add(chip.text.toString())
            }
        }

        isSaving = true
        binding.progressBar.visibility = View.VISIBLE
        binding.btnSave.isEnabled = false
        binding.btnSaveTop.isEnabled = false

        viewLifecycleOwner.lifecycleScope.launch {
            val context = requireContext()
            var photoSkipped = false
            try {
                val uid = FirebaseAuth.getInstance().currentUser?.uid ?: SampleUsers.ME.id
                val updatedSpots = spots.map { spot ->
                    val uri = spot.photoUrl?.let { runCatching { Uri.parse(it) }.getOrNull() }
                    if (uri != null && (uri.scheme == "content" || uri.scheme == "file")) {
                        val fileMissing = if (uri.scheme == "file") {
                            val path = uri.path
                            path == null || !File(path).exists()
                        } else {
                            try {
                                context.contentResolver.openInputStream(uri)?.use { } == null
                            } catch (e: Exception) {
                                if (e is CancellationException) throw e
                                true
                            }
                        }

                        if (fileMissing) {
                            photoSkipped = true
                            spot.copy(photoUrl = null)
                        } else {
                            val compressedBytes = PhotoCompressor.compress(context, uri)
                            val storageRef = FirebaseStorage.getInstance().reference.child("photos/$uid/${log.id}/${spot.id}.jpg")

                            val putResult = withTimeoutOrNull(20_000) {
                                storageRef.putBytes(compressedBytes).await()
                                true
                            }
                            if (putResult == null) {
                                binding.progressBar.visibility = View.GONE
                                binding.btnSave.isEnabled = true
                                binding.btnSaveTop.isEnabled = true
                                isSaving = false
                                Snackbar.make(binding.root, getString(R.string.publish_error_photo_upload_network), Snackbar.LENGTH_LONG)
                                    .setBackgroundTint(ContextCompat.getColor(requireContext(), R.color.navy))
                                    .setTextColor(Color.WHITE)
                                    .show()
                                return@launch
                            }

                            val downloadUrlResult = withTimeoutOrNull(20_000) {
                                storageRef.downloadUrl.await().toString()
                            }
                            if (downloadUrlResult == null) {
                                binding.progressBar.visibility = View.GONE
                                binding.btnSave.isEnabled = true
                                binding.btnSaveTop.isEnabled = true
                                isSaving = false
                                Snackbar.make(binding.root, getString(R.string.publish_error_photo_upload_network), Snackbar.LENGTH_LONG)
                                    .setBackgroundTint(ContextCompat.getColor(requireContext(), R.color.navy))
                                    .setTextColor(Color.WHITE)
                                    .show()
                                return@launch
                            }
                            spot.copy(photoUrl = downloadUrlResult)
                        }
                    } else {
                        spot
                    }
                }

                val updatedLog = log.copy(
                    title = newTitle,
                    caption = newCaption,
                    tags = newTags,
                    segments = segments,
                    spots = updatedSpots,
                    visibility = selectedVisibility
                )

                val confirmed = try {
                    Repositories.logs.update(updatedLog)
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    if (e is com.google.firebase.firestore.FirebaseFirestoreException && e.code == com.google.firebase.firestore.FirebaseFirestoreException.Code.PERMISSION_DENIED ||
                        e.message?.contains("PERMISSION_DENIED") == true) {
                        binding.progressBar.visibility = View.GONE
                        binding.btnSave.isEnabled = true
                        binding.btnSaveTop.isEnabled = true
                        isSaving = false
                        Snackbar.make(binding.root, getString(R.string.edit_log_error_permission), Snackbar.LENGTH_LONG)
                            .setBackgroundTint(ContextCompat.getColor(requireContext(), R.color.navy))
                            .setTextColor(Color.WHITE)
                            .show()
                        return@launch
                    }
                    throw e
                }

                (requireActivity() as? MainActivity)?.reloadFeed()
                (requireActivity() as? MainActivity)?.reloadExplore()

                parentFragmentManager.setFragmentResult("edit_log_request", Bundle())
                requireActivity().supportFragmentManager.popBackStack()

                val message = if (confirmed) {
                    if (photoSkipped) {
                        getString(R.string.publish_photo_skipped)
                    } else {
                        getString(R.string.edit_log_saved)
                    }
                } else {
                    getString(R.string.profile_saved_offline)
                }

                Snackbar.make(
                    requireActivity().findViewById(android.R.id.content),
                    message,
                    Snackbar.LENGTH_LONG
                )
                    .setBackgroundTint(ContextCompat.getColor(context, R.color.navy))
                    .setTextColor(Color.WHITE)
                    .show()

            } catch (e: Exception) {
                if (e is CancellationException) throw e
                binding.progressBar.visibility = View.GONE
                binding.btnSave.isEnabled = true
                binding.btnSaveTop.isEnabled = true
                isSaving = false
                Snackbar.make(binding.root, getString(R.string.edit_log_error_save_failed), Snackbar.LENGTH_LONG)
                    .setBackgroundTint(ContextCompat.getColor(requireContext(), R.color.navy))
                    .setTextColor(Color.WHITE)
                    .show()
            }
        }
    }

    private fun hasChanges(): Boolean {
        val currentTitle = binding.etTitle.text.toString().trim()
        val currentCaption = binding.etCaption.text.toString().trim()

        val currentTags = mutableSetOf<String>()
        for (i in 0 until binding.chipGroupTags.childCount) {
            val chip = binding.chipGroupTags.getChildAt(i) as? com.google.android.material.chip.Chip
            if (chip?.isChecked == true) {
                currentTags.add(chip.text.toString())
            }
        }

        return currentTitle != initialTitle ||
                currentCaption != initialCaption ||
                currentTags != initialTags ||
                selectedVisibility != initialVisibility ||
                segments != initialSegments ||
                spots != initialSpots
    }

    private fun checkLeave() {
        if (hasChanges()) {
            MaterialAlertDialogBuilder(requireContext())
                .setMessage(R.string.edit_log_dialog_discard_message)
                .setNegativeButton(R.string.keep_editing) { dialog, _ ->
                    dialog.dismiss()
                }
                .setPositiveButton(R.string.discard) { dialog, _ ->
                    dialog.dismiss()
                    parentFragmentManager.setFragmentResult("edit_log_request", Bundle())
                    requireActivity().supportFragmentManager.popBackStack()
                }
                .show()
        } else {
            parentFragmentManager.setFragmentResult("edit_log_request", Bundle())
            requireActivity().supportFragmentManager.popBackStack()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        private const val ARG_LOG_ID = "log_id"

        fun newInstance(logId: String): EditLogFragment {
            return EditLogFragment().apply {
                arguments = Bundle().apply {
                    putString(ARG_LOG_ID, logId)
                }
            }
        }
    }
}
