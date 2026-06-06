package com.tdpham.sentryhub.ui

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.tdpham.sentryhub.R
import com.tdpham.sentryhub.model.AppInfo

class AppAdapter(
    private var apps: List<AppInfo>,
    private val onLockChanged: (AppInfo, Boolean) -> Unit,
) : RecyclerView.Adapter<AppAdapter.ViewHolder>() {

    class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val icon: ImageView = view.findViewById(R.id.appIcon)
        val name: TextView = view.findViewById(R.id.appName)
        val checkBox: CheckBox = view.findViewById(R.id.appCheckBox)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_app, parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        val app = apps[position]
        holder.name.text = app.name
        holder.icon.setImageDrawable(app.icon)
        holder.checkBox.isChecked = app.isLocked

        holder.itemView.setOnClickListener {
            val newState = !app.isLocked
            app.isLocked = newState
            holder.checkBox.isChecked = newState
            onLockChanged(app, newState)
        }
    }

    override fun getItemCount() = apps.size

    fun updateData(newApps: List<AppInfo>) {
        apps = newApps
        notifyDataSetChanged()
    }
}
