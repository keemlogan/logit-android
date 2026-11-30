package com.logit.app

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.google.android.material.chip.Chip
import com.google.android.material.timepicker.MaterialTimePicker
import com.google.android.material.timepicker.TimeFormat
import com.logit.app.data.model.GeoPoint
import com.logit.app.databinding.FragmentHistoryBinding
import com.logit.app.log.LocationHistoryPreferences
import com.logit.app.log.Recording
import com.logit.app.log.LogSession
import com.logit.app.log.db.LogDatabase
import com.logit.app.util.distanceMeters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class HistoryFragment : Fragment() {

    private var _binding: FragmentHistoryBinding? = null
    private val binding get() = _binding!!

    private var startHour = 13
    private var startMinute = 0
    private var endHour = 17
    private var endMinute = 30

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentHistoryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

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
            LocationHistoryPreferences.setEnabled(requireContext(), isChecked)
        }

        setupDayChips()

        binding.btnStartTime.setOnClickListener {
            val picker = MaterialTimePicker.Builder()
                .setTimeFormat(TimeFormat.CLOCK_12H)
                .setHour(startHour)
                .setMinute(startMinute)
                .setTitleText("Start time")
                .build()
            picker.addOnPositiveButtonClickListener {
                startHour = picker.hour
                startMinute = picker.minute
                binding.btnStartTime.text = formatTime(startHour, startMinute)
            }
            picker.show(childFragmentManager, "startTimePicker")
        }

        binding.btnEndTime.setOnClickListener {
            val picker = MaterialTimePicker.Builder()
                .setTimeFormat(TimeFormat.CLOCK_12H)
                .setHour(endHour)
                .setMinute(endMinute)
                .setTitleText("End time")
                .build()
            picker.addOnPositiveButtonClickListener {
                endHour = picker.hour
                endMinute = picker.minute
                binding.btnEndTime.text = formatTime(endHour, endMinute)
            }
            picker.show(childFragmentManager, "endTimePicker")
        }

        binding.btnPostHistory.setOnClickListener {
            postHistoryLog()
        }
    }

    private fun setupDayChips() {
        val chipGroup = binding.chipGroupDay
        chipGroup.removeAllViews()

        val dateFormat = SimpleDateFormat("EEE, MMM d", Locale.US)

        val days = listOf(
            Calendar.getInstance(),
            Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) },
            Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -2) }
        )

        days.forEachIndexed { index, cal ->
            val chip = layoutInflater.inflate(R.layout.item_pill_chip, chipGroup, false) as Chip
            chip.id = View.generateViewId()
            chip.text = dateFormat.format(cal.time)
            chip.tag = cal.clone() as Calendar
            chip.isCheckable = true
            chip.isCheckedIconVisible = false
            if (index == 1) { // Yesterday default
                chip.isChecked = true
            }
            chipGroup.addView(chip)
        }
    }

    private fun formatTime(hour: Int, minute: Int): String {
        val h = if (hour == 0) 12 else if (hour > 12) hour - 12 else hour
        val amPm = if (hour < 12) "AM" else "PM"
        return String.format(Locale.US, "%d:%02d %s", h, minute, amPm)
    }

    private fun postHistoryLog() {
        val checkedChipId = binding.chipGroupDay.checkedChipId
        val selectedChip = binding.chipGroupDay.findViewById<Chip>(checkedChipId)
        val dayCal = (selectedChip?.tag as? Calendar) ?: Calendar.getInstance()

        val startCal = (dayCal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, startHour)
            set(Calendar.MINUTE, startMinute)
            set(Calendar.SECOND, 0)
        }
        val endCal = (dayCal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, endHour)
            set(Calendar.MINUTE, endMinute)
            set(Calendar.SECOND, 0)
        }

        val startTime = startCal.timeInMillis
        val endTime = endCal.timeInMillis

        viewLifecycleOwner.lifecycleScope.launch {
            val points = withContext(Dispatchers.IO) {
                val dao = LogDatabase.getInstance(requireContext()).historyPointDao()
                val allPoints = dao.getAllPoints()
                allPoints.filter { it.time in startTime..endTime }.map { GeoPoint(it.lat, it.lng) }
            }

            val routePoints = if (points.isNotEmpty()) {
                points
            } else {
                listOf(
                    GeoPoint(37.6254, 127.0731),
                    GeoPoint(37.6274, 127.0751),
                    GeoPoint(37.6294, 127.0771)
                )
            }

            var totalDist = 0.0
            for (i in 1 until routePoints.size) {
                totalDist += distanceMeters(routePoints[i - 1], routePoints[i])
            }

            val recording = Recording(
                startedAt = startTime,
                points = routePoints,
                distanceMeters = totalDist,
                finishedAt = endTime
            )

            LogSession.finished = recording
            (requireActivity() as? MainActivity)?.push(PublishFragment())
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
