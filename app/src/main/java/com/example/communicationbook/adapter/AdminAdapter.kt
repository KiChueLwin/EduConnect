
package com.example.communicationbook.adapter

import android.content.Intent
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.communicationbook.AdminDetailsActivity
import com.example.communicationbook.R
import com.example.communicationbook.databinding.ItemAdminBinding
import com.example.communicationbook.network.Admin

class AdminAdapter(private val admins: List<Admin>) : RecyclerView.Adapter<AdminAdapter.AdminViewHolder>() {



    // Make sure the binding type matches
    inner class AdminViewHolder(val binding: ItemAdminBinding) : RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): AdminViewHolder {
        // Inflate your list item layout here
        val binding = ItemAdminBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return AdminViewHolder(binding)
    }

    override fun onBindViewHolder(holder: AdminViewHolder, position: Int) {
        val admin = admins[position]
        holder.binding.apply {

            tvAdminName.text = admin.name
            tvAdminGmail.text = admin.gmail

            // Load profile image using Glide for the list item's ImageView
            admin.profileUrl?.let { url ->
                if (url.isNotEmpty()) {
                    Glide.with(ivAdminProfile.context)
                        .load(url)
                        .placeholder(R.drawable.default_profile_icon)
                        .error(R.drawable.default_profile_icon)
                        .into(ivAdminProfile) // Use ivAdminProfile from ItemAdminBinding
                } else {
                    ivAdminProfile.setImageResource(R.drawable.default_profile_icon)
                }
            } ?: ivAdminProfile.setImageResource(R.drawable.default_profile_icon)

            // Set click listener for the item
            root.setOnClickListener {
                val intent = Intent(it.context, AdminDetailsActivity::class.java).apply {
                    putExtra("ADMIN_ID", admin.id) // Pass the adminID
                }
                it.context.startActivity(intent)
            }
        }
    }

    override fun getItemCount(): Int = admins.size
}