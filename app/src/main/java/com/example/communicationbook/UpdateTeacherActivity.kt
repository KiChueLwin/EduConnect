package com.example.communicationbook

import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.example.communicationbook.databinding.ActivityUpdateTeacherBinding
import com.example.communicationbook.network.ApiService
import com.example.communicationbook.network.Teacher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException

class UpdateTeacherActivity : AppCompatActivity() {

    private lateinit var binding: ActivityUpdateTeacherBinding
    private val apiService = ApiService.create()

    private var teacherId: String? = null
    private var schoolId: String? = null // Passed from TeacherListActivity
    private var adminId: String? = null // Passed from TeacherListActivity

    private var currentTeacherDetails: Teacher? = null // To store the fetched teacher data
    private var selectedImageUri: Uri? = null // For new profile photo selection

    private val TAG = "UpdateTeacherActivity"

    // ActivityResultLauncher for picking an image from the gallery
    private val pickImageLauncher: ActivityResultLauncher<Intent> =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) {
                selectedImageUri = result.data?.data // Get the URI of the selected image
                selectedImageUri?.let { uri ->
                    binding.ivProfilePhoto.setImageURI(uri) // Display the selected image
                    Toast.makeText(this, "New photo selected!", Toast.LENGTH_SHORT).show()
                    Log.d(TAG, "Selected new image URI: $uri")
                } ?: run {
                    Toast.makeText(this, "Failed to get new image URI.", Toast.LENGTH_SHORT).show()
                    Log.e(TAG, "Selected image data was null after picking.")
                }
            } else {
                // If user cancels photo selection, keep the existing image or placeholder
                Toast.makeText(this, "Photo selection cancelled.", Toast.LENGTH_SHORT).show()
                Log.d(TAG, "Photo selection cancelled by user. Keeping existing image.")
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityUpdateTeacherBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Retrieve data from intent
        teacherId = intent.getStringExtra("trID")
        schoolId = intent.getStringExtra("school_id")
        adminId = intent.getStringExtra("admin_id")

        if (teacherId == null) {
            Toast.makeText(this, "Teacher ID not found. Cannot update teacher.", Toast.LENGTH_LONG).show()
            Log.e(TAG, "Teacher ID is null. Finishing activity.")
            finish()
            return
        }

        Log.d(TAG, "Received Teacher ID: '$teacherId', School ID: '$schoolId', Admin ID: '$adminId'")

        // Set up the toolbar's back button and title
        binding.ivBack.setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }
        binding.tvToolbarTitle.text = "Update Teacher" // Specific title for this activity

        // Set up click listeners
        binding.btnSelectPhoto.setOnClickListener {
            openImageChooser()
        }

        binding.btnUpdateTeacherDetails.setOnClickListener {
            updateTeacherDetails() // This function will now be fully implemented
        }

        binding.btnUpdateTeacherPassword.setOnClickListener {
            // --- NEW: Navigate to UpdateTeacherPasswordActivity ---
            val intent = Intent(this, UpdateTeacherPasswordActivity::class.java).apply {
                putExtra("trID", teacherId) // Pass the teacher's ID
                putExtra("school_id", schoolId) // Pass for toolbar theme consistency
                putExtra("admin_id", adminId) // Pass for logging/context if needed in password activity
            }
            startActivity(intent)
            Log.d(TAG, "Navigating to UpdateTeacherPasswordActivity for teacher: $teacherId")
            // --- END NEW ---
        }

        // Load teacher details and school theme color when the activity is created
        loadTeacherDetails()
        loadSchoolThemeColor()
    }

    private fun openImageChooser() {
        val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "image/*" // Filter for image files
        }
        if (intent.resolveActivity(packageManager) != null) {
            pickImageLauncher.launch(intent)
        } else {
            Toast.makeText(this, "No application available to pick images.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun loadTeacherDetails() {
        // Show progress bar
        binding.progressBar.visibility = View.VISIBLE
        // Disable input fields while loading
        setInputsEnabled(false)

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                // Call API to get teacher details by ID
                val response = apiService.getTeacherDetails(trID = teacherId!!)

                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE // Hide progress bar
                    setInputsEnabled(true) // Enable input fields

                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse != null && apiResponse.status == "success" && apiResponse.teacher != null) {
                            currentTeacherDetails = apiResponse.teacher // Store fetched data
                            populateUI(apiResponse.teacher) // Populate UI with fetched data
                            Log.d(TAG, "Teacher details loaded successfully for ID: ${teacherId}")
                        } else {
                            val message = apiResponse?.message ?: "Failed to load teacher details."
                            Toast.makeText(this@UpdateTeacherActivity, message, Toast.LENGTH_LONG).show()
                            Log.e(TAG, "Failed to load teacher details: ${response.code()} - $message")
                            finish() // Close activity if details can't be loaded
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "Server error loading details.")
                        } catch (e: Exception) {
                            "Error parsing server error response."
                        }
                        Toast.makeText(this@UpdateTeacherActivity, "Error loading teacher details: $serverMessage", Toast.LENGTH_LONG).show()
                        Log.e(TAG, "API call to get teacher details failed: ${response.code()} - $serverMessage")
                        finish() // Close activity on API error
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    setInputsEnabled(true)
                    Toast.makeText(this@UpdateTeacherActivity, "Network error: Cannot connect to server. ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Network error fetching teacher details: ${e.message}", e)
                    finish()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    setInputsEnabled(true)
                    Toast.makeText(this@UpdateTeacherActivity, "An unexpected error occurred: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Unexpected error fetching teacher details: ${e.message}", e)
                    finish()
                }
            }
        }
    }

    private fun populateUI(teacher: Teacher) {
        binding.etTeacherName.setText(teacher.trName)
        binding.etTeacherPosition.setText(teacher.trPosition)
        binding.etTeacherEmail.setText(teacher.trMail)

        // Load profile image using Glide
        if (!teacher.trProfileUrl.isNullOrEmpty()) {
            Glide.with(this)
                .load(teacher.trProfileUrl)
                .placeholder(R.drawable.ic_image_placeholder) // Placeholder image
                .error(R.drawable.ic_image_placeholder) // Error image if loading fails
                .into(binding.ivProfilePhoto)
        } else {
            binding.ivProfilePhoto.setImageResource(R.drawable.ic_image_placeholder)
        }
        // Reset selectedImageUri to null as we've loaded the current photo.
        // It will only be set if the user explicitly picks a NEW photo.
        selectedImageUri = null
    }

    private fun updateTeacherDetails() {
        val newTeacherName = binding.etTeacherName.text.toString().trim()
        val newTeacherPosition = binding.etTeacherPosition.text.toString().trim()
        val newTeacherEmail = binding.etTeacherEmail.text.toString().trim()

        // Get current status from currentTeacherDetails (assuming we keep the status as is, e.g., "Active")
        val currentStatus = currentTeacherDetails?.trStatus ?: "Active"

        // Basic validation
        if (newTeacherName.isEmpty() || newTeacherPosition.isEmpty() || newTeacherEmail.isEmpty()) {
            Toast.makeText(this, "Please fill all required fields.", Toast.LENGTH_SHORT).show()
            return
        }

        // Email validation
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(newTeacherEmail).matches()) {
            Toast.makeText(this, "Please enter a valid email address.", Toast.LENGTH_SHORT).show()
            return
        }

        binding.progressBar.visibility = View.VISIBLE // Show progress bar
        setInputsEnabled(false) // Disable inputs during update

        // Prepare MultipartBody.Part for the image if a new one was selected
        var profileImagePart: MultipartBody.Part? = null
        selectedImageUri?.let { uri ->
            try {
                contentResolver.openInputStream(uri)?.use { inputStream ->
                    val byteArrayOutputStream = ByteArrayOutputStream()
                    inputStream.copyTo(byteArrayOutputStream)
                    val imageBytes = byteArrayOutputStream.toByteArray()
                    val requestFile = imageBytes.toRequestBody("image/*".toMediaTypeOrNull())
                    // "trProfile" must match the @Part name in ApiService and $_FILES key in PHP
                    profileImagePart = MultipartBody.Part.createFormData("trProfile", "profile_image.jpg", requestFile)
                    Log.d(TAG, "New image data prepared for upload. Size: ${imageBytes.size} bytes.")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error preparing new image for upload: ${e.message}", e)
                Toast.makeText(this, "Error preparing new image for upload.", Toast.LENGTH_SHORT).show()
                binding.progressBar.visibility = View.GONE
                setInputsEnabled(true)
                return // Stop the process if image prep fails
            }
        }

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                // Call the updateTeacher endpoint
                val response = apiService.updateTeacher(
                    trID = teacherId!!, // Use the ID we received
                    trName = newTeacherName,
                    trPosition = newTeacherPosition,
                    trMail = newTeacherEmail,
                    trStatus = currentStatus, // Keep current status
                    trProfile = profileImagePart // Will be null if no new image selected
                )

                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE // Hide progress bar
                    setInputsEnabled(true) // Enable inputs

                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse != null && apiResponse.status == "success") {
                            Toast.makeText(this@UpdateTeacherActivity, apiResponse.message, Toast.LENGTH_LONG).show()
                            Log.d(TAG, "Teacher details updated successfully for ID: $teacherId")
                            finish() // Go back to the previous activity (TeacherListActivity)
                        } else {
                            val message = apiResponse?.message ?: "Unknown error updating teacher."
                            Toast.makeText(this@UpdateTeacherActivity, "Failed to update teacher: $message", Toast.LENGTH_LONG).show()
                            Log.e(TAG, "Failed to update teacher: ${response.code()} - $message")
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "Server error updating teacher.")
                        } catch (e: Exception) {
                            "Error parsing server error response."
                        }
                        Toast.makeText(this@UpdateTeacherActivity, "Error updating teacher: $serverMessage", Toast.LENGTH_LONG).show()
                        Log.e(TAG, "API call to update teacher failed: ${response.code()} - $serverMessage")
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    setInputsEnabled(true)
                    Toast.makeText(this@UpdateTeacherActivity, "Network error: Cannot connect to server. ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Network error updating teacher: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    binding.progressBar.visibility = View.GONE
                    setInputsEnabled(true)
                    Toast.makeText(this@UpdateTeacherActivity, "An unexpected error occurred: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Unexpected error updating teacher: ${e.message}", e)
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
                                        binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@UpdateTeacherActivity, R.color.defaultSchoolColor))
                                    }
                                } else {
                                    Log.d(TAG, "Theme color is null or empty for school ID: $id. Using default.")
                                    binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@UpdateTeacherActivity, R.color.defaultSchoolColor))
                                }
                            } else {
                                Log.e(TAG, "Failed to get school details for theme: ${schoolDetailsResponse?.message}. Using default color.")
                                binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@UpdateTeacherActivity, R.color.defaultSchoolColor))
                            }
                        } else {
                            Log.e(TAG, "API call for school details failed for theme: ${response.code()}. Using default color.")
                            binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@UpdateTeacherActivity, R.color.defaultSchoolColor))
                        }
                    }
                } catch (e: IOException) {
                    Log.e(TAG, "Network error fetching school theme color: ${e.message}", e)
                    withContext(Dispatchers.Main) {
                        binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@UpdateTeacherActivity, R.color.defaultSchoolColor))
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error fetching school theme color: ${e.message}", e)
                    withContext(Dispatchers.Main) {
                        binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@UpdateTeacherActivity, R.color.defaultSchoolColor))
                    }
                }
            }
        } ?: run {
            Log.d(TAG, "School ID is null when trying to load theme color. Using default.")
            binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@UpdateTeacherActivity, R.color.defaultSchoolColor))
        }
    }

    // Helper function to enable/disable input fields and buttons
    private fun setInputsEnabled(enabled: Boolean) {
        binding.etTeacherName.isEnabled = enabled
        binding.etTeacherPosition.isEnabled = enabled
        binding.etTeacherEmail.isEnabled = enabled
        binding.btnSelectPhoto.isEnabled = enabled
        binding.btnUpdateTeacherDetails.isEnabled = enabled
        binding.btnUpdateTeacherPassword.isEnabled = enabled
    }
}
