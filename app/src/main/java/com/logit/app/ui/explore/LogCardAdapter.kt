package com.logit.app.ui.explore

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.logit.app.data.model.LogEntry
import com.logit.app.databinding.ItemLogCardBinding
import com.logit.app.util.Format

class LogCardAdapter(
    var lesserKnownIds: Set<String>,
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

            val initials = log.authorName.split(" ")
                .mapNotNull { it.firstOrNull()?.toString() }
                .take(2)
                .joinToString("")
                .uppercase()
            binding.avatar.text = initials

            binding.author.text = log.authorName
            binding.area.text = log.area
            binding.area.visibility = if (log.area.isEmpty()) View.GONE else View.VISIBLE

            binding.title.text = log.title
            binding.caption.text = log.caption
            binding.caption.visibility = if (log.caption.isEmpty()) View.GONE else View.VISIBLE

            binding.lesserKnownLabel.visibility = if (log.id in lesserKnownIds) View.VISIBLE else View.GONE

            // Distance stat
            binding.statDistance.label.text = "Distance"
            binding.statDistance.value.text = Format.distance(log.distanceMeters)

            // Time stat (duration)
            binding.statTime.label.text = "Time"
            binding.statTime.value.text = Format.duration(log.durationMillis)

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
