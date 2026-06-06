package com.tdpham.sentryhub.ui

import android.graphics.BitmapFactory
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.tdpham.sentryhub.R
import com.tdpham.sentryhub.util.AnalyticsHelper
import java.io.File

class GalleryActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_gallery)

        AnalyticsHelper.logScreenView("Intruder Gallery", "GalleryActivity")

        val recyclerView = findViewById<RecyclerView>(R.id.galleryRecyclerView)
        recyclerView.layoutManager = GridLayoutManager(this, 2)

        val files = getExternalFilesDir(null)?.listFiles { file ->
            file.extension == "jpg"
        }?.sortedByDescending { it.lastModified() } ?: emptyList()

        recyclerView.adapter = GalleryAdapter(files)
    }

    class GalleryAdapter(private val files: List<File>) :
        RecyclerView.Adapter<GalleryAdapter.ViewHolder>() {

        class ViewHolder(view: View) : RecyclerView.ViewHolder(view) {
            val image: ImageView = view.findViewById(R.id.intruderImage)
            val timestamp: TextView = view.findViewById(R.id.intruderTimestamp)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
            val view = LayoutInflater.from(parent.context)
                .inflate(R.layout.item_gallery, parent, false)
            return ViewHolder(view)
        }

        override fun onBindViewHolder(holder: ViewHolder, position: Int) {
            val file = files[position]
            val bitmap = BitmapFactory.decodeFile(file.absolutePath)
            holder.image.setImageBitmap(bitmap)
            holder.timestamp.text = file.nameWithoutExtension.replace("-", ":")
        }

        override fun getItemCount() = files.size
    }
}
