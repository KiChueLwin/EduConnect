package com.example.communicationbook

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.communicationbook.databinding.ActivityPostCategoryListBinding
import com.example.communicationbook.databinding.ItemPostCategoryBinding
import com.example.communicationbook.network.ApiService
import com.example.communicationbook.network.PostCategory // This will be a new data class, defined below
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException

class PostCategoryListActivity : AppCompatActivity() {

    private lateinit var binding: ActivityPostCategoryListBinding
    private val apiService = ApiService.create()

    private var adminId: String? = null
    private var schoolId: String? = null

    private lateinit var categoryAdapter: PostCategoryAdapter

    companion object {
        private const val TAG = "PostCategoryListActivity"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityPostCategoryListBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Retrieve IDs from intent
        adminId = intent.getStringExtra("admin_id")
        schoolId = intent.getStringExtra("school_id")

        if (adminId == null || schoolId == null) {
            Toast.makeText(this, "Admin ID or School ID not found. Cannot load post categories.", Toast.LENGTH_LONG).show()
            Log.e(TAG, "Admin ID or School ID is null. Finishing activity.")
            finish()
            return
        }

        setupToolbar()
        loadSchoolThemeColor()
        setupRecyclerView()
        loadPostCategories() // Initial load of categories
    }

    override fun onResume() {
        super.onResume()
        // Refresh the list every time the activity comes to the foreground
        // This ensures the list is updated after adding/updating a category (e.g., from dialog)
        loadPostCategories()
    }

    private fun setupToolbar() {
        binding.ivBack.setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }
        binding.tvToolbarTitle.text = "Post Categories"

