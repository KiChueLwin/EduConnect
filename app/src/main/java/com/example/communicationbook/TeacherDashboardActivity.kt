package com.example.communicationbook

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.communicationbook.databinding.ActivityTeacherDashboardBinding
import com.example.communicationbook.network.ApiService
import com.example.communicationbook.network.FetchedPost
import com.google.android.material.bottomnavigation.BottomNavigationView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException

class TeacherDashboardActivity : AppCompatActivity() {

    private lateinit var binding: ActivityTeacherDashboardBinding
    private val apiService = ApiService.create()

    private var teacherId: String? = null
    private var teacherName: String? = null
    private var teacherEmail: String? = null
    private var schoolId: String? = null

    // For Social Posts Display
    private lateinit var socialPostsAdapter: SocialPostsAdapter
    private val postsList = mutableListOf<FetchedPost>() // Data source for the adapter

    companion object {
        private const val TAG = "TeacherDashboardActivity"
        const val EXTRA_SELECTED_TAB = "selected_tab"
        const val TAB_HOME = "tab_home"
        const val TAB_MANAGE = "tab_manage" // New tab constant
        const val TAB_ALL_CATEGORIES = "tab_all_categories" // New tab constant
        const val TAB_POST = "tab_post"
        const val TAB_PROFILE = "tab_profile"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityTeacherDashboardBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Retrieve teacher and school info from the intent
        teacherId = intent.getStringExtra("trID")
        teacherName = intent.getStringExtra("trName")
        teacherEmail = intent.getStringExtra("trMail")
        schoolId = intent.getStringExtra("schID")

        if (teacherId == null || schoolId == null) {
            Toast.makeText(this, "Teacher ID or School ID not found. Cannot load dashboard.", Toast.LENGTH_LONG).show()
            Log.e(TAG, "Teacher ID or School ID is null. Finishing activity.")
            finish()
            return
        }

        Log.d(TAG, "Teacher Logged in: ID: $teacherId, Name: $teacherName, Email: $teacherEmail, School ID: $schoolId")

        setupToolbar()
        loadSchoolThemeColor()
        setupBottomNavigation()
        setupRecyclerViewForSocialPosts() // Initialize RecyclerView for posts

        // Set initial selected tab based on intent or default to Home
        val initialTab = intent.getStringExtra(EXTRA_SELECTED_TAB) ?: TAB_HOME
        selectBottomNavigationTab(initialTab) // This will now trigger content display
    }

