package com.example.communicationbook

import android.app.Activity
import android.app.DatePickerDialog
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.util.Base64
import android.util.Log
import android.view.View // Import View for ProgressBar visibility
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.example.communicationbook.network.ApiService
import com.example.communicationbook.network.SchoolDetail // Ensure this exists in your network package
import com.example.communicationbook.network.SchoolUpdateRequest // Ensure this exists in your network package
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class UpdateSchoolActivity : AppCompatActivity() {

    private lateinit var apiService: ApiService
    private lateinit var schoolId: String // The ID of the school being updated

    // UI elements - UPDATED IDs TO MATCH XML
    private lateinit var updateSchoolTitle: TextView
    private lateinit var iconBackUpdateSchool: ImageView
    private lateinit var iconHomeUpdateSchool: ImageView
    private lateinit var txtSchoolId: EditText
    private lateinit var txtSchoolName: EditText
    private lateinit var radioGroupStatus: RadioGroup
    private lateinit var radioStatusActive: RadioButton
    private lateinit var radioStatusInactive: RadioButton
    private lateinit var txtDate: EditText
    private lateinit var txtThemeColor: EditText
    private lateinit var imageViewSchoolLogo: ImageView
    private lateinit var btnPickLogo: Button
    private lateinit var btnBack: Button
    private lateinit var btnUpdateSchool: Button
    private lateinit var progressBarUpdateSchool: ProgressBar

    private var selectedImageBitmap: Bitmap? = null
    private var isNewImageSelected: Boolean = false
    private var currentSchoolLogoUrl: String? = null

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

        // Initialize UI elements
        updateSchoolTitle = findViewById(R.id.updateSchoolTitle)
        iconBackUpdateSchool = findViewById(R.id.iconBackUpdateSchool)
        iconHomeUpdateSchool = findViewById(R.id.iconHomeUpdateSchool)
        txtSchoolId = findViewById(R.id.txtSchoolId)
        txtSchoolName = findViewById(R.id.txtSchoolName)
        radioGroupStatus = findViewById(R.id.radioGroupStatus)
        radioStatusActive = findViewById(R.id.radioStatusActive)
        radioStatusInactive = findViewById(R.id.radioStatusInactive)
        txtDate = findViewById(R.id.txtDate)
        txtThemeColor = findViewById(R.id.txtThemeColor)
        imageViewSchoolLogo = findViewById(R.id.imageViewSchoolLogo)
        btnPickLogo = findViewById(R.id.btnPickLogo)
        btnBack = findViewById(R.id.btnBack)
        btnUpdateSchool = findViewById(R.id.btnUpdateSchool)
        progressBarUpdateSchool = findViewById(R.id.progressBarUpdateSchool)

        // Get school ID from the intent
        schoolId = intent.getStringExtra("school_id") ?: run {
            Toast.makeText(this, "School ID not provided.", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        // Make School ID non-editable
        txtSchoolId.setText(schoolId)
        txtSchoolId.isEnabled = false

        setupListeners()
        loadSchoolDetails(schoolId)
    }

    private fun setupListeners() {
        // Handle back button click in header
        iconBackUpdateSchool.setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }

        // Handle home icon click in header to navigate to SchoolListActivity
        iconHomeUpdateSchool.setOnClickListener {
            navigateToSchoolList()
        }

        // Handle the "Back" button at the bottom of the form
        btnBack.setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }

        btnPickLogo.setOnClickListener {
            openImageChooser()
        }

        txtDate.setOnClickListener {
            showDatePickerDialog()
        }

        btnUpdateSchool.setOnClickListener {
            updateSchool()
        }
    }

    private fun navigateToSchoolList() {
        // Create an Intent to go to SchoolListActivity
        val intent = Intent(this, SchoolListActivity::class.java)

        intent.flags = Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
        startActivity(intent)
        finish()
    }

    private fun loadSchoolDetails(id: String) {
        progressBarUpdateSchool.visibility = View.VISIBLE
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
                        finish()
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
                progressBarUpdateSchool.visibility = View.GONE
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


        currentSchoolLogoUrl = school.logoUrl

        // Load image using Glide
        school.logoUrl?.let { url ->
            if (url.isNotEmpty()) {
                Glide.with(this)
                    .load(url)
                    .placeholder(R.drawable.ic_image_placeholder)
                    .error(R.drawable.ic_image_error)
                    .into(imageViewSchoolLogo)
            }
        }
    }

    private fun openImageChooser() {
        val intent = Intent(Intent.ACTION_PICK, MediaStore.Images.Media.EXTERNAL_CONTENT_URI)
        pickImageLauncher.launch(intent)
    }

    private fun showDatePickerDialog() {
        val calendar = Calendar.getInstance()
        val year = calendar.get(Calendar.YEAR)
        val month = calendar.get(Calendar.MONTH)
        val day = calendar.get(Calendar.DAY_OF_MONTH)

        DatePickerDialog(this, { _, selectedYear, selectedMonth, selectedDay ->
            val selectedDate = Calendar.getInstance().apply {
                set(selectedYear, selectedMonth, selectedDay)
            }
            val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            txtDate.setText(dateFormat.format(selectedDate.time))
        }, year, month, day).show()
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

        progressBarUpdateSchool.visibility = View.VISIBLE
        btnUpdateSchool.isEnabled = false // Disable buttons during update
        btnBack.isEnabled = false
        btnPickLogo.isEnabled = false
        iconBackUpdateSchool.isEnabled = false
        iconHomeUpdateSchool.isEnabled = false


        lifecycleScope.launch {
            try {
                // Prepare base64 string for logo
                val logoBase64: String? = if (isNewImageSelected && selectedImageBitmap != null) {
                    bitmapToBase64(selectedImageBitmap!!)
                } else {
                    // If no new image selected, send null. PHP will handle keeping the old one.
                    null
                }

                val request = SchoolUpdateRequest(
                    schoolId = schoolId,
                    schoolName = name,
                    schoolStatus = status,
                    date = createDate,
                    themeColor = themeColor,
                    schoolLogoBase64 = logoBase64 // This will be null if no new image selected
                )

                val response = withContext(Dispatchers.IO) {
                    apiService.updateSchoolDetails(request) // Call the correct API service method
                }

                withContext(Dispatchers.Main) { // Switch back to Main thread for UI updates
                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse?.status == "success") {
                            Toast.makeText(this@UpdateSchoolActivity, apiResponse.message, Toast.LENGTH_LONG).show()
                            // Navigate back to SchoolListActivity after successful update
                            navigateToSchoolList()
                        } else {
                            Toast.makeText(this@UpdateSchoolActivity, apiResponse?.message ?: "Update failed.", Toast.LENGTH_LONG).show()
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        Log.e("UpdateSchoolActivity", "HTTP Error: ${response.code()} - $errorBody")
                        Toast.makeText(this@UpdateSchoolActivity, "Error updating school: ${response.code()}", Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: Exception) {
                Log.e("UpdateSchoolActivity", "Network/API Error updating school: ${e.message}", e)
                Toast.makeText(this@UpdateSchoolActivity, "Network error: ${e.message}", Toast.LENGTH_LONG).show()
            } finally {
                withContext(Dispatchers.Main) { // Ensure UI re-enabling happens on Main thread
                    progressBarUpdateSchool.visibility = View.GONE
                    btnUpdateSchool.isEnabled = true
                    btnBack.isEnabled = true
                    btnPickLogo.isEnabled = true
                    iconBackUpdateSchool.isEnabled = true
                    iconHomeUpdateSchool.isEnabled = true
                }
            }
        }
    }

    private fun bitmapToBase64(bitmap: Bitmap): String {
        val byteArrayOutputStream = ByteArrayOutputStream()

        bitmap.compress(Bitmap.CompressFormat.PNG, 100, byteArrayOutputStream)
        val byteArray = byteArrayOutputStream.toByteArray()
        return Base64.encodeToString(byteArray, Base64.DEFAULT)
    }
}