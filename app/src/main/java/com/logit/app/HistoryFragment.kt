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
import android.widget.LinearLayout
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentManager
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.CompositeDateValidator
import com.google.android.material.datepicker.DateValidatorPointBackward
import com.google.android.material.datepicker.DateValidatorPointForward
import com.google.android.material.datepicker.MaterialDatePicker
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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

class HistoryFragment : Fragment() {

    private var _binding: FragmentHistoryBinding? = null
    private val binding get() = _binding!!

    private var progressBar: com.google.android.material.progressindicator.LinearProgressIndicator? = null

    private var selectedCalendar: Calendar = Calendar.getInstance()

    private var isPosting = false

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

        if (savedInstanceState != null) {
            if (savedInstanceState.containsKey("selected_date_ms")) {
                selectedCalendar = Calendar.getInstance().apply {
                    timeInMillis = savedInstanceState.getLong("selected_date_ms")
                }
            }
        }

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

        setupDatePicker()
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
                .setTitleText(getString(R.string.history_picker_start_time))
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
                .setTitleText(getString(R.string.history_picker_end_time))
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

        loadHistoryData()
    }

    private fun setupDatePicker() {
        val pattern = android.text.format.DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEMMMd")
        val dateFormat = SimpleDateFormat(pattern, Locale.getDefault())
        binding.btnDate.text = dateFormat.format(selectedCalendar.time)

        binding.btnDate.setOnClickListener {
            showDatePicker()
        }
    }

    private fun showDatePicker() {
        val localToday = Calendar.getInstance()
        val year = localToday.get(Calendar.YEAR)
        val month = localToday.get(Calendar.MONTH)
        val dayOfMonth = localToday.get(Calendar.DAY_OF_MONTH)

        val todayUtcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month, dayOfMonth)
        }
        val todayUtcMs = todayUtcCal.timeInMillis

        val minUtcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(year, month, dayOfMonth)
            add(Calendar.DAY_OF_MONTH, -29)
        }
        val minUtcMs = minUtcCal.timeInMillis

        val selYear = selectedCalendar.get(Calendar.YEAR)
        val selMonth = selectedCalendar.get(Calendar.MONTH)
        val selDay = selectedCalendar.get(Calendar.DAY_OF_MONTH)

        val selUtcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            clear()
            set(selYear, selMonth, selDay)
        }
        val selectedUtcMs = selUtcCal.timeInMillis.coerceIn(minUtcMs, todayUtcMs)

        val constraints = CalendarConstraints.Builder()
            .setStart(minUtcMs)
            .setEnd(todayUtcMs)
            .setOpenAt(selectedUtcMs)
            .setValidator(
                CompositeDateValidator.allOf(
                    listOf(
                        DateValidatorPointForward.from(minUtcMs),
                        DateValidatorPointBackward.before(todayUtcMs)
                    )
                )
            )
            .build()

        val datePicker = MaterialDatePicker.Builder.datePicker()
            .setTitleText(getString(R.string.history_picker_select_date))
            .setSelection(selectedUtcMs)
            .setCalendarConstraints(constraints)
            .build()

        datePicker.addOnPositiveButtonClickListener { selectionMs ->
            if (selectionMs != null) {
                val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
                    timeInMillis = selectionMs
                }
                val y = utcCal.get(Calendar.YEAR)
                val m = utcCal.get(Calendar.MONTH)
                val d = utcCal.get(Calendar.DAY_OF_MONTH)

                selectedCalendar = Calendar.getInstance().apply {
                    set(Calendar.YEAR, y)
                    set(Calendar.MONTH, m)
                    set(Calendar.DAY_OF_MONTH, d)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                viewModel.isTitleManuallyEdited = false
                loadHistoryData()
            }
        }
        datePicker.show(childFragmentManager, "datePicker")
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
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
        }
        return android.text.format.DateFormat.getTimeFormat(requireContext()).format(cal.time)
    }

    private fun loadHistoryData() {
        val dayCal = selectedCalendar
        val pattern = android.text.format.DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEEMMMd")
        val dateFormat = SimpleDateFormat(pattern, Locale.getDefault())
        val dayText = dateFormat.format(dayCal.time)
        binding.btnDate.text = dayText

        val startCal = (dayCal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, viewModel.startHour)
            set(Calendar.MINUTE, viewModel.startMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endCal = (dayCal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, viewModel.endHour)
            set(Calendar.MINUTE, viewModel.endMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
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

            binding.statDistance.label.text = getString(R.string.stat_distance)
            binding.statDistance.value.text = Format.distance(totalDist)
            binding.statDistance.value.setTextAppearance(requireContext(), R.style.TextAppearance_Logit_StatValue_Small)

            binding.statTime.label.text = getString(R.string.stat_time)
            val durationMillis = (endTime - startTime).coerceAtLeast(0L)
            binding.statTime.value.text = Format.duration(requireContext(), durationMillis)
            binding.statTime.value.setTextAppearance(requireContext(), R.style.TextAppearance_Logit_StatValue_Small)

            binding.statPoints.label.text = getString(R.string.history_stat_points)
            binding.statPoints.value.text = getString(R.string.stat_count_format, points.size)
            binding.statPoints.value.setTextAppearance(requireContext(), R.style.TextAppearance_Logit_StatValue_Small)

            val firstPoint = points.firstOrNull()
            val area = if (firstPoint != null) {
                withContext(Dispatchers.IO) {
                    try {
                        val geocoder = android.location.Geocoder(requireContext(), Locale.getDefault())
                        val addresses = geocoder.getFromLocation(firstPoint.lat, firstPoint.lng, 1)
                        val addr = addresses?.firstOrNull()
                        addr?.subLocality?.takeIf { it.isNotBlank() }
                            ?: addr?.locality?.takeIf { it.isNotBlank() }
                            ?: addr?.adminArea?.takeIf { it.isNotBlank() }
                    } catch (_: Exception) {
                        null
                    }
                }
            } else {
                null
            }

            val defaultTitle = if (!area.isNullOrEmpty()) {
                getString(R.string.history_default_title_area, dayText, area)
            } else {
                getString(R.string.history_default_title_walk, dayText)
            }

            if (!viewModel.isTitleManuallyEdited || dayText != viewModel.lastDayText) {
                viewModel.title = defaultTitle
                binding.etTitle.setText(defaultTitle)
                viewModel.isTitleManuallyEdited = false
            }
            viewModel.lastDayText = dayText

            val canPost = isTimeValid && points.size >= 2
            val reason = if (!isTimeValid) {
                getString(R.string.history_error_time_range)
            } else if (points.size < 2) {
                getString(R.string.history_error_no_points)
            } else {
                null
            }
            setPostButtonEnabled(canPost, reason)
        }
    }

    private fun tryPostHistory() {
        if (isPosting) return
        val dayCal = selectedCalendar

        val startCal = (dayCal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, viewModel.startHour)
            set(Calendar.MINUTE, viewModel.startMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endCal = (dayCal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, viewModel.endHour)
            set(Calendar.MINUTE, viewModel.endMinute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }

        val startTime = startCal.timeInMillis
        val endTime = endCal.timeInMillis

        if (startTime >= endTime) {
            Snackbar.make(binding.root, getString(R.string.history_error_time_range), Snackbar.LENGTH_SHORT)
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
                Snackbar.make(binding.root, getString(R.string.history_error_no_points), Snackbar.LENGTH_SHORT)
                    .setBackgroundTint(ContextCompat.getColor(requireContext(), R.color.navy))
                    .setTextColor(Color.WHITE)
                    .show()
                return@launch
            }

            postHistoryLog(startTime, endTime, historyPoints)
        }
    }

    private fun postHistoryLog(startTime: Long, endTime: Long, historyPoints: List<HistoryPointEntity>) {
        if (isPosting) return
        val points = historyPoints.map { GeoPoint(it.lat, it.lng) }
        val title = viewModel.title.trim()
        if (title.isEmpty()) {
            Snackbar.make(binding.root, getString(R.string.publish_error_title_required), Snackbar.LENGTH_SHORT)
                .setBackgroundTint(ContextCompat.getColor(requireContext(), R.color.navy))
                .setTextColor(Color.WHITE)
                .show()
            return
        }

        isPosting = true
        setPostButtonEnabled(false, null)
        viewLifecycleOwner.lifecycleScope.launch {
            try {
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
                val (countryCode, area) = if (firstPoint != null) {
                    withContext(Dispatchers.IO) {
                        try {
                            val geocoder = android.location.Geocoder(requireContext(), Locale.getDefault())
                            val addresses = geocoder.getFromLocation(firstPoint.lat, firstPoint.lng, 1)
                            val address = addresses?.firstOrNull()
                            val cc = address?.countryCode ?: "KR"
                            val ar = address?.subLocality?.takeIf { it.isNotBlank() }
                                ?: address?.locality?.takeIf { it.isNotBlank() }
                                ?: address?.adminArea?.takeIf { it.isNotBlank() }
                                ?: ""
                            Pair(cc, ar)
                        } catch (e: Exception) {
                            if (e is CancellationException) throw e
                            Pair("KR", "")
                        }
                    }
                } else {
                    Pair("KR", "")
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
                    area = area,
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

                if (_binding == null) {
                    return@launch
                }

                (requireActivity() as? MainActivity)?.reloadFeed()
                (requireActivity() as? MainActivity)?.reloadExplore()

                val fm = requireActivity().supportFragmentManager
                fm.popBackStack(null, FragmentManager.POP_BACK_STACK_INCLUSIVE)

                (requireActivity() as? MainActivity)?.selectTab(R.id.tabFeed)

                val message = if (confirmed) {
                    getString(R.string.history_posted)
                } else {
                    getString(R.string.profile_saved_offline)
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
                    Snackbar.make(binding.root, getString(R.string.history_error_post_failed), Snackbar.LENGTH_LONG)
                        .setBackgroundTint(ContextCompat.getColor(requireContext(), R.color.navy))
                        .setTextColor(Color.WHITE)
                        .show()
                }
            } finally {
                isPosting = false
            }
        }
    }

    private fun setPostButtonEnabled(enabled: Boolean, reason: String? = null) {
        binding.btnPostHistory.isEnabled = enabled && !isPosting
        if (enabled || reason == null || isPosting) {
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
        Snackbar.make(binding.root, getString(R.string.history_location_off_snackbar), Snackbar.LENGTH_SHORT)
            .setBackgroundTint(ContextCompat.getColor(requireContext(), R.color.navy))
            .setTextColor(Color.WHITE)
            .show()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putLong("selected_date_ms", selectedCalendar.timeInMillis)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        progressBar = null
        _binding = null
    }
}
