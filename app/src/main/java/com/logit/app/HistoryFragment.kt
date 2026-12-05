package com.logit.app

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import com.google.android.material.chip.Chip
import com.google.android.material.snackbar.Snackbar
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import com.google.firebase.auth.FirebaseAuth
import com.logit.app.data.Repositories
import com.logit.app.data.firestore.FirestoreUsers
import com.logit.app.data.model.GeoPoint
import com.logit.app.data.model.LogEntry
import com.logit.app.data.model.Visibility
import com.logit.app.data.sample.SampleUsers
import com.logit.app.databinding.FragmentHistoryBinding
import com.logit.app.log.HistoryRange
import com.logit.app.log.LocationHistoryPreferences
import com.logit.app.log.db.HistoryPointEntity
import com.logit.app.log.db.LogDatabase
import com.logit.app.util.Format
import com.logit.app.util.SegmentBuilder
import com.logit.app.util.distanceMeters
import com.logit.app.util.mergeShort
import com.logit.app.util.modeForSpeed
import android.widget.LinearLayout
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.TimeUnit

class HistoryFragment : Fragment() {

    private var _binding: FragmentHistoryBinding? = null
    private val binding get() = _binding!!

    private var progressBar: com.google.android.material.progressindicator.LinearProgressIndicator? = null

    private val viewModel: HistoryViewModel by viewModels()

