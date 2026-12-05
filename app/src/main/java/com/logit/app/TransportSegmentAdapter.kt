package com.logit.app

import android.content.Context
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textfield.TextInputLayout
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
    private val modes = availableModes.map { TransportStyle.labelForMode(context, it) }

    fun updateData(newSegments: List<Segment>) {
        segments = newSegments
        notifyDataSetChanged()
    }

    class ViewHolder(val container: LinearLayout, val colorDot: View, val tvDistance: TextView, val autoComplete: MaterialAutoCompleteTextView, val btnMerge: Button) : RecyclerView.ViewHolder(container)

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

        // Dropdown / MaterialAutoCompleteTextView inside TextInputLayout
        val textInputLayout = TextInputLayout(context, null, com.google.android.material.R.attr.textInputStyle).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = (8 * density).toInt()
            }
            boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
            boxStrokeColor = ContextCompat.getColor(context, R.color.navy)
            setBoxCornerRadii(8f * density, 8f * density, 8f * density, 8f * density)
            endIconMode = TextInputLayout.END_ICON_DROPDOWN_MENU
        }

        val autoComplete = MaterialAutoCompleteTextView(context).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            setTextAppearance(R.style.TextAppearance_Logit_Body)
            isFocusable = false
            isClickable = true
            setOnClickListener { showDropDown() }
        }
        textInputLayout.addView(autoComplete)
        root.addView(textInputLayout)

        // Merge button
        val btnMerge = Button(context, null, com.google.android.material.R.attr.borderlessButtonStyle).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT)
            text = context.getString(R.string.merge)
            setTextAppearance(R.style.TextAppearance_Logit_Note)
            setTextColor(ContextCompat.getColor(context, R.color.navy_muted))
        }
        root.addView(btnMerge)

        return ViewHolder(root, colorDot, tvDistance, autoComplete, btnMerge)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val segment = segments[position]
        val dist = segmentLength(segment, routePoints)
        holder.tvDistance.text = Format.distance(dist)

        val colorRes = TransportStyle.colorResForMode(segment.mode)
        val color = ContextCompat.getColor(context, colorRes)
        (holder.colorDot.background as? GradientDrawable)?.setColor(color)

        val modeStr = modeToString(segment.mode)
        holder.autoComplete.setText(modeStr, false)

        val adapter = ArrayAdapter(context, android.R.layout.simple_dropdown_item_1line, modes)
        holder.autoComplete.setAdapter(adapter)

        holder.autoComplete.setOnItemClickListener { _, _, _, _ ->
            val selectedStr = holder.autoComplete.text.toString()
            val newMode = stringToMode(selectedStr)
            if (newMode != segment.mode) {
                onModeChanged(position, newMode)
            }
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

    private fun modeToString(mode: TransportMode): String {
        return TransportStyle.labelForMode(context, mode)
    }

    private fun stringToMode(str: String): TransportMode {
        return availableModes.firstOrNull { TransportStyle.labelForMode(context, it) == str } ?: TransportMode.WALK
    }
}
