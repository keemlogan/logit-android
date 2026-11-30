package com.logit.app

import android.graphics.Color
import android.util.Log
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.lifecycle.lifecycleScope
import coil.load
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.snackbar.Snackbar
import android.net.Uri
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.storage.FirebaseStorage
import com.logit.app.data.Repositories
import com.logit.app.util.PhotoCompressor
import kotlinx.coroutines.tasks.await
import com.logit.app.data.model.LogEntry
import com.logit.app.data.model.Visibility
import com.logit.app.data.sample.SampleUsers
import com.logit.app.databinding.FragmentPublishBinding
import com.logit.app.databinding.ItemPublishSpotBinding
import com.logit.app.log.LogSession
import com.logit.app.util.Format
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.concurrent.TimeUnit

class PublishFragment : Fragment() {

    private var _binding: FragmentPublishBinding? = null
    private val binding get() = _binding!!

    private var selectedVisibility = Visibility.FOLLOWERS
    private val repository get() = Repositories.logs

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
            discardLog()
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
        val title = binding.etTitle.text.toString().trim()
        if (title.isEmpty()) {
            Snackbar.make(binding.root, "Please enter a title for your log.", Snackbar.LENGTH_SHORT)
                .setBackgroundTint(ContextCompat.getColor(requireContext(), R.color.navy))
                .setTextColor(Color.WHITE)
                .show()
            return
        }

        val recording = LogSession.finished ?: return
        val caption = binding.etCaption.text.toString().trim()

        val tags = mutableListOf<String>()
        for (i in 0 until binding.chipGroupTags.childCount) {
            val chip = binding.chipGroupTags.getChildAt(i) as? com.google.android.material.chip.Chip
            if (chip?.isChecked == true) {
                tags.add(chip.text.toString())
            }
        }

        _binding?.progressBar?.visibility = View.VISIBLE
        binding.btnPublish.isEnabled = false
        binding.btnPublishTop.isEnabled = false

        lifecycleScope.launch {
            try {
                val firstPoint = recording.points.firstOrNull()
                val countryCode = if (firstPoint != null) {
                    withContext(Dispatchers.IO) {
                        try {
                            val geocoder = android.location.Geocoder(requireContext(), Locale.getDefault())
                            val addresses = geocoder.getFromLocation(firstPoint.lat, firstPoint.lng, 1)
                            addresses?.firstOrNull()?.countryCode ?: "KR"
                        } catch (_: Exception) {
                            "KR"
                        }
                    }
                } else {
                    "KR"
                }

                val logId = "log_${System.currentTimeMillis()}"
                val uid = FirebaseAuth.getInstance().currentUser?.uid ?: SampleUsers.ME.id

                val localPhotoSpots = recording.spots.filter { spot ->
                    val uri = spot.photoUrl?.let { runCatching { Uri.parse(it) }.getOrNull() }
                    uri != null && (uri.scheme == "content" || uri.scheme == "file")
                }
                val totalPhotos = localPhotoSpots.size
                var currentPhotoIndex = 0

                val updatedSpots = recording.spots.map { spot ->
                    val uri = spot.photoUrl?.let { runCatching { Uri.parse(it) }.getOrNull() }
                    if (uri != null && (uri.scheme == "content" || uri.scheme == "file")) {
                        currentPhotoIndex++
                        val progressText = "Uploading $currentPhotoIndex/$totalPhotos…"
                        withContext(Dispatchers.Main) {
                            binding.btnPublish.text = progressText
                        }
                        val compressedBytes = PhotoCompressor.compress(requireContext(), uri)
                        val storageRef = FirebaseStorage.getInstance().reference.child("photos/$uid/$logId/${spot.id}.jpg")
                        storageRef.putBytes(compressedBytes).await()
                        val downloadUrl = storageRef.downloadUrl.await().toString()
                        spot.copy(photoUrl = downloadUrl)
                    } else {
                        spot
                    }
                }

                val logEntry = LogEntry(
                    id = logId,
                    authorId = uid,
                    authorName = SampleUsers.ME.displayName,
                    title = title,
                    caption = caption,
                    tags = tags,
                    countryCode = countryCode,
                    route = recording.points,
                    spots = updatedSpots,
                    startedAt = recording.startedAt,
                    endedAt = recording.finishedAt,
                    distanceMeters = recording.distanceMeters,
                    visibility = selectedVisibility,
                    saveCount = 0,
                    createdAt = System.currentTimeMillis()
                )

                repository.publish(logEntry)
                (requireActivity() as? MainActivity)?.reloadFeed()
                _binding?.progressBar?.visibility = View.GONE
                binding.btnPublish.isEnabled = true
                binding.btnPublishTop.isEnabled = true
                binding.btnPublish.text = "Publish log"
                LogSession.finished = null

                val fm = requireActivity().supportFragmentManager
                fm.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)

                (requireActivity() as? MainActivity)?.selectTab(R.id.tabFeed)

                val visibilityName = when (selectedVisibility) {
                    Visibility.FRIENDS -> "Friends"
                    Visibility.FOLLOWERS -> "Followers"
                    Visibility.PUBLIC -> "Public"
                    Visibility.ONLY_ME -> "Only me"
                }

                Snackbar.make(requireActivity().findViewById(android.R.id.content), "Log posted · Visible to: $visibilityName", Snackbar.LENGTH_LONG)
                    .setBackgroundTint(ContextCompat.getColor(requireContext(), R.color.navy))
                    .setTextColor(Color.WHITE)
                    .show()
            } catch (e: Exception) {
                Log.e("PublishFragment", "Publish failed", e)
                _binding?.progressBar?.visibility = View.GONE
                binding.btnPublish.isEnabled = true
                binding.btnPublishTop.isEnabled = true
                binding.btnPublish.text = "Publish log"
                _binding?.root?.let { view ->
                    Snackbar.make(view, "Photo upload failed. Try again.", Snackbar.LENGTH_LONG)
                        .setBackgroundTint(ContextCompat.getColor(requireContext(), R.color.navy))
                        .setTextColor(Color.WHITE)
                        .show()
                }
            }
        }
    }

    private fun discardLog() {
        LogSession.finished = null
        val fm = requireActivity().supportFragmentManager
        fm.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)
        (requireActivity() as? MainActivity)?.selectTab(R.id.tabLog)
    }

    private fun showDiscardDialog() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Discard this log?")
            .setNegativeButton("Keep editing") { dialog, _ ->
                dialog.dismiss()
            }
            .setPositiveButton("Discard") { dialog, _ ->
                dialog.dismiss()
                discardLog()
            }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
