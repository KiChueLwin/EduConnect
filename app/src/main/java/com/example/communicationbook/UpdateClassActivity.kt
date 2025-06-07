package com.example.communicationbook

import android.app.Activity
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ImageView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import android.graphics.Color

import com.example.communicationbook.network.ApiService
import com.example.communicationbook.network.Program
import com.example.communicationbook.network.UpdateClassRequest // New data class for update request
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException

class UpdateClassActivity : AppCompatActivity() {

    private lateinit var ivBack: ImageView
    private lateinit var tvToolbarTitle: TextView
    private lateinit var toolbarContentLayout: ConstraintLayout
    private lateinit var etClassName: TextInputEditText
    private lateinit var spinnerClassStatus: Spinner
    private lateinit var spinnerProgram: Spinner
    private lateinit var btnUpdateClass: Button
    private lateinit var btnCancel: Button

    private val apiService = ApiService.create()
    private var classId: String? = null
    private var schoolId: String? = null // Needed to fetch programs for this school

    private var allPrograms: List<Program> = emptyList()
    private var selectedProgramId: String? = null // To hold the currently selected program ID

    private val TAG = "UpdateClassActivity"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_update_class) // You'll create this layout next

        // Initialize UI elements
        ivBack = findViewById(R.id.iv_back)
        tvToolbarTitle = findViewById(R.id.tv_toolbar_title)
        toolbarContentLayout = findViewById(R.id.toolbar_content_layout)
        etClassName = findViewById(R.id.et_class_name)
        spinnerClassStatus = findViewById(R.id.spinner_class_status)
        spinnerProgram = findViewById(R.id.spinner_program)
        btnUpdateClass = findViewById(R.id.btn_update_class)
        btnCancel = findViewById(R.id.btn_cancel)

        // Get classId and schoolId from intent
        classId = intent.getStringExtra("class_id")
        schoolId = intent.getStringExtra("school_id")

        if (classId.isNullOrEmpty() || schoolId.isNullOrEmpty()) {
            Toast.makeText(this, "Class ID or School ID not provided. Cannot update class.", Toast.LENGTH_SHORT).show()
            Log.e(TAG, "Class ID ($classId) or School ID ($schoolId) is null or empty from Intent extras. Finishing.")
            setResult(Activity.RESULT_CANCELED)
            finish()
            return
        }
        Log.d(TAG, "onCreate: Received classId=$classId, schoolId=$schoolId")

        tvToolbarTitle.text = "Update Class"
        loadSchoolThemeColor()

        // Setup Back Button
        ivBack.setOnClickListener {
            setResult(Activity.RESULT_CANCELED) // Indicate that no update occurred
            onBackPressedDispatcher.onBackPressed()
        }

        // Setup Class Status Spinner
        ArrayAdapter.createFromResource(
            this,
            R.array.class_status_options,
            android.R.layout.simple_spinner_item
        ).also { adapter ->
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            spinnerClassStatus.adapter = adapter
        }

        // Setup Program Spinner selection listener
        spinnerProgram.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                if (position > 0) { // Avoid selecting "Select Program" if it's the first item
                    selectedProgramId = allPrograms[position - 1].pgID // Adjust for "Select Program" offset
                    Log.d(TAG, "Selected Program: ${allPrograms[position - 1].pgName} (ID: $selectedProgramId)")
                } else {
                    selectedProgramId = null
                }
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {
                selectedProgramId = null
            }
        }

        // Fetch class details and programs when activity starts
        fetchClassDetailsAndPrograms()

        // Setup Update Class Button
        btnUpdateClass.setOnClickListener {
            updateClass()
        }

        // Setup Cancel Button
        btnCancel.setOnClickListener {
            setResult(Activity.RESULT_CANCELED) // Indicate that no update occurred
            finish() // Close activity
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
                                        toolbarContentLayout.setBackgroundColor(color)
                                    } catch (e: IllegalArgumentException) {
                                        Log.e(TAG, "Invalid theme color hex: $themeColorHex", e)
                                        toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@UpdateClassActivity, R.color.defaultSchoolColor))
                                    }
                                } else {
                                    Log.d(TAG, "Theme color is null or empty for school ID: $id")
                                    toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@UpdateClassActivity, R.color.defaultSchoolColor))
                                }
                            } else {
                                Log.e(TAG, "Failed to get school details: ${schoolDetailsResponse?.message}")
                                toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@UpdateClassActivity, R.color.defaultSchoolColor))
                            }
                        } else {
                            Log.e(TAG, "API call for school details failed: ${response.code()}")
                            toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@UpdateClassActivity, R.color.defaultSchoolColor))
                        }
                    }
                } catch (e: IOException) {
                    Log.e(TAG, "Network error fetching school theme color: ${e.message}")
                    withContext(Dispatchers.Main) {
                        toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@UpdateClassActivity, R.color.defaultSchoolColor))
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error fetching school theme color: ${e.message}")
                    withContext(Dispatchers.Main) {
                        toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@UpdateClassActivity, R.color.defaultSchoolColor))
                    }
                }
            }
        }
    }

    private fun fetchClassDetailsAndPrograms() {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                // Fetch class details
                val classDetailsResponse = apiService.getClassDetailsById(classId!!)
                // Fetch all active programs for this school (similar to AddClassActivity)
                val allProgramsResponse = apiService.getProgramsBySchoolId(schoolId!!)

                withContext(Dispatchers.Main) {
                    // Handle class details response
                    if (classDetailsResponse.isSuccessful && classDetailsResponse.body()?.status == "success") {
                        val classDetails = classDetailsResponse.body()?.classObj

                        if (classDetails != null) {
                            etClassName.setText(classDetails.clName)
                            // Set class status spinner selection
                            val statusAdapter = spinnerClassStatus.adapter as ArrayAdapter<String>
                            val statusPosition = statusAdapter.getPosition(classDetails.clStatus)
                            if (statusPosition >= 0) {
                                spinnerClassStatus.setSelection(statusPosition)
                            }
                            // Set initial selected program ID
                            selectedProgramId = classDetails.pgID
                            Log.d(TAG, "Class details loaded: ${classDetails.clName}, Status: ${classDetails.clStatus}, Program ID: ${classDetails.pgID}")
                        } else {
                            Toast.makeText(this@UpdateClassActivity, "Failed to load class details: ${classDetailsResponse.body()?.message}", Toast.LENGTH_LONG).show()
                            Log.e(TAG, "Class details response body is null or status not success: ${classDetailsResponse.body()?.message}")
                            setResult(Activity.RESULT_CANCELED)
                            finish()
                        }
                    } else {
                        val errorBody = classDetailsResponse.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "Failed to load class details.")
                        } catch (e: Exception) {
                            "Error parsing error body."
                        }
                        Toast.makeText(this@UpdateClassActivity, "Error loading class details: $serverMessage", Toast.LENGTH_LONG).show()
                        Log.e(TAG, "Error loading class details: ${classDetailsResponse.code()} - $serverMessage")
                        setResult(Activity.RESULT_CANCELED)
                        finish()
                    }

                    // Handle all programs response
                    if (allProgramsResponse.isSuccessful && allProgramsResponse.body()?.status == "success" && !allProgramsResponse.body()?.programs.isNullOrEmpty()) {
                        allPrograms = allProgramsResponse.body()?.programs ?: emptyList()

                        val programNames = mutableListOf("Select Program")
                        programNames.addAll(allPrograms.map { it.pgName })

                        val adapter = ArrayAdapter(
                            this@UpdateClassActivity,
                            android.R.layout.simple_spinner_item,
                            programNames
                        )
                        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                        spinnerProgram.adapter = adapter

                        // Set program spinner to the class's current program
                        val currentProgramPosition = allPrograms.indexOfFirst { it.pgID == selectedProgramId }
                        if (currentProgramPosition != -1) {
                            spinnerProgram.setSelection(currentProgramPosition + 1) // +1 for "Select Program" hint
                        }
                        Log.d(TAG, "Fetched ${allPrograms.size} active programs for school $schoolId")
                    } else {
                        allPrograms = emptyList()
                        val msg = allProgramsResponse.body()?.message ?: "No active programs found for this school."
                        Toast.makeText(this@UpdateClassActivity, msg, Toast.LENGTH_SHORT).show()
                        Log.d(TAG, msg)
                        val adapter = ArrayAdapter(
                            this@UpdateClassActivity,
                            android.R.layout.simple_spinner_item,
                            listOf("No Programs Available")
                        )
                        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                        spinnerProgram.adapter = adapter
                        spinnerProgram.isEnabled = false
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@UpdateClassActivity, "Network error: Cannot load class details or programs. ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Network error fetching class details/programs: ${e.message}", e)
                    setResult(Activity.RESULT_CANCELED)
                    finish()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@UpdateClassActivity, "An unexpected error occurred while loading data: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Unexpected error fetching class details/programs: ${e.message}", e)
                    setResult(Activity.RESULT_CANCELED)
                    finish()
                }
            }
        }
    }

    private fun updateClass() {
        val className = etClassName.text.toString().trim()
        val classStatus = spinnerClassStatus.selectedItem.toString()

        // Input validation
        if (className.isEmpty()) {
            Toast.makeText(this, "Please enter class name.", Toast.LENGTH_SHORT).show()
            etClassName.error = "Class name is required"
            return
        }
        if (selectedProgramId.isNullOrEmpty()) {
            Toast.makeText(this, "Please select a program.", Toast.LENGTH_SHORT).show()
            return
        }

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val updateClassRequest = UpdateClassRequest(
                    clID = classId!!,
                    clName = className,
                    clStatus = classStatus,
                    pgID = selectedProgramId!!
                )
                val response = apiService.updateClass(updateClassRequest)

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse != null && apiResponse.status == "success") {
                            Toast.makeText(this@UpdateClassActivity, apiResponse.message, Toast.LENGTH_SHORT).show()
                            Log.d(TAG, "Class '${className}' (ID: $classId) updated successfully.")
                            setResult(Activity.RESULT_OK) // Indicate success to previous activity
                            finish() // Close activity
                        } else {
                            val message = apiResponse?.message ?: "Unknown error updating class."
                            Toast.makeText(this@UpdateClassActivity, "Failed to update class: $message", Toast.LENGTH_LONG).show()
                            Log.e(TAG, "Failed to update class: ${response.code()} - ${message}")
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "Failed to update class.")
                        } catch (e: Exception) {
                            "Error parsing error body for class update."
                        }
                        Toast.makeText(this@UpdateClassActivity, "Error updating class: $serverMessage", Toast.LENGTH_LONG).show()
                        Log.e(TAG, "Error updating class: ${response.code()} - $serverMessage")
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@UpdateClassActivity, "Network error: Cannot connect to server. ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Network error updating class: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@UpdateClassActivity, "An unexpected error occurred: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Unexpected error updating class: ${e.message}", e)
                }
            }
        }
    }
}