package com.example.communicationbook.adapter

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.example.communicationbook.R
// IMPORTANT: This import needs to change if Student class is now in ApiService.kt
import com.example.communicationbook.network.Student // <--- UPDATED IMPORT

// Define an interface for click callbacks
interface StudentActionListener {
    fun onStudentClick(student: Student)
    fun onResetPasswordClick(student: Student)
    fun onChangeStatusClick(student: Student)
}

class StudentAdapter(
    private var students: List<Student>,
    private val listener: StudentActionListener
) : RecyclerView.Adapter<StudentAdapter.StudentViewHolder>() {

    // ViewHolder class to hold the views for each item
    inner class StudentViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
        val profileImage: ImageView = itemView.findViewById(R.id.iv_student_profile)
        val nameTextView: TextView = itemView.findViewById(R.id.tv_student_name)
        val statusTextView: TextView = itemView.findViewById(R.id.tv_student_status)
        val emailTextView: TextView = itemView.findViewById(R.id.tv_student_email)
        val resetButton: Button = itemView.findViewById(R.id.btn_reset_student_password)
        val changeStatusButton: Button = itemView.findViewById(R.id.btn_change_student_status)

        // Initialize click listeners for the item and its buttons
        init {
            itemView.setOnClickListener {
                if (adapterPosition != RecyclerView.NO_POSITION) {
                    listener.onStudentClick(students[adapterPosition])
                }
            }
            resetButton.setOnClickListener {
                if (adapterPosition != RecyclerView.NO_POSITION) {
                    listener.onResetPasswordClick(students[adapterPosition])
                }
            }
            changeStatusButton.setOnClickListener {
                if (adapterPosition != RecyclerView.NO_POSITION) {
                    listener.onChangeStatusClick(students[adapterPosition])
                }
            }
        }
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): StudentViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_student, parent, false)
        return StudentViewHolder(view)
    }

    override fun onBindViewHolder(holder: StudentViewHolder, position: Int) {
        val student = students[position]
        holder.nameTextView.text = student.stName
        holder.emailTextView.text = "Email: ${student.stGmail}" // Prepend "Email: "
        holder.statusTextView.text = "Status: ${student.stStatus}" // Prepend "Status: "

        // Load profile image using Glide
        // If stProfile is null or empty, Glide will automatically load the placeholder
        Glide.with(holder.itemView.context)
            .load(student.stProfile) // This will be the full URL from get_students.php
            .placeholder(R.drawable.ic_image_placeholder) // Default placeholder image
            .error(R.drawable.ic_image_placeholder) // Image to show on error
            .diskCacheStrategy(DiskCacheStrategy.ALL) // Cache image for faster loading
            .into(holder.profileImage)

        // Optionally, adjust button text based on current status (e.g., "Activate" vs "Deactivate")
        // This makes the button context-aware
        when (student.stStatus) {
            "Active" -> holder.changeStatusButton.text = "Deactivate"
            "Inactive" -> holder.changeStatusButton.text = "Activate"
            "Deleted" -> {
                holder.changeStatusButton.text = "Deleted"
                holder.changeStatusButton.isEnabled = false // Disable if already deleted
                holder.resetButton.isEnabled = false // Disable reset for deleted students
            }
            else -> holder.changeStatusButton.text = "Change Status" // Default
        }
    }

    override fun getItemCount(): Int = students.size

    // Function to update the data in the adapter
    fun updateStudents(newStudents: List<Student>) {
        this.students = newStudents
        notifyDataSetChanged() // Notify RecyclerView to re-render
    }
}