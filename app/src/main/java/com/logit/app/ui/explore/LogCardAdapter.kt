package com.logit.app.ui.explore

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.logit.app.R
import com.logit.app.data.model.LogEntry
import com.logit.app.databinding.ItemLogCardBinding
import com.logit.app.util.Format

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
        fun bind(log: LogEntry) {
            binding.root.setOnClickListener {
                onItemClick(log)
            }

            binding.layoutAuthor.setOnClickListener {
                onAuthorClick(log)
            }

            binding.routePreview.setRoute(log.route, log.spots.map { it.location })

            val initials = log.authorName.split(" ")
                .mapNotNull { it.firstOrNull()?.toString() }
                .take(2)
                .joinToString("")
                .uppercase()
            binding.avatar.text = initials

            binding.author.text = log.authorName
            val visibilityStr = Format.visibility(log.visibility)
            binding.area.text = if (showVisibility) {
                if (log.area.isNotEmpty()) "${log.area} · $visibilityStr" else visibilityStr
            } else {
                log.area
            }
            binding.area.visibility = if (showVisibility || log.area.isNotEmpty()) View.VISIBLE else View.GONE

            binding.title.text = log.title
            binding.caption.text = log.caption
            binding.caption.visibility = if (log.caption.isEmpty()) View.GONE else View.VISIBLE

            binding.lesserKnownLabel.visibility = if (!showVisibility && log.id in lesserKnownIds) View.VISIBLE else View.GONE

            // Distance stat
            binding.statDistance.label.text = "Distance"
            binding.statDistance.value.text = Format.distance(log.distanceMeters)

            // Time stat (duration)
            binding.statTime.label.text = "Time"
            binding.statTime.value.text = Format.duration(log.durationMillis)

            // Spots stat
            binding.statSpots.label.text = "Spots"
            binding.statSpots.value.text = log.spots.size.toString()

            // Tags
            binding.tags.text = log.tags.joinToString(" ") { "#$it" }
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
                text = "You're all caught up."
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

    companion object {
        private const val VIEW_TYPE_CARD = 0
        private const val VIEW_TYPE_FOOTER = 1
    }
}
