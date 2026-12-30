package com.liteclass.app

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class CourseAdapter(
    private var items: List<Course>,
    private val onClick: (Course) -> Unit
) : RecyclerView.Adapter<CourseAdapter.VH>() {

    class VH(view: View) : RecyclerView.ViewHolder(view) {
        val colorBar: View = view.findViewById(R.id.view_color)
        val tvName: TextView = view.findViewById(R.id.tv_course_name)
        val tvMeta: TextView = view.findViewById(R.id.tv_course_meta)
    }

    fun submit(newItems: List<Course>) {
        items = newItems
        notifyDataSetChanged()
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_course, parent, false)
        return VH(v)
    }

    override fun getItemCount(): Int = items.size

    override fun onBindViewHolder(holder: VH, position: Int) {
        val c = items[position]
        holder.tvName.text = c.name
        val meta = buildString {
            append("${c.dayLabel()}  ·  ${c.startTime} - ${c.endTime}")
            if (c.room.isNotBlank()) append("  ·  ${c.room}")
        }
        holder.tvMeta.text = meta
        try {
            holder.colorBar.setBackgroundColor(Color.parseColor(c.colorHex))
        } catch (_: Exception) {
            holder.colorBar.setBackgroundColor(Color.parseColor("#5B9DFF"))
        }
        holder.itemView.setOnClickListener { onClick(c) }
    }
}
