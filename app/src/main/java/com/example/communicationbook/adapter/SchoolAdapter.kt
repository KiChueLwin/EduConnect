package com.example.communicationbook.adapter

import android.content.Intent // Import for Intent
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.communicationbook.R
import com.example.communicationbook.SchoolDetailActivity
import com.example.communicationbook.network.School

class SchoolAdapter(private val schools: MutableList<School>) :
    RecyclerView.Adapter<SchoolAdapter.SchoolViewHolder>() {

    // Removed 'var onItemClick: ((School) -> Unit)? = null' because we'll handle navigation directly

    class SchoolViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val tvSchoolName: TextView = itemView.findViewById(R.id.tvSchoolName)
        val tvSchoolId: TextView = itemView.findViewById(R.id.tvSchoolId)
        val imageViewSchoolLogo: ImageView = itemView.findViewById(R.id.imageViewSchoolLogo)
        // No need for cardView if you're not interacting with it directly here,
        // as the click listener is on the entire itemView.
        // If your item_school.xml roots with a CardView, you still don't need its ID here unless you want to change its properties on click.
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): SchoolViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_school, parent, false)
        return SchoolViewHolder(view)
    }

    override fun onBindViewHolder(holder: SchoolViewHolder, position: Int) {
        val school = schools[position]
        holder.tvSchoolName.text = school.name
        holder.tvSchoolId.text = "ID: ${school.id}"

        if (!school.logoUrl.isNullOrEmpty()) {
            Glide.with(holder.itemView.context)
                .load(school.logoUrl)
                .placeholder(R.drawable.ic_image_placeholder)
                .error(R.drawable.ic_image_error)
                .into(holder.imageViewSchoolLogo)
        } else {
            holder.imageViewSchoolLogo.setImageResource(R.drawable.ic_image_placeholder)
        }

        // --- UPDATED CLICK LISTENER ---
        holder.itemView.setOnClickListener {
            val context = holder.itemView.context
            Log.d("SchoolAdapter", "Preparing to send ID: ${school.id}")
            val intent = Intent(context, SchoolDetailActivity::class.java)
            intent.putExtra("school_id", school.id) // Pass the school ID to the detail activity
            Log.d("SchoolAdapter", "Clicked school: ${school.name} (ID: ${school.id})")

            context.startActivity(intent)
        }
        // ------------------------------
    }

    override fun getItemCount(): Int = schools.size

    fun updateSchools(newSchools: List<School>) {
        schools.clear()
        schools.addAll(newSchools)
        notifyDataSetChanged()
    }
}