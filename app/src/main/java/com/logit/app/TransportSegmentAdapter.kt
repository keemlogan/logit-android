package com.logit.app

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.widget.PopupMenu
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.logit.app.data.model.GeoPoint
import com.logit.app.data.model.Segment
import com.logit.app.data.model.TransportMode
import com.logit.app.ui.common.TransportStyle
import com.logit.app.util.Format
import com.logit.app.util.segmentLength

class TransportSegmentAdapter(
    private val context: Context,
    private var segments: List<Segment>,
    private val routePoints: List<GeoPoint>,
    private val onModeChanged: (Int, TransportMode) -> Unit,
    private val onMerge: (Int) -> Unit
) : RecyclerView.Adapter<TransportSegmentAdapter.ViewHolder>() {

    private val availableModes = listOf(
        TransportMode.WALK,
        TransportMode.BIKE,
        TransportMode.VEHICLE,
        TransportMode.CAR,
        TransportMode.BUS,
        TransportMode.SUBWAY,
        TransportMode.TRAIN,
        TransportMode.BOAT,
        TransportMode.PLANE
    )

    fun updateData(newSegments: List<Segment>) {
        segments = newSegments
        notifyDataSetChanged()
    }

    class ViewHolder(
        val container: LinearLayout,
        val colorDot: View,
        val tvDistance: TextView,
        val modeRow: LinearLayout,
        val tvMode: TextView,
        val btnMerge: Button
    ) : RecyclerView.ViewHolder(container)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val density = context.resources.displayMetrics.density
        val root = LinearLayout(context).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, (8 * density).toInt(), 0, (8 * density).toInt())
        }

        // Color dot
        val colorDot = View(context).apply {
            layoutParams = LinearLayout.LayoutParams((16 * density).toInt(), (16 * density).toInt()).apply {
                marginEnd = (12 * density).toInt()
            }
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.GRAY)
            }
        }
        root.addView(colorDot)

        // Distance
        val tvDistance = TextView(context).apply {
            layoutParams = LinearLayout.LayoutParams((72 * density).toInt(), ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                marginEnd = (12 * density).toInt()
            }
            setTextAppearance(R.style.TextAppearance_Logit_Body)
        }
        root.addView(tvDistance)

        // Mode row (clickable outlined box with label and arrow)
        val modeRow = LinearLayout(context).apply {
            layoutParams = LinearLayout.LayoutParams(0, (44 * density).toInt(), 1f).apply {
                marginEnd = (8 * density).toInt()
            }
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding((12 * density).toInt(), 0, (12 * density).toInt(), 0)
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                setColor(ContextCompat.getColor(context, R.color.white))
                setStroke((1 * density).toInt(), ContextCompat.getColor(context, R.color.navy))
                cornerRadius = 8f * density
            }
            isClickable = true
            isFocusable = true
        }

        val tvMode = TextView(context).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            setTextAppearance(R.style.TextAppearance_Logit_Body)
            setTextColor(ContextCompat.getColor(context, R.color.navy))
        }
        modeRow.addView(tvMode)

        val ivArrow = ImageView(context).apply {
            layoutParams = LinearLayout.LayoutParams((16 * density).toInt(), (16 * density).toInt()).apply {
                marginStart = (4 * density).toInt()
            }
            setImageResource(R.drawable.ic_chev)
            rotation = 90f
            setColorFilter(ContextCompat.getColor(context, R.color.navy))
        }
        modeRow.addView(ivArrow)

        root.addView(modeRow)

        // Merge button
        val btnMerge = Button(context, null, com.google.android.material.R.attr.borderlessButtonStyle).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            text = context.getString(R.string.transport_merge_up)
            contentDescription = context.getString(R.string.transport_merge_up_desc)
            setTextAppearance(R.style.TextAppearance_Logit_Note)
            setTextColor(ContextCompat.getColor(context, R.color.navy_muted))
        }
        root.addView(btnMerge)

        return ViewHolder(root, colorDot, tvDistance, modeRow, tvMode, btnMerge)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val segment = segments[position]
        val dist = segmentLength(segment, routePoints)
        holder.tvDistance.text = Format.distance(dist)

        val colorRes = TransportStyle.colorResForMode(segment.mode)
        val color = ContextCompat.getColor(context, colorRes)
        (holder.colorDot.background as? GradientDrawable)?.setColor(color)

        holder.tvMode.text = TransportStyle.labelForMode(context, segment.mode)

        holder.modeRow.setOnClickListener {
            val popup = PopupMenu(context, holder.modeRow)
            availableModes.forEachIndexed { index, mode ->
                val label = TransportStyle.labelForMode(context, mode)
                popup.menu.add(0, index, index, label)
            }
            popup.setOnMenuItemClickListener { menuItem ->
                val selectedIndex = menuItem.itemId
                if (selectedIndex in availableModes.indices) {
                    val selectedMode = availableModes[selectedIndex]
                    if (selectedMode != segment.mode) {
                        onModeChanged(position, selectedMode)
                    }
                }
                true
            }
            popup.show()
        }

        if (position == 0) {
            holder.btnMerge.visibility = View.GONE
        } else {
            holder.btnMerge.visibility = View.VISIBLE
            holder.btnMerge.setOnClickListener {
                onMerge(position)
            }
        }
    }

    override fun getItemCount(): Int = segments.size
}
