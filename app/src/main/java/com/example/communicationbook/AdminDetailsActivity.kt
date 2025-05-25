// In file: app/src/main/java/com/example/communicationbook/AdminDetailsActivity.kt
package com.example.communicationbook

import android.app.Activity // Required for Activity.RESULT_OK
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts // Required for ActivityResultContracts
import androidx.appcompat.app.AlertDialog // Import for AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.example.communicationbook.databinding.ActivityAdminDetailsBinding // Ensure this matches your layout file
import com.example.communicationbook.network.Admin
import com.example.communicationbook.network.ApiService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AdminDetailsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAdminDetailsBinding
    private val apiService = ApiService.create()
    private var adminId: String? = null

    // Launcher to handle result from UpdateAdminActivity or ChangeAdminPasswordActivity
    private val activityResultLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            // If the launched activity finished with RESULT_OK, it means an update/change was successful
            // Refresh the admin details on this page. This is good practice even if password change
            // doesn't directly affect the displayed details, it ensures consistency.
            adminId?.let { fetchAdminDetails() }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAdminDetailsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        adminId = intent.getStringExtra("ADMIN_ID")
        Log.d("AdminDetailsActivity", "Received Admin ID: $adminId")

        if (adminId.isNullOrEmpty()) {
            Toast.makeText(this, "Admin ID is missing. Cannot load details.", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        binding.iconBackAdminDetail.setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }

        binding.btnUpdateAdmin.setOnClickListener {
            adminId?.let { id ->
                // Launch the UpdateAdminActivity, passing the admin ID
                val intent = Intent(this, UpdateAdminActivity::class.java).apply {
                    putExtra("ADMIN_ID", id)
                }
                activityResultLauncher.launch(intent) // Use the launcher to get a result back
            }
        }

        binding.btnDeleteAdmin.setOnClickListener {
            adminId?.let { id ->
                showDeleteConfirmationDialog(id) // Call the confirmation dialog
            }
        }

        // NEW: Change Password button listener
        binding.btnChangePassword.setOnClickListener {
            adminId?.let { id ->
                val intent = Intent(this, ChangeAdminPasswordActivity::class.java).apply {
                    putExtra("ADMIN_ID", id) // Pass the admin ID
                }
                activityResultLauncher.launch(intent) // Use the launcher
            }
        }

        // Initial data fetch when the activity is created
        fetchAdminDetails()
    }

    // Function to fetch admin details from the API
    private fun fetchAdminDetails() {
        binding.progressBarAdminDetail.visibility = View.VISIBLE
        lifecycleScope.launch {
            try {
                val response = withContext(Dispatchers.IO) {
                    apiService.getAdminDetails(adminId!!)
                }

                if (response.isSuccessful) {
                    val apiResponse = response.body()
                    if (apiResponse?.status == "success" && apiResponse.admin != null) {
                        displayAdminDetails(apiResponse.admin)
                    } else {
                        val errorMessage = apiResponse?.message ?: "Unknown error"
                        Toast.makeText(this@AdminDetailsActivity, "API Error: $errorMessage", Toast.LENGTH_LONG).show()
                        Log.e("AdminDetailsActivity", "API Error: $errorMessage")
                        // Consider finishing the activity if details cannot be loaded
                        // finish()
                    }
                } else {
                    val errorBody = response.errorBody()?.string()
                    val errorMessage = "HTTP Error: ${response.code()} - ${errorBody}"
                    Toast.makeText(this@AdminDetailsActivity, errorMessage, Toast.LENGTH_LONG).show()
                    Log.e("AdminDetailsActivity", errorMessage)
                    // Consider finishing the activity on HTTP error
                    // finish()
                }
            } catch (e: Exception) {
                Toast.makeText(this@AdminDetailsActivity, "Error fetching admin details: ${e.message}", Toast.LENGTH_LONG).show()
                Log.e("AdminDetailsActivity", "Error fetching admin details: ${e.message}", e)
                // Consider finishing the activity on network error
                // finish()
            } finally {
                binding.progressBarAdminDetail.visibility = View.GONE
            }
        }
    }

    // Function to populate UI elements with admin data
    private fun displayAdminDetails(admin: Admin) {
        binding.tvDetailAdminId.text = admin.id
        binding.tvDetailAdminName.text = admin.name
        binding.tvDetailAdminGmail.text = admin.gmail
        binding.tvDetailAdminPhone.text = admin.phone
        binding.tvDetailAdminStatus.text = admin.status

        admin.profileUrl?.let { url ->
            if (url.isNotEmpty()) {
                Glide.with(this)
                    .load(url)
                    .placeholder(R.drawable.default_profile_icon)
                    .error(R.drawable.default_profile_icon)
                    .into(binding.imageViewAdminProfileDetail)
            } else {
                binding.imageViewAdminProfileDetail.setImageResource(R.drawable.default_profile_icon)
            }
        } ?: binding.imageViewAdminProfileDetail.setImageResource(R.drawable.default_profile_icon)
    }

    // Dialog for confirming admin deactivation/deletion
    private fun showDeleteConfirmationDialog(id: String) {
        AlertDialog.Builder(this)
            .setTitle("Confirm Deactivation")
            .setMessage("Are you sure you want to deactivate this admin? Inactive admins will not appear in the active admin list.")
            .setPositiveButton("Yes, Deactivate") { dialog, _ ->
                deleteAdmin(id) // Proceed with deactivation if confirmed
                dialog.dismiss()
            }
            .setNegativeButton("Cancel") { dialog, _ ->
                dialog.dismiss() // Dismiss the dialog if cancelled
            }
            .show()
    }

    // Function to "delete" (deactivate) an admin via API call
    private fun deleteAdmin(id: String) {
        binding.progressBarAdminDetail.visibility = View.VISIBLE
        lifecycleScope.launch {
            try {
                val response = withContext(Dispatchers.IO) {
                    apiService.updateAdminStatus(id, "Inactive") // Set status to 'Inactive'
                }

                if (response.isSuccessful) {
                    val apiResponse = response.body()
                    if (apiResponse?.status == "success") {
                        Toast.makeText(this@AdminDetailsActivity, apiResponse.message, Toast.LENGTH_SHORT).show()
                        // Admin successfully "deleted" (status changed), now go back to list
                        setResult(Activity.RESULT_OK) // Indicate success to the calling activity (e.g., AdminListActivity)
                        finish()
                    } else {
                        val errorMessage = apiResponse?.message ?: "Unknown error"
                        Toast.makeText(this@AdminDetailsActivity, "Deactivation failed: $errorMessage", Toast.LENGTH_LONG).show()
                        Log.e("AdminDetailsActivity", "Deactivation API Error: $errorMessage")
                    }
                } else {
                    val errorBody = response.errorBody()?.string()
                    val errorMessage = "Deactivation HTTP Error: ${response.code()} - ${errorBody}"
                    Toast.makeText(this@AdminDetailsActivity, errorMessage, Toast.LENGTH_LONG).show()
                    Log.e("AdminDetailsActivity", errorMessage)
                }
            } catch (e: Exception) {
                Toast.makeText(this@AdminDetailsActivity, "Error deactivating admin: ${e.message}", Toast.LENGTH_LONG).show()
                Log.e("AdminDetailsActivity", "Error deactivating admin: ${e.message}", e)
            } finally {
                binding.progressBarAdminDetail.visibility = View.GONE
            }
        }
    }
}