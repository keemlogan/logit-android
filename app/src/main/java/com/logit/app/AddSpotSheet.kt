package com.logit.app

import android.app.Dialog
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Parcelable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.lifecycleScope
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.material.bottomsheet.BottomSheetDialog
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.logit.app.data.model.GeoPoint
import com.logit.app.data.model.Spot
import com.logit.app.data.model.SpotType
import com.logit.app.databinding.SheetAddSpotBinding
import com.logit.app.log.LogSession
import com.logit.app.log.NearbyNames
import com.logit.app.log.SpotSuggestion
import com.logit.app.ui.common.MapStyle
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class AddSpotSheet : BottomSheetDialogFragment() {

    private var _binding: SheetAddSpotBinding? = null
    private val binding get() = _binding!!

    private var googleMap: GoogleMap? = null
    private var marker: Marker? = null
    private var currentGeoPoint: GeoPoint = LogSession.recording.value?.points?.lastOrNull()
        ?: GeoPoint(37.6254, 127.0731)

    private var photoUri: Uri? = null
    private var pendingCameraUri: Uri? = null

    private val pickMedia = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            photoUri = uri
            updatePhotoUI()
        }
    }

    private val takePicture = registerForActivityResult(ActivityResultContracts.TakePicture()) { success ->
        if (success && pendingCameraUri != null) {
            photoUri = pendingCameraUri
            updatePhotoUI()
        }
    }

    override fun onCreateDialog(savedInstanceState: Bundle?): Dialog {
        val dialog = super.onCreateDialog(savedInstanceState)
        dialog.setOnShowListener { dialogInterface ->
            val bottomSheetDialog = dialogInterface as BottomSheetDialog
            val bottomSheet = bottomSheetDialog.findViewById<View>(com.google.android.material.R.id.design_bottom_sheet)
            bottomSheet?.background = ContextCompat.getDrawable(requireContext(), R.drawable.bg_panel)
        }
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

        savedInstanceState?.let { bundle ->
            photoUri = bundle.getParcelableCompat("photo_uri")
            pendingCameraUri = bundle.getParcelableCompat("pending_camera_uri")
        }

        binding.btnCancel.setOnClickListener {
            dismiss()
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
                val spot = Spot(
                    title = title,
                    location = currentGeoPoint,
                    type = spotType,
                    note = note,
                    photoUrl = photoUri?.toString()
                )
                LogSession.addSpot(spot)
                dismiss()
            }
        }

        binding.btnAdd.isEnabled = false
        binding.btnAdd.setTextColor(ContextCompat.getColor(requireContext(), R.color.navy_hint))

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
            val photosDir = File(requireContext().cacheDir, "photos").apply { mkdirs() }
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
            marker = map.addMarker(
                MarkerOptions()
                    .position(latLng)
                    .icon(MapStyle.draggablePin(requireContext()))
                    .anchor(0.5f, 26f / 28f)
                    .draggable(true)
            )
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(latLng, 16f))

            map.setOnMarkerDragListener(object : GoogleMap.OnMarkerDragListener {
                override fun onMarkerDragStart(m: Marker) {}
                override fun onMarkerDrag(m: Marker) {}
                override fun onMarkerDragEnd(m: Marker) {
                    currentGeoPoint = GeoPoint(m.position.latitude, m.position.longitude)
                    binding.tvLocationHint.text = "Moved by hand. The spot is pinned here."
                    loadSuggestions()
                }
            })
        }

        loadSuggestions()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putParcelable("photo_uri", photoUri)
        outState.putParcelable("pending_camera_uri", pendingCameraUri)
    }

    private fun updatePhotoUI() {
        val binding = _binding ?: return
        if (photoUri != null) {
            binding.layoutPhotoPreview.visibility = View.VISIBLE
            binding.cardChosenPhoto.visibility = View.VISIBLE
            loadUriIntoImageView(photoUri, binding.ivPhotoPreview)
            loadUriIntoImageView(photoUri, binding.ivChosenPhotoThumb)
        } else {
            binding.layoutPhotoPreview.visibility = View.GONE
            binding.cardChosenPhoto.visibility = View.GONE
            binding.ivPhotoPreview.setImageURI(null)
            binding.ivChosenPhotoThumb.setImageURI(null)
        }
    }

    private fun loadUriIntoImageView(uri: Uri?, imageView: ImageView) {
        if (uri == null) {
            imageView.setImageURI(null)
            return
        }
        val context = context ?: return
        viewLifecycleOwner.lifecycleScope.launch(Dispatchers.IO) {
            try {
                val inputStream = context.contentResolver.openInputStream(uri)
                val bitmap = BitmapFactory.decodeStream(inputStream)
                inputStream?.close()
                withContext(Dispatchers.Main) {
                    if (_binding != null) {
                        imageView.setImageBitmap(bitmap)
                    }
                }
            } catch (_: Exception) {
                withContext(Dispatchers.Main) {
                    try {
                        imageView.setImageURI(uri)
                    } catch (_: Exception) {}
                }
            }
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
        val binding = _binding ?: return
        val chipGroup = binding.chipGroupSuggestions
        chipGroup.removeAllViews()

        val nearbySpots = NearbyNames.getNearbyPinnedSpots(currentGeoPoint)
        val addedTitles = mutableSetOf<String>()

        for (suggestion in nearbySpots) {
            if (addedTitles.add(suggestion.title.lowercase())) {
                addSuggestionChip(suggestion)
            }
        }

        viewLifecycleOwner.lifecycleScope.launch {
            val streetSuggestion = NearbyNames.getStreetNameSuggestion(requireContext(), currentGeoPoint)
            if (streetSuggestion != null && addedTitles.add(streetSuggestion.title.lowercase())) {
                if (_binding != null) {
                    addSuggestionChip(streetSuggestion)
                }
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

    override fun onDestroyView() {
        super.onDestroyView()
        binding.mapView.onDestroy()
        googleMap = null
        marker = null
        _binding = null
    }

    override fun onLowMemory() {
        super.onLowMemory()
        binding.mapView.onLowMemory()
    }
}
