package com.example.communicationbook.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.communicationbook.R
import com.example.communicationbook.network.Admin // Make sure this import is correct

class AdminAdapter(private val admins: List<Admin>) :
    RecyclerView.Adapter<AdminAdapter.AdminViewHolder>() {

    inner class AdminViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val adminProfile: ImageView = itemView.findViewById(R.id.iv_admin_profile)
        val adminName: TextView = itemView.findViewById(R.id.tv_admin_name)
        val adminGmail: TextView = itemView.findViewById(R.id.tv_admin_gmail)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AdminViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_admin, parent, false)
        return AdminViewHolder(view)
    }

    override fun onBindViewHolder(holder: AdminViewHolder, position: Int) {
        val admin = admins[position]
        holder.adminName.text = admin.name
        holder.adminGmail.text = admin.gmail

        // Load profile image using Glide
        if (!admin.profileUrl.isNullOrEmpty()) {
            Glide.with(holder.itemView.context)
                .load(admin.profileUrl)
                .placeholder(R.drawable.default_profile_icon) // Default icon if image loading fails
                .error(R.drawable.default_profile_icon) // Default icon if image loading fails
                .into(holder.adminProfile)
        } else {
            holder.adminProfile.setImageResource(R.drawable.default_profile_icon)
        }

        // You can add click listeners here if you want to navigate to AdminDetailActivity later
        // holder.itemView.setOnClickListener {
        //     // Handle click: navigate to AdminDetailActivity, passing admin.id
        // }
    }

    override fun getItemCount(): Int = admins.size
}