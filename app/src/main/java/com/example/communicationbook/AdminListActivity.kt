// AdminListActivity.kt
// This file should be in your main package, e.g., com.example.communicationbook

package com.example.communicationbook

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.ImageView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.communicationbook.adapter.AdminAdapter // Make sure this import is correct
import com.example.communicationbook.network.ApiService
import com.example.communicationbook.network.AdminListResponse // Make sure this import is correct
import com.google.android.material.floatingactionbutton.FloatingActionButton
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers // Import for Dispatchers
import kotlinx.coroutines.withContext // Import for withContext
import java.io.IOException // Import for IOException

class AdminListActivity : AppCompatActivity() {

    private lateinit var rvAdminList: RecyclerView
    private lateinit var fabAddAdmin: FloatingActionButton
    private lateinit var ivHome: ImageView // Home icon to navigate to SchoolListActivity
    private var schoolId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_admin_list) // Make sure this layout file exists

        rvAdminList = findViewById(R.id.rv_admin_list)
        fabAddAdmin = findViewById(R.id.fab_add_admin)
        ivHome = findViewById(R.id.iv_home) // Initialize the home icon

        rvAdminList.layoutManager = LinearLayoutManager(this)

        // Get school ID passed from SchoolDetailActivity
        schoolId = intent.getStringExtra("SCHOOL_ID") // Ensure key matches SchoolDetailActivity

        if (schoolId.isNullOrEmpty()) {
            Toast.makeText(this, "Error: School ID not provided.", Toast.LENGTH_LONG).show()
            finish() // Close activity if no school ID
            return
        }

        // Load admins for the current school
        fetchAdmins(schoolId!!)

        // Floating Action Button click listener
        fabAddAdmin.setOnClickListener {
            Toast.makeText(this, "Add new admin (Coming Soon!)", Toast.LENGTH_SHORT).show()
            // Future: Start AddAdminActivity here, passing schoolId
            // val intent = Intent(this, AddAdminActivity::class.java)
            // intent.putExtra("SCHOOL_ID", schoolId)
            // startActivity(intent)
        }

        // Home icon click listener
        ivHome.setOnClickListener {
            val intent = Intent(this, SchoolListActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
            startActivity(intent)
            finish() // Finish current activity to clear back stack
        }
    }

    private fun fetchAdmins(schoolId: String) {
        lifecycleScope.launch {
            // Optional: Show a loading indicator if you have one in activity_admin_list.xml
            // progressBar.visibility = View.VISIBLE

            try {
                val response = withContext(Dispatchers.IO) { // Perform network operation on IO thread
                    ApiService.create().getAdminsBySchool(schoolId)
                }

                withContext(Dispatchers.Main) { // Switch back to Main thread for UI updates
                    if (response.isSuccessful && response.body() != null) {
                        val adminListResponse = response.body()
                        if (adminListResponse?.status == "success") {
                            val admins = adminListResponse.admins
                            if (admins.isNotEmpty()) {
                                val adapter = AdminAdapter(admins)
                                rvAdminList.adapter = adapter
                            } else {
                                Toast.makeText(this@AdminListActivity, "No admins found for this school.", Toast.LENGTH_SHORT).show()
                                rvAdminList.adapter = AdminAdapter(emptyList()) // Clear list if no admins
                            }
                        } else {
                            Toast.makeText(this@AdminListActivity, "API Error: ${adminListResponse?.message}", Toast.LENGTH_LONG).show()
                            Log.e("AdminListActivity", "API Error: ${adminListResponse?.message} for School ID: $schoolId")
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val errorMessage = "Network/API Error: ${response.code()} - ${response.message()}\n$errorBody"
                        Log.e("AdminListActivity", errorMessage)
                        Toast.makeText(this@AdminListActivity, errorMessage, Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Log.e("AdminListActivity", "Error fetching admins (Network): ${e.message}", e)
                    Toast.makeText(this@AdminListActivity, "Network error: ${e.message}", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Log.e("AdminListActivity", "Error fetching admins (General): ${e.message}", e)
                    Toast.makeText(this@AdminListActivity, "An unexpected error occurred: ${e.message}", Toast.LENGTH_LONG).show()
                }
            } finally {
                // Optional: Hide loading indicator
                // progressBar.visibility = View.GONE
            }
        }
    }
}