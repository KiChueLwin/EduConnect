package com.example.communicationbook

import android.app.DatePickerDialog
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.example.communicationbook.databinding.ActivityAddStudentBinding
import com.example.communicationbook.network.ApiService
import com.example.communicationbook.network.Parent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class AddStudentActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAddStudentBinding
    private val apiService = ApiService.create()

    private var adminId: String? = null
    private var schoolId: String? = null
    private var selectedImageUri: Uri? = null


    private var allParents: List<Parent> = emptyList()


    private var selectedParent: Parent? = null

    companion object {
        private const val TAG = "AddStudentActivity"
    }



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
                selectedImageUri = null
                binding.ivProfilePhoto.setImageResource(R.drawable.ic_image_placeholder)
                Toast.makeText(this, "Photo selection cancelled.", Toast.LENGTH_SHORT).show()
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAddStudentBinding.inflate(layoutInflater)
        setContentView(binding.root)


        adminId = intent.getStringExtra("admin_id")
        schoolId = intent.getStringExtra("school_id")

        if (adminId == null || schoolId == null) {
            Toast.makeText(this, "Admin ID or School ID not found. Cannot add student.", Toast.LENGTH_LONG).show()
            Log.e(TAG, "Admin ID or School ID is null. Finishing activity.")
            finish()
            return
        }


        binding.ivBack.setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }
        binding.tvToolbarTitle.text = "Add New Student"


        loadSchoolThemeColor()


        binding.btnSelectPhoto.setOnClickListener {
            openImageChooser()
        }


        binding.etStudentDob.setOnClickListener {
            showDatePickerDialog()
        }
        binding.tilStudentDob.setEndIconOnClickListener {
            showDatePickerDialog()
        }



        setupParentAutoCompleteTextView()

        loadParents()


        binding.btnAddStudent.setOnClickListener {
            addStudent()
        }


        binding.btnViewStudentList.setOnClickListener {
            // TODO: Implement StudentListActivity navigation here
            val intent = Intent(this, StudentListActivity::class.java).apply {
                putExtra("school_id", schoolId)
                putExtra("admin_id", adminId)
            }
            startActivity(intent)
            Toast.makeText(this, "View Student List functionality (TODO)", Toast.LENGTH_SHORT).show()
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
                                        binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@AddStudentActivity, R.color.defaultSchoolColor))
                                    }
                                } else {
                                    Log.d(TAG, "Theme color is null or empty for school ID: $id. Using default.")
                                    binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@AddStudentActivity, R.color.defaultSchoolColor))
                                }
                            } else {
                                Log.e(TAG, "Failed to get school details for theme: ${schoolDetailsResponse?.message}. Using default color.")
                                binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@AddStudentActivity, R.color.defaultSchoolColor))
                            }
                        } else {
                            Log.e(TAG, "API call for school details failed for theme: ${response.code()}. Using default color.")
                            binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@AddStudentActivity, R.color.defaultSchoolColor))
                        }
                    }
                } catch (e: IOException) {
                    Log.e(TAG, "Network error fetching school theme color: ${e.message}", e)
                    withContext(Dispatchers.Main) {
                        binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@AddStudentActivity, R.color.defaultSchoolColor))
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error fetching school theme color: ${e.message}", e)
                    withContext(Dispatchers.Main) {
                        binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@AddStudentActivity, R.color.defaultSchoolColor))
                    }
                }
            }
        } ?: run {
            Log.d(TAG, "School ID is null when trying to load theme color. Using default.")
            binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@AddStudentActivity, R.color.defaultSchoolColor))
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

    private fun showDatePickerDialog() {
        val calendar = Calendar.getInstance()
        val year = calendar.get(Calendar.YEAR)
        val month = calendar.get(Calendar.MONTH)
        val day = calendar.get(Calendar.DAY_OF_MONTH)

        val datePickerDialog = DatePickerDialog(
            this,
            { _, selectedYear, selectedMonth, selectedDay ->
                // Format the date as YYYY-MM-DD
                val selectedDate = String.format(Locale.getDefault(), "%04d-%02d-%02d",
                    selectedYear, selectedMonth + 1, selectedDay)
                binding.etStudentDob.setText(selectedDate)
            },
            year,
            month,
            day
        )
        datePickerDialog.show()
    }

    private fun setupParentAutoCompleteTextView() {

        val parentNamesAdapter = ArrayAdapter<String>(
            this,
            android.R.layout.simple_dropdown_item_1line,
            mutableListOf()
        )
        binding.actvParentSelector.setAdapter(parentNamesAdapter)


        binding.actvParentSelector.threshold = 1


        binding.actvParentSelector.setOnItemClickListener { parent, view, position, id ->
            val selectedParentName = parent.getItemAtPosition(position).toString()

            selectedParent = allParents.find { it.parName == selectedParentName }
            Log.d(TAG, "Selected parent: ${selectedParent?.parName} (ID: ${selectedParent?.parID})")
        }

        binding.actvParentSelector.onFocusChangeListener = View.OnFocusChangeListener { v, hasFocus ->
            if (!hasFocus) {

                val currentText = (v as AutoCompleteTextView).text.toString().trim()
                val foundParent = allParents.find { it.parName == currentText }
                if (foundParent == null) {
                    selectedParent = null
                    binding.actvParentSelector.setText("")
                    Toast.makeText(this, "Please select a valid parent from the list.", Toast.LENGTH_SHORT).show()
                } else {
                    selectedParent = foundParent
                }
            }
        }
    }

    private fun loadParents() {
        val currentSchoolId = schoolId
        if (currentSchoolId.isNullOrEmpty()) {
            Toast.makeText(this, "School ID is missing. Cannot load parents for selection.", Toast.LENGTH_LONG).show()
            return
        }


        Toast.makeText(this, "Loading parents...", Toast.LENGTH_SHORT).show()

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val response = apiService.getParents(
                    schID = currentSchoolId,
                    parStatus = "Active"
                )

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse != null && apiResponse.status == "success" && !apiResponse.parents.isNullOrEmpty()) {
                            allParents = apiResponse.parents
                            val parentNames = allParents.map { it.parName }
                            val adapter = binding.actvParentSelector.adapter as ArrayAdapter<String>
                            adapter.clear()
                            adapter.addAll(parentNames)
                            adapter.notifyDataSetChanged()
                            Log.d(TAG, "Parents loaded for AutoCompleteTextView: ${allParents.size} parents.")
                        } else {
                            allParents = emptyList()
                            val adapter = binding.actvParentSelector.adapter as ArrayAdapter<String>
                            adapter.clear()
                            adapter.notifyDataSetChanged()
                            binding.actvParentSelector.setText("") // Clear previous selection
                            selectedParent = null
                            Toast.makeText(this@AddStudentActivity, apiResponse?.message ?: "No active parents found for this school.", Toast.LENGTH_LONG).show()
                            Log.d(TAG, "No active parents found or API message: ${apiResponse?.message}")
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "Failed to load parents for selection.")
                        } catch (e: Exception) {
                            "Error parsing server error message."
                        }
                        Toast.makeText(this@AddStudentActivity, "Error loading parents: $serverMessage", Toast.LENGTH_LONG).show()
                        Log.e(TAG, "API call failed for parents: ${response.code()} - $serverMessage")
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@AddStudentActivity, "Network error: Cannot connect to server to load parents.", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Network exception loading parents: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@AddStudentActivity, "An unexpected error occurred while loading parents.", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "General exception loading parents: ${e.message}", e)
                }
            }
        }
    }


    private fun addStudent() {
        val studentName = binding.etStudentName.text.toString().trim()
        val studentDOB = binding.etStudentDob.text.toString().trim()
        val studentAddress = binding.etStudentAddress.text.toString().trim()
        val studentGmail = binding.etStudentEmail.text.toString().trim()
        val studentPassword = binding.etStudentPassword.text.toString().trim()
        val studentStatus = "Active"


        val parentId = selectedParent?.parID

        if (schoolId == null) {
            Toast.makeText(this, "School ID is missing. Cannot add student.", Toast.LENGTH_LONG).show()
            return
        }

        // Basic validation
        if (studentName.isEmpty() || studentDOB.isEmpty() || studentAddress.isEmpty() ||
            studentGmail.isEmpty() || studentPassword.isEmpty()) {
            Toast.makeText(this, "Please fill all required student fields.", Toast.LENGTH_SHORT).show()
            return
        }

        // Validate that a parent for selection
        if (parentId == null) {
            Toast.makeText(this, "Please select a parent for the student.", Toast.LENGTH_LONG).show()
            return
        }

        // Email validation
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(studentGmail).matches()) {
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


                    profileImagePart = MultipartBody.Part.createFormData("stProfile", "profile_image.jpg", requestFile)
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error preparing image for upload: ${e.message}", e)
                Toast.makeText(this, "Error preparing image for upload.", Toast.LENGTH_SHORT).show()
                return
            }
        }


        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val response = apiService.addStudent(
                    stName = studentName,
                    stDob = studentDOB,
                    stAddress = studentAddress,
                    stGmail = studentGmail,
                    stPassword = studentPassword,
                    stStatus = studentStatus,
                    parID = parentId,
                    schID = schoolId!!,
                    stProfile = profileImagePart
                )

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse != null && apiResponse.status == "success") {
                            Toast.makeText(this@AddStudentActivity, apiResponse.message, Toast.LENGTH_LONG).show()
                            Log.i(TAG, "Student added successfully. ID: ${apiResponse.stID}") // Assuming response has stID

                            val intent = Intent(this@AddStudentActivity, AccountDashboardActivity::class.java)
                            startActivity(intent)
                            finish()
                        } else {
                            val message = apiResponse?.message ?: "Unknown error adding student."
                            Toast.makeText(this@AddStudentActivity, "Failed to add student: $message", Toast.LENGTH_LONG).show()
                            Log.e(TAG, "API failed response: ${response.code()} - $message")
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "Failed to add student.")
                        } catch (e: Exception) {
                            "Error parsing server error message."
                        }
                        Toast.makeText(this@AddStudentActivity, "Error adding student: $serverMessage", Toast.LENGTH_LONG).show()
                        Log.e(TAG, "HTTP error: ${response.code()} - $serverMessage")
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@AddStudentActivity, "Network error: Cannot connect to server.", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Network exception: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@AddStudentActivity, "An unexpected error occurred.", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "General exception: ${e.message}", e)
                }
            }
        }
    }
}