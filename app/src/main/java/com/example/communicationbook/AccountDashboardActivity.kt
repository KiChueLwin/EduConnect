package com.example.communicationbook

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.communicationbook.databinding.ActivityAccountDashboardBinding // Import the generated binding class
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.bottomnavigation.BottomNavigationView // Import BottomNavigationView
import com.google.android.material.card.MaterialCardView

class AccountDashboardActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAccountDashboardBinding // Declared

    // Toolbar elements (can be accessed via binding now, but your current setup is also fine)
    private lateinit var toolbarAccountDashboard: MaterialToolbar
    private lateinit var tvToolbarTitle: TextView

    // Card elements (can be accessed via binding now)
    private lateinit var cardAddTeacher: MaterialCardView
    private lateinit var cardAddParent: MaterialCardView
    private lateinit var cardAddStudent: MaterialCardView

    // Bottom Navigation View (can be accessed via binding now)
    private lateinit var bottomNavigationView: BottomNavigationView

    // Data passed from previous activity
    private var adminId: String? = null
    private var schoolId: String? = null

    // Constants for Intent extras to tell AdminDashboardActivity which tab to select
    companion object {
        const val EXTRA_SELECTED_TAB = "selected_tab"
        const val TAB_HOME = "tab_home"
        const val TAB_DASHBOARD = "tab_dashboard"
        const val TAB_ACCOUNT = "tab_account"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // 1. Initialize View Binding
        binding = ActivityAccountDashboardBinding.inflate(layoutInflater)
        // 2. Set the content view using the binding's root view
        setContentView(binding.root)

        // Retrieve adminId and schoolId from intent
        adminId = intent.getStringExtra("admin_id")
        schoolId = intent.getStringExtra("school_id")

        // Basic validation for received IDs
        if (adminId == null || schoolId == null) {
            Toast.makeText(this, "Admin ID or School ID not found. Cannot manage accounts.", Toast.LENGTH_LONG).show()
            Log.e("AccountDashboard", "Admin ID or School ID is null. Finishing activity.")
            finish()
            return
        }

        Log.d("AccountDashboard", "Received Admin ID: $adminId, School ID: $schoolId")

        // Initialize UI elements using binding where possible (recommended practice)
        // If you've been using findViewById, you can transition to binding.
        // For now, I'll keep your findViewById for elements you declared as lateinit var,
        // but it's cleaner to use binding.elementId directly if it's convenient.

        toolbarAccountDashboard = binding.toolbarAccountDashboard // Using binding
        tvToolbarTitle = binding.tvTitleToolbar                   // Using binding
        cardAddTeacher = binding.cardAddTeacher                   // Using binding
        cardAddParent = binding.cardAddParent                     // Using binding
        cardAddStudent = binding.cardAddStudent                   // Using binding
        bottomNavigationView = binding.bottomNavigation           // Using binding

        // Set the custom title for the toolbar
        tvToolbarTitle.text = "Account Dashboard"

        // Set up back button using the MaterialToolbar's navigation icon listener
        toolbarAccountDashboard.setNavigationOnClickListener {
            onBackPressedDispatcher.onBackPressed() // Standard back navigation
        }

        // --- Set up BottomNavigationView listener ---
        binding.bottomNavigation.setOnItemSelectedListener { item -> // Using binding correctly now
            when (item.itemId) {
                R.id.nav_home -> {
                    Toast.makeText(this, "Navigating to Home Dashboard", Toast.LENGTH_SHORT).show()
                    navigateToAdminDashboard(TAB_HOME)
                    true
                }
                R.id.nav_account -> {
                    // Already on Account Dashboard, just confirm selection or do nothing
                    Toast.makeText(this, "You are already on the Account Dashboard", Toast.LENGTH_SHORT).show()
                    true // Keep this item selected
                }
                R.id.nav_post -> {
                    Toast.makeText(this, "Navigating to Admin Post management", Toast.LENGTH_SHORT).show()
                    // TODO: Create AdminPostActivity and uncomment this:
                    // val intent = Intent(this, AdminPostActivity::class.java).apply {
                    //     putExtra("school_id", schoolId)
                    //     putExtra("admin_id", adminId)
                    // }
                    // startActivity(intent)
                    true // Returning true for this tab to be selected, assuming it's a primary nav item
                }
                else -> false
            }
        }

        // Set the 'Account' tab as selected when this activity is opened
        bottomNavigationView.selectedItemId = R.id.nav_account // Using the initialized bottomNavigationView


        cardAddTeacher.setOnClickListener {
            Toast.makeText(this, "Navigating to Add Teacher Account...", Toast.LENGTH_SHORT).show()
            // TODO: Create AddTeacherActivity and uncomment this:
            val intent = Intent(this, AddTeacherActivity::class.java).apply { // <--- CHANGE THIS LINE
                putExtra("admin_id", adminId)
                putExtra("school_id", schoolId)
            }
            startActivity(intent)
        }

        cardAddParent.setOnClickListener {
            Toast.makeText(this, "Adding Parent Account...", Toast.LENGTH_SHORT).show()
            // TODO: Create AddParentActivity and uncomment this:
            // val intent = Intent(this, AddParentActivity::class.java).apply {
            //     putExtra("admin_id", adminId)
            //     putExtra("school_id", schoolId)
            // }
            // startActivity(intent)
        }

        cardAddStudent.setOnClickListener {
            Toast.makeText(this, "Adding Student Account...", Toast.LENGTH_SHORT).show()
            // TODO: Create AddStudentActivity and uncomment this:
            // val intent = Intent(this, AddStudentActivity::class.java).apply {
            //     putExtra("admin_id", adminId)
            //     putExtra("school_id", schoolId)
            // }
            // startActivity(intent)
        }
    }

    /**
     * Navigates back to AdminDashboardActivity and tells it which tab to select.
     */
    private fun navigateToAdminDashboard(selectedTab: String) {
        val intent = Intent(this, AdminDashboardActivity::class.java).apply {
            putExtra("admin_id", adminId)
            putExtra("school_id", schoolId)
            putExtra(EXTRA_SELECTED_TAB, selectedTab)
            // Clear the back stack to avoid multiple AdminDashboardActivities
            // and bring the existing one to top if it exists.
            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        startActivity(intent)
        finish() // Finish AccountDashboardActivity as we are navigating away
    }
}