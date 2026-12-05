package com.logit.app.ui.explore

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.logit.app.R
import com.logit.app.data.model.LogEntry
import com.logit.app.databinding.ItemLogCardBinding
import com.logit.app.ui.common.CardMap
import com.logit.app.ui.common.MapStyle
import com.logit.app.ui.common.TransportStyle
import com.logit.app.util.Format
import com.logit.app.util.Tags
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

class LogCardAdapter(
    var lesserKnownIds: Set<String>,
    var savedLogIds: Set<String>,
    private val onSave: (LogEntry) -> Unit,
    private val onShare: (LogEntry) -> Unit,
    private val onItemClick: (LogEntry) -> Unit,
    private val onAuthorClick: (LogEntry) -> Unit
) : ListAdapter<LogEntry, RecyclerView.ViewHolder>(DiffCallback()) {

    var showVisibility: Boolean = false
    var showFooter: Boolean = false

    class DiffCallback : DiffUtil.ItemCallback<LogEntry>() {
        override fun areItemsTheSame(oldItem: LogEntry, newItem: LogEntry): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: LogEntry, newItem: LogEntry): Boolean {
            return oldItem == newItem
        }
    }

    inner class LogCardViewHolder(val binding: ItemLogCardBinding) : RecyclerView.ViewHolder(binding.root) {
        private var googleMap: GoogleMap? = null
        private var pendingLog: LogEntry? = null
        private var currentLogId: String? = null
        private var bindJob: Job? = null

        init {
            binding.mapView.onCreate(null)
            binding.mapView.getMapAsync { map ->
                map.uiSettings.isMapToolbarEnabled = false
                googleMap = map
                map.setOnMapClickListener {
                    pendingLog?.let { onItemClick(it) }
                }
                pendingLog?.let { log ->
                    renderMap(log)
                }
            }
            binding.mapOverlay.setOnClickListener {
                pendingLog?.let { onItemClick(it) }
            }
            binding.cardMap.setOnClickListener {
                pendingLog?.let { onItemClick(it) }
            }
        }

        fun bind(log: LogEntry) {
            bindJob?.cancel()
            pendingLog = log
            currentLogId = log.id

            binding.root.setOnClickListener {
                onItemClick(log)
            }

            binding.layoutAuthor.setOnClickListener {
                onAuthorClick(log)
            }

            val map = googleMap
            if (map != null) {
                renderMap(log)
            }

            val initials = log.authorName.split(" ")
                .mapNotNull { it.firstOrNull()?.toString() }
                .take(2)
                .joinToString("")
                .uppercase()
            binding.avatar.text = initials

            binding.author.text = log.authorName
            val visibilityStr = Format.visibility(binding.root.context, log.visibility)
            binding.area.text = if (showVisibility) {
                if (log.area.isNotEmpty()) binding.root.context.getString(R.string.log_card_area_visibility, log.area, visibilityStr) else visibilityStr
            } else {
                log.area
            }
            binding.area.visibility = if (showVisibility || log.area.isNotEmpty()) View.VISIBLE else View.GONE

            binding.title.text = log.title
            binding.caption.text = log.caption
            binding.caption.visibility = if (log.caption.isEmpty()) View.GONE else View.VISIBLE

            binding.lesserKnownLabel.visibility = if (!showVisibility && log.id in lesserKnownIds) View.VISIBLE else View.GONE

            // Distance stat
            binding.statDistance.label.text = binding.root.context.getString(R.string.stat_distance)
            binding.statDistance.value.text = Format.distance(log.distanceMeters)

            // Time stat (duration)
            binding.statTime.label.text = binding.root.context.getString(R.string.stat_time)
            binding.statTime.value.text = Format.duration(binding.root.context, log.durationMillis)

            // Spots stat
            binding.statSpots.label.text = binding.root.context.getString(R.string.stat_spots)
            binding.statSpots.value.text = binding.root.context.getString(R.string.stat_count_format, log.spots.size)

            // Tags
            val context = binding.root.context
            binding.tags.text = log.tags.joinToString(" ") { tag ->
                val displayLabel = Tags.getDisplayLabel(context, tag)
                context.getString(R.string.explore_tag_format, displayLabel)
            }
            binding.tags.visibility = if (log.tags.isEmpty()) View.GONE else View.VISIBLE

            // Share
            binding.share.setOnClickListener {
                onShare(log)
            }

            // Save
            val currentUserId = com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid ?: com.logit.app.data.sample.SampleUsers.ME.id
            val isMine = log.authorId == currentUserId || log.authorId == com.logit.app.data.sample.SampleUsers.ME.id
            if (isMine) {
                binding.save.visibility = View.GONE
            } else {
                binding.save.visibility = View.VISIBLE
                val isSaved = log.id in savedLogIds
                binding.save.text = if (isSaved) binding.root.context.getString(R.string.saved) else binding.root.context.getString(R.string.save)
                binding.save.setIconResource(if (isSaved) R.drawable.ic_save_filled else R.drawable.ic_save)
                binding.save.setOnClickListener {
                    onSave(log)
                }
            }
        }

        private fun renderMap(log: LogEntry) {
            val map = googleMap ?: return
            val context = binding.root.context
            val logId = log.id

            map.clear()
            map.uiSettings.isMapToolbarEnabled = false

            if (log.route.isNotEmpty()) {
                TransportStyle.addRoutePolylines(context, map, log)
            }

            val markerMap = mutableMapOf<Int, Marker>()
            log.spots.forEachIndexed { index, spot ->
                val number = index + 1
                val marker = map.addMarker(
                    MarkerOptions()
                        .position(LatLng(spot.location.lat, spot.location.lng))
                        .icon(MapStyle.spotPin(context, number))
                        .anchor(0.5f, 0.5f)
                )
                if (marker != null) {
                    markerMap[index] = marker
                }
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
                val logId = log.id
                binding.mapView.post {
                    if (currentLogId == logId && googleMap == map) {
                        val density = context.resources.displayMetrics.density
                        val mapViewWidth = binding.mapView.width
                        val mapViewHeight = binding.mapView.height
                        val widthDp = if (mapViewWidth > 0 && density > 0f) {
                            mapViewWidth / density
                        } else {
                            val screenWidth = context.resources.displayMetrics.widthPixels
                            val recyclerView = binding.root.parent as? RecyclerView
                            val rvPadding = recyclerView?.let { it.paddingStart + it.paddingEnd } ?: 0
                            val cardMapMargin = (32 * density).toInt()
                            val computedWidthPx = screenWidth - rvPadding - cardMapMargin
                            if (density > 0f) computedWidthPx / density else computedWidthPx.toFloat()
                        }
                        val heightDp = if (mapViewHeight > 0 && density > 0f) {
                            mapViewHeight / density
                        } else {
                            180f
                        }
                        val mapWidthDp = widthDp - 24f
                        val mapHeightDp = heightDp - 24f

                        val bounds = builder.build()
                        val south = bounds.southwest.latitude
                        val west = bounds.southwest.longitude
                        val north = bounds.northeast.latitude
                        val east = bounds.northeast.longitude

                        val zoom = CardMap.fitZoom(south, west, north, east, mapWidthDp, mapHeightDp)
                        val center = LatLng((north + south) / 2.0, (east + west) / 2.0)
                        try {
                            map.moveCamera(CameraUpdateFactory.newLatLngZoom(center, zoom))
                        } catch (_: Exception) {}
                    }
                }
            }

            val spotsWithPhotos = log.spots.mapIndexedNotNull { index, spot ->
                if (!spot.photoUrl.isNullOrEmpty()) index to spot else null
            }

            if (spotsWithPhotos.isNotEmpty()) {
                val lifecycleOwner = (context as? LifecycleOwner)
                bindJob = lifecycleOwner?.lifecycleScope?.launch {
                    for ((index, spot) in spotsWithPhotos) {
                        val number = index + 1
                        val photoUrl = spot.photoUrl ?: continue
                        val bitmap = CardMap.loadBitmapWithCoil(context, photoUrl, 32f)
                        if (currentLogId == logId && googleMap == map) {
                            val marker = markerMap[index]
                            if (marker != null) {
                                if (bitmap != null) {
                                    marker.setIcon(CardMap.photoPin(context, bitmap, number))
                                } else {
                                    marker.setIcon(MapStyle.spotPin(context, number))
                                }
                            }
                        }
                    }
                }
            }
        }

        fun onRecycled() {
            bindJob?.cancel()
            bindJob = null
            pendingLog = null
            currentLogId = null
            googleMap?.clear()
        }
    }

    class FooterViewHolder(textView: TextView) : RecyclerView.ViewHolder(textView)

    override fun getItemViewType(position: Int): Int {
        return if (showFooter && position == super.getItemCount()) VIEW_TYPE_FOOTER else VIEW_TYPE_CARD
    }

    override fun getItemCount(): Int {
        val count = super.getItemCount()
        return if (showFooter && count > 0) count + 1 else count
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): RecyclerView.ViewHolder {
        return if (viewType == VIEW_TYPE_FOOTER) {
            val textView = TextView(parent.context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
                gravity = android.view.Gravity.CENTER
                val pad = (28 * parent.context.resources.displayMetrics.density).toInt()
                setPadding(pad, pad, pad, pad)
                setTextAppearance(R.style.TextAppearance_Logit_Note)
                text = context.getString(R.string.log_card_footer_caught_up)
            }
            FooterViewHolder(textView)
        } else {
            val binding = ItemLogCardBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            LogCardViewHolder(binding)
        }
    }

    override fun onBindViewHolder(holder: RecyclerView.ViewHolder, position: Int) {
        if (getItemViewType(position) == VIEW_TYPE_FOOTER) {
            // Footer
        } else {
            val item = getItem(position)
            (holder as LogCardViewHolder).bind(item)
        }
    }

    override fun onViewRecycled(holder: RecyclerView.ViewHolder) {
        super.onViewRecycled(holder)
        if (holder is LogCardViewHolder) {
            holder.onRecycled()
        }
    }

    companion object {
        private const val VIEW_TYPE_CARD = 0
        private const val VIEW_TYPE_FOOTER = 1
    }
}
