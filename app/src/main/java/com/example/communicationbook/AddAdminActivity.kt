// In file: app/src/main/java/com/example/communicationbook/AddAdminActivity.kt
package com.example.communicationbook

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.communicationbook.databinding.ActivityAddAdminBinding
import com.example.communicationbook.network.ApiService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

class AddAdminActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAddAdminBinding
    private val apiService = ApiService.create()
    private var selectedImageUri: Uri? = null
    private var schoolId: String? = null

    // ActivityResultLauncher for image selection
    private val pickImageLauncher: ActivityResultLauncher<String> =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri: Uri? ->
            if (uri != null) {
                selectedImageUri = uri
                binding.ivAdminProfileAdd.setImageURI(uri)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAddAdminBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Retrieve schoolId from the intent
        schoolId = intent.getStringExtra("SCHOOL_ID")
        Log.d("AddAdminActivity", "Received schoolId: $schoolId")

        if (schoolId.isNullOrEmpty()) {
            Toast.makeText(this, "School ID is missing. Cannot add admin.", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        binding.iconBackAddAdmin.setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }

        binding.btnSelectProfileImage.setOnClickListener {
            openImageChooser()
        }

        binding.btnAddAdminSubmit.setOnClickListener {
            addAdmin()
        }
    }

    private fun openImageChooser() {
        pickImageLauncher.launch("image/*")
    }

    private fun uriToFile(uri: Uri): File? {
        val contentResolver = applicationContext.contentResolver
        val fileName = "${System.currentTimeMillis()}_profile"
        val file = File(cacheDir, fileName) // Use cache directory for temporary file

        try {
            contentResolver.openInputStream(uri)?.use { inputStream ->
                FileOutputStream(file).use { outputStream ->
                    inputStream.copyTo(outputStream)
                }
            }
            return file
        } catch (e: IOException) {
            Log.e("AddAdminActivity", "Error converting URI to file: ${e.message}")
            e.printStackTrace()
            return null
        }
    }

    private fun addAdmin() {
        // Retrieve values from EditText fields
        val adminId = binding.etAdminId.text.toString().trim() // Get Admin ID
        val adminName = binding.etAdminName.text.toString().trim()
        val adminGmail = binding.etAdminGmail.text.toString().trim()
        val adminPhone = binding.etAdminPhone.text.toString().trim()
        val adminPassword = binding.etAdminPassword.text.toString().trim()

        // Basic validation
        if (adminId.isEmpty() || adminName.isEmpty() || adminGmail.isEmpty() || adminPhone.isEmpty() || adminPassword.isEmpty()) {
            Toast.makeText(this, "Please fill all required fields.", Toast.LENGTH_SHORT).show()
            return
        }

        binding.progressBarAddAdmin.visibility = View.VISIBLE
        binding.btnAddAdminSubmit.isEnabled = false

        lifecycleScope.launch {
            try {
                val profileImagePart = selectedImageUri?.let { uri ->
                    uriToFile(uri)?.let { file ->
                        val requestFile = file.asRequestBody("image/*".toMediaTypeOrNull())
                        MultipartBody.Part.createFormData("adminProfile", file.name, requestFile)
                    }
                }

                val response = withContext(Dispatchers.IO) {
                    apiService.addAdmin(
                        adminId, // Pass adminId here
                        schoolId!!,
                        adminName,
                        adminPhone,
                        adminGmail,
                        adminPassword,
                        "Active", // Default status to Active
                        profileImagePart
                    )
                }

                if (response.isSuccessful) {
                    val apiResponse = response.body()
                    if (apiResponse?.status == "success") {
                        Toast.makeText(this@AddAdminActivity, apiResponse.message, Toast.LENGTH_SHORT).show()
                        setResult(Activity.RESULT_OK) // Signal AdminListActivity to refresh
                        finish() // Close this activity
                    } else {
                        val errorMessage = apiResponse?.message ?: "Unknown error"
                        Toast.makeText(this@AddAdminActivity, "API Error: $errorMessage", Toast.LENGTH_LONG).show()
                        Log.e("AddAdminActivity", "API Error: $errorMessage")
                    }
                } else {
                    val errorBody = response.errorBody()?.string()
                    val errorMessage = "HTTP Error: ${response.code()} - ${errorBody}"
                    Toast.makeText(this@AddAdminActivity, errorMessage, Toast.LENGTH_LONG).show()
                    Log.e("AddAdminActivity", errorMessage)
                }
            } catch (e: IOException) {
                Toast.makeText(this@AddAdminActivity, "Network connection error: ${e.message}", Toast.LENGTH_LONG).show()
                Log.e("AddAdminActivity", "Network error: ${e.message}", e)
            } catch (e: Exception) {
                Toast.makeText(this@AddAdminActivity, "An unexpected error occurred: ${e.message}", Toast.LENGTH_LONG).show()
                Log.e("AddAdminActivity", "Unexpected error: ${e.message}", e)
            } finally {
                binding.progressBarAddAdmin.visibility = View.GONE
                binding.btnAddAdminSubmit.isEnabled = true
            }
        }
    }
}