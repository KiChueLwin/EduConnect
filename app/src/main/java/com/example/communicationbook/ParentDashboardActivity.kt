package com.example.communicationbook

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.communicationbook.databinding.ActivityParentDashboardBinding
import com.example.communicationbook.network.ApiService
import com.google.android.material.bottomnavigation.BottomNavigationView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException

class ParentDashboardActivity : AppCompatActivity() {

    private lateinit var binding: ActivityParentDashboardBinding
    private val apiService = ApiService.create()

    private var parentId: String? = null
    private var parentName: String? = null
    private var parentEmail: String? = null
    private var schoolId: String? = null

    companion object {
        private const val TAG = "ParentDashboardActivity"
        const val EXTRA_SELECTED_TAB = "selected_tab"
        const val TAB_HOME = "tab_home"
        const val TAB_POST = "tab_post"
        const val TAB_RESULT = "tab_result"
        const val TAB_PROFILE = "tab_profile"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityParentDashboardBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Retrieve parent and school info from the intent
        parentId = intent.getStringExtra("parID")
        parentName = intent.getStringExtra("parName")
        parentEmail = intent.getStringExtra("parGmail")
        schoolId = intent.getStringExtra("schID")

        if (parentId == null || schoolId == null) {
            Toast.makeText(this, "Parent ID or School ID not found. Cannot load dashboard.", Toast.LENGTH_LONG).show()
            Log.e(TAG, "Parent ID or School ID is null. Finishing activity.")
            finish()
            return
        }

        Log.d(TAG, "Parent Logged in: ID: $parentId, Name: $parentName, Email: $parentEmail, School ID: $schoolId")

        setupToolbar()
        loadSchoolThemeColor()
        setupBottomNavigation()

        // Set initial selected tab based on intent (e.g., if navigated from another activity)
        val selectedTab = intent.getStringExtra(EXTRA_SELECTED_TAB) ?: TAB_HOME
        selectBottomNavigationTab(selectedTab)

        // For now, update the FrameLayout content with a simple message
        // In a real app, you would load fragments here based on tab selection
        val welcomeTextView = binding.parentDashboardContentFrame.findViewById<TextView>(R.id.parent_welcome_text)
        if (welcomeTextView != null) {
            welcomeTextView.text = "Welcome, ${parentName ?: "Parent"}!"
        } else {
            // If you removed the initial TextView, you might want to add one programmatically
            // or confirm your FrameLayout's initial child setup
            Log.w(TAG, "TextView with ID parent_welcome_text not found in parent_dashboard_content_frame. Content might not update dynamically.")
        }
    }

    private fun setupToolbar() {
        binding.tvToolbarTitle.text = "Parent Dashboard" // Sets the title in the toolbar
        // No back button needed on the main dashboard, but you can add it if required for some flows
        // binding.toolbarParentDashboard.setNavigationOnClickListener {
        //     // Handle back button click if necessary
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
                                        binding.toolbarParentDashboard.setBackgroundColor(color)
                                        // You might also want to set the status bar color here
                                        window.statusBarColor = color
                                    } catch (e: IllegalArgumentException) {
                                        Log.e(TAG, "Invalid theme color hex: $themeColorHex", e)
                                        binding.toolbarParentDashboard.setBackgroundColor(ContextCompat.getColor(this@ParentDashboardActivity, R.color.defaultSchoolColor))
                                    }
                                } else {
                                    Log.d(TAG, "Theme color is null or empty for school ID: $id. Using default.")
                                    binding.toolbarParentDashboard.setBackgroundColor(ContextCompat.getColor(this@ParentDashboardActivity, R.color.defaultSchoolColor))
                                }
                            } else {
                                Log.e(TAG, "Failed to get school details for theme: ${schoolDetailsResponse?.message}. Using default color.")
                                binding.toolbarParentDashboard.setBackgroundColor(ContextCompat.getColor(this@ParentDashboardActivity, R.color.defaultSchoolColor))
                            }
                        } else {
                            Log.e(TAG, "API call for school details failed for theme: ${response.code()}. Using default color.")
                            binding.toolbarParentDashboard.setBackgroundColor(ContextCompat.getColor(this@ParentDashboardActivity, R.color.defaultSchoolColor))
                        }
                    }
                } catch (e: IOException) {
                    Log.e(TAG, "Network error fetching school theme color: ${e.message}", e)
                    withContext(Dispatchers.Main) {
                        binding.toolbarParentDashboard.setBackgroundColor(ContextCompat.getColor(this@ParentDashboardActivity, R.color.defaultSchoolColor))
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error fetching school theme color: ${e.message}", e)
                    withContext(Dispatchers.Main) {
                        binding.toolbarParentDashboard.setBackgroundColor(ContextCompat.getColor(this@ParentDashboardActivity, R.color.defaultSchoolColor))
                    }
                }
            }
        } ?: run {
            Log.d(TAG, "School ID is null when trying to load theme color. Using default.")
            binding.toolbarParentDashboard.setBackgroundColor(ContextCompat.getColor(this@ParentDashboardActivity, R.color.defaultSchoolColor))
        }
    }

    private fun setupBottomNavigation() {
        binding.bottomNavigationParent.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> {
                    // For Parent Dashboard, "Home" links to ParentDashboard itself
                    Toast.makeText(this, "Already on Parent Dashboard", Toast.LENGTH_SHORT).show()
                    true
                }
                R.id.nav_post -> {
                    Toast.makeText(this, "Navigating to Parent Post (TODO)", Toast.LENGTH_SHORT).show()
                    // TODO: Implement navigation to ParentPostActivity
                    // val intent = Intent(this, ParentPostActivity::class.java).apply {
                    //     putExtra("parID", parentId)
                    //     putExtra("schID", schoolId)
                    // }
                    // startActivity(intent)
                    true
                }
                R.id.nav_result -> {
                    Toast.makeText(this, "Navigating to Parent Result (TODO)", Toast.LENGTH_SHORT).show()
                    // TODO: Implement navigation to ParentResultActivity
                    true
                }
                R.id.nav_profile -> {
                    Toast.makeText(this, "Navigating to Parent Profile (TODO)", Toast.LENGTH_SHORT).show()
                    // TODO: Implement navigation to ParentProfileActivity
                    true
                }
                else -> false
            }
        }
    }

    // Function to programmatically select a tab, useful for initial setup or returning from other activities
    private fun selectBottomNavigationTab(tabId: String) {
        when (tabId) {
            TAB_HOME -> binding.bottomNavigationParent.selectedItemId = R.id.nav_home
            TAB_POST -> binding.bottomNavigationParent.selectedItemId = R.id.nav_post
            TAB_RESULT -> binding.bottomNavigationParent.selectedItemId = R.id.nav_result
            TAB_PROFILE -> binding.bottomNavigationParent.selectedItemId = R.id.nav_profile
        }
    }
}