        // The iv_add_category icon was removed from the XML, so this listener is no longer needed:
        // binding.ivAddCategory.setOnClickListener {
        //     // If you wanted to add a category directly from here, you would implement the dialog again
        //     // For now, adding is handled via the AdminDashboard.
        //     Toast.makeText(this, "Add category functionality is on Admin Dashboard", Toast.LENGTH_SHORT).show()
        // }
    }

    private fun loadSchoolThemeColor() {
        schoolId?.let { id ->
            lifecycleScope.launch(Dispatchers.IO) {
                try {
                    val response = apiService.getSchoolDetailsById(id)
                    withContext(Dispatchers.Main) {
                        if (response.isSuccessful) {
                            val schoolDetailsResponse = response.body()
                            if (schoolDetailsResponse?.status == "success" && schoolDetailsResponse.school != null) {
                                val themeColorHex = schoolDetailsResponse.school.themeColor
                                if (!themeColorHex.isNullOrEmpty()) {
                                    try {
                                        val color = Color.parseColor(themeColorHex)
                                        binding.toolbarContentLayout.setBackgroundColor(color)
                                        window.statusBarColor = color // Set status bar color
                                    } catch (e: IllegalArgumentException) {
                                        Log.e(TAG, "Invalid theme color hex: $themeColorHex", e)
                                        binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@PostCategoryListActivity, R.color.defaultSchoolColor))
                                    }
                                } else {
                                    Log.d(TAG, "Theme color is null or empty for school ID: $id. Using default.")
                                    binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@PostCategoryListActivity, R.color.defaultSchoolColor))
                                }
                            } else {
                                Log.e(TAG, "Failed to get school details for theme: ${schoolDetailsResponse?.message}. Using default color.")
                                binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@PostCategoryListActivity, R.color.defaultSchoolColor))
                            }
                        } else {
                            Log.e(TAG, "API call for school details failed for theme: ${response.code()}. Using default color.")
                            binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@PostCategoryListActivity, R.color.defaultSchoolColor))
                        }
                    }
                } catch (e: IOException) {
                    Log.e(TAG, "Network error fetching school theme color: ${e.message}", e)
                    withContext(Dispatchers.Main) {
                        binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@PostCategoryListActivity, R.color.defaultSchoolColor))
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error fetching school theme color: ${e.message}", e)
                    withContext(Dispatchers.Main) {
                        binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@PostCategoryListActivity, R.color.defaultSchoolColor))
                    }
                }
            }
        } ?: run {
            Log.d(TAG, "School ID is null when trying to load theme color. Using default.")
            binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@PostCategoryListActivity, R.color.defaultSchoolColor))
        }
    }

    private fun setupRecyclerView() {
        categoryAdapter = PostCategoryAdapter(
            onDeleteClick = { category ->
                confirmDeleteCategory(category)
            }
            // Add an onItemClick listener for editing category details if needed
        )
        binding.rvPostCategories.apply {
            layoutManager = LinearLayoutManager(this@PostCategoryListActivity)
            adapter = categoryAdapter
        }
    }

    private fun loadPostCategories() {
        binding.progressBar.visibility = View.VISIBLE
        binding.rvPostCategories.visibility = View.GONE
        binding.tvEmptyList.visibility = View.GONE

        schoolId?.let { schId ->
            lifecycleScope.launch(Dispatchers.IO) {
                try {
                    // Assuming you will create an API endpoint get_post_categories.php
                    val response = apiService.getPostCategories(
                        schID = schId,
                        catStatus = "Active" // Only fetch active categories
                    )

                    withContext(Dispatchers.Main) {
                        binding.progressBar.visibility = View.GONE
                        if (response.isSuccessful) {
                            val apiResponse = response.body()
                            if (apiResponse?.status == "success" && !apiResponse.categories.isNullOrEmpty()) {
                                categoryAdapter.submitList(apiResponse.categories)
                                binding.rvPostCategories.visibility = View.VISIBLE
                                binding.tvEmptyList.visibility = View.GONE
                                Log.d(TAG, "Post Categories loaded: ${apiResponse.categories.size}")
                            } else {
                                categoryAdapter.submitList(emptyList()) // Clear the list
                                binding.rvPostCategories.visibility = View.GONE
                                binding.tvEmptyList.visibility = View.VISIBLE
                                binding.tvEmptyList.text = apiResponse?.message ?: "No active post categories found."
                                Log.d(TAG, "No active post categories found or API message: ${apiResponse?.message}")
                            }
                        } else {
                            val errorBody = response.errorBody()?.string()
                            val serverMessage = try {
                                JSONObject(errorBody ?: "{}").optString("message", "Failed to load post categories.")
                            } catch (e: Exception) {
                                "Error parsing server error message."
                            }
                            binding.tvEmptyList.visibility = View.VISIBLE
                            binding.tvEmptyList.text = "Error: $serverMessage"
                            Toast.makeText(this@PostCategoryListActivity, "Error loading post categories: $serverMessage", Toast.LENGTH_LONG).show()
                            Log.e(TAG, "API call failed for post categories: ${response.code()} - $serverMessage")
                        }
                    }
                } catch (e: IOException) {
                    withContext(Dispatchers.Main) {
                        binding.progressBar.visibility = View.GONE
                        binding.tvEmptyList.visibility = View.VISIBLE
                        binding.tvEmptyList.text = "Network error. Please check your connection."
                        Toast.makeText(this@PostCategoryListActivity, "Network error: Cannot connect to server to load post categories.", Toast.LENGTH_LONG).show()
                        Log.e(TAG, "Network exception loading post categories: ${e.message}", e)
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        binding.progressBar.visibility = View.GONE
                        binding.tvEmptyList.visibility = View.VISIBLE
                        binding.tvEmptyList.text = "An unexpected error occurred."
                        Toast.makeText(this@PostCategoryListActivity, "An unexpected error occurred while loading post categories.", Toast.LENGTH_LONG).show()
                        Log.e(TAG, "General exception loading post categories: ${e.message}", e)
                    }
                }
            }
        } ?: run {
            binding.progressBar.visibility = View.GONE
            binding.tvEmptyList.visibility = View.VISIBLE
            binding.tvEmptyList.text = "School ID is missing."
            Toast.makeText(this, "School ID is missing. Cannot load post categories.", Toast.LENGTH_LONG).show()
        }
    }

    private fun confirmDeleteCategory(category: PostCategory) {
        AlertDialog.Builder(this)
            .setTitle("Delete Category")
            .setMessage("Are you sure you want to delete the category '${category.catName}'? This action cannot be undone.")
            .setPositiveButton("Delete") { dialog, _ ->
                deletePostCategory(category.catID)
                dialog.dismiss()
            }
            .setNegativeButton("Cancel") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    private fun deletePostCategory(catID: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                // Assuming you will create an API endpoint update_post_category_status.php
                // and changing status to "Deleted" means deletion for your app logic.
                val response = apiService.updatePostCategoryStatus(catID, "Deleted") // Or "Inactive" if you prefer soft delete

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse?.status == "success") {
                            Toast.makeText(this@PostCategoryListActivity, apiResponse.message, Toast.LENGTH_SHORT).show()
                            Log.i(TAG, "Post category deleted for ID: $catID")
                            loadPostCategories() // Reload the list to reflect the change
                            // Also notify AdminDashboard to update its count
                            setResult(RESULT_OK) // Indicate a change occurred
                        } else {
                            val message = apiResponse?.message ?: "Failed to delete category."
                            Toast.makeText(this@PostCategoryListActivity, message, Toast.LENGTH_LONG).show()
                            Log.e(TAG, "API failed response for category delete: ${response.code()} - $message")
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "Failed to delete category.")
                        } catch (e: Exception) {
                            "Error parsing server error message."
                        }
                        Toast.makeText(this@PostCategoryListActivity, "Error deleting category: $serverMessage", Toast.LENGTH_LONG).show()
                        Log.e(TAG, "HTTP error for category delete: ${response.code()} - $serverMessage")
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@PostCategoryListActivity, "Network error: Cannot connect to server to delete category.", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Network exception for category delete: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@PostCategoryListActivity, "An unexpected error occurred while deleting category.", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "General exception for category delete: ${e.message}", e)
                }
            }
        }
    }


    // RecyclerView Adapter
    class PostCategoryAdapter(
        private val onDeleteClick: (PostCategory) -> Unit
    ) : RecyclerView.Adapter<PostCategoryAdapter.PostCategoryViewHolder>() {

        private var categories: List<PostCategory> = emptyList()

        fun submitList(newCategories: List<PostCategory>) {
            categories = newCategories
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PostCategoryViewHolder {
            val binding = ItemPostCategoryBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return PostCategoryViewHolder(binding)
        }

        override fun onBindViewHolder(holder: PostCategoryViewHolder, position: Int) {
            val category = categories[position]
            holder.bind(category)
        }

        override fun getItemCount(): Int = categories.size

        inner class PostCategoryViewHolder(private val binding: ItemPostCategoryBinding) : RecyclerView.ViewHolder(binding.root) {
            fun bind(category: PostCategory) {
                binding.tvCategoryName.text = category.catName
                binding.tvCategoryStatus.text = "Status: ${category.catStatus}"

                binding.btnDeleteCategory.setOnClickListener {
                    onDeleteClick(category)
                }

                // TODO: Add an item click listener for the entire card if you want to view/edit details
                // binding.root.setOnClickListener {
                //    onItemClick(category)
                // }
            }
        }
    }
}
