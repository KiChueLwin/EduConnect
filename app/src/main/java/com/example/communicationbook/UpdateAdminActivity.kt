// In file: app/src/main/java/com/example/communicationbook/UpdateAdminActivity.kt
package com.example.communicationbook

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.util.Base64
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.example.communicationbook.databinding.ActivityUpdateAdminBinding
import com.example.communicationbook.network.Admin
import com.example.communicationbook.network.AdminUpdateRequest
import com.example.communicationbook.network.ApiService // Assuming ApiService is in this package
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream

class UpdateAdminActivity : AppCompatActivity() {

    private lateinit var binding: ActivityUpdateAdminBinding
    private val apiService = ApiService.create()
    private var adminId: String? = null

    private var selectedImageBitmap: Bitmap? = null
    private var isNewImageSelected: Boolean = false // Flag to track if a new image was selected

    // ActivityResultLauncher for image selection
    private val pickImageLauncher: ActivityResultLauncher<Intent> =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val imageUri: Uri? = result.data?.data
                imageUri?.let {
                    try {
                        val inputStream: InputStream? = contentResolver.openInputStream(it)
                        selectedImageBitmap = BitmapFactory.decodeStream(inputStream)
                        binding.imageViewAdminProfile.setImageBitmap(selectedImageBitmap) // Update UI
                        isNewImageSelected = true // Mark that a new image is selected
                    } catch (e: Exception) {
                        Log.e("UpdateAdminActivity", "Error loading image: ${e.message}")
                        Toast.makeText(this, "Failed to load image", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityUpdateAdminBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Get admin ID from the intent
        adminId = intent.getStringExtra("ADMIN_ID") ?: run {
            Toast.makeText(this, "Admin ID not provided.", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        // Make Admin ID non-editable
        binding.txtAdminId.setText(adminId)
        binding.txtAdminId.isEnabled = false

        // Load existing admin data
        adminId?.let { loadAdminDetails(it) }

        // Button Listeners
        binding.btnPickProfileImage.setOnClickListener {
            openImageChooser()
        }

        binding.iconBackUpdateAdmin.setOnClickListener { // Use the header back icon
            onBackPressedDispatcher.onBackPressed() // Go back to previous activity
        }

        binding.btnUpdateAdmin.setOnClickListener {
            updateAdmin() // Call the new update function
        }
    }

    private fun loadAdminDetails(id: String) {
        binding.progressBarUpdateAdmin.visibility = View.VISIBLE
        lifecycleScope.launch {
            try {
                val response = withContext(Dispatchers.IO) {
                    apiService.getAdminDetails(id) // Re-use getAdminDetails API
                }

                if (response.isSuccessful) {
                    val adminDetailsResponse = response.body()
                    if (adminDetailsResponse?.status == "success" && adminDetailsResponse.admin != null) {
                        populateUI(adminDetailsResponse.admin)
                    } else {
                        Toast.makeText(this@UpdateAdminActivity, adminDetailsResponse?.message ?: "Admin not found.", Toast.LENGTH_LONG).show()
                        finish() // Close activity if admin not found
                    }
                } else {
                    val errorBody = response.errorBody()?.string()
                    Log.e("UpdateAdminActivity", "HTTP Error: ${response.code()} - $errorBody")
                    Toast.makeText(this@UpdateAdminActivity, "Error loading admin: ${response.code()}", Toast.LENGTH_LONG).show()
                    finish()
                }
            } catch (e: Exception) {
                Log.e("UpdateAdminActivity", "Network/API Error loading admin: ${e.message}", e)
                Toast.makeText(this@UpdateAdminActivity, "Network error: ${e.message}", Toast.LENGTH_LONG).show()
                finish()
            } finally {
                binding.progressBarUpdateAdmin.visibility = View.GONE
            }
        }
    }

    private fun populateUI(admin: Admin) {
        binding.txtAdminName.setText(admin.name)
        binding.txtAdminGmail.setText(admin.gmail)
        binding.txtAdminPhone.setText(admin.phone)

        if (admin.status == "Active") {
            binding.radioAdminStatusActive.isChecked = true
        } else {
            binding.radioAdminStatusInactive.isChecked = true
        }

        // Load profile image using Glide
        admin.profileUrl?.let { url ->
            if (url.isNotEmpty()) {
                Glide.with(this)
                    .load(url)
                    .placeholder(R.drawable.default_profile_icon) // Add your placeholder
                    .error(R.drawable.default_profile_icon) // Add your error image
                    .into(binding.imageViewAdminProfile)
            } else {
                binding.imageViewAdminProfile.setImageResource(R.drawable.default_profile_icon)
            }
        } ?: binding.imageViewAdminProfile.setImageResource(R.drawable.default_profile_icon)
    }

    private fun openImageChooser() {
        val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        pickImageLauncher.launch(intent)
    }

    // New function to handle the update logic
    private fun updateAdmin() {
        val id = adminId // Already retrieved from intent
        val name = binding.txtAdminName.text.toString().trim()
        val gmail = binding.txtAdminGmail.text.toString().trim()
        val phone = binding.txtAdminPhone.text.toString().trim()
        val status = if (binding.radioAdminStatusActive.isChecked) "Active" else "Inactive"

        // Basic input validation
        if (id.isNullOrEmpty() || name.isEmpty() || gmail.isEmpty() || phone.isEmpty()) {
            Toast.makeText(this, "Please fill all required fields.", Toast.LENGTH_SHORT).show()
            return
        }

        binding.progressBarUpdateAdmin.visibility = View.VISIBLE

        lifecycleScope.launch {
            try {
                // Prepare base64 string for profile image if a new one was selected
                val profileBase64: String? = if (isNewImageSelected && selectedImageBitmap != null) {
                    bitmapToBase64(selectedImageBitmap!!)
                } else {
                    // If no new image selected, send null to PHP to indicate no change.
                    null
                }

                val request = AdminUpdateRequest(
                    adminId = id,
                    adminName = name,
                    adminGmail = gmail,
                    adminPhone = phone,
                    adminStatus = status,
                    adminProfileBase64 = profileBase64
                )

                val response = withContext(Dispatchers.IO) {
                    apiService.updateAdminDetails(request)
                }

                if (response.isSuccessful) {
                    val apiResponse = response.body()
                    if (apiResponse?.status == "success") {
                        Toast.makeText(this@UpdateAdminActivity, apiResponse.message, Toast.LENGTH_LONG).show()
                        setResult(Activity.RESULT_OK) // Indicate success to previous activity
                        finish() // Close the update activity
                    } else {
                        Toast.makeText(this@UpdateAdminActivity, apiResponse?.message ?: "Admin update failed.", Toast.LENGTH_LONG).show()
                        Log.e("UpdateAdminActivity", "API Error: ${apiResponse?.message}")
                    }
                } else {
                    val errorBody = response.errorBody()?.string()
                    Log.e("UpdateAdminActivity", "HTTP Error: ${response.code()} - $errorBody")
                    Toast.makeText(this@UpdateAdminActivity, "Error updating admin: ${response.code()}", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Log.e("UpdateAdminActivity", "Network/API Error updating admin: ${e.message}", e)
                Toast.makeText(this@UpdateAdminActivity, "Network error: ${e.message}", Toast.LENGTH_LONG).show()
            } finally {
                binding.progressBarUpdateAdmin.visibility = View.GONE
            }
        }
    }

    private fun bitmapToBase64(bitmap: Bitmap): String {
        val byteArrayOutputStream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, byteArrayOutputStream) // PNG for transparency
        val byteArray = byteArrayOutputStream.toByteArray()
        return Base64.encodeToString(byteArray, Base64.DEFAULT)
    }
}