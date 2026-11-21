package com.logit.app.ui.explore

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.logit.app.data.model.LogEntry
import com.logit.app.databinding.ItemLogCardBinding
import java.util.Locale
import java.util.concurrent.TimeUnit

class LogCardAdapter(
    private val lesserKnownIds: Set<String>,
    private val onClick: (LogEntry) -> Unit
) : ListAdapter<LogEntry, LogCardAdapter.LogCardViewHolder>(DiffCallback()) {

    class DiffCallback : DiffUtil.ItemCallback<LogEntry>() {
        override fun areItemsTheSame(oldItem: LogEntry, newItem: LogEntry): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: LogEntry, newItem: LogEntry): Boolean {
            return oldItem == newItem
        }
    }

    inner class LogCardViewHolder(val binding: ItemLogCardBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(log: LogEntry) {
            binding.routePreview.setRoute(log.route, log.spots.map { it.location })

            binding.author.text = log.authorName
            binding.title.text = log.title
            binding.caption.text = log.caption
            binding.caption.visibility = if (log.caption.isEmpty()) View.GONE else View.VISIBLE

            binding.lesserKnownLabel.visibility = if (log.id in lesserKnownIds) View.VISIBLE else View.GONE

            // Distance stat
            binding.statDistance.label.text = "Distance"
            val distanceKm = log.distanceMeters / 1000.0
            binding.statDistance.value.text = if (distanceKm >= 1.0) {
                String.format(Locale.getDefault(), "%.1f km", distanceKm)
            } else {
                String.format(Locale.getDefault(), "%.0f m", log.distanceMeters)
            }

            // Time stat (duration)
            binding.statTime.label.text = "Time"
            val durationMillis = log.durationMillis
            val hours = TimeUnit.MILLISECONDS.toHours(durationMillis)
            val minutes = TimeUnit.MILLISECONDS.toMinutes(durationMillis) % 60
            binding.statTime.value.text = if (hours > 0) {
                String.format(Locale.getDefault(), "%dh %02dm", hours, minutes)
            } else {
                String.format(Locale.getDefault(), "%d min", minutes.coerceAtLeast(1))
            }

            // Spots stat
            binding.statSpots.label.text = "Spots"
            binding.statSpots.value.text = log.spots.size.toString()

            binding.root.setOnClickListener {
                onClick(log)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): LogCardViewHolder {
        val binding = ItemLogCardBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return LogCardViewHolder(binding)
    }

    override fun onBindViewHolder(holder: LogCardViewHolder, position: Int) {
        val item = getItem(position)
        holder.bind(item)
    }
}
