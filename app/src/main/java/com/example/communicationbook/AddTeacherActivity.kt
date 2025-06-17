package com.example.communicationbook

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.communicationbook.databinding.ActivityAddTeacherBinding
import com.example.communicationbook.network.ApiService
import com.example.communicationbook.network.AddTeacherResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException

class AddTeacherActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAddTeacherBinding

    private val apiService = ApiService.create()
    private var adminId: String? = null
    private var schoolId: String? = null
    private var selectedImageUri: Uri? = null

    private val TAG = "AddTeacherActivity"

    // ActivityResultLauncher for picking an image from the gallery
    private val pickImageLauncher: ActivityResultLauncher<Intent> =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) {
                selectedImageUri = result.data?.data // Get the URI of the selected image
                selectedImageUri?.let { uri ->
                    binding.ivProfilePhoto.setImageURI(uri) // Display the selected image
                    Toast.makeText(this, "Photo selected!", Toast.LENGTH_SHORT).show()
                    Log.d(TAG, "Selected image URI: $uri")
                } ?: run {
                    Toast.makeText(this, "Failed to get image URI.", Toast.LENGTH_SHORT).show()
                    Log.e(TAG, "Selected image data was null.")
                }
            } else {
                // If user cancels photo selection, reset selectedImageUri to null
                selectedImageUri = null
                binding.ivProfilePhoto.setImageResource(R.drawable.ic_image_placeholder) // Reset to default placeholder
                Toast.makeText(this, "Photo selection cancelled.", Toast.LENGTH_SHORT).show()
                Log.d(TAG, "Photo selection cancelled by user.")
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAddTeacherBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Retrieve adminId and schoolId from intent (if needed, adjust as per your app flow)
        adminId = intent.getStringExtra("admin_id")
        schoolId = intent.getStringExtra("school_id") // Fetch schoolId if relevant for teachers

        // Optional: Check if schoolId or adminId are crucial for adding teachers
        if (adminId == null) { // Or schoolId == null if teachers are tied to schools
            Toast.makeText(this, "Admin ID not found. Cannot add teacher.", Toast.LENGTH_LONG).show()
            Log.e(TAG, "Admin ID is null. Finishing activity.")
            finish()
            return
        }

        Log.d(TAG, "Received Admin ID: $adminId, School ID: $schoolId (if applicable)")


        // Set up the toolbar's back button and title
        binding.ivBack.setOnClickListener {
            onBackPressedDispatcher.onBackPressed() // Standard back navigation
        }
        binding.tvToolbarTitle.text = "Add New Teacher" // Set title for this activity


        binding.btnSelectPhoto.setOnClickListener {
            openImageChooser()
        }


        binding.btnAddTeacher.setOnClickListener {
            addTeacher()
        }

        binding.btnViewTeacherList.setOnClickListener {
            val intent = Intent(this, TeacherListActivity::class.java).apply {
                putExtra("school_id", schoolId)
                putExtra("admin_id", adminId)
            }
            startActivity(intent)
        }
    }

    private fun openImageChooser() {
        val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "image/*" // Filter for image files
        }
        // Ensure the intent can be handled
        if (intent.resolveActivity(packageManager) != null) {
            pickImageLauncher.launch(intent)
        } else {
            Toast.makeText(this, "No application available to pick images.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun addTeacher() {
        val teacherName = binding.etTeacherName.text.toString().trim()
        val teacherPosition = binding.etTeacherPosition.text.toString().trim()
        val teacherEmail = binding.etTeacherEmail.text.toString().trim()
        val teacherPassword = binding.etTeacherPassword.text.toString().trim()
        val teacherStatus = "Active"
        val schoolId = intent.getStringExtra("school_id")


        if (schoolId == null) {
            Toast.makeText(this, "School ID is missing. Cannot add teacher.", Toast.LENGTH_LONG).show()
            return
        }

        if (teacherName.isEmpty() || teacherPosition.isEmpty() || teacherEmail.isEmpty() || teacherPassword.isEmpty() || schoolId.isNullOrEmpty()) {
            Toast.makeText(this, "Please fill all required fields, including School ID.", Toast.LENGTH_SHORT).show()
            return
        }

        // DEBUG LOGS (keep these for now if you're still debugging other issues, otherwise you can remove them)
        Log.d(TAG, "DEBUG (Client): teacherEmail (trimmed) before API call: '${teacherEmail}'")
        Log.d(TAG, "DEBUG (Client): teacherEmail length (trimmed) before API call: ${teacherEmail.length}")

        // Basic validation for required fields
        if (teacherName.isEmpty() || teacherPosition.isEmpty() || teacherEmail.isEmpty() || teacherPassword.isEmpty()) {
            Toast.makeText(this, "Please fill all required fields.", Toast.LENGTH_SHORT).show()
            return
        }

        // Email validation
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(teacherEmail).matches()) {
            Toast.makeText(this, "Please enter a valid email address.", Toast.LENGTH_SHORT).show()
            return
        }

        // Prepare MultipartBody.Part for the image
        var profileImagePart: MultipartBody.Part? = null
        selectedImageUri?.let { uri ->
            try {
                // Read the image data from the URI
                contentResolver.openInputStream(uri)?.use { inputStream ->
                    val byteArrayOutputStream = ByteArrayOutputStream()
                    inputStream.copyTo(byteArrayOutputStream)
                    val imageBytes = byteArrayOutputStream.toByteArray()

                    // Create RequestBody from byte array
                    val requestFile = imageBytes.toRequestBody("image/*".toMediaTypeOrNull())

                    // Create MultipartBody.Part
                    // "trProfile" must match the @Part name in ApiService and $_FILES key in PHP
                    profileImagePart = MultipartBody.Part.createFormData("trProfile", "profile_image.jpg", requestFile)
                    Log.d(TAG, "Image data prepared for upload. Size: ${imageBytes.size} bytes.")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error preparing image for upload: ${e.message}", e)
                Toast.makeText(this, "Error preparing image for upload.", Toast.LENGTH_SHORT).show()
                return // Stop the process if image prep fails
            }
        }


        // Make the API call using Coroutines
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                // Call the addTeacher endpoint from ApiService
                val response = apiService.addTeacher(
                    trName = teacherName,
                    trPosition = teacherPosition,
                    trMail = teacherEmail,
                    trPassword = teacherPassword,
                    trStatus = teacherStatus,
                    schID = schoolId,
                    trProfile = profileImagePart
                )

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse != null && apiResponse.status == "success") {
                            Toast.makeText(this@AddTeacherActivity, apiResponse.message, Toast.LENGTH_LONG).show()
                            Log.d(TAG, "Teacher '${teacherName}' added successfully. New ID: ${apiResponse.trID}")

                            // --- NAVIGATION CHANGE HERE ---
                            // Create an Intent to go back to the AccountDashboardActivity
                            val intent = Intent(this@AddTeacherActivity, AccountDashboardActivity::class.java)
                            // You might want to pass data back if needed, e.g., if dashboard needs to refresh
                            // intent.putExtra("refresh_teachers", true)
                            startActivity(intent)
                            finish() // Finish this activity so the user can't come back to it with the back button
                            // --- END NAVIGATION CHANGE ---

                        } else {
                            val message = apiResponse?.message ?: "Unknown error adding teacher."
                            Toast.makeText(this@AddTeacherActivity, "Failed to add teacher: $message", Toast.LENGTH_LONG).show()
                            Log.e(TAG, "Failed to add teacher: ${response.code()} - $message")
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "Failed to add teacher.")
                        } catch (e: Exception) {
                            "Error parsing error body."
                        }
                        Toast.makeText(this@AddTeacherActivity, "Error adding teacher: $serverMessage", Toast.LENGTH_LONG).show()
                        Log.e(TAG, "Error adding teacher: ${response.code()} - $serverMessage")
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@AddTeacherActivity, "Network error: Cannot connect to server. ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Network error adding teacher: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@AddTeacherActivity, "An unexpected error occurred: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Unexpected error adding teacher: ${e.message}", e)
                }
            }
        }
    }
}