    private fun setupToolbar() {
        binding.tvToolbarTitle.text = "Teacher Dashboard" // Sets the title in the toolbar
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
                                        binding.toolbarTeacherDashboard.setBackgroundColor(color)
                                        window.statusBarColor = color // Set status bar color
                                    } catch (e: IllegalArgumentException) {
                                        Log.e(TAG, "Invalid theme color hex: $themeColorHex", e)
                                        binding.toolbarTeacherDashboard.setBackgroundColor(ContextCompat.getColor(this@TeacherDashboardActivity, R.color.defaultSchoolColor))
                                    }
                                } else {
                                    Log.d(TAG, "Theme color is null or empty for school ID: $id. Using default.")
                                    binding.toolbarTeacherDashboard.setBackgroundColor(ContextCompat.getColor(this@TeacherDashboardActivity, R.color.defaultSchoolColor))
                                }
                            } else {
                                Log.e(TAG, "Failed to get school details for theme: ${schoolDetailsResponse?.message}. Using default color.")
                                binding.toolbarTeacherDashboard.setBackgroundColor(ContextCompat.getColor(this@TeacherDashboardActivity, R.color.defaultSchoolColor))
                            }
                        } else {
                            Log.e(TAG, "API call for school details failed for theme: ${response.code()}. Using default color.")
                            binding.toolbarTeacherDashboard.setBackgroundColor(ContextCompat.getColor(this@TeacherDashboardActivity, R.color.defaultSchoolColor))
                        }
                    }
                } catch (e: IOException) {
                    Log.e(TAG, "Network error fetching school theme color: ${e.message}", e)
                    withContext(Dispatchers.Main) {
                        binding.toolbarTeacherDashboard.setBackgroundColor(ContextCompat.getColor(this@TeacherDashboardActivity, R.color.defaultSchoolColor))
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error fetching school theme color: ${e.message}", e)
                    withContext(Dispatchers.Main) {
                        binding.toolbarTeacherDashboard.setBackgroundColor(ContextCompat.getColor(this@TeacherDashboardActivity, R.color.defaultSchoolColor))
                    }
                }
            }
        } ?: run {
            Log.d(TAG, "School ID is null when trying to load theme color. Using default.")
            binding.toolbarTeacherDashboard.setBackgroundColor(ContextCompat.getColor(this@TeacherDashboardActivity, R.color.defaultSchoolColor))
        }
    }

    private fun setupBottomNavigation() {
        binding.bottomNavigationTeacher.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> {
                    displayHomeContent() // Show social posts
                    true
                }
                R.id.nav_manage -> { // Handle "Manage"
                    Toast.makeText(this, "Navigating to Manage (TODO)", Toast.LENGTH_SHORT).show()
                    hideAllContentViews()
                    binding.teacherWelcomeText.text = "Manage Content Placeholder" // Corrected binding variable
                    binding.teacherWelcomeText.visibility = View.VISIBLE
                    true
                }
                R.id.nav_all_categories -> { // Handle "All Categories"
                    Toast.makeText(this, "Navigating to All Categories (TODO)", Toast.LENGTH_SHORT).show()
                    hideAllContentViews()
                    binding.teacherWelcomeText.text = "All Categories Content Placeholder" // Corrected binding variable
                    binding.teacherWelcomeText.visibility = View.VISIBLE
                    true
                }
                R.id.nav_post -> {
                    if (teacherId != null && schoolId != null) {
                        val intent = Intent(this, TeacherPostInputActivity::class.java).apply {
                            putExtra("trID", teacherId)
                            putExtra("schID", schoolId)
                        }
                        startActivity(intent)
                    } else {
                        Toast.makeText(this, "Missing teacher or school info. Cannot create post.", Toast.LENGTH_SHORT).show()
                    }
                    true
                }
                R.id.nav_profile -> {
                    Toast.makeText(this, "Navigating to Teacher Profile (TODO)", Toast.LENGTH_SHORT).show()
                    hideAllContentViews()
                    binding.teacherWelcomeText.text = "Profile Content Placeholder" // Corrected binding variable
                    binding.teacherWelcomeText.visibility = View.VISIBLE
                    true
                }
                else -> false
            }
        }
    }

    // Function to prepare RecyclerView for social posts
    private fun setupRecyclerViewForSocialPosts() {
        socialPostsAdapter = SocialPostsAdapter(postsList)
        binding.rvSocialPosts.apply {
            layoutManager = LinearLayoutManager(this@TeacherDashboardActivity)
            adapter = socialPostsAdapter
        }
    }

    // Function to display home content (social posts)
    private fun displayHomeContent() {
        hideAllContentViews() // Hide other placeholder content
        if (schoolId != null) {
            fetchSocialPosts(schoolId!!)
        } else {
            binding.tvNoPostsMessage.text = "School ID is missing. Cannot load social posts."
            binding.tvNoPostsMessage.visibility = View.VISIBLE
        }
    }

    // Function to fetch social posts
    private fun fetchSocialPosts(schID: String) {
        binding.progressBarDashboard.visibility = View.VISIBLE
        binding.tvNoPostsMessage.visibility = View.GONE
        binding.rvSocialPosts.visibility = View.GONE
        binding.teacherWelcomeText.visibility = View.GONE // Corrected binding variable

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                Log.d(TAG, "Fetching social posts for schID: $schID")
                val response = apiService.getSocialPosts(schID)
                withContext(Dispatchers.Main) {
                    binding.progressBarDashboard.visibility = View.GONE
                    if (response.isSuccessful) {
                        val socialPostsResponse = response.body()
                        Log.d(TAG, "Social posts API response: Status=${socialPostsResponse?.status}, Message=${socialPostsResponse?.message}, Posts Count=${socialPostsResponse?.posts?.size}")

                        if (socialPostsResponse?.status == "success" && !socialPostsResponse.posts.isNullOrEmpty()) {
                            postsList.clear()
                            postsList.addAll(socialPostsResponse.posts)
                            socialPostsAdapter.updatePosts(postsList)
                            binding.rvSocialPosts.visibility = View.VISIBLE
                            Log.d(TAG, "Successfully loaded ${postsList.size} social posts.")
                        } else {
                            binding.tvNoPostsMessage.visibility = View.VISIBLE
                            binding.tvNoPostsMessage.text = socialPostsResponse?.message ?: "No social posts found for this school."
                            Log.d(TAG, "No social posts found: ${socialPostsResponse?.message}")
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "Server error.")
                        } catch (e: Exception) {
                            "Error parsing server error message."
                        }
                        binding.tvNoPostsMessage.visibility = View.VISIBLE
                        binding.tvNoPostsMessage.text = "Failed to load posts: $serverMessage"
                        Toast.makeText(this@TeacherDashboardActivity, "Error loading posts: $serverMessage", Toast.LENGTH_LONG).show()
                        Log.e(TAG, "API call failed for social posts: ${response.code()} - $serverMessage, Raw Error: $errorBody")
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    binding.progressBarDashboard.visibility = View.GONE
                    binding.tvNoPostsMessage.visibility = View.VISIBLE
                    binding.tvNoPostsMessage.text = "Network error: Check your internet connection or server status."
                    Toast.makeText(this@TeacherDashboardActivity, "Network error: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Network exception fetching social posts: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    binding.progressBarDashboard.visibility = View.GONE
                    binding.tvNoPostsMessage.visibility = View.VISIBLE
                    binding.tvNoPostsMessage.text = "An unexpected error occurred while loading posts."
                    Toast.makeText(this@TeacherDashboardActivity, "An unexpected error occurred: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "General exception fetching social posts: ${e.message}", e)
                }
            }
        }
    }

    // Helper function to hide all content views
    private fun hideAllContentViews() {
        binding.rvSocialPosts.visibility = View.GONE
        binding.progressBarDashboard.visibility = View.GONE
        binding.tvNoPostsMessage.visibility = View.GONE
        binding.teacherWelcomeText.visibility = View.GONE // Corrected binding variable
    }

    // Function to programmatically select a tab
    private fun selectBottomNavigationTab(tabId: String) {
        when (tabId) {
            TAB_HOME -> {
                binding.bottomNavigationTeacher.selectedItemId = R.id.nav_home
                displayHomeContent() // Directly display home content
            }
            TAB_MANAGE -> {
                binding.bottomNavigationTeacher.selectedItemId = R.id.nav_manage
                hideAllContentViews()
                binding.teacherWelcomeText.text = "Manage Content Placeholder" // Corrected binding variable
                binding.teacherWelcomeText.visibility = View.VISIBLE
            }
            TAB_ALL_CATEGORIES -> {
                binding.bottomNavigationTeacher.selectedItemId = R.id.nav_all_categories
                hideAllContentViews()
                binding.teacherWelcomeText.text = "All Categories Content Placeholder" // Corrected binding variable
                binding.teacherWelcomeText.visibility = View.VISIBLE
            }
            TAB_POST -> {
                binding.bottomNavigationTeacher.selectedItemId = R.id.nav_post
            }
            TAB_PROFILE -> {
                binding.bottomNavigationTeacher.selectedItemId = R.id.nav_profile
                hideAllContentViews()
                binding.teacherWelcomeText.text = "Profile Content Placeholder" // Corrected binding variable
                binding.teacherWelcomeText.visibility = View.VISIBLE
            }
        }
    }
}
