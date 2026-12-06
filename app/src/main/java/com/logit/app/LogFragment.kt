package com.logit.app

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.IntentSender
import androidx.activity.result.IntentSenderRequest
import com.google.android.gms.common.api.ResolvableApiException
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.LocationSettingsRequest
import com.google.android.gms.location.Priority
import android.location.LocationManager
import android.provider.Settings
import androidx.core.location.LocationManagerCompat
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.maps.model.Polyline
import com.google.android.material.snackbar.Snackbar
import com.logit.app.data.model.GeoPoint
import com.logit.app.databinding.FragmentLogBinding
import com.logit.app.log.LocationService
import com.logit.app.log.LogSession
import com.logit.app.log.Recording
import com.logit.app.ui.common.MapStyle
import com.logit.app.ui.common.TransportStyle
import com.logit.app.util.Format
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale

class LogFragment : Fragment() {

    private var _binding: FragmentLogBinding? = null
    private val binding get() = _binding!!

    private var timerJob: Job? = null
    private var googleMap: GoogleMap? = null
    private val polylines = mutableListOf<Polyline>()
    private var meMarker: Marker? = null
    private val spotMarkers = mutableMapOf<String, Marker>()
    private var lastRecordedPoint: GeoPoint? = null
    private var permissionDeniedPermanently = false
    private var pendingLocationReadyAction: (() -> Unit)? = null

