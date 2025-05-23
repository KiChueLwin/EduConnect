// In file: app/src/main/java/com/example/communicationbook/UpdateSchoolActivity.kt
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
import android.widget.EditText
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView // Added for header title
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.example.communicationbook.network.ApiService
import com.example.communicationbook.network.SchoolDetail
import com.example.communicationbook.network.SchoolUpdateRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream

class UpdateSchoolActivity : AppCompatActivity() {

    private lateinit var apiService: ApiService
    private lateinit var schoolId: String // The ID of the school being updated

    // UI elements - UPDATED IDs TO MATCH XML
    private lateinit var updateSchoolTitle: TextView // For the header title
    private lateinit var txtSchoolId: EditText
    private lateinit var txtSchoolName: EditText
    private lateinit var radioGroupStatus: RadioGroup
    private lateinit var radioStatusActive: RadioButton
    private lateinit var radioStatusInactive: RadioButton
    private lateinit var txtDate: EditText
    private lateinit var txtThemeColor: EditText
    private lateinit var imageViewSchoolLogo: ImageView
    private lateinit var btnPickLogo: Button // Renamed for consistency
    private lateinit var btnBack: Button // New button
    private lateinit var btnUpdateSchool: Button // Renamed for consistency
    private lateinit var progressBarUpdateSchool: ProgressBar // Renamed for consistency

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
                        imageViewSchoolLogo.setImageBitmap(selectedImageBitmap)
                        isNewImageSelected = true // Mark that a new image is selected
                    } catch (e: Exception) {
                        Log.e("UpdateSchoolActivity", "Error loading image: ${e.message}")
                        Toast.makeText(this, "Failed to load image", Toast.LENGTH_SHORT).show()
                    }
                }
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_update_school)

        apiService = ApiService.create()

        // Initialize UI elements - UPDATED IDs
        updateSchoolTitle = findViewById(R.id.updateSchoolTitle)
        txtSchoolId = findViewById(R.id.txtSchoolId)
        txtSchoolName = findViewById(R.id.txtSchoolName)
        radioGroupStatus = findViewById(R.id.radioGroupStatus)
        radioStatusActive = findViewById(R.id.radioStatusActive)
        radioStatusInactive = findViewById(R.id.radioStatusInactive)
        txtDate = findViewById(R.id.txtDate)
        txtThemeColor = findViewById(R.id.txtThemeColor)
        imageViewSchoolLogo = findViewById(R.id.imageViewSchoolLogo)
        btnPickLogo = findViewById(R.id.btnPickLogo) // Renamed
        btnBack = findViewById(R.id.btnBack) // New button
        btnUpdateSchool = findViewById(R.id.btnUpdateSchool) // Renamed
        progressBarUpdateSchool = findViewById(R.id.progressBarUpdateSchool) // Renamed

        // Get school ID from the intent
        schoolId = intent.getStringExtra("school_id") ?: run {
            Toast.makeText(this, "School ID not provided.", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        // Make School ID non-editable
        txtSchoolId.setText(schoolId)
        txtSchoolId.isEnabled = false

        // Load existing school data
        loadSchoolDetails(schoolId)

        // Button Listeners
        btnPickLogo.setOnClickListener { // Renamed
            openImageChooser()
        }

        btnBack.setOnClickListener {
            onBackPressedDispatcher.onBackPressed() // Go back to previous activity
        }

        btnUpdateSchool.setOnClickListener { // Renamed
            updateSchool()
        }
    }

    private fun loadSchoolDetails(id: String) {
        progressBarUpdateSchool.visibility = ProgressBar.VISIBLE // Renamed
        lifecycleScope.launch {
            try {
                val response = withContext(Dispatchers.IO) {
                    apiService.getSchoolDetails(id)
                }

                if (response.isSuccessful) {
                    val schoolDetailsResponse = response.body()
                    if (schoolDetailsResponse?.status == "success" && schoolDetailsResponse.school != null) {
                        populateUI(schoolDetailsResponse.school)
                    } else {
                        Toast.makeText(this@UpdateSchoolActivity, schoolDetailsResponse?.message ?: "School not found.", Toast.LENGTH_LONG).show()
                        finish() // Close activity if school not found
                    }
                } else {
                    val errorBody = response.errorBody()?.string()
                    Log.e("UpdateSchoolActivity", "HTTP Error: ${response.code()} - $errorBody")
                    Toast.makeText(this@UpdateSchoolActivity, "Error loading school: ${response.code()}", Toast.LENGTH_LONG).show()
                    finish()
                }
            } catch (e: Exception) {
                Log.e("UpdateSchoolActivity", "Network/API Error loading school: ${e.message}", e)
                Toast.makeText(this@UpdateSchoolActivity, "Network error: ${e.message}", Toast.LENGTH_LONG).show()
                finish()
            } finally {
                progressBarUpdateSchool.visibility = ProgressBar.GONE // Renamed
            }
        }
    }

    private fun populateUI(school: SchoolDetail) {
        txtSchoolName.setText(school.name)
        if (school.status == "Active") {
            radioStatusActive.isChecked = true
        } else {
            radioStatusInactive.isChecked = true
        }
        txtDate.setText(school.createDate)
        txtThemeColor.setText(school.themeColor)

        // Load image using Glide
        school.logoUrl?.let { url ->
            if (url.isNotEmpty()) {
                Glide.with(this)
                    .load(url)
                    .placeholder(R.drawable.ic_image_placeholder) // Add a placeholder drawable
                    .error(R.drawable.ic_image_error) // Add an error drawable
                    .into(imageViewSchoolLogo)
            }
        }
    }

    private fun openImageChooser() {
        val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        pickImageLauncher.launch(intent)
    }

    private fun updateSchool() {
        val name = txtSchoolName.text.toString().trim()
        val status = if (radioStatusActive.isChecked) "Active" else "Inactive"
        val createDate = txtDate.text.toString().trim()
        val themeColor = txtThemeColor.text.toString().trim()

        if (name.isEmpty() || createDate.isEmpty() || themeColor.isEmpty()) {
            Toast.makeText(this, "Please fill all fields.", Toast.LENGTH_SHORT).show()
            return
        }

        progressBarUpdateSchool.visibility = ProgressBar.VISIBLE // Renamed

        lifecycleScope.launch {
            try {
                // Prepare base64 string for logo
                val logoBase64: String? = if (isNewImageSelected && selectedImageBitmap != null) {
                    bitmapToBase64(selectedImageBitmap!!)
                } else {
                    // If no new image selected, send null to PHP to indicate no change.
                    // The PHP script is designed to handle null/empty for logo by not updating it.
                    null
                }

                val request = SchoolUpdateRequest(
                    schoolId = schoolId,
                    schoolName = name,
                    schoolStatus = status,
                    date = createDate,
                    themeColor = themeColor,
                    schoolLogoBase64 = logoBase64
                )

                val response = withContext(Dispatchers.IO) {
                    apiService.updateSchoolDetails(request)
                }

                if (response.isSuccessful) {
                    val apiResponse = response.body()
                    if (apiResponse?.status == "success") {
                        Toast.makeText(this@UpdateSchoolActivity, apiResponse.message, Toast.LENGTH_LONG).show()
                        setResult(Activity.RESULT_OK) // Indicate success to previous activity
                        finish()
                    } else {
                        Toast.makeText(this@UpdateSchoolActivity, apiResponse?.message ?: "Update failed.", Toast.LENGTH_LONG).show()
                    }
                } else {
                    val errorBody = response.errorBody()?.string()
                    Log.e("UpdateSchoolActivity", "HTTP Error: ${response.code()} - $errorBody")
                    Toast.makeText(this@UpdateSchoolActivity, "Error updating school: ${response.code()}", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Log.e("UpdateSchoolActivity", "Network/API Error updating school: ${e.message}", e)
                Toast.makeText(this@UpdateSchoolActivity, "Network error: ${e.message}", Toast.LENGTH_LONG).show()
            } finally {
                progressBarUpdateSchool.visibility = ProgressBar.GONE // Renamed
            }
        }
    }

    private fun bitmapToBase64(bitmap: Bitmap): String {
        val byteArrayOutputStream = ByteArrayOutputStream()
        // Compress with PNG by default for transparency, or JPEG for smaller size (no transparency)
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, byteArrayOutputStream)
        val byteArray = byteArrayOutputStream.toByteArray()
        return Base64.encodeToString(byteArray, Base64.DEFAULT)
    }
}