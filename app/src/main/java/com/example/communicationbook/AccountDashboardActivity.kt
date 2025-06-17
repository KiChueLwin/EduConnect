package com.example.communicationbook

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.communicationbook.databinding.ActivityAccountDashboardBinding
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.card.MaterialCardView

class AccountDashboardActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAccountDashboardBinding


    private lateinit var toolbarAccountDashboard: MaterialToolbar
    private lateinit var tvToolbarTitle: TextView


    private lateinit var cardAddTeacher: MaterialCardView
    private lateinit var cardAddParent: MaterialCardView
    private lateinit var cardAddStudent: MaterialCardView


    private lateinit var bottomNavigationView: BottomNavigationView


    private var adminId: String? = null
    private var schoolId: String? = null


    companion object {
        const val EXTRA_SELECTED_TAB = "selected_tab"
        const val TAB_HOME = "tab_home"
        const val TAB_DASHBOARD = "tab_dashboard"
        const val TAB_ACCOUNT = "tab_account"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        binding = ActivityAccountDashboardBinding.inflate(layoutInflater)

        setContentView(binding.root)



        adminId = intent.getStringExtra("admin_id")
        schoolId = intent.getStringExtra("school_id")

        // Basic validation for IDs
        if (adminId == null || schoolId == null) {
            Toast.makeText(this, "Admin ID or School ID not found. Cannot manage accounts.", Toast.LENGTH_LONG).show()
            Log.e("AccountDashboard", "Admin ID or School ID is null. Finishing activity.")
            finish()
            return
        }

        Log.d("AccountDashboard", "Received Admin ID: $adminId, School ID: $schoolId")


        toolbarAccountDashboard = binding.toolbarAccountDashboard
        tvToolbarTitle = binding.tvTitleToolbar
        cardAddTeacher = binding.cardAddTeacher
        cardAddParent = binding.cardAddParent
        cardAddStudent = binding.cardAddStudent
        bottomNavigationView = binding.bottomNavigation


        tvToolbarTitle.text = "Account Dashboard"


        toolbarAccountDashboard.setNavigationOnClickListener {
            // When the back button is pressed, navigate back to AdminDashboardActivity

            // Here, we'll assume it should return to the home tab of the admin dashboard.
            navigateToAdminDashboard(TAB_HOME)
        }


        binding.bottomNavigation.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> {
                    Toast.makeText(this, "Navigating to Home Dashboard", Toast.LENGTH_SHORT).show()
                    navigateToAdminDashboard(TAB_HOME)
                    true
                }
                R.id.nav_account -> {

                    Toast.makeText(this, "You are already on the Account Dashboard", Toast.LENGTH_SHORT).show()
                    true
                }
                R.id.nav_post -> {
                    Toast.makeText(this, "Navigating to Admin Post management", Toast.LENGTH_SHORT).show()
                    // TODO: Create AdminPostActivity and uncomment this:
                    val intent = Intent(this, AdminProfileActivity::class.java).apply { // Assuming AdminPostActivity exists
                        putExtra("school_id", schoolId)
                        putExtra("admin_id", adminId)
                    }
                    startActivity(intent)
                    finish()
                    true
                }
                else -> false
            }
        }


        bottomNavigationView.selectedItemId = R.id.nav_account


        cardAddTeacher.setOnClickListener {
            Toast.makeText(this, "Navigating to Add Teacher Account...", Toast.LENGTH_SHORT).show()
            val intent = Intent(this, AddTeacherActivity::class.java).apply {
                putExtra("admin_id", adminId)
                putExtra("school_id", schoolId)
            }
            startActivity(intent)


            // finish()
        }

        cardAddParent.setOnClickListener {
            Toast.makeText(this, "Adding Parent Account...", Toast.LENGTH_SHORT).show()
            // TODO: Create AddParentActivity and uncomment this:
            // val intent = Intent(this, AddParentActivity::class.java).apply {
            //     putExtra("admin_id", adminId)
            //     putExtra("school_id", schoolId)
            // }
            // startActivity(intent)
            // You might want to finish this activity here as well.
            // finish()
        }

        cardAddStudent.setOnClickListener {
            Toast.makeText(this, "Adding Student Account...", Toast.LENGTH_SHORT).show()
            // TODO: Create AddStudentActivity and uncomment this:
            // val intent = Intent(this, AddStudentActivity::class.java).apply {
            //     putExtra("admin_id", adminId)
            //     putExtra("school_id", schoolId)
            // }
            // startActivity(intent)
            // You might want to finish this activity here as well.
            // finish()
        }
    }

    /**
     * Navigates back to AdminDashboardActivity and tells it which tab to select.
     * This helper function ensures consistent navigation to the main dashboard.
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