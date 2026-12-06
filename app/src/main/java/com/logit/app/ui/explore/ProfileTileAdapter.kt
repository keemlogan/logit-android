package com.logit.app.ui.explore

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.DiffUtil
import androidx.recyclerview.widget.ListAdapter
import androidx.recyclerview.widget.RecyclerView
import com.logit.app.data.model.LogEntry
import com.logit.app.databinding.ItemProfileTileBinding

class ProfileTileAdapter(
    private val onItemClick: (LogEntry) -> Unit
) : ListAdapter<LogEntry, ProfileTileAdapter.TileViewHolder>(DiffCallback()) {

    class DiffCallback : DiffUtil.ItemCallback<LogEntry>() {
        override fun areItemsTheSame(oldItem: LogEntry, newItem: LogEntry): Boolean {
            return oldItem.id == newItem.id
        }

        override fun areContentsTheSame(oldItem: LogEntry, newItem: LogEntry): Boolean {
            return oldItem == newItem
        }
    }

    inner class TileViewHolder(val binding: ItemProfileTileBinding) : RecyclerView.ViewHolder(binding.root) {
        fun bind(log: LogEntry) {
            binding.routeView.setRoute(log.route, log.spots.map { it.location }, log.segments)
            binding.tvTitle.text = log.title
            binding.routeView.onMapClick = { onItemClick(log) }
            binding.root.setOnClickListener {
                onItemClick(log)
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TileViewHolder {
        val binding = ItemProfileTileBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return TileViewHolder(binding)
    }

    override fun onBindViewHolder(holder: TileViewHolder, position: Int) {
        holder.bind(getItem(position))
    }
}

class GridSpacingItemDecoration(private val spanCount: Int, private val gapPx: Int) : RecyclerView.ItemDecoration() {
    override fun getItemOffsets(outRect: android.graphics.Rect, view: android.view.View, parent: RecyclerView, state: RecyclerView.State) {
        val position = parent.getChildAdapterPosition(view)
        val column = position % spanCount
        outRect.left = column * gapPx / spanCount
        outRect.right = gapPx - (column + 1) * gapPx / spanCount
        outRect.top = if (position >= spanCount) gapPx else 0
        outRect.bottom = 0
    }
}
