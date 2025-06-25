package com.example.communicationbook // Adjust package name if you created an 'adapters' subpackage

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.communicationbook.databinding.ItemSocialPostBinding
import com.example.communicationbook.network.FetchedPost

class SocialPostsAdapter(private var posts: List<FetchedPost>) :
    RecyclerView.Adapter<SocialPostsAdapter.PostViewHolder>() {

    fun updatePosts(newPosts: List<FetchedPost>) {
        posts = newPosts
        notifyDataSetChanged() // For simplicity, though DiffUtil would be more efficient for large lists
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PostViewHolder {
        val binding = ItemSocialPostBinding.inflate(
            LayoutInflater.from(parent.context),
            parent,
            false
        )
        return PostViewHolder(binding)
    }

    override fun onBindViewHolder(holder: PostViewHolder, position: Int) {
        val post = posts[position]
        holder.bind(post)
    }

    override fun getItemCount(): Int = posts.size

    inner class PostViewHolder(private val binding: ItemSocialPostBinding) :
        RecyclerView.ViewHolder(binding.root) {

        // Initialize the inner RecyclerView for post details with a mutable list
        private val socialPostDetailAdapter = SocialPostDetailAdapter(mutableListOf()) // Initialize with mutableListOf()
        init {
            binding.rvPostDetails.apply {
                layoutManager = LinearLayoutManager(itemView.context)
                adapter = socialPostDetailAdapter
                isNestedScrollingEnabled = false // Important for smooth scrolling
            }
        }

        fun bind(post: FetchedPost) {
            binding.tvTeacherName.text = post.trName
            binding.tvPostTitle.text = post.postTitle
            binding.tvPostDate.text = "Posted on: ${formatDate(post.postCreated)}" // Format date for display

            // Update the inner RecyclerView's data
            post.details?.let {
                socialPostDetailAdapter.updateDetails(it) // Call update method on inner adapter
            } ?: run {
                socialPostDetailAdapter.updateDetails(emptyList()) // Clear if no details
            }
        }

        private fun formatDate(dateTimeString: String): String {
            // Simple date formatting, can be enhanced with SimpleDateFormat
            // Example input: "2025-06-25 17:25:05"
            // Example output: "June 25, 2025 at 17:25"
            return try {
                val parts = dateTimeString.split(" ")
                if (parts.size == 2) {
                    val dateParts = parts[0].split("-")
                    if (dateParts.size == 3) {
                        val year = dateParts[0]
                        val monthNum = dateParts[1].toInt()
                        val day = dateParts[2]
                        val monthName = when (monthNum) {
                            1 -> "January"
                            2 -> "February"
                            3 -> "March"
                            4 -> "April"
                            5 -> "May"
                            6 -> "June"
                            7 -> "July"
                            8 -> "August"
                            9 -> "September"
                            10 -> "October"
                            11 -> "November"
                            12 -> "December"
                            else -> ""
                        }
                        "$monthName $day, $year at ${parts[1].substring(0, 5)}" // Display time as HH:MM
                    } else {
                        dateTimeString // Return original if date format is unexpected
                    }
                } else {
                    dateTimeString // Return original if format is unexpected
                }
            } catch (e: Exception) {
                // Log error for debugging if date parsing fails
                e.printStackTrace()
                dateTimeString // Return original string in case of error
            }
        }
    }
}
