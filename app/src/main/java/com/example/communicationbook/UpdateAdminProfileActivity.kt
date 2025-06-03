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
import android.widget.Button
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.example.communicationbook.network.AdminUpdateRequest
import com.example.communicationbook.network.ApiService
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException

class UpdateAdminProfileActivity : AppCompatActivity() {

    private lateinit var ivBack: ImageView
    private lateinit var ivProfilePictureEditable: ImageView
    private lateinit var ivEditProfilePicture: ImageView
    private lateinit var etName: TextInputEditText
    private lateinit var etEmail: TextInputEditText
    private lateinit var etPhone: TextInputEditText
    private lateinit var btnSaveProfile: Button

    private val apiService = ApiService.create()
    private var adminId: String? = null
    private var selectedImageBase64: String? = null
    private var currentProfileUrl: String? = null // To store the current profile URL

    // ActivityResultLauncher for image selection
    private val pickImageLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val imageUri: Uri? = result.data?.data
            imageUri?.let { uri ->
                try {
                    val bitmap = MediaStore.Images.Media.getBitmap(this.contentResolver, uri)
                    ivProfilePictureEditable.setImageBitmap(bitmap) // Display selected image
                    selectedImageBase64 = encodeImageToBase64(bitmap) // Encode for upload
                } catch (e: IOException) {
                    Toast.makeText(this, "Failed to load image: ${e.message}", Toast.LENGTH_SHORT).show()
                    Log.e("UpdateAdminProfile", "Error loading image from URI: $uri", e)
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_update_admin_profile)

        // Initialize UI elements
        ivBack = findViewById(R.id.iv_back)
        ivProfilePictureEditable = findViewById(R.id.iv_profile_picture_editable)
        ivEditProfilePicture = findViewById(R.id.iv_edit_profile_picture)
        etName = findViewById(R.id.et_name)
        etEmail = findViewById(R.id.et_email)
        etPhone = findViewById(R.id.et_phone)
        btnSaveProfile = findViewById(R.id.btn_save_profile)

        adminId = intent.getStringExtra("admin_id")

        if (adminId.isNullOrEmpty()) {
            Toast.makeText(this, "Admin ID not found. Cannot update profile.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        // Pre-fill fields with current data passed from previous activity
        etName.setText(intent.getStringExtra("admin_name"))
        etEmail.setText(intent.getStringExtra("admin_email"))
        etPhone.setText(intent.getStringExtra("admin_phone"))

        // Load existing profile picture
        currentProfileUrl = intent.getStringExtra("profile_url") // Assuming you might pass this
        if (!currentProfileUrl.isNullOrEmpty()) {
            Glide.with(this)
                .load(currentProfileUrl)
                .placeholder(R.drawable.ic_person)
                .error(R.drawable.ic_error)
                .into(ivProfilePictureEditable)
        } else {
            ivProfilePictureEditable.setImageResource(R.drawable.ic_person)
        }

        // Fetch current details just in case they weren't passed or for fresher data
        fetchAdminDetails(adminId!!)


        ivBack.setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }

        ivEditProfilePicture.setOnClickListener {
            openImageChooser()
        }

        btnSaveProfile.setOnClickListener {
            saveAdminProfile()
        }
    }

    private fun openImageChooser() {
        val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        pickImageLauncher.launch(intent)
    }

    private fun encodeImageToBase64(bitmap: Bitmap): String {
        val byteArrayOutputStream = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.JPEG, 100, byteArrayOutputStream) // You can adjust format and quality
        val byteArray = byteArrayOutputStream.toByteArray()
        return Base64.encodeToString(byteArray, Base64.DEFAULT)
    }

    private fun fetchAdminDetails(adminId: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val response = apiService.getAdminProfile(adminId) // Use getAdminProfile

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val adminDetailsResponse = response.body()
                        if (adminDetailsResponse != null && adminDetailsResponse.status == "success") {
                            val admin = adminDetailsResponse.admin
                            if (admin != null) {
                                etName.setText(admin.name)
                                etEmail.setText(admin.gmail)
                                etPhone.setText(admin.phone)
                                currentProfileUrl = admin.profileUrl // Update current URL

                                if (!admin.profileUrl.isNullOrEmpty()) {
                                    Glide.with(this@UpdateAdminProfileActivity)
                                        .load(admin.profileUrl)
                                        .placeholder(R.drawable.ic_person)
                                        .error(R.drawable.ic_error)
                                        .into(ivProfilePictureEditable)
                                } else {
                                    ivProfilePictureEditable.setImageResource(R.drawable.ic_person)
                                }
                            }
                        } else {
                            Toast.makeText(this@UpdateAdminProfileActivity, "Failed to load current profile data: ${adminDetailsResponse?.message}", Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        Toast.makeText(this@UpdateAdminProfileActivity, "Error fetching current profile data: ${response.code()}", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@UpdateAdminProfileActivity, "Network error fetching profile: ${e.message}", Toast.LENGTH_SHORT).show()
                    Log.e("UpdateAdminProfile", "Error fetching admin details for pre-fill: ${e.message}", e)
                }
            }
        }
    }

    private fun saveAdminProfile() {
        val name = etName.text.toString().trim()
        val email = etEmail.text.toString().trim()
        val phone = etPhone.text.toString().trim()

        if (name.isEmpty() || email.isEmpty() || phone.isEmpty()) {
            Toast.makeText(this, "Please fill all fields.", Toast.LENGTH_SHORT).show()
            return
        }

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val request = AdminUpdateRequest(
                    adminId = adminId!!,
                    adminName = name,
                    adminGmail = email,
                    adminPhone = phone,
                    adminStatus = "Active", // Assuming status is not changed via this screen
                    adminProfileBase64 = selectedImageBase64 // Will be null if no new image selected
                )
                val response = apiService.updateAdminDetails(request)

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse != null && apiResponse.status == "success") {
                            Toast.makeText(this@UpdateAdminProfileActivity, "Profile updated successfully!", Toast.LENGTH_LONG).show()
                            setResult(Activity.RESULT_OK) // Indicate success to previous activity
                            finish()
                        } else {
                            val message = apiResponse?.message ?: "Unknown error"
                            Toast.makeText(this@UpdateAdminProfileActivity, "Update failed: $message", Toast.LENGTH_LONG).show()
                            Log.e("UpdateAdminProfile", "API returned status error: ${apiResponse?.status}, Message: $message")
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "No specific server message.")
                        } catch (e: Exception) {
                            "Error parsing error body."
                        }
                        Toast.makeText(this@UpdateAdminProfileActivity, "Update API failed. Code: ${response.code()} - $serverMessage", Toast.LENGTH_LONG).show()
                        Log.e("UpdateAdminProfile", "Update API call failed. Code: ${response.code()} - $serverMessage")
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@UpdateAdminProfileActivity, "Network error during update: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e("UpdateAdminProfile", "Network error updating admin details: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@UpdateAdminProfileActivity, "An unexpected error occurred: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e("UpdateAdminProfile", "Unexpected error updating admin details: ${e.message}", e)
                }
            }
        }
    }
}