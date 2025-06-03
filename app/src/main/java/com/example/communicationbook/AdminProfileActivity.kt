package com.example.communicationbook

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.example.communicationbook.network.ApiService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException

class AdminProfileActivity : AppCompatActivity() {

    private lateinit var ivBack: ImageView
    private lateinit var tvAdminName: TextView
    private lateinit var tvAdminEmail: TextView
    private lateinit var tvAdminPhone: TextView
    private lateinit var tvAdminStatus: TextView
    private lateinit var ivProfilePicture: ImageView
    private lateinit var btnUpdateProfile: Button
    private lateinit var btnChangePassword: Button

    private val apiService = ApiService.create()
    private var adminId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_admin_profile)

        // Initialize UI elements
        ivBack = findViewById(R.id.iv_back)
        tvAdminName = findViewById(R.id.tv_admin_name)
        tvAdminEmail = findViewById(R.id.tv_admin_email)
        tvAdminPhone = findViewById(R.id.tv_admin_phone)
        tvAdminStatus = findViewById(R.id.tv_admin_status)
        ivProfilePicture = findViewById(R.id.iv_profile_picture)
        btnUpdateProfile = findViewById(R.id.btn_update_profile)
        btnChangePassword = findViewById(R.id.btn_change_password)

        // Get admin ID from intent
        adminId = intent.getStringExtra("admin_id")

        if (adminId.isNullOrEmpty()) {
            Toast.makeText(this, "Admin ID not found.", Toast.LENGTH_SHORT).show()
            Log.e("AdminProfileActivity", "Admin ID is null or empty in intent.")
            finish() // Close activity if no admin ID
            return
        }

        // Set up back button
        ivBack.setOnClickListener {
            onBackPressedDispatcher.onBackPressed() // Recommended way to handle back press
        }

        // Set up button listeners (will navigate to new activities later)
        btnUpdateProfile.setOnClickListener {
            // TODO: Navigate to UpdateAdminProfileActivity
            if (adminId != null) {
                val intent = Intent(this, UpdateAdminProfileActivity::class.java).apply {
                    putExtra("admin_id", adminId)

                    putExtra("admin_name", tvAdminName.text.toString())
                    putExtra("admin_email", tvAdminEmail.text.toString())
                    putExtra("admin_phone", tvAdminPhone.text.toString())
                    putExtra("admin_status", tvAdminStatus.text.toString())

                }
                startActivity(intent)
            }
        }

        btnChangePassword.setOnClickListener {
            // TODO: Navigate to ChangeAdminPasswordActivity
            if (adminId != null) {
                val intent = Intent(this, ChangePasswordByAdminActivity::class.java).apply {
                    putExtra("admin_id", adminId)
                }
                startActivity(intent)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Refresh admin details when returning to this activity (e.g., after updating profile)
        adminId?.let {
            fetchAdminDetails(it)
        }
    }

    private fun fetchAdminDetails(adminId: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                Log.d("AdminProfileActivity", "Fetching admin details for adminID: $adminId...")
                // *** CHANGE: Calling getAdminProfile instead of getAdminDetails ***
                val response = apiService.getAdminProfile(adminId)

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val adminDetailsResponse = response.body()
                        if (adminDetailsResponse != null && adminDetailsResponse.status == "success") {
                            val admin = adminDetailsResponse.admin
                            if (admin != null) {
                                tvAdminName.text = admin.name
                                tvAdminEmail.text = admin.gmail
                                tvAdminPhone.text = admin.phone
                                tvAdminStatus.text = admin.status // Display the status

                                // Load profile picture using Glide
                                if (!admin.profileUrl.isNullOrEmpty()) {
                                    Glide.with(this@AdminProfileActivity)
                                        .load(admin.profileUrl)
                                        .placeholder(R.drawable.ic_person) // Placeholder while loading
                                        .error(R.drawable.ic_error) // Error image if loading fails
                                        .into(ivProfilePicture)
                                } else {
                                    ivProfilePicture.setImageResource(R.drawable.ic_person) // Default if no URL
                                }
                                Log.d("AdminProfileActivity", "Admin details loaded successfully for ID: $adminId")
                            } else {
                                Toast.makeText(this@AdminProfileActivity, "Admin data is null in response.", Toast.LENGTH_LONG).show()
                                Log.e("AdminProfileActivity", "Admin data object is null within successful response for ID: $adminId")
                            }
                        } else {
                            val errorMessage = adminDetailsResponse?.message ?: "Unknown error"
                            Toast.makeText(this@AdminProfileActivity, "Failed to load admin details: $errorMessage", Toast.LENGTH_LONG).show()
                            Log.e("AdminProfileActivity", "API returned status error for ID: $adminId: ${adminDetailsResponse?.status}, Message: $errorMessage")
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "No specific server message.")
                        } catch (e: Exception) {
                            "Error parsing error body."
                        }
                        val errorMessage = "API call failed for ID: $adminId. Code: ${response.code()} - $serverMessage"
                        Toast.makeText(this@AdminProfileActivity, errorMessage, Toast.LENGTH_LONG).show()
                        Log.e("AdminProfileActivity", errorMessage)
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@AdminProfileActivity, "Network error: Cannot connect to server. Check URL and server status. ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e("AdminProfileActivity", "Network error fetching admin details for ID: $adminId: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@AdminProfileActivity, "An unexpected error occurred: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e("AdminProfileActivity", "Unexpected error fetching admin details for ID: $adminId: ${e.message}", e)
                }
            }
        }
    }
}