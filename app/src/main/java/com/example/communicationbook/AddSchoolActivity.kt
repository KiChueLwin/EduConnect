package com.example.communicationbook

import android.app.Activity
import android.content.Intent // Import Intent
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.communicationbook.databinding.ActivityAddSchoolBinding
import com.example.communicationbook.data.SchoolRequest
import com.example.communicationbook.network.ApiService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import android.app.DatePickerDialog

class AddSchoolActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAddSchoolBinding
    private lateinit var selectImageLauncher: ActivityResultLauncher<Intent>
    private var selectedImageUri: Uri? = null

    private val apiService: ApiService by lazy {
        ApiService.create()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAddSchoolBinding.inflate(layoutInflater)
        setContentView(binding.root)

        selectImageLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                val data: Intent? = result.data
                selectedImageUri = data?.data
                selectedImageUri?.let { uri ->
                    binding.imageViewSchoolLogo.setImageURI(uri)
                    Log.d("AddSchoolActivity", "Selected Image URI: $uri")
                }
            } else {
                Log.d("AddSchoolActivity", "Image selection cancelled or failed.")
            }
        }

        binding.btnPickLogo.setOnClickListener {
            openImageChooser()
        }

        binding.btnAddSchool.setOnClickListener {
            addSchool()
        }

        binding.txtDate.setOnClickListener {
            showDatePickerDialog()
        }

        // Set up click listener for the new floating action button
        binding.iconListAddSchool.setOnClickListener {
            val intent = Intent(this, SchoolListActivity::class.java)
            startActivity(intent)
            // No finish() here, as user might want to return to Add School after viewing list
        }

        binding.progressBarAddSchool.visibility = View.GONE
        binding.btnAddSchool.isEnabled = true
    }

    private fun openImageChooser() {
        val intent = Intent(Intent.ACTION_PICK)
        intent.type = "image/*"
        selectImageLauncher.launch(intent)
    }

    private fun showDatePickerDialog() {
        val calendar = Calendar.getInstance()
        val year = calendar.get(Calendar.YEAR)
        val month = calendar.get(Calendar.MONTH)
        val day = calendar.get(Calendar.DAY_OF_MONTH)

        val datePickerDialog = DatePickerDialog(
            this,
            { _, selectedYear, selectedMonth, selectedDay ->
                val formattedDate = String.format(Locale.getDefault(), "%04d-%02d-%02d", selectedYear, selectedMonth + 1, selectedDay)
                binding.txtDate.setText(formattedDate)
            },
            year,
            month,
            day
        )
        datePickerDialog.show()
    }

    private fun addSchool() {
        clearErrorMessages()

        val schoolId = binding.txtSchoolId.text.toString().trim()
        val schoolName = binding.txtSchoolName.text.toString().trim()
        val schoolStatus = if (binding.radioStatusActive.isChecked) "Active" else "Inactive"
        val date = binding.txtDate.text.toString().trim()
        val themeColor = binding.txtThemeColor.text.toString().trim()

        var isValid = true

        if (schoolId.isEmpty()) {
            binding.tilSchoolId.error = "School ID cannot be empty."
            isValid = false
        } else {
            binding.tilSchoolId.error = null
        }

        if (schoolName.isEmpty()) {
            binding.tilSchoolName.error = "School Name cannot be empty."
            isValid = false
        } else {
            binding.tilSchoolName.error = null
        }

        if (date.isEmpty()) {
            binding.tilDate.error = "Date cannot be empty."
            isValid = false
        } else {
            binding.tilDate.error = null
        }

        if (themeColor.isEmpty()) {
            binding.tilThemeColor.error = "Theme Color cannot be empty."
            isValid = false
        } else {
            binding.tilThemeColor.error = null
        }

        if (selectedImageUri == null) {
            Toast.makeText(this, "Please select a school logo.", Toast.LENGTH_SHORT).show()
            isValid = false
        }

        if (!isValid) {
            return
        }

        lifecycleScope.launch {
            binding.progressBarAddSchool.visibility = View.VISIBLE
            binding.btnAddSchool.isEnabled = false

            try {
                val schoolLogoBase64 = withContext(Dispatchers.IO) {
                    selectedImageUri?.let { uri ->
                        contentResolver.openInputStream(uri)?.use { inputStream ->
                            val bytes = inputStream.readBytes()
                            Base64.encodeToString(bytes, Base64.DEFAULT)
                        }
                    } ?: ""
                }

                if (schoolLogoBase64.isEmpty()) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@AddSchoolActivity, "Failed to encode image. Please try again.", Toast.LENGTH_SHORT).show()
                    }
                    return@launch
                }

                val request = SchoolRequest(
                    schoolId = schoolId,
                    schoolName = schoolName,
                    schoolStatus = schoolStatus,
                    date = date,
                    themeColor = themeColor,
                    schoolLogoBase64 = schoolLogoBase64
                )

                val response = withContext(Dispatchers.IO) {
                    apiService.addSchool(request)
                }

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse != null && apiResponse.status == "success") {
                            Toast.makeText(this@AddSchoolActivity, "Success: ${apiResponse.message}", Toast.LENGTH_LONG).show()
                            clearInputFields()

                            // --- NEW CODE HERE: Navigate to SchoolListActivity ---
                            val intent = Intent(this@AddSchoolActivity, SchoolListActivity::class.java)
                            startActivity(intent)
                            finish() // Optional: Call finish() to remove AddSchoolActivity from the back stack
                            // ---------------------------------------------------

                        } else {
                            Toast.makeText(this@AddSchoolActivity, "API Error: ${apiResponse?.message ?: "Unknown API error"}", Toast.LENGTH_LONG).show()
                            Log.e("AddSchoolActivity", "API Error: ${apiResponse?.message ?: "Unknown API error"}")
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        Toast.makeText(this@AddSchoolActivity, "Network Error (${response.code()}): $errorBody", Toast.LENGTH_LONG).show()
                        Log.e("AddSchoolActivity", "Network HTTP Error: ${response.code()} - $errorBody")
                    }
                }

            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@AddSchoolActivity, "Network connection error: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e("AddSchoolActivity", "Network connection error", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@AddSchoolActivity, "An unexpected error occurred: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e("AddSchoolActivity", "Unexpected error", e)
                }
            } finally {
                withContext(Dispatchers.Main) {
                    binding.progressBarAddSchool.visibility = View.GONE
                    binding.btnAddSchool.isEnabled = true
                }
            }
        }
    }

    private fun clearErrorMessages() {
        binding.tilSchoolId.error = null
        binding.tilSchoolName.error = null
        binding.tilDate.error = null
        binding.tilThemeColor.error = null
    }

    private fun clearInputFields() {
        binding.txtSchoolId.text?.clear()
        binding.txtSchoolName.text?.clear()
        binding.txtDate.text?.clear()
        binding.txtThemeColor.text?.clear()
        binding.radioStatusActive.isChecked = true
        binding.imageViewSchoolLogo.setImageURI(null)
        selectedImageUri = null
    }
}