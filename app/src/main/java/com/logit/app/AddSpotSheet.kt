package com.logit.app

import android.app.Dialog
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Parcelable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import coil.load
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.model.LatLng
import com.google.android.material.bottomsheet.BottomSheetBehavior
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.logit.app.data.model.GeoPoint
import com.logit.app.data.model.Spot
import com.logit.app.data.model.SpotType
import com.logit.app.databinding.SheetAddSpotBinding
import com.logit.app.log.LogSession
import com.logit.app.log.NearbyNames
import com.logit.app.log.SpotSuggestion
import com.logit.app.ui.common.MapStyle
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class AddSpotSheet : BottomSheetDialogFragment() {

    private var _binding: SheetAddSpotBinding? = null
    private val binding get() = _binding!!

    private var googleMap: GoogleMap? = null
    private lateinit var currentGeoPoint: GeoPoint
    private var usedFixedFallback = false
    private var locationCancellationTokenSource: com.google.android.gms.tasks.CancellationTokenSource? = null

    private var photoUri: Uri? = null
    private var pendingCameraUri: Uri? = null
    private var isDiscardConfirmed = false
    private var suggestionsJob: Job? = null

    private val pickMedia = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            lifecycleScope.launch {
                val copiedUri = try {
                    withContext(Dispatchers.IO) {
                        val photosDir = File(requireContext().filesDir, "photos").apply { mkdirs() }
                        val photoFile = File(photosDir, "spot_${System.currentTimeMillis()}.jpg")
                        requireContext().contentResolver.openInputStream(uri)?.use { input ->
                            photoFile.outputStream().use { output ->
                                input.copyTo(output)
                            }
                        }
                        Uri.fromFile(photoFile)
                    }
                } catch (e: Exception) {
                    if (e is CancellationException) throw e
                    uri
                }
                photoUri = copiedUri
                updatePhotoUI()
            }
        }
    }

    private val takePicture = registerForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success && pendingCameraUri != null) {
            photoUri = pendingCameraUri
            updatePhotoUI()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val hasSavedState = savedInstanceState != null && savedInstanceState.containsKey("current_lat") && savedInstanceState.containsKey("current_lng")
        val hasArgs = arguments != null && arguments?.containsKey("lat") == true && arguments?.containsKey("lng") == true
        val recordingPoint = LogSession.recording.value?.points?.lastOrNull()
        val finishedPoint = LogSession.finished?.points?.lastOrNull()

        usedFixedFallback = !hasSavedState && !hasArgs && recordingPoint == null && finishedPoint == null

        currentGeoPoint = when {
            hasSavedState -> {
                GeoPoint(savedInstanceState.getDouble("current_lat"), savedInstanceState.getDouble("current_lng"))
            }
            hasArgs -> {
                val args = requireArguments()
                GeoPoint(args.getDouble("lat"), args.getDouble("lng"))
            }
            recordingPoint != null -> recordingPoint
            finishedPoint != null -> finishedPoint
            else -> GeoPoint(37.6254, 127.0731)
        }
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = super.onCreateDialog(savedInstanceState)
        dialog.setOnShowListener { dialogInterface ->
            val bottomSheetDialog = dialogInterface as BottomSheetDialog
            val bottomSheet = bottomSheetDialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
            bottomSheet?.background = ContextCompat.getDrawable(requireContext(), R.drawable.bg_panel)
            if (bottomSheet != null) {
                val behavior = BottomSheetBehavior.from(bottomSheet)
                behavior.isDraggable = false
                behavior.isHideable = false
                behavior.skipCollapsed = true
                behavior.state = BottomSheetBehavior.STATE_EXPANDED
            }

            val touchOutside = bottomSheetDialog.findViewById<View>(com.google.android.material.R.id.touch_outside)
            touchOutside?.setOnClickListener {
                confirmDiscardOrDismiss()
            }
        }

        (dialog as? BottomSheetDialog)?.onBackPressedDispatcher?.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                confirmDiscardOrDismiss()
            }
        })

        return dialog
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = SheetAddSpotBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val isEditMode = !arguments?.getString(ARG_EDIT_SPOT_ID).isNullOrEmpty()
        if (isEditMode) {
            binding.tvSheetTitle.text = getString(R.string.edit_spot_title)
            binding.btnAdd.text = getString(R.string.save)
            binding.tvLocationHint.text = getString(R.string.add_spot_location_hint_moved)
        }

        savedInstanceState?.let { bundle ->
            photoUri = bundle.getParcelableCompat("photo_uri")
            pendingCameraUri = bundle.getParcelableCompat("pending_camera_uri")
        }

        binding.btnCancel.setOnClickListener {
            confirmDiscardOrDismiss()
        }

        val args = arguments
        if (savedInstanceState == null && args != null) {
            val editTitle = args.getString(ARG_EDIT_SPOT_TITLE)
            if (!editTitle.isNullOrEmpty()) {
                binding.etTitle.setText(editTitle)
            }
            val editNote = args.getString(ARG_EDIT_SPOT_NOTE)
            if (!editNote.isNullOrEmpty()) {
                binding.etNote.setText(editNote)
            }
            val editType = args.getString(ARG_EDIT_SPOT_TYPE)
            if (!editType.isNullOrEmpty()) {
                val buttonId = when (editType) {
                    "EAT" -> R.id.btnEat
                    "CAFE" -> R.id.btnCafe
                    "DO" -> R.id.btnDo
                    "SPOT" -> R.id.btnSpot
                    else -> View.NO_ID
                }
                if (buttonId != View.NO_ID) {
                    binding.toggleGroupType.check(buttonId)
                }
            }
            val editPhotoUrl = args.getString(ARG_EDIT_SPOT_PHOTO_URL)
            if (!editPhotoUrl.isNullOrEmpty()) {
                photoUri = Uri.parse(editPhotoUrl)
                updatePhotoUI()
            }
        }

        binding.btnAdd.setOnClickListener {
            val title = binding.etTitle.text.toString().trim()
            if (title.isNotEmpty()) {
                val spotType = when (binding.toggleGroupType.checkedButtonId) {
                    R.id.btnEat -> SpotType.EAT
                    R.id.btnCafe -> SpotType.CAFE
                    R.id.btnDo -> SpotType.DO
                    R.id.btnSpot -> SpotType.SPOT
                    else -> null
                }
                val note = binding.etNote.text.toString().trim().takeIf { it.isNotEmpty() }
                val spotId = arguments?.getString(ARG_EDIT_SPOT_ID) ?: java.util.UUID.randomUUID().toString()
                val spotTime = arguments?.let { args ->
                    if (args.containsKey(ARG_EDIT_SPOT_TIME)) args.getLong(ARG_EDIT_SPOT_TIME) else null
                } ?: System.currentTimeMillis()
                val spot = Spot(
                    id = spotId,
                    title = title,
                    location = currentGeoPoint,
                    time = spotTime,
                    photoUrl = photoUri?.toString(),
                    type = spotType,
                    note = note
                )
                val reqKey = arguments?.getString(ARG_REQUEST_KEY)
                if (reqKey != null) {
                    val result = Bundle().apply {
                        putString("spot_id", spot.id)
                        putString("spot_title", spot.title)
                        putDouble("spot_lat", spot.location.lat)
                        putDouble("spot_lng", spot.location.lng)
                        putLong("spot_time", spot.time)
                        putString("spot_photo_url", spot.photoUrl)
                        putString("spot_type", spot.type?.name)
                        putString("spot_note", spot.note)
                    }
                    parentFragmentManager.setFragmentResult(reqKey, result)
                } else {
                    LogSession.addSpot(spot)
                    parentFragmentManager.setFragmentResult("add_spot_request", Bundle())
                }
                isDiscardConfirmed = true
                dismiss()
            }
        }

        val hasInitialTitle = !binding.etTitle.text.isNullOrBlank()
        binding.btnAdd.isEnabled = hasInitialTitle
        val initialTextColor = ContextCompat.getColor(
            requireContext(),
            if (hasInitialTitle) R.color.navy else R.color.navy_hint
        )
        binding.btnAdd.setTextColor(initialTextColor)

        binding.etTitle.doAfterTextChanged { text ->
            val isEnabled = !text.isNullOrBlank()
            binding.btnAdd.isEnabled = isEnabled
            val textColor = ContextCompat.getColor(
                requireContext(),
                if (isEnabled) R.color.navy else R.color.navy_hint
            )
            binding.btnAdd.setTextColor(textColor)
        }

        binding.cardCamera.setOnClickListener {
            val photosDir = File(requireContext().filesDir, "photos").apply { mkdirs() }
            val photoFile = File(photosDir, "spot_${System.currentTimeMillis()}.jpg")
            val authority = "${requireContext().packageName}.fileprovider"
            pendingCameraUri = FileProvider.getUriForFile(requireContext(), authority, photoFile)
            takePicture.launch(pendingCameraUri!!)
        }

        binding.cardGallery.setOnClickListener {
            pickMedia.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }

        binding.cardNone.setOnClickListener {
            photoUri = null
            updatePhotoUI()
        }

        binding.btnRemovePhoto.setOnClickListener {
            photoUri = null
            updatePhotoUI()
        }

        updatePhotoUI()

        binding.mapView.onCreate(savedInstanceState)
        binding.mapView.getMapAsync { map ->
            googleMap = map
            map.uiSettings.isMapToolbarEnabled = false
            map.uiSettings.isZoomControlsEnabled = false

            val latLng = LatLng(currentGeoPoint.lat, currentGeoPoint.lng)
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(latLng, 16f))

            var isUserGesture = false
            map.setOnCameraMoveStartedListener { reason ->
                if (reason == GoogleMap.OnCameraMoveStartedListener.REASON_GESTURE) {
                    isUserGesture = true
                }
            }
            map.setOnCameraIdleListener {
                if (isUserGesture) {
                    isUserGesture = false
                    val target = map.cameraPosition.target
                    currentGeoPoint = GeoPoint(target.latitude, target.longitude)
                    if (_binding != null) {
                        binding.tvLocationHint.text = getString(R.string.add_spot_location_hint_moved)
                    }
                    loadSuggestions()
                }
            }

            if (usedFixedFallback) {
                val hasLocationPermission = ContextCompat.checkSelfPermission(
                    requireContext(), android.Manifest.permission.ACCESS_FINE_LOCATION
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED || ContextCompat.checkSelfPermission(
                    requireContext(), android.Manifest.permission.ACCESS_COARSE_LOCATION
                ) == android.content.pm.PackageManager.PERMISSION_GRANTED

                if (hasLocationPermission) {
                    try {
                        val fusedClient = com.google.android.gms.location.LocationServices.getFusedLocationProviderClient(requireContext())
                        locationCancellationTokenSource?.cancel()
                        locationCancellationTokenSource = com.google.android.gms.tasks.CancellationTokenSource()

                        fusedClient.lastLocation.addOnSuccessListener { lastLoc ->
                            if (!isAdded || _binding == null || googleMap != map) return@addOnSuccessListener
                            if (lastLoc != null) {
                                currentGeoPoint = GeoPoint(lastLoc.latitude, lastLoc.longitude)
                                val newLatLng = LatLng(lastLoc.latitude, lastLoc.longitude)
                                map.moveCamera(CameraUpdateFactory.newLatLngZoom(newLatLng, 17f))
                                loadSuggestions()
                            }
                        }

                        fusedClient.getCurrentLocation(
                            com.google.android.gms.location.Priority.PRIORITY_BALANCED_POWER_ACCURACY,
                            locationCancellationTokenSource!!.token
                        ).addOnSuccessListener { location ->
                            if (!isAdded || _binding == null || googleMap != map) return@addOnSuccessListener
                            if (location != null) {
                                currentGeoPoint = GeoPoint(location.latitude, location.longitude)
                                val newLatLng = LatLng(location.latitude, location.longitude)
                                map.moveCamera(CameraUpdateFactory.newLatLngZoom(newLatLng, 17f))
                                loadSuggestions()
                            }
                        }
                    } catch (_: Exception) {}
                }
            }
        }

        loadSuggestions()
    }

    override fun onStart() {
        super.onStart()
        binding.mapView.onStart()
        getBottomSheetBehavior()?.apply {
            isDraggable = false
            isHideable = false
            skipCollapsed = true
            state = BottomSheetBehavior.STATE_EXPANDED
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putParcelable("photo_uri", photoUri)
        outState.putParcelable("pending_camera_uri", pendingCameraUri)
        outState.putDouble("current_lat", currentGeoPoint.lat)
        outState.putDouble("current_lng", currentGeoPoint.lng)
        if (_binding != null) {
            binding.mapView.onSaveInstanceState(outState)
        }
    }

    override fun onStop() {
        super.onStop()
        binding.mapView.onStop()
    }

    private fun updatePhotoUI() {
        val binding = _binding ?: return
        if (photoUri != null) {
            binding.layoutPhotoPreview.visibility = View.VISIBLE
            binding.cardChosenPhoto.visibility = View.VISIBLE
            binding.ivPhotoPreview.load(photoUri) {
                crossfade(true)
            }
            binding.ivChosenPhotoThumb.load(photoUri) {
                crossfade(true)
            }
        } else {
            binding.layoutPhotoPreview.visibility = View.GONE
            binding.cardChosenPhoto.visibility = View.GONE
            binding.ivPhotoPreview.setImageURI(null)
            binding.ivChosenPhotoThumb.setImageURI(null)
        }
    }

    private inline fun <reified T : Parcelable> Bundle.getParcelableCompat(key: String): T? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            getParcelable(key, T::class.java)
        } else {
            @Suppress("DEPRECATION")
            getParcelable(key) as? T
        }
    }

    private fun loadSuggestions() {
        suggestionsJob?.cancel()
        val binding = _binding ?: return
        val chipGroup = binding.chipGroupSuggestions
        chipGroup.removeAllViews()

        val addedTitles = mutableSetOf<String>()

        suggestionsJob = viewLifecycleOwner.lifecycleScope.launch {
            try {
                val places = NearbyNames.placeSuggestions(requireContext(), currentGeoPoint).take(3)
                if (_binding == null) return@launch

                for (suggestion in places) {
                    if (addedTitles.add(suggestion.title.lowercase())) {
                        addSuggestionChip(suggestion)
                    }
                }

                val nearbySpots = NearbyNames.getNearbyPinnedSpots(currentGeoPoint)
                for (suggestion in nearbySpots) {
                    if (addedTitles.add(suggestion.title.lowercase())) {
                        addSuggestionChip(suggestion)
                    }
                }

                if (places.isEmpty()) {
                    val streetSuggestion = NearbyNames.getStreetNameSuggestion(requireContext(), currentGeoPoint)
                    if (streetSuggestion != null && addedTitles.add(streetSuggestion.title.lowercase())) {
                        if (_binding != null) {
                            addSuggestionChip(streetSuggestion)
                        }
                    }
                }
            } catch (e: Exception) {
                if (e is CancellationException) throw e
            }
        }
    }

    private fun addSuggestionChip(suggestion: SpotSuggestion) {
        val binding = _binding ?: return
        val chip = LayoutInflater.from(requireContext())
            .inflate(R.layout.item_pill_chip, binding.chipGroupSuggestions, false) as com.google.android.material.chip.Chip
        chip.id = View.generateViewId()
        chip.text = suggestion.displayText
        chip.isCheckable = true
        chip.isCheckedIconVisible = false
        chip.setOnClickListener {
            binding.etTitle.setText(suggestion.title)
            binding.etTitle.setSelection(suggestion.title.length)
            chip.isChecked = true
        }
        binding.chipGroupSuggestions.addView(chip)
    }

    override fun onResume() {
        super.onResume()
        binding.mapView.onResume()
    }

    override fun onPause() {
        super.onPause()
        binding.mapView.onPause()
    }

    private fun getBottomSheetBehavior(): BottomSheetBehavior<*>? {
        val bottomSheetDialog = dialog as? BottomSheetDialog ?: return null
        val bottomSheet = bottomSheetDialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet) ?: return null
        return BottomSheetBehavior.from(bottomSheet)
    }

    private fun hasTypedSomething(): Boolean {
        val binding = _binding ?: return false
        val title = binding.etTitle.text?.toString()?.trim()
        val note = binding.etNote.text?.toString()?.trim()
        return !title.isNullOrEmpty() || !note.isNullOrEmpty() || photoUri != null || binding.toggleGroupType.checkedButtonId != View.NO_ID
    }

    private fun confirmDiscardOrDismiss() {
        if (isDiscardConfirmed) {
            dismiss()
            return
        }
        if (hasTypedSomething()) {
            MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.add_spot_dialog_discard_title)
                .setNegativeButton(R.string.keep_editing) { dialog, _ ->
                    dialog.dismiss()
                }
                .setPositiveButton(R.string.discard) { dialog, _ ->
                    dialog.dismiss()
                    isDiscardConfirmed = true
                    dismiss()
                }
                .show()
        } else {
            dismiss()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        locationCancellationTokenSource?.cancel()
        locationCancellationTokenSource = null
        suggestionsJob?.cancel()
        suggestionsJob = null
        binding.mapView.onDestroy()
        googleMap = null
        _binding = null
    }

    companion object {
        private const val ARG_LAT = "lat"
        private const val ARG_LNG = "lng"
        private const val ARG_REQUEST_KEY = "request_key"
        private const val ARG_EDIT_SPOT_ID = "edit_spot_id"
        private const val ARG_EDIT_SPOT_TITLE = "edit_spot_title"
        private const val ARG_EDIT_SPOT_TYPE = "edit_spot_type"
        private const val ARG_EDIT_SPOT_NOTE = "edit_spot_note"
        private const val ARG_EDIT_SPOT_PHOTO_URL = "edit_spot_photo_url"
        private const val ARG_EDIT_SPOT_TIME = "edit_spot_time"

        fun newInstance(lat: Double, lng: Double): AddSpotSheet {
            return AddSpotSheet().apply {
                arguments = Bundle().apply {
                    putDouble(ARG_LAT, lat)
                    putDouble(ARG_LNG, lng)
                }
            }
        }

        fun newInstanceForEdit(
            lat: Double,
            lng: Double,
            spot: Spot? = null,
            requestKey: String = "add_spot_result",
            spotTime: Long? = null
        ): AddSpotSheet {
            return AddSpotSheet().apply {
                arguments = Bundle().apply {
                    putDouble(ARG_LAT, lat)
                    putDouble(ARG_LNG, lng)
                    putString(ARG_REQUEST_KEY, requestKey)
                    spot?.let {
                        putString(ARG_EDIT_SPOT_ID, it.id)
                        putString(ARG_EDIT_SPOT_TITLE, it.title)
                        it.type?.name?.let { t -> putString(ARG_EDIT_SPOT_TYPE, t) }
                        it.note?.let { n -> putString(ARG_EDIT_SPOT_NOTE, n) }
                        it.photoUrl?.let { p -> putString(ARG_EDIT_SPOT_PHOTO_URL, p) }
                        putLong(ARG_EDIT_SPOT_TIME, it.time)
                    }
                    if (spot == null && spotTime != null) {
                        putLong(ARG_EDIT_SPOT_TIME, spotTime)
                    }
                }
            }
        }
    }

    override fun onLowMemory() {
        super.onLowMemory()
        binding.mapView.onLowMemory()
    }
}
