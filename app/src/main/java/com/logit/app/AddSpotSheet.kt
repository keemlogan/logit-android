package com.logit.app

import android.app.Dialog
import android.content.res.ColorStateList
import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.widget.doAfterTextChanged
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
import com.logit.app.ui.common.MapStyle

class AddSpotSheet : BottomSheetDialogFragment() {

    private var _binding: SheetAddSpotBinding? = null
    private val binding get() = _binding!!

    private var googleMap: GoogleMap? = null
    private var marker: Marker? = null
    private var currentGeoPoint: GeoPoint = LogSession.recording.value?.points?.lastOrNull()
        ?: GeoPoint(37.6254, 127.0731)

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
                    note = note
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

        binding.toggleGroupType.addOnButtonCheckedListener { _, checkedId, _ ->
            val buttons = listOf(binding.btnEat, binding.btnCafe, binding.btnDo, binding.btnSpot)
            val whiteColor = ContextCompat.getColor(requireContext(), R.color.white)
            val transparentColor = Color.TRANSPARENT
            val navyColor = ContextCompat.getColor(requireContext(), R.color.navy)
            val mutedColor = ContextCompat.getColor(requireContext(), R.color.navy_muted)

            for (btn in buttons) {
                if (btn.id == checkedId) {
                    ViewCompat.setBackgroundTintList(btn, ColorStateList.valueOf(whiteColor))
                    btn.setTextColor(navyColor)
                    btn.elevation = 2f
                } else {
                    ViewCompat.setBackgroundTintList(btn, ColorStateList.valueOf(transparentColor))
                    btn.setTextColor(mutedColor)
                    btn.elevation = 0f
                }
            }
        }

        binding.mapView.onCreate(savedInstanceState)
        binding.mapView.getMapAsync { map ->
            googleMap = map
            map.uiSettings.isMapToolbarEnabled = false
            map.uiSettings.isZoomControlsEnabled = false

            val latLng = LatLng(currentGeoPoint.lat, currentGeoPoint.lng)
            marker = map.addMarker(
                MarkerOptions()
                    .position(latLng)
                    .icon(MapStyle.meDot(requireContext()))
                    .anchor(0.5f, 0.5f)
                    .draggable(true)
            )
            map.moveCamera(CameraUpdateFactory.newLatLngZoom(latLng, 16f))

            map.setOnMarkerDragListener(object : GoogleMap.OnMarkerDragListener {
                override fun onMarkerDragStart(m: Marker) {}
                override fun onMarkerDrag(m: Marker) {}
                override fun onMarkerDragEnd(m: Marker) {
                    currentGeoPoint = GeoPoint(m.position.latitude, m.position.longitude)
                    binding.tvLocationHint.text = "Moved by hand. The spot is pinned here."
                }
            })
        }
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
