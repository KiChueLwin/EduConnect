// SchoolDetailActivity.kt
// This file should be in your main package, e.g., com.example.communicationbook

package com.example.communicationbook

import android.app.Activity
import android.content.Intent // Import for Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AlertDialog
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.example.communicationbook.databinding.ActivitySchoolDetailBinding
import com.example.communicationbook.network.ApiService
import com.example.communicationbook.network.SchoolDetail
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import android.util.Log
import androidx.activity.result.ActivityResultLauncher // Import for ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts // Import for ActivityResultContracts

class SchoolDetailActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySchoolDetailBinding
    private val apiService: ApiService by lazy {
        ApiService.create()
    }
    private var currentSchoolId: String? = null

    // Declare the ActivityResultLauncher for UpdateSchoolActivity
    private val updateSchoolLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            // This block executes when UpdateSchoolActivity finishes with RESULT_OK
            // It means school details might have been updated, so refresh the display
            currentSchoolId?.let {
                fetchSchoolDetails(it) // Re-fetch details to update UI
                Toast.makeText(this, "School details refreshed!", Toast.LENGTH_SHORT).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySchoolDetailBinding.inflate(layoutInflater)
        setContentView(binding.root)

        currentSchoolId = intent.getStringExtra("school_id")

        if (currentSchoolId == null) {
            Toast.makeText(this, "School ID not provided.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        fetchSchoolDetails(currentSchoolId!!)
        setupListeners()
    }

    private fun setupListeners() {
        binding.iconBackSchoolDetail.setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }

        binding.btnDeleteSchool.setOnClickListener {
            showDeleteConfirmationDialog()
        }

        binding.btnUpdateSchool.setOnClickListener {
            currentSchoolId?.let { id ->
                val intent = Intent(this, UpdateSchoolActivity::class.java)
                intent.putExtra("school_id", id)
                updateSchoolLauncher.launch(intent)
            } ?: run {
                Toast.makeText(this, "School ID is not available for update.", Toast.LENGTH_SHORT).show()
            }
        }

        // --- MODIFIED SECTION ---
        binding.cardAdmin.setOnClickListener {
            // Navigate to AdminListActivity, passing the school ID
            currentSchoolId?.let { id ->
                val intent = Intent(this, AdminListActivity::class.java)
                intent.putExtra("SCHOOL_ID", id) // Key should match what AdminListActivity expects
                startActivity(intent)
            } ?: run {
                Toast.makeText(this, "School ID not available to view admins.", Toast.LENGTH_SHORT).show()
            }
        }
        // --- END MODIFIED SECTION ---

        binding.cardFranchise.setOnClickListener {
            Toast.makeText(this, "Franchise details for ${currentSchoolId} coming soon!", Toast.LENGTH_SHORT).show()
            // TODO: Navigate to Franchise list/details page for this school
        }
    }

    private fun fetchSchoolDetails(schoolId: String) {
        lifecycleScope.launch {
            binding.progressBarSchoolDetail.visibility = View.VISIBLE
            // Hide main content elements until loaded
            binding.headerSchoolDetail.visibility = View.GONE
            binding.imageViewSchoolLogoDetail.visibility = View.GONE
            binding.cardSchoolDetails.visibility = View.GONE
            binding.cardAdmin.visibility = View.GONE
            binding.cardFranchise.visibility = View.GONE
            binding.btnDeleteSchool.visibility = View.GONE
            binding.btnUpdateSchool.visibility = View.GONE

            try {
                val response = withContext(Dispatchers.IO) {
                    apiService.getSchoolDetails(schoolId)
                }

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val schoolDetailsResponse = response.body()
                        if (schoolDetailsResponse != null && schoolDetailsResponse.status == "success" && schoolDetailsResponse.school != null) {
                            displaySchoolDetails(schoolDetailsResponse.school)
                            // Show content elements once loaded
                            binding.headerSchoolDetail.visibility = View.VISIBLE
                            binding.imageViewSchoolLogoDetail.visibility = View.VISIBLE
                            binding.cardSchoolDetails.visibility = View.VISIBLE
                            binding.cardAdmin.visibility = View.VISIBLE
                            binding.cardFranchise.visibility = View.VISIBLE
                            binding.btnDeleteSchool.visibility = View.VISIBLE
                            binding.btnUpdateSchool.visibility = View.VISIBLE
                        } else {
                            val errorMessage = schoolDetailsResponse?.message ?: "School not found."
                            Toast.makeText(this@SchoolDetailActivity, "API Error: $errorMessage", Toast.LENGTH_LONG).show()
                            Log.e("SchoolDetailActivity", "API Error: $errorMessage for ID: $schoolId")
                            finish()
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        Toast.makeText(this@SchoolDetailActivity, "HTTP Error (${response.code()}): $errorBody", Toast.LENGTH_LONG).show()
                        Log.e("SchoolDetailActivity", "HTTP Error ${response.code()} fetching school details for ID: $schoolId, Body: $errorBody")
                        finish()
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@SchoolDetailActivity, "Network connection error: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e("SchoolDetailActivity", "IOException while fetching school details for ID: $schoolId", e)
                    finish()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@SchoolDetailActivity, "An unexpected error occurred: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e("SchoolDetailActivity", "General Exception while fetching school details for ID: $schoolId", e)
                    finish()
                }
            } finally {
                withContext(Dispatchers.Main) {
                    binding.progressBarSchoolDetail.visibility = View.GONE
                }
            }
        }
    }

    private fun displaySchoolDetails(school: SchoolDetail) {
        binding.tvDetailSchoolId.text = school.id
        binding.tvDetailSchoolName.text = school.name
        binding.tvDetailSchoolStatus.text = school.status
        binding.tvDetailCreateDate.text = school.createDate
        binding.tvDetailThemeColor.text = school.themeColor

        if (!school.logoUrl.isNullOrEmpty()) {
            Glide.with(this)
                .load(school.logoUrl)
                .placeholder(R.drawable.ic_image_placeholder)
                .error(R.drawable.ic_image_error)
                .into(binding.imageViewSchoolLogoDetail)
        } else {
            binding.imageViewSchoolLogoDetail.setImageResource(R.drawable.ic_image_placeholder)
        }
    }

    private fun showDeleteConfirmationDialog() {
        AlertDialog.Builder(this)
            .setTitle("Confirm Deactivation") // Changed title for clarity
            .setMessage("Are you sure you want to deactivate this school? Its status will be changed to 'Inactive'.")
            .setPositiveButton("Deactivate") { dialog, _ ->
                currentSchoolId?.let {
                    updateSchoolStatus(it, "Inactive")
                }
                dialog.dismiss()
            }
            .setNegativeButton("Cancel") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    private fun updateSchoolStatus(schoolId: String, newStatus: String) {
        lifecycleScope.launch {
            binding.progressBarSchoolDetail.visibility = View.VISIBLE
            binding.btnDeleteSchool.isEnabled = false // Disable delete button during operation

            try {
                val response = withContext(Dispatchers.IO) {
                    apiService.updateSchoolStatus(schoolId, newStatus)
                }

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse != null && apiResponse.status == "success") {
                            Toast.makeText(this@SchoolDetailActivity, "School status updated to '$newStatus'.", Toast.LENGTH_SHORT).show()
                            fetchSchoolDetails(schoolId) // Re-fetch details to update UI with new status
                        } else {
                            val errorMessage = apiResponse?.message ?: "Unknown error"
                            Toast.makeText(this@SchoolDetailActivity, "Failed to update status: $errorMessage", Toast.LENGTH_LONG).show()
                            Log.e("SchoolDetailActivity", "API Error updating status for ID: $schoolId, Status: $newStatus, Message: $errorMessage")
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        Toast.makeText(this@SchoolDetailActivity, "HTTP Error (${response.code()}): $errorBody", Toast.LENGTH_LONG).show()
                        Log.e("SchoolDetailActivity", "HTTP Error ${response.code()} updating status for ID: $schoolId, Body: $errorBody")
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@SchoolDetailActivity, "Network connection error: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e("SchoolDetailActivity", "IOException while updating school status for ID: $schoolId", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@SchoolDetailActivity, "An unexpected error occurred: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e("SchoolDetailActivity", "General Exception while updating school status for ID: $schoolId", e)
                }
            } finally {
                withContext(Dispatchers.Main) {
                    binding.progressBarSchoolDetail.visibility = View.GONE
                    binding.btnDeleteSchool.isEnabled = true // Re-enable delete button
                }
            }
        }
    }
}