    private val repository get() = Repositories.logs

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        val coarseGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] ?: false
        if (fineGranted || coarseGranted) {
            LocationHistoryPreferences.setEnabled(requireContext(), true)
            binding.switchHistory.isChecked = true
        } else {
            binding.switchHistory.isChecked = false
            showLocationOffSnackbar()
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHistoryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val pBar = com.google.android.material.progressindicator.LinearProgressIndicator(requireContext()).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            isIndeterminate = true
            setIndicatorColor(ContextCompat.getColor(requireContext(), R.color.amber))
            trackColor = ContextCompat.getColor(requireContext(), R.color.navy_soft)
            visibility = View.GONE
        }
        binding.root.addView(pBar, 1)
        progressBar = pBar

        requireActivity().onBackPressedDispatcher.addCallback(viewLifecycleOwner, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                requireActivity().supportFragmentManager.popBackStack()
            }
        })

        binding.btnBack.setOnClickListener {
            requireActivity().supportFragmentManager.popBackStack()
        }

        val isEnabled = LocationHistoryPreferences.isEnabled(requireContext())
        binding.switchHistory.isChecked = isEnabled
        binding.switchHistory.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked) {
                val hasLocationPermission = ContextCompat.checkSelfPermission(
                    requireContext(), Manifest.permission.ACCESS_FINE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
                    requireContext(), Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED

                if (hasLocationPermission) {
                    LocationHistoryPreferences.setEnabled(requireContext(), true)
                } else {
                    requestLocationPermission()
                }
            } else {
                LocationHistoryPreferences.setEnabled(requireContext(), false)
            }
        }

        setupDayChips()
        setupVisibilityRows()

        binding.etTitle.setText(viewModel.title)
        binding.etTitle.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                viewModel.title = s?.toString() ?: ""
                viewModel.isTitleManuallyEdited = true
            }
        })

        binding.btnStartTime.text = formatTime(viewModel.startHour, viewModel.startMinute)
        binding.btnStartTime.setOnClickListener {
            val picker = MaterialTimePicker.Builder()
                .setTimeFormat(TimeFormat.CLOCK_12H)
                .setHour(viewModel.startHour)
                .setMinute(viewModel.startMinute)
                .setTitleText("Start time")
                .build()
            picker.addOnPositiveButtonClickListener {
                viewModel.startHour = picker.hour
                viewModel.startMinute = picker.minute
                binding.btnStartTime.text = formatTime(viewModel.startHour, viewModel.startMinute)
                loadHistoryData()
            }
            picker.show(childFragmentManager, "startTimePicker")
        }

        binding.btnEndTime.text = formatTime(viewModel.endHour, viewModel.endMinute)
        binding.btnEndTime.setOnClickListener {
            val picker = MaterialTimePicker.Builder()
                .setTimeFormat(TimeFormat.CLOCK_12H)
                .setHour(viewModel.endHour)
                .setMinute(viewModel.endMinute)
                .setTitleText("End time")
                .build()
            picker.addOnPositiveButtonClickListener {
                viewModel.endHour = picker.hour
                viewModel.endMinute = picker.minute
                binding.btnEndTime.text = formatTime(viewModel.endHour, viewModel.endMinute)
                loadHistoryData()
            }
            picker.show(childFragmentManager, "endTimePicker")
        }

        binding.btnPostHistory.setOnClickListener {
            tryPostHistory()
        }

        binding.containerPostHistory.setOnClickListener {
            tryPostHistory()
        }

        loadHistoryData()
    }

    private fun setupDayChips() {
        val chipGroup = binding.chipGroupDay
        chipGroup.removeAllViews()

        val dateFormat = SimpleDateFormat("EEE, MMM d", Locale.US)

        val days = listOf(
            Calendar.getInstance(),
            Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) },
            Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -2) },
            Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -3) }
        )

        days.forEachIndexed { index, cal ->
            val chip = layoutInflater.inflate(R.layout.item_pill_chip, chipGroup, false) as Chip
            chip.id = View.generateViewId()
            chip.text = when (index) {
                0 -> "Today"
                1 -> "Yesterday"
                else -> dateFormat.format(cal.time)
            }
            chip.tag = cal.clone() as Calendar
            chip.isCheckable = true
            chip.isCheckedIconVisible = false
            if (index == viewModel.selectedDayIndex) {
                chip.isChecked = true
            }
            chipGroup.addView(chip)
        }

        chipGroup.setOnCheckedChangeListener { group, checkedId ->
            val checkedChip = group.findViewById<Chip>(checkedId)
            if (checkedChip != null) {
                viewModel.selectedDayIndex = group.indexOfChild(checkedChip)
            }
            viewModel.isTitleManuallyEdited = false
            loadHistoryData()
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
            row.ivRadio.isSelected = (visibility == viewModel.visibility)

            row.root.setOnClickListener {
                viewModel.visibility = visibility
                rows.forEach { (r, v, _) ->
                    r.ivRadio.isSelected = (v == viewModel.visibility)
                }
            }
        }
    }

    private fun formatTime(hour: Int, minute: Int): String {
        val h = if (hour == 0) 12 else if (hour > 12) hour - 12 else hour
        val amPm = if (hour < 12) "AM" else "PM"
        return String.format(Locale.US, "%d:%02d %s", h, minute, amPm)
    }

    private fun loadHistoryData() {
        val checkedChipId = binding.chipGroupDay.checkedChipId
        val selectedChip = binding.chipGroupDay.findViewById<Chip>(checkedChipId)
        val dayCal = (selectedChip?.tag as? Calendar) ?: Calendar.getInstance()
        val dayText = selectedChip?.text?.toString() ?: "Yesterday"

        val startCal = (dayCal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, viewModel.startHour)
            set(Calendar.MINUTE, viewModel.startMinute)
            set(Calendar.SECOND, 0)
        }
        val endCal = (dayCal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, viewModel.endHour)
            set(Calendar.MINUTE, viewModel.endMinute)
            set(Calendar.SECOND, 0)
        }

        val startTime = startCal.timeInMillis
        val endTime = endCal.timeInMillis

        val isTimeValid = startTime < endTime

        viewLifecycleOwner.lifecycleScope.launch {
            val points = if (isTimeValid) {
                withContext(Dispatchers.IO) {
                    val dao = LogDatabase.getInstance(requireContext()).historyPointDao()
                    val allPoints = dao.getAllPoints()
                    HistoryRange.filterPointsByTimeRange(allPoints, startTime, endTime).map { GeoPoint(it.lat, it.lng) }
                }
            } else {
                emptyList()
            }

            var totalDist = 0.0
            for (i in 1 until points.size) {
                totalDist += distanceMeters(points[i - 1], points[i])
            }

            binding.routePreview.setRoute(points, emptyList())

            binding.statDistance.label.text = "Distance"
            binding.statDistance.value.text = Format.distance(totalDist)
            binding.statDistance.value.setTextAppearance(requireContext(), R.style.TextAppearance_Logit_StatValue_Small)

            binding.statTime.label.text = "Time"
            val durationMillis = (endTime - startTime).coerceAtLeast(0L)
            val totalMinutes = TimeUnit.MILLISECONDS.toMinutes(durationMillis).coerceAtLeast(0L)
            val hours = totalMinutes / 60
            val minutes = totalMinutes % 60
            binding.statTime.value.text = String.format(Locale.US, "%dh %02dm", hours, minutes)
            binding.statTime.value.setTextAppearance(requireContext(), R.style.TextAppearance_Logit_StatValue_Small)

            binding.statPoints.label.text = "Points"
            binding.statPoints.value.text = points.size.toString()
            binding.statPoints.value.setTextAppearance(requireContext(), R.style.TextAppearance_Logit_StatValue_Small)

            val firstPoint = points.firstOrNull()
            val area = if (firstPoint != null) {
                withContext(Dispatchers.IO) {
                    try {
                        val geocoder = android.location.Geocoder(requireContext(), Locale.getDefault())
                        val addresses = geocoder.getFromLocation(firstPoint.lat, firstPoint.lng, 1)
                        addresses?.firstOrNull()?.subLocality
                    } catch (_: Exception) {
                        null
                    }
                }
            } else {
                null
            }

            val defaultTitle = if (!area.isNullOrEmpty()) {
                "$dayText in $area"
            } else {
                "$dayText's walk"
            }

            if (!viewModel.isTitleManuallyEdited || dayText != viewModel.lastDayText) {
                viewModel.title = defaultTitle
                binding.etTitle.setText(defaultTitle)
                viewModel.isTitleManuallyEdited = false
            }
            viewModel.lastDayText = dayText

            val canPost = isTimeValid && points.size >= 2
            val reason = if (!isTimeValid) {
                "End time must be after start time."
            } else if (points.size < 2) {
                "No location points in this time range."
            } else {
                null
            }
            setPostButtonEnabled(canPost, reason)
        }
    }

    private fun tryPostHistory() {
        val checkedChipId = binding.chipGroupDay.checkedChipId
        val selectedChip = binding.chipGroupDay.findViewById<Chip>(checkedChipId)
        val dayCal = (selectedChip?.tag as? Calendar) ?: Calendar.getInstance()

        val startCal = (dayCal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, viewModel.startHour)
            set(Calendar.MINUTE, viewModel.startMinute)
            set(Calendar.SECOND, 0)
        }
        val endCal = (dayCal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, viewModel.endHour)
            set(Calendar.MINUTE, viewModel.endMinute)
            set(Calendar.SECOND, 0)
        }

        val startTime = startCal.timeInMillis
        val endTime = endCal.timeInMillis

        if (startTime >= endTime) {
            Snackbar.make(binding.root, "End time must be after start time.", Snackbar.LENGTH_SHORT)
                .setBackgroundTint(ContextCompat.getColor(requireContext(), R.color.navy))
                .setTextColor(Color.WHITE)
                .show()
            return
        }

        viewLifecycleOwner.lifecycleScope.launch {
            val historyPoints = withContext(Dispatchers.IO) {
                val dao = LogDatabase.getInstance(requireContext()).historyPointDao()
                val allPoints = dao.getAllPoints()
                HistoryRange.filterPointsByTimeRange(allPoints, startTime, endTime)
            }

            val points = historyPoints.map { GeoPoint(it.lat, it.lng) }

            if (points.size < 2) {
                Snackbar.make(binding.root, "No location points in this time range.", Snackbar.LENGTH_SHORT)
                    .setBackgroundTint(ContextCompat.getColor(requireContext(), R.color.navy))
                    .setTextColor(Color.WHITE)
                    .show()
                return@launch
            }

            postHistoryLog(startTime, endTime, historyPoints)
        }
    }

    private fun postHistoryLog(startTime: Long, endTime: Long, historyPoints: List<HistoryPointEntity>) {
        val points = historyPoints.map { GeoPoint(it.lat, it.lng) }
        val title = viewModel.title.trim()
        if (title.isEmpty()) {
            Snackbar.make(binding.root, "Please enter a title for your log.", Snackbar.LENGTH_SHORT)
                .setBackgroundTint(ContextCompat.getColor(requireContext(), R.color.navy))
                .setTextColor(Color.WHITE)
                .show()
            return
        }

        viewLifecycleOwner.lifecycleScope.launch {
            try {
                setPostButtonEnabled(false, null)
                progressBar?.visibility = View.VISIBLE

                var totalDist = 0.0
                for (i in 1 until points.size) {
                    totalDist += distanceMeters(points[i - 1], points[i])
                }

                val segmentBuilder = SegmentBuilder()
                for (i in historyPoints.indices) {
                    val speed = if (i > 0) {
                        val prev = historyPoints[i - 1]
                        val curr = historyPoints[i]
                        val dist = distanceMeters(GeoPoint(prev.lat, prev.lng), GeoPoint(curr.lat, curr.lng))
                        val timeDeltaMs = curr.time - prev.time
                        if (timeDeltaMs > 0) dist / (timeDeltaMs / 1000.0) else 0.0
                    } else {
                        0.0
                    }
                    val mode = modeForSpeed(speed)
                    segmentBuilder.add(i, mode)
                }
                val segments = mergeShort(segmentBuilder.build(), points)

                val firstPoint = points.firstOrNull()
                val countryCode = if (firstPoint != null) {
                    withContext(Dispatchers.IO) {
                        try {
                            val geocoder = android.location.Geocoder(requireContext(), Locale.getDefault())
                            val addresses = geocoder.getFromLocation(firstPoint.lat, firstPoint.lng, 1)
                            addresses?.firstOrNull()?.countryCode ?: "KR"
                        } catch (e: Exception) {
                            if (e is CancellationException) throw e
                            "KR"
                        }
                    }
                } else {
                    "KR"
                }

                val logId = "log_${System.currentTimeMillis()}"
                val uid = FirebaseAuth.getInstance().currentUser?.uid ?: SampleUsers.ME.id

                val authorName = if (FirebaseAuth.getInstance().currentUser != null) {
                    try {
                        FirestoreUsers.get(uid)?.displayName ?: SampleUsers.ME.displayName
                    } catch (_: Exception) {
                        SampleUsers.ME.displayName
                    }
                } else {
                    SampleUsers.ME.displayName
                }

                val logEntry = LogEntry(
                    id = logId,
                    authorId = uid,
                    authorName = authorName,
                    title = title,
                    caption = "",
                    tags = emptyList(),
                    countryCode = countryCode,
                    route = points,
                    segments = segments,
                    spots = emptyList(),
                    startedAt = startTime,
                    endedAt = endTime,
                    distanceMeters = totalDist,
                    visibility = viewModel.visibility,
                    saveCount = 0,
                    createdAt = System.currentTimeMillis()
                )

                val confirmed = repository.publish(logEntry)

                if (_binding == null) return@launch

                (requireActivity() as? MainActivity)?.reloadFeed()
                (requireActivity() as? MainActivity)?.reloadExplore()

                val fm = requireActivity().supportFragmentManager
                fm.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)

                (requireActivity() as? MainActivity)?.selectTab(R.id.tabFeed)

                val message = if (confirmed) {
                    "Log posted"
                } else {
                    "Saved. It will sync when you're back online."
                }

                Snackbar.make(requireActivity().findViewById(android.R.id.content), message, Snackbar.LENGTH_LONG)
                    .setBackgroundTint(ContextCompat.getColor(requireContext(), R.color.navy))
                    .setTextColor(Color.WHITE)
                    .show()

            } catch (e: Exception) {
                if (e is CancellationException) throw e
                if (_binding != null) {
                    progressBar?.visibility = View.GONE
                    loadHistoryData()
                    Snackbar.make(binding.root, "Couldn't post. Check your connection.", Snackbar.LENGTH_LONG)
                        .setBackgroundTint(ContextCompat.getColor(requireContext(), R.color.navy))
                        .setTextColor(Color.WHITE)
                        .show()
                }
            }
        }
    }

    private fun setPostButtonEnabled(enabled: Boolean, reason: String? = null) {
        binding.btnPostHistory.isEnabled = enabled
        binding.btnPostHistory.isClickable = enabled
        if (enabled || reason == null) {
            binding.tvPostReason.visibility = View.GONE
        } else {
            binding.tvPostReason.visibility = View.VISIBLE
            binding.tvPostReason.text = reason
        }
    }

    private fun requestLocationPermission() {
        val permissions = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            permissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        permissionLauncher.launch(permissions.toTypedArray())
    }

    private fun showLocationOffSnackbar() {
        Snackbar.make(binding.root, "Location is off. Allow it in Settings to keep history.", Snackbar.LENGTH_SHORT)
            .setBackgroundTint(ContextCompat.getColor(requireContext(), R.color.navy))
            .setTextColor(Color.WHITE)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        progressBar = null
        _binding = null
    }
}
