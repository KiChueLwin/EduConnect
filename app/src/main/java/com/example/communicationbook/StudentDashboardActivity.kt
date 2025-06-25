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
import com.example.communicationbook.databinding.ActivityStudentDashboardBinding
import com.example.communicationbook.network.ApiService
import com.google.android.material.bottomnavigation.BottomNavigationView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException

class StudentDashboardActivity : AppCompatActivity() {

    private lateinit var binding: ActivityStudentDashboardBinding
    private val apiService = ApiService.create()

    private var studentId: String? = null
    private var studentName: String? = null
    private var studentEmail: String? = null
    private var parentId: String? = null // Student is linked to a parent
    private var schoolId: String? = null

    companion object {
        private const val TAG = "StudentDashboardActivity"
        const val EXTRA_SELECTED_TAB = "selected_tab"
        const val TAB_HOME = "tab_home"
        const val TAB_POST = "tab_post"
        const val TAB_RESULT = "tab_result"
        const val TAB_PROFILE = "tab_profile"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityStudentDashboardBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Retrieve student and school info from the intent
        studentId = intent.getStringExtra("stID")
        studentName = intent.getStringExtra("stName")
        studentEmail = intent.getStringExtra("stGmail")
        parentId = intent.getStringExtra("parID") // Get parent ID if needed
        schoolId = intent.getStringExtra("schID")

        if (studentId == null || schoolId == null) {
            Toast.makeText(this, "Student ID or School ID not found. Cannot load dashboard.", Toast.LENGTH_LONG).show()
            Log.e(TAG, "Student ID or School ID is null. Finishing activity.")
            finish()
            return
        }

        Log.d(TAG, "Student Logged in: ID: $studentId, Name: $studentName, Email: $studentEmail, Parent ID: $parentId, School ID: $schoolId")

        setupToolbar()
        loadSchoolThemeColor()
        setupBottomNavigation()

        // Set initial selected tab based on intent
        val selectedTab = intent.getStringExtra(EXTRA_SELECTED_TAB) ?: TAB_HOME
        selectBottomNavigationTab(selectedTab)

        // Update the FrameLayout content with a simple welcome message
        val welcomeTextView = binding.studentDashboardContentFrame.findViewById<TextView>(R.id.student_welcome_text)
        if (welcomeTextView != null) {
            welcomeTextView.text = "Welcome, ${studentName ?: "Student"}!"
        } else {
            Log.w(TAG, "TextView with ID student_welcome_text not found in student_dashboard_content_frame. Content might not update dynamically.")
        }
    }

    private fun setupToolbar() {
        binding.tvToolbarTitle.text = "Student Dashboard" // Sets the title in the toolbar
        // No back button on the main dashboard for students, similar to parents.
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
                                        binding.toolbarStudentDashboard.setBackgroundColor(color)
                                        window.statusBarColor = color // Set status bar color
                                    } catch (e: IllegalArgumentException) {
                                        Log.e(TAG, "Invalid theme color hex: $themeColorHex", e)
                                        binding.toolbarStudentDashboard.setBackgroundColor(ContextCompat.getColor(this@StudentDashboardActivity, R.color.defaultSchoolColor))
                                    }
                                } else {
                                    Log.d(TAG, "Theme color is null or empty for school ID: $id. Using default.")
                                    binding.toolbarStudentDashboard.setBackgroundColor(ContextCompat.getColor(this@StudentDashboardActivity, R.color.defaultSchoolColor))
                                }
                            } else {
                                Log.e(TAG, "Failed to get school details for theme: ${schoolDetailsResponse?.message}. Using default color.")
                                binding.toolbarStudentDashboard.setBackgroundColor(ContextCompat.getColor(this@StudentDashboardActivity, R.color.defaultSchoolColor))
                            }
                        } else {
                            Log.e(TAG, "API call for school details failed for theme: ${response.code()}. Using default color.")
                            binding.toolbarStudentDashboard.setBackgroundColor(ContextCompat.getColor(this@StudentDashboardActivity, R.color.defaultSchoolColor))
                        }
                    }
                } catch (e: IOException) {
                    Log.e(TAG, "Network error fetching school theme color: ${e.message}", e)
                    withContext(Dispatchers.Main) {
                        binding.toolbarStudentDashboard.setBackgroundColor(ContextCompat.getColor(this@StudentDashboardActivity, R.color.defaultSchoolColor))
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error fetching school theme color: ${e.message}", e)
                    withContext(Dispatchers.Main) {
                        binding.toolbarStudentDashboard.setBackgroundColor(ContextCompat.getColor(this@StudentDashboardActivity, R.color.defaultSchoolColor))
                    }
                }
            }
        } ?: run {
            Log.d(TAG, "School ID is null when trying to load theme color. Using default.")
            binding.toolbarStudentDashboard.setBackgroundColor(ContextCompat.getColor(this@StudentDashboardActivity, R.color.defaultSchoolColor))
        }
    }

    private fun setupBottomNavigation() {
        binding.bottomNavigationStudent.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> {
                    // For Student Dashboard, "Home" links to StudentDashboard itself
                    Toast.makeText(this, "Already on Student Dashboard", Toast.LENGTH_SHORT).show()
                    true
                }
                R.id.nav_post -> {
                    Toast.makeText(this, "Navigating to Student Post (TODO)", Toast.LENGTH_SHORT).show()
                    // TODO: Implement navigation to StudentPostActivity
                    // val intent = Intent(this, StudentPostActivity::class.java).apply {
                    //     putExtra("stID", studentId)
                    //     putExtra("schID", schoolId)
                    // }
                    // startActivity(intent)
                    true
                }
                R.id.nav_result -> {
                    Toast.makeText(this, "Navigating to Student Result (TODO)", Toast.LENGTH_SHORT).show()
                    // TODO: Implement navigation to StudentResultActivity
                    true
                }
                R.id.nav_profile -> {
                    Toast.makeText(this, "Navigating to Student Profile (TODO)", Toast.LENGTH_SHORT).show()
                    // TODO: Implement navigation to StudentProfileActivity
                    true
                }
                else -> false
            }
        }
    }

    // Function to programmatically select a tab
    private fun selectBottomNavigationTab(tabId: String) {
        when (tabId) {
            TAB_HOME -> binding.bottomNavigationStudent.selectedItemId = R.id.nav_home
            TAB_POST -> binding.bottomNavigationStudent.selectedItemId = R.id.nav_post
            TAB_RESULT -> binding.bottomNavigationStudent.selectedItemId = R.id.nav_result
            TAB_PROFILE -> binding.bottomNavigationStudent.selectedItemId = R.id.nav_profile
        }
    }
}
