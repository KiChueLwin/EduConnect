package com.example.communicationbook

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.communicationbook.adapter.AdminAdapter
import com.example.communicationbook.network.ApiService
import com.example.communicationbook.network.AdminListResponse
import com.google.android.material.floatingactionbutton.FloatingActionButton
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException

class AdminListActivity : AppCompatActivity() {

    private lateinit var rvAdminList: RecyclerView
    private lateinit var fabAddAdmin: FloatingActionButton
    private lateinit var ivHome: ImageView
    private lateinit var ivBackAdminList: ImageView // New: Back icon reference
    private lateinit var tvNoAdmins: TextView
    private var schoolId: String? = null

    // Launcher for AddAdminActivity
    private val addAdminLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {

            schoolId?.let { fetchAdmins(it) }
            Toast.makeText(this, "Admin added successfully!", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_admin_list)

        rvAdminList = findViewById(R.id.rv_admin_list)
        fabAddAdmin = findViewById(R.id.fab_add_admin)
        ivHome = findViewById(R.id.iv_home)
        ivBackAdminList = findViewById(R.id.iv_back_admin_list) // Initialize the new back icon
        tvNoAdmins = findViewById(R.id.tv_no_admins)

        rvAdminList.layoutManager = LinearLayoutManager(this)

        schoolId = intent.getStringExtra("SCHOOL_ID")

        if (schoolId.isNullOrEmpty()) {
            Toast.makeText(this, "Error: School ID not provided.", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        fetchAdmins(schoolId!!)

        // Set up click listener for the new back icon
        ivBackAdminList.setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }

        fabAddAdmin.setOnClickListener {
            if (schoolId.isNullOrEmpty()) {
                Toast.makeText(this, "Error: School ID is missing, cannot add admin.", Toast.LENGTH_LONG).show()
                Log.e("AdminListActivity", "Attempted to add admin with null or empty schoolId.")
                return@setOnClickListener
            }
            Log.d("AdminListActivity", "Launching AddAdminActivity with School ID: $schoolId")
            val intent = Intent(this, AddAdminActivity::class.java)
            intent.putExtra("SCHOOL_ID", schoolId)
            addAdminLauncher.launch(intent)
        }

        ivHome.setOnClickListener {
            val intent = Intent(this, SchoolListActivity::class.java)

            intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            startActivity(intent)
            finish()
        }
    }

    private fun fetchAdmins(schoolId: String) {
        lifecycleScope.launch {
            try {
                val response = withContext(Dispatchers.IO) {
                    ApiService.create().getAdminsBySchool(schoolId)
                }

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful && response.body() != null) {
                        val adminListResponse = response.body()
                        if (adminListResponse?.status == "success") {
                            val admins = adminListResponse.admins
                            if (admins.isNotEmpty()) {
                                rvAdminList.visibility = View.VISIBLE
                                tvNoAdmins.visibility = View.GONE
                                val adapter = AdminAdapter(admins)
                                rvAdminList.adapter = adapter
                            } else {
                                rvAdminList.visibility = View.GONE
                                tvNoAdmins.visibility = View.VISIBLE
                            }
                        } else {
                            Toast.makeText(this@AdminListActivity, "API Error: ${adminListResponse?.message}", Toast.LENGTH_LONG).show()
                            Log.e("AdminListActivity", "API Error: ${adminListResponse?.message} for School ID: $schoolId")
                            rvAdminList.visibility = View.GONE
                            tvNoAdmins.visibility = View.GONE
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val errorMessage = "Network/API Error: ${response.code()} - ${response.message()}\n$errorBody"
                        Log.e("AdminListActivity", errorMessage)
                        Toast.makeText(this@AdminListActivity, errorMessage, Toast.LENGTH_LONG).show()
                        rvAdminList.visibility = View.GONE
                        tvNoAdmins.visibility = View.GONE
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Log.e("AdminListActivity", "Error fetching admins (Network): ${e.message}", e)
                    Toast.makeText(this@AdminListActivity, "Network error: ${e.message}", Toast.LENGTH_LONG).show()
                    rvAdminList.visibility = View.GONE
                    tvNoAdmins.visibility = View.GONE
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Log.e("AdminListActivity", "An unexpected error occurred: ${e.message}", e)
                    Toast.makeText(this@AdminListActivity, "An unexpected error occurred: ${e.message}", Toast.LENGTH_LONG).show()
                    rvAdminList.visibility = View.GONE
                    tvNoAdmins.visibility = View.GONE
                }
            }
        }
    }
}