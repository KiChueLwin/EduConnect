package com.example.communicationbook

import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.communicationbook.databinding.ActivityUpdateTeacherPasswordBinding
import com.example.communicationbook.network.ApiService
import com.example.communicationbook.network.TeacherPasswordChangeRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException

class UpdateTeacherPasswordActivity : AppCompatActivity() {

    private lateinit var binding: ActivityUpdateTeacherPasswordBinding
    private val apiService = ApiService.create()

    private var teacherId: String? = null
    private var schoolId: String? = null // For theme color if needed
    private var adminId: String? = null // For logging/context

    private val TAG = "UpdateTeacherPasswordAct"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityUpdateTeacherPasswordBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Retrieve teacherId from intent
        teacherId = intent.getStringExtra("trID")
        schoolId = intent.getStringExtra("school_id") // For toolbar theme
        adminId = intent.getStringExtra("admin_id")

        if (teacherId == null) {
            Toast.makeText(this, "Teacher ID not found. Cannot change password.", Toast.LENGTH_LONG).show()
            Log.e(TAG, "Teacher ID is null. Finishing activity.")
            finish()
            return
        }

        Log.d(TAG, "Changing password for Teacher ID: '$teacherId', School ID: '$schoolId', Admin ID: '$adminId'")

        // Set up the toolbar
        binding.ivBack.setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }
        binding.tvToolbarTitle.text = "Change Teacher Password"

        // Set up button click listener
        binding.btnChangePassword.setOnClickListener {
            changeTeacherPassword()
        }

        // Load school theme color for the toolbar
        loadSchoolThemeColor()
    }

    private fun changeTeacherPassword() {
        val currentPassword = binding.etCurrentPassword.text.toString()
        val newPassword = binding.etNewPassword.text.toString()
        val confirmPassword = binding.etConfirmPassword.text.toString()

        // Input validation
        if (currentPassword.isEmpty() || newPassword.isEmpty() || confirmPassword.isEmpty()) {
            Toast.makeText(this, "Please fill all fields.", Toast.LENGTH_SHORT).show()
            return
        }
        if (newPassword != confirmPassword) {
            Toast.makeText(this, "New password and confirm password do not match.", Toast.LENGTH_SHORT).show()
            return
        }
        if (newPassword.length < 6) { // Example: minimum password length
            Toast.makeText(this, "New password must be at least 6 characters long.", Toast.LENGTH_SHORT).show()
            return
        }

        binding.progressBar.visibility = View.VISIBLE // Show progress bar
        setInputsEnabled(false) // Disable inputs during API call

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val request = TeacherPasswordChangeRequest(
                    trID = teacherId!!, // Use the teacher ID
                    currentPassword = currentPassword,
                    newPassword = newPassword
                )
                // Call the API endpoint
                val response = apiService.changeTeacherPassword(request)

                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE // Hide progress bar
                    setInputsEnabled(true) // Re-enable inputs

                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse != null && apiResponse.status == "success") {
                            Toast.makeText(this@UpdateTeacherPasswordActivity, apiResponse.message, Toast.LENGTH_LONG).show()
                            Log.d(TAG, "Teacher password updated successfully for ID: $teacherId")
                            finish() // Go back to the previous activity (UpdateTeacherActivity)
                        } else {
                            val message = apiResponse?.message ?: "Unknown error changing password."
                            Toast.makeText(this@UpdateTeacherPasswordActivity, "Failed to change password: $message", Toast.LENGTH_LONG).show()
                            Log.e(TAG, "Failed to change password: ${response.code()} - $message")
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "Server error changing password.")
                        } catch (e: Exception) {
                            "Error parsing server error response."
                        }
                        Toast.makeText(this@UpdateTeacherPasswordActivity, "Error changing password: $serverMessage", Toast.LENGTH_LONG).show()
                        Log.e(TAG, "API call to change teacher password failed: ${response.code()} - $serverMessage")
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    setInputsEnabled(true)
                    Toast.makeText(this@UpdateTeacherPasswordActivity, "Network error: Cannot connect to server. ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Network error changing teacher password: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    setInputsEnabled(true)
                    Toast.makeText(this@UpdateTeacherPasswordActivity, "An unexpected error occurred: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Unexpected error changing teacher password: ${e.message}", e)
                }
            }
        }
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
                                        binding.toolbarContentLayout.setBackgroundColor(color)
                                    } catch (e: IllegalArgumentException) {
                                        Log.e(TAG, "Invalid theme color hex: $themeColorHex", e)
                                        binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@UpdateTeacherPasswordActivity, R.color.defaultSchoolColor))
                                    }
                                } else {
                                    Log.d(TAG, "Theme color is null or empty for school ID: $id. Using default.")
                                    binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@UpdateTeacherPasswordActivity, R.color.defaultSchoolColor))
                                }
                            } else {
                                Log.e(TAG, "Failed to get school details for theme: ${schoolDetailsResponse?.message}. Using default color.")
                                binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@UpdateTeacherPasswordActivity, R.color.defaultSchoolColor))
                            }
                        } else {
                            Log.e(TAG, "API call for school details failed for theme: ${response.code()}. Using default color.")
                            binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@UpdateTeacherPasswordActivity, R.color.defaultSchoolColor))
                        }
                    }
                } catch (e: IOException) {
                    Log.e(TAG, "Network error fetching school theme color: ${e.message}", e)
                    withContext(Dispatchers.Main) {
                        binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@UpdateTeacherPasswordActivity, R.color.defaultSchoolColor))
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error fetching school theme color: ${e.message}", e)
                    withContext(Dispatchers.Main) {
                        binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@UpdateTeacherPasswordActivity, R.color.defaultSchoolColor))
                    }
                }
            }
        } ?: run {
            Log.d(TAG, "School ID is null when trying to load theme color. Using default.")
            binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@UpdateTeacherPasswordActivity, R.color.defaultSchoolColor))
        }
    }

    // Helper function to enable/disable input fields and buttons
    private fun setInputsEnabled(enabled: Boolean) {
        binding.etCurrentPassword.isEnabled = enabled
        binding.etNewPassword.isEnabled = enabled
        binding.etConfirmPassword.isEnabled = enabled
        binding.btnChangePassword.isEnabled = enabled
    }
}