    private val locationSettingsLauncher = registerForActivityResult(
        ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            pendingLocationReadyAction?.invoke()
        } else {
            Snackbar.make(binding.root, R.string.log_location_off_snackbar, Snackbar.LENGTH_SHORT)
                .setBackgroundTint(ContextCompat.getColor(requireContext(), R.color.navy))
                .setTextColor(Color.WHITE)
                .show()
        }
        pendingLocationReadyAction = null
    }

    private var followMe = true
    private var locationCancellationTokenSource: com.google.android.gms.tasks.CancellationTokenSource? = null

    private fun moveToMyLocation(animate: Boolean) {
        if (!isAdded || _binding == null) return
        val map = googleMap ?: return
        if (!animate && LogSession.recording.value != null) return

        if (!animate) {
            val target = lastRecordedPoint?.let { LatLng(it.lat, it.lng) } ?: LatLng(37.6254, 127.0731)
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(target, 16f))
        }

        val hasLocationPermission = ContextCompat.checkSelfPermission(
            requireContext(), Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
            requireContext(), Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasLocationPermission) {
            if (animate) {
                val showRationale = androidx.core.app.ActivityCompat.shouldShowRequestPermissionRationale(
                    requireActivity(), Manifest.permission.ACCESS_FINE_LOCATION
                )
                showLocationDeniedSnackbar(permanentlyDenied = !showRationale)
            }
            return
        }

        val fetchAction = {
            try {
                val fusedClient = com.google.android.gms.location.LocationServices.getFusedLocationProviderClient(requireContext())
                locationCancellationTokenSource?.cancel()
                locationCancellationTokenSource = com.google.android.gms.tasks.CancellationTokenSource()

                fusedClient.lastLocation.addOnSuccessListener { lastLoc ->
                    if (!isAdded || _binding == null || googleMap != map) return@addOnSuccessListener
                    if (!animate && LogSession.recording.value != null) return@addOnSuccessListener

                    if (lastLoc != null) {
                        val latLng = LatLng(lastLoc.latitude, lastLoc.longitude)
                        if (animate) {
                            map.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, 16f))
                        } else {
                            map.moveCamera(CameraUpdateFactory.newLatLngZoom(latLng, 16f))
                        }
                        if (meMarker == null) {
                            meMarker = map.addMarker(
                                MarkerOptions()
                                    .position(latLng)
                                    .icon(MapStyle.meDot(requireContext()))
                                    .anchor(0.5f, 0.5f)
                                    .flat(true)
                            )
                        } else {
                            meMarker?.position = latLng
                        }
                    }

                    fusedClient.getCurrentLocation(
                        com.google.android.gms.location.Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                        locationCancellationTokenSource!!.token
                    ).addOnSuccessListener { location ->
                        if (!isAdded || _binding == null || googleMap != map) return@addOnSuccessListener
                        if (!animate && LogSession.recording.value != null) return@addOnSuccessListener

                        if (location != null) {
                            val latLng = LatLng(location.latitude, location.longitude)
                            if (animate) {
                                map.animateCamera(CameraUpdateFactory.newLatLngZoom(latLng, 16f))
                            } else {
                                map.moveCamera(CameraUpdateFactory.newLatLngZoom(latLng, 16f))
                            }
                            if (meMarker == null) {
                                meMarker = map.addMarker(
                                    MarkerOptions()
                                        .position(latLng)
                                        .icon(MapStyle.meDot(requireContext()))
                                        .anchor(0.5f, 0.5f)
                                        .flat(true)
                                )
                            } else {
                                meMarker?.position = latLng
                            }
                        }
                    }
                }
            } catch (_: SecurityException) {
                // ignore
            }
        }

        if (animate) {
            ensureLocationSettings {
                fetchAction()
            }
        } else {
            if (!isDeviceLocationOn()) {
                return
            }
            fetchAction()
        }
    }

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val fineGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] ?: false
        val coarseGranted = permissions[Manifest.permission.ACCESS_COARSE_LOCATION] ?: false
        if (fineGranted || coarseGranted) {
            permissionDeniedPermanently = false
            ensureLocationSettings {
                LocationService.start(requireContext())
            }
        } else {
            val showRationale = androidx.core.app.ActivityCompat.shouldShowRequestPermissionRationale(
                requireActivity(), Manifest.permission.ACCESS_FINE_LOCATION
            )
            if (!showRationale) {
                permissionDeniedPermanently = true
            }
            showLocationDeniedSnackbar(permanentlyDenied = !showRationale)
            renderMapAndPills(LogSession.recording.value)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentLogBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.metricTime.metricLabel.text = getString(R.string.stat_time)
        binding.metricDistance.metricLabel.text = getString(R.string.stat_distance)
        binding.metricSpots.metricLabel.text = getString(R.string.stat_spots)

        binding.btnStart.setOnClickListener {
            if (LogSession.finished != null) {
                com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                    .setTitle(R.string.log_dialog_discard_title)
                    .setMessage(R.string.log_dialog_discard_message)
                    .setNegativeButton(R.string.log_dialog_discard_continue) { dialog, _ ->
                        dialog.dismiss()
                        refreshUnpublishedCard()
                        if (LogSession.finished == null) return@setNegativeButton
                        (requireActivity() as? MainActivity)?.push(PublishFragment())
                    }
                    .setPositiveButton(R.string.log_dialog_discard_and_start) { dialog, _ ->
                        dialog.dismiss()
                        LogSession.clearFinished(requireContext())
                        refreshUnpublishedCard()
                        checkAndRequestPermissions()
                    }
                    .show()
            } else {
                checkAndRequestPermissions()
            }
        }

        binding.btnContinueUnpublished.setOnClickListener {
            refreshUnpublishedCard()
            if (LogSession.finished == null) return@setOnClickListener
            (requireActivity() as? MainActivity)?.push(PublishFragment())
        }

        binding.btnDiscardUnpublished.setOnClickListener {
            com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.log_dialog_discard_title)
                .setNegativeButton(R.string.keep_editing) { dialog, _ ->
                    dialog.dismiss()
                }
                .setPositiveButton(R.string.discard) { dialog, _ ->
                    dialog.dismiss()
                    LogSession.clearFinished(requireContext())
                    binding.cardUnpublishedLog.visibility = View.GONE
                }
                .show()
        }

        binding.rowFromHistory.setOnClickListener {
            (requireActivity() as? MainActivity)?.push(HistoryFragment())
        }

        binding.btnAddSpot.setOnClickListener {
            AddSpotSheet().show(parentFragmentManager, "AddSpotSheet")
        }

        binding.btnFinish.setOnClickListener {
            binding.btnFinish.isEnabled = false
            val stoppedRecording = LogSession.stop(requireContext())
            if (stoppedRecording != null) {
                lastRecordedPoint = stoppedRecording.points.lastOrNull() ?: lastRecordedPoint
                LocationService.stop(requireContext())
                if (stoppedRecording.points.size < 2) {
                    com.google.android.material.dialog.MaterialAlertDialogBuilder(requireContext())
                        .setTitle(R.string.log_dialog_no_route_title)
                        .setMessage(R.string.log_dialog_no_route_message)
                        .setCancelable(false)
                        .setNegativeButton(R.string.log_dialog_no_route_keep) { dialog, _ ->
                            dialog.dismiss()
                            LogSession.resume(requireContext(), stoppedRecording)
                        }
                        .setPositiveButton(R.string.discard) { dialog, _ ->
                            dialog.dismiss()
                            LogSession.clearFinished(requireContext())
                            refreshUnpublishedCard()
                            binding.btnFinish.isEnabled = true
                        }
                        .show()
                } else {
                    (requireActivity() as? MainActivity)?.push(PublishFragment())
                }
            }
        }

        binding.pillFeed.setOnClickListener {
            (requireActivity() as? MainActivity)?.selectTab(R.id.tabFeed)
        }

        var lastBottomPadding = -1
        binding.bottomPanel.addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ ->
            val panelHeight = binding.bottomPanel.height
            if (panelHeight > 0) {
                val params = binding.btnMyLocation.layoutParams as android.widget.FrameLayout.LayoutParams
                val marginPx = (12 * resources.displayMetrics.density).toInt()
                params.bottomMargin = panelHeight + marginPx
                binding.btnMyLocation.layoutParams = params
                if (panelHeight != lastBottomPadding) {
                    lastBottomPadding = panelHeight
                    googleMap?.setPadding(0, 0, 0, panelHeight)
                    if (LogSession.recording.value == null && meMarker != null) {
                        googleMap?.moveCamera(CameraUpdateFactory.newLatLng(meMarker!!.position))
                    }
                }
            }
        }

        binding.btnMyLocation.setOnClickListener {
            followMe = true
            val recording = LogSession.recording.value
            if (recording != null && recording.points.isNotEmpty()) {
                val latest = recording.points.last()
                googleMap?.animateCamera(CameraUpdateFactory.newLatLngZoom(LatLng(latest.lat, latest.lng), 16f))
            } else {
                moveToMyLocation(animate = true)
            }
        }

        val mapFragment = childFragmentManager.findFragmentById(R.id.map) as? SupportMapFragment
        mapFragment?.getMapAsync { map ->
            googleMap = map
            val panelHeight = binding.bottomPanel.height
            if (panelHeight > 0) {
                map.setPadding(0, 0, 0, panelHeight)
            }
            map.uiSettings.isMapToolbarEnabled = false
            map.uiSettings.isZoomControlsEnabled = false
            map.setOnCameraMoveStartedListener { reason ->
                if (reason == GoogleMap.OnCameraMoveStartedListener.REASON_GESTURE) {
                    followMe = false
                }
            }
            renderMapAndPills(LogSession.recording.value)
        }

        var previousRecording: Recording? = null
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                LogSession.recording.collect { recording ->
                    if (recording != null && previousRecording == null) {
                        followMe = true
                    }
                    previousRecording = recording
                    if (recording != null) {
                        binding.idlePanel.visibility = View.GONE
                        binding.recordingPanel.visibility = View.VISIBLE
                        binding.btnFinish.isEnabled = true
                        startTimer(recording.startedAt)
                        updateMetrics(recording.startedAt, recording.distanceMeters, recording.spots.size)
                    } else {
                        stopTimer()
                        binding.recordingPanel.visibility = View.GONE
                        binding.idlePanel.visibility = View.VISIBLE
                    }
                    refreshUnpublishedCard()
                    renderMapAndPills(recording)
                }
            }
        }
    }

    private fun refreshUnpublishedCard() {
        if (_binding != null) {
            binding.cardUnpublishedLog.visibility = if (LogSession.recording.value == null && LogSession.finished != null) View.VISIBLE else View.GONE
        }
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden) {
            refreshUnpublishedCard()
        }
    }

    private fun renderMapAndPills(recording: Recording?) {
        val map = googleMap ?: return
        if (recording != null) {
            updatePills(true)
            val points = recording.points
            if (points.isNotEmpty()) {
                polylines.forEach { it.remove() }
                polylines.clear()
                polylines.addAll(TransportStyle.addRoutePolylines(requireContext(), map, points, recording.segments))
                val latest = points.last()
                val latestLatLng = LatLng(latest.lat, latest.lng)
                if (meMarker == null) {
                    meMarker = map.addMarker(
                        MarkerOptions()
                            .position(latestLatLng)
                            .icon(MapStyle.meDot(requireContext()))
                            .anchor(0.5f, 0.5f)
                            .flat(true)
                    )
                } else {
                    meMarker?.position = latestLatLng
                }
                if (followMe) {
                    map.animateCamera(CameraUpdateFactory.newLatLngZoom(latestLatLng, 16f))
                }
            }
            val spots = recording.spots
            spots.forEachIndexed { index, spot ->
                if (!spotMarkers.containsKey(spot.id)) {
                    val latLng = LatLng(spot.location.lat, spot.location.lng)
                    val spotId = spot.id
                    val photoUrl = spot.photoUrl
                    val number = index + 1

                    if (!photoUrl.isNullOrEmpty()) {
                        viewLifecycleOwner.lifecycleScope.launch {
                            val bitmap = loadBitmapWithCoil(requireContext(), photoUrl, 36f)
                            if (_binding != null && googleMap != null && !spotMarkers.containsKey(spotId)) {
                                val icon = if (bitmap != null) {
                                    MapStyle.photoPin(requireContext(), bitmap, number)
                                } else {
                                    MapStyle.spotPin(requireContext(), number)
                                }
                                val marker = googleMap?.addMarker(
                                    MarkerOptions()
                                        .position(latLng)
                                        .icon(icon)
                                        .anchor(0.5f, 0.5f)
                                )
                                if (marker != null) {
                                    spotMarkers[spotId] = marker
                                }
                            }
                        }
                    } else {
                        val marker = googleMap?.addMarker(
                            MarkerOptions()
                                .position(latLng)
                                .icon(MapStyle.spotPin(requireContext(), number))
                                .anchor(0.5f, 0.5f)
                        )
                        if (marker != null) {
                            spotMarkers[spotId] = marker
                        }
                    }
                }
            }
        } else {
            updatePills(false)
            polylines.forEach { it.remove() }
            polylines.clear()
            if (meMarker != null) {
                meMarker?.remove()
                meMarker = null
            }
            spotMarkers.values.forEach { it.remove() }
            spotMarkers.clear()
            moveToMyLocation(animate = false)
        }
    }

    private suspend fun loadBitmapWithCoil(context: android.content.Context, data: Any?, sizeDp: Float): Bitmap? {
        if (data == null) return null
        val density = context.resources.displayMetrics.density
        val sizePx = (sizeDp * density).toInt()
        try {
            val request = ImageRequest.Builder(context)
                .data(data)
                .size(sizePx, sizePx)
                .allowHardware(false)
                .build()
            val result = coil.Coil.imageLoader(context).execute(request)
            val drawable = (result as? SuccessResult)?.drawable ?: return null
            return if (drawable is BitmapDrawable) {
                drawable.bitmap
            } else {
                val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                drawable.setBounds(0, 0, canvas.width, canvas.height)
                drawable.draw(canvas)
                bitmap
            }
        } catch (e: Exception) {
            if (e is CancellationException) throw e
            return null
        }
    }

    override fun onResume() {
        super.onResume()
        if (_binding != null) {
            renderMapAndPills(LogSession.recording.value)
            refreshUnpublishedCard()
        }
    }

    private fun updatePills(isRecording: Boolean) {
        val hasLocationPermission = ContextCompat.checkSelfPermission(
            requireContext(), Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
            requireContext(), Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED

        if (isRecording) {
            binding.pillStatus.setCardBackgroundColor(ContextCompat.getColor(requireContext(), R.color.navy))
            binding.pillStatusText.text = getString(R.string.log_pill_logging)
            binding.pillStatusText.setTextColor(ContextCompat.getColor(requireContext(), R.color.white))
            val dotDrawable = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(ContextCompat.getColor(requireContext(), R.color.amber))
            }
            binding.pillStatusDot.background = dotDrawable
            binding.pillFeed.visibility = View.VISIBLE
        } else {
            binding.pillStatus.setCardBackgroundColor(ContextCompat.getColor(requireContext(), R.color.white))
            binding.pillStatusText.text = if (hasLocationPermission && isDeviceLocationOn()) getString(R.string.log_pill_gps_ready) else getString(R.string.log_pill_gps_off)
            binding.pillStatusText.setTextColor(ContextCompat.getColor(requireContext(), R.color.navy))
            val dotDrawable = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(ContextCompat.getColor(requireContext(), R.color.navy))
            }
            binding.pillStatusDot.background = dotDrawable
            binding.pillFeed.visibility = View.GONE
        }
    }

    private fun checkAndRequestPermissions() {
        val requiredPermissions = mutableListOf(
            Manifest.permission.ACCESS_FINE_LOCATION,
            Manifest.permission.ACCESS_COARSE_LOCATION
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            requiredPermissions.add(Manifest.permission.ACTIVITY_RECOGNITION)
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            requiredPermissions.add(Manifest.permission.POST_NOTIFICATIONS)
        }

        val missing = requiredPermissions.any {
            ContextCompat.checkSelfPermission(requireContext(), it) != PackageManager.PERMISSION_GRANTED
        }

        if (missing) {
            val fineNotGranted = ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED
            val showRationale = androidx.core.app.ActivityCompat.shouldShowRequestPermissionRationale(requireActivity(), Manifest.permission.ACCESS_FINE_LOCATION)
            if (fineNotGranted && !showRationale && permissionDeniedPermanently) {
                showLocationDeniedSnackbar(permanentlyDenied = true)
            } else {
                permissionLauncher.launch(requiredPermissions.toTypedArray())
            }
        } else {
            ensureLocationSettings {
                LocationService.start(requireContext())
            }
        }
    }

    private fun ensureLocationSettings(onReady: () -> Unit) {
        val locationRequest = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 5000L).build()
        val settingsRequest = LocationSettingsRequest.Builder()
            .addLocationRequest(locationRequest)
            .setAlwaysShow(true)
            .build()

        LocationServices.getSettingsClient(requireActivity())
            .checkLocationSettings(settingsRequest)
            .addOnSuccessListener {
                onReady()
            }
            .addOnFailureListener { exception ->
                if (exception is ResolvableApiException) {
                    try {
                        pendingLocationReadyAction = onReady
                        val intentSenderRequest = IntentSenderRequest.Builder(exception.resolution).build()
                        locationSettingsLauncher.launch(intentSenderRequest)
                    } catch (_: IntentSender.SendIntentException) {
                        pendingLocationReadyAction = null
                        showLocationOffDialog()
                    }
                } else {
                    showLocationOffDialog()
                }
            }
    }

    private fun isDeviceLocationOn(): Boolean {
        val locationManager = requireContext().getSystemService(LocationManager::class.java)
        return locationManager != null && LocationManagerCompat.isLocationEnabled(locationManager)
    }

    private fun showLocationOffDialog() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.location_off_dialog_title)
            .setMessage(R.string.location_off_dialog_message)
            .setPositiveButton(R.string.location_off_dialog_positive) { _, _ ->
                startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun showLocationDeniedSnackbar(permanentlyDenied: Boolean = false) {
        val snackbar = Snackbar.make(binding.root, R.string.log_location_off_snackbar, Snackbar.LENGTH_LONG)
            .setBackgroundTint(ContextCompat.getColor(requireContext(), R.color.navy))
            .setTextColor(Color.WHITE)
        if (permanentlyDenied) {
            snackbar.setAction(R.string.settings) {
                val intent = Intent(android.provider.Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = android.net.Uri.fromParts("package", requireContext().packageName, null)
                }
                startActivity(intent)
            }
            snackbar.setActionTextColor(ContextCompat.getColor(requireContext(), R.color.amber))
        }
        snackbar.show()
    }

    private fun startTimer(startedAt: Long) {
        timerJob?.cancel()
        timerJob = viewLifecycleOwner.lifecycleScope.launch {
            while (true) {
                val recording = LogSession.recording.value
                if (recording != null) {
                    updateMetrics(recording.startedAt, recording.distanceMeters, recording.spots.size)
                }
                delay(1000L)
            }
        }
    }

    private fun stopTimer() {
        timerJob?.cancel()
        timerJob = null
    }

    private fun updateMetrics(startedAt: Long, distanceMeters: Double, spotsCount: Int) {
        val elapsedMillis = System.currentTimeMillis() - startedAt
        binding.metricTime.metricValue.text = formatHms(elapsedMillis)
        binding.metricDistance.metricValue.text = Format.distance(distanceMeters)
        binding.metricSpots.metricValue.text = getString(R.string.stat_count_format, spotsCount)
    }

    private fun formatHms(millis: Long): String {
        val totalSeconds = (millis / 1000).coerceAtLeast(0)
        val hours = totalSeconds / 3600
        val minutes = (totalSeconds % 3600) / 60
        val seconds = totalSeconds % 60
        return String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        locationCancellationTokenSource?.cancel()
        locationCancellationTokenSource = null
        stopTimer()
        polylines.forEach { it.remove() }
        polylines.clear()
        meMarker?.remove()
        meMarker = null
        spotMarkers.values.forEach { it.remove() }
        spotMarkers.clear()
        googleMap = null
        _binding = null
    }
}
