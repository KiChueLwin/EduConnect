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
import com.example.communicationbook.databinding.ActivityAddParentBinding
import com.example.communicationbook.network.ApiService
import com.example.communicationbook.network.AddParentResponse
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException

class AddParentActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAddParentBinding

    private val apiService = ApiService.create()
    private var adminId: String? = null
    private var schoolId: String? = null
    private var selectedImageUri: Uri? = null

    private val TAG = "AddParentActivity" // Keep for focused logging

    // ActivityResultLauncher for picking an image from the gallery
    private val pickImageLauncher: ActivityResultLauncher<Intent> =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == RESULT_OK) {
                selectedImageUri = result.data?.data
                selectedImageUri?.let { uri ->
                    binding.ivProfilePhoto.setImageURI(uri)
                    Toast.makeText(this, "Photo selected!", Toast.LENGTH_SHORT).show()
                } ?: run {
                    Toast.makeText(this, "Failed to get image URI.", Toast.LENGTH_SHORT).show()
                }
            } else {
                selectedImageUri = null // Reset if selection is cancelled
                binding.ivProfilePhoto.setImageResource(R.drawable.ic_image_placeholder)
                Toast.makeText(this, "Photo selection cancelled.", Toast.LENGTH_SHORT).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAddParentBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Retrieve adminId and schoolId from intent
        adminId = intent.getStringExtra("admin_id")
        schoolId = intent.getStringExtra("school_id")

        if (adminId == null || schoolId == null) {
            Toast.makeText(this, "Admin ID or School ID not found. Cannot add parent.", Toast.LENGTH_LONG).show()
            Log.e(TAG, "Admin ID or School ID is null. Finishing activity.") // Critical error logging
            finish()
            return
        }

        // Set up the toolbar's back button and title
        binding.ivBack.setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }
        binding.tvToolbarTitle.text = "Add New Parent"

        // Set up click listener for selecting profile photo
        binding.btnSelectPhoto.setOnClickListener {
            openImageChooser()
        }

        // Set up click listener for adding parent
        binding.btnAddParent.setOnClickListener {
            addParent()
        }

        // Set up click listener for viewing parent list
        binding.btnViewParentList.setOnClickListener {
            // TODO: Implement ParentListActivity navigation here
             val intent = Intent(this, ParentListActivity::class.java).apply {
                 putExtra("school_id", schoolId)
                 putExtra("admin_id", adminId)
             }
             startActivity(intent)
            Toast.makeText(this, "View Parent List functionality (TODO)", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openImageChooser() {
        val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "image/*"
        }
        if (intent.resolveActivity(packageManager) != null) {
            pickImageLauncher.launch(intent)
        } else {
            Toast.makeText(this, "No application available to pick images.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun addParent() {
        val parentName = binding.etParentName.text.toString().trim()
        val parentPhone = binding.etParentPhone.text.toString().trim()
        val parentNRC = binding.etParentNrc.text.toString().trim()
        val parentAddress = binding.etParentAddress.text.toString().trim()
        val parentGmail = binding.etParentEmail.text.toString().trim() // Corrected to parentGmail
        val parentPassword = binding.etParentPassword.text.toString().trim()
        val parentStatus = "Active"

        if (schoolId == null) {
            Toast.makeText(this, "School ID is missing. Cannot add parent.", Toast.LENGTH_LONG).show()
            return
        }

        // Basic validation for required fields
        if (parentName.isEmpty() || parentPhone.isEmpty() || parentNRC.isEmpty() ||
            parentAddress.isEmpty() || parentGmail.isEmpty() || parentPassword.isEmpty()) { // Validating parentGmail
            Toast.makeText(this, "Please fill all required fields.", Toast.LENGTH_SHORT).show()
            return
        }

        // Email validation
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(parentGmail).matches()) { // Validating parentGmail
            Toast.makeText(this, "Please enter a valid email address.", Toast.LENGTH_SHORT).show()
            return
        }

        // Prepare MultipartBody.Part for the image
        var profileImagePart: MultipartBody.Part? = null
        selectedImageUri?.let { uri ->
            try {
                contentResolver.openInputStream(uri)?.use { inputStream ->
                    val byteArrayOutputStream = ByteArrayOutputStream()
                    inputStream.copyTo(byteArrayOutputStream)
                    val imageBytes = byteArrayOutputStream.toByteArray()

                    val requestFile = imageBytes.toRequestBody("image/*".toMediaTypeOrNull())

                    // "parProfile" must match the @Part name in ApiService and $_FILES key in PHP
                    profileImagePart = MultipartBody.Part.createFormData("parProfile", "profile_image.jpg", requestFile)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error preparing image for upload: ${e.message}", e) // Log image prep errors
                Toast.makeText(this, "Error preparing image for upload.", Toast.LENGTH_SHORT).show()
                return
            }
        }

        // Make the API call using Coroutines
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val response = apiService.addParent(
                    parName = parentName,
                    parPhone = parentPhone,
                    parNRC = parentNRC,
                    parAddress = parentAddress,
                    parGmail = parentGmail, // Corrected to parGmail
                    parPassword = parentPassword,
                    parStatus = parentStatus,
                    schID = schoolId!!,
                    parProfile = profileImagePart
                )

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse != null && apiResponse.status == "success") {
                            Toast.makeText(this@AddParentActivity, apiResponse.message, Toast.LENGTH_LONG).show()
                            Log.i(TAG, "Parent added successfully. ID: ${apiResponse.parID}") // Info log
                            // Navigate back to AccountDashboardActivity
                            val intent = Intent(this@AddParentActivity, AccountDashboardActivity::class.java)
                            startActivity(intent)
                            finish()
                        } else {
                            val message = apiResponse?.message ?: "Unknown error adding parent."
                            Toast.makeText(this@AddParentActivity, "Failed to add parent: $message", Toast.LENGTH_LONG).show()
                            Log.e(TAG, "API failed response: ${response.code()} - $message") // Error log
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "Failed to add parent.")
                        } catch (e: Exception) {
                            "Error parsing server error message."
                        }
                        Toast.makeText(this@AddParentActivity, "Error adding parent: $serverMessage", Toast.LENGTH_LONG).show()
                        Log.e(TAG, "HTTP error: ${response.code()} - $serverMessage") // Error log
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@AddParentActivity, "Network error: Cannot connect to server.", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Network exception: ${e.message}", e) // Critical error log
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@AddParentActivity, "An unexpected error occurred.", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "General exception: ${e.message}", e) // Critical error log
                }
            }
        }
    }
}