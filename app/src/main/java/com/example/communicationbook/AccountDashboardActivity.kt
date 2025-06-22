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

                    val intent = Intent(this, AdminProfileActivity::class.java).apply {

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


        }



        cardAddParent.setOnClickListener {

            val intent = Intent(this, AddParentActivity::class.java).apply {

                putExtra("admin_id", adminId)

                putExtra("school_id", schoolId)

            }

            startActivity(intent)

        }

        cardAddStudent.setOnClickListener {

            Toast.makeText(this, "Navigating to Add Student Account...", Toast.LENGTH_SHORT).show()

            // TODO: Create AddStudentActivity and uncomment this: // <-- REMOVE THIS LINE

            val intent = Intent(this, AddStudentActivity::class.java).apply {
                putExtra("admin_id", adminId)
                putExtra("school_id", schoolId)
            }
            startActivity(intent)


        }

    }


    private fun navigateToAdminDashboard(selectedTab: String) {

        val intent = Intent(this, AdminDashboardActivity::class.java).apply {

            putExtra("admin_id", adminId)

            putExtra("school_id", schoolId)

            putExtra(EXTRA_SELECTED_TAB, selectedTab)

            addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)

        }

        startActivity(intent)

        finish()

    }

}