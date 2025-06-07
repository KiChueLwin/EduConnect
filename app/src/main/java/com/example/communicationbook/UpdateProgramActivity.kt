package com.example.communicationbook

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.View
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

import com.example.communicationbook.network.ApiService
import com.example.communicationbook.network.Franchise

import com.example.communicationbook.network.UpdateProgramRequest // New data class for update request
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException

class UpdateProgramActivity : AppCompatActivity() {

    private lateinit var ivBack: ImageView
    private lateinit var tvToolbarTitle: TextView
    private lateinit var toolbarContentLayout: ConstraintLayout
    private lateinit var etProgramName: TextInputEditText
    private lateinit var spinnerProgramStatus: Spinner
    private lateinit var btnSelectFranchises: Button
    private lateinit var tvSelectedFranchises: TextView
    private lateinit var btnUpdateProgram: Button // Renamed from btnAddProgram
    private lateinit var btnCancel: Button // Renamed from btnViewProgramList

    private val apiService = ApiService.create()
    private var programId: String? = null
    private var schoolId: String? = null // Needed to fetch all franchises for this school

    private var allFranchises: List<Franchise> = emptyList()
    private val currentSelectedFranchiseIds = mutableListOf<String>() // Holds IDs of franchises initially linked
    private val currentSelectedFranchiseNames = mutableListOf<String>() // Holds names of franchises initially linked

    // Define a TAG for logging
    private val TAG = "UpdateProgramActivity"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.d(TAG, "onCreate: UpdateProgramActivity started.")
        setContentView(R.layout.activity_update_program) // Use the new layout

        // Initialize UI elements
        ivBack = findViewById(R.id.iv_back)
        tvToolbarTitle = findViewById(R.id.tv_toolbar_title)
        toolbarContentLayout = findViewById(R.id.toolbar_content_layout)
        etProgramName = findViewById(R.id.et_program_name)
        spinnerProgramStatus = findViewById(R.id.spinner_program_status)
        btnSelectFranchises = findViewById(R.id.btn_select_franchises)
        tvSelectedFranchises = findViewById(R.id.tv_selected_franchises)
        btnUpdateProgram = findViewById(R.id.btn_add_program) // Reference for update button
        btnCancel = findViewById(R.id.btn_view_program_list) // Reference for cancel button
        Log.d(TAG, "onCreate: UI elements initialized.")

        // Get programId and schoolId from intent
        programId = intent.getStringExtra("program_id")
        schoolId = intent.getStringExtra("school_id") // Pass schoolId from ProgramListActivity

        if (programId.isNullOrEmpty() || schoolId.isNullOrEmpty()) {
            Toast.makeText(this, "Program ID or School ID not provided. Cannot update program.", Toast.LENGTH_SHORT).show()
            Log.e(TAG, "Program ID ($programId) or School ID ($schoolId) is null or empty from Intent extras. Finishing.")
            finish()
            return
        }
        Log.d(TAG, "onCreate: Received programId=$programId, schoolId=$schoolId")

        tvToolbarTitle.text = "Update Program" // Ensure toolbar title is set for update
        loadSchoolThemeColor() // Load theme color

        // Setup Back Button
        ivBack.setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }

        // Setup Program Status Spinner
        ArrayAdapter.createFromResource(
            this,
            R.array.program_status_options,
            android.R.layout.simple_spinner_item
        ).also { adapter ->
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            spinnerProgramStatus.adapter = adapter
        }

        // Fetch program details and all franchises when activity starts
        fetchProgramDetailsAndFranchises()

        // Setup Select Franchises Button
        btnSelectFranchises.setOnClickListener {
            showFranchiseMultiSelectDialog()
        }

        // Setup Update Program Button
        btnUpdateProgram.setOnClickListener {
            updateProgram()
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
                                        toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@UpdateProgramActivity, R.color.defaultSchoolColor))
                                    }
                                } else {
                                    Log.d(TAG, "Theme color is null or empty for school ID: $id")
                                    toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@UpdateProgramActivity, R.color.defaultSchoolColor))
                                }
                            } else {
                                Log.e(TAG, "Failed to get school details: ${schoolDetailsResponse?.message}")
                                toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@UpdateProgramActivity, R.color.defaultSchoolColor))
                            }
                        } else {
                            Log.e(TAG, "API call for school details failed: ${response.code()}")
                            toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@UpdateProgramActivity, R.color.defaultSchoolColor))
                        }
                    }
                } catch (e: IOException) {
                    Log.e(TAG, "Network error fetching school theme color: ${e.message}")
                    withContext(Dispatchers.Main) {
                        toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@UpdateProgramActivity, R.color.defaultSchoolColor))
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error fetching school theme color: ${e.message}")
                    withContext(Dispatchers.Main) {
                        toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@UpdateProgramActivity, R.color.defaultSchoolColor))
                    }
                }
            }
        }
    }

    private fun fetchProgramDetailsAndFranchises() {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                // Fetch program details
                val programDetailsResponse = apiService.getProgramDetailsById(programId!!)
                // Fetch all active franchises for this school
                val allFranchisesResponse = apiService.getFranchisesBySchoolAndStatus(schoolId!!, "Active")

                withContext(Dispatchers.Main) {
                    if (programDetailsResponse.isSuccessful && programDetailsResponse.body()?.status == "success") {
                        val programDetails = programDetailsResponse.body()?.program
                        val selectedFranchises = programDetailsResponse.body()?.selectedFranchises

                        if (programDetails != null) {
                            etProgramName.setText(programDetails.pgName)
                            // Set spinner selection
                            val adapter = spinnerProgramStatus.adapter as ArrayAdapter<String>
                            val spinnerPosition = adapter.getPosition(programDetails.pgStatus)
                            if (spinnerPosition >= 0) {
                                spinnerProgramStatus.setSelection(spinnerPosition)
                            }

                            // Populate initially selected franchises
                            selectedFranchises?.let {
                                currentSelectedFranchiseIds.clear()
                                currentSelectedFranchiseNames.clear()
                                for (sf in it) {
                                    currentSelectedFranchiseIds.add(sf.frID)
                                    currentSelectedFranchiseNames.add(sf.frName)
                                }
                                tvSelectedFranchises.text = if (currentSelectedFranchiseNames.isEmpty()) "None" else currentSelectedFranchiseNames.joinToString(", ")
                            }
                            Log.d(TAG, "Program details loaded: ${programDetails.pgName}, Status: ${programDetails.pgStatus}, Linked Franchises: ${currentSelectedFranchiseNames.joinToString()}")
                        } else {
                            Toast.makeText(this@UpdateProgramActivity, "Failed to load program details: ${programDetailsResponse.body()?.message}", Toast.LENGTH_LONG).show()
                            Log.e(TAG, "Program details response body is null or status not success: ${programDetailsResponse.body()?.message}")
                            setResult(Activity.RESULT_CANCELED)
                            finish()
                        }
                    } else {
                        val errorBody = programDetailsResponse.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "Failed to load program details.")
                        } catch (e: Exception) {
                            "Error parsing error body."
                        }
                        Toast.makeText(this@UpdateProgramActivity, "Error loading program details: $serverMessage", Toast.LENGTH_LONG).show()
                        Log.e(TAG, "Error loading program details: ${programDetailsResponse.code()} - $serverMessage")
                        setResult(Activity.RESULT_CANCELED)
                        finish()
                    }

                    // Handle all franchises response
                    if (allFranchisesResponse.isSuccessful && allFranchisesResponse.body()?.status == "success" && !allFranchisesResponse.body()?.franchises.isNullOrEmpty()) {
                        allFranchises = allFranchisesResponse.body()?.franchises ?: emptyList()
                        Log.d(TAG, "Fetched ${allFranchises.size} active franchises for school $schoolId")
                    } else {
                        allFranchises = emptyList() // No active franchises found
                        val msg = allFranchisesResponse.body()?.message ?: "No active franchises found."
                        Toast.makeText(this@UpdateProgramActivity, msg, Toast.LENGTH_SHORT).show()
                        Log.d(TAG, msg)
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@UpdateProgramActivity, "Network error: Cannot load program details or franchises. ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Network error fetching program details/franchises: ${e.message}", e)
                    setResult(Activity.RESULT_CANCELED)
                    finish()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@UpdateProgramActivity, "An unexpected error occurred while loading data: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Unexpected error fetching program details/franchises: ${e.message}", e)
                    setResult(Activity.RESULT_CANCELED)
                    finish()
                }
            }
        }
    }

    private fun showFranchiseMultiSelectDialog() {
        if (allFranchises.isEmpty()) {
            Toast.makeText(this, "No active franchises available to select.", Toast.LENGTH_SHORT).show()
            Log.d(TAG, "No franchises to show in dialog.")
            return
        }

        val franchiseNames = allFranchises.map { it.frName }.toTypedArray()
        val checkedItems = BooleanArray(allFranchises.size) { i ->
            currentSelectedFranchiseIds.contains(allFranchises[i].frID)
        }

        AlertDialog.Builder(this)
            .setTitle("Select Franchises")
            .setMultiChoiceItems(franchiseNames, checkedItems) { dialog, which, isChecked ->
                val selectedFranchise = allFranchises[which]
                if (isChecked) {
                    if (!currentSelectedFranchiseIds.contains(selectedFranchise.frID)) {
                        currentSelectedFranchiseIds.add(selectedFranchise.frID)
                        currentSelectedFranchiseNames.add(selectedFranchise.frName)
                    }
                } else {
                    currentSelectedFranchiseIds.remove(selectedFranchise.frID)
                    currentSelectedFranchiseNames.remove(selectedFranchise.frName)
                }
                Log.d(TAG, "Currently selected franchises in dialog: ${currentSelectedFranchiseNames.joinToString(", ")}")
            }
            .setPositiveButton("OK") { dialog, which ->
                tvSelectedFranchises.text = if (currentSelectedFranchiseNames.isEmpty()) "None" else currentSelectedFranchiseNames.joinToString(", ")
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun updateProgram() {
        val programName = etProgramName.text.toString().trim()
        val programStatus = spinnerProgramStatus.selectedItem.toString()

        // Input validation
        if (programName.isEmpty()) {
            Toast.makeText(this, "Please enter program name.", Toast.LENGTH_SHORT).show()
            etProgramName.error = "Program name is required"
            return
        }
        if (currentSelectedFranchiseIds.isEmpty()) {
            Toast.makeText(this, "Please select at least one franchise.", Toast.LENGTH_SHORT).show()
            return
        }

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val updateProgramRequest = UpdateProgramRequest(
                    pgID = programId!!, // Use the programId received via intent
                    pgName = programName,
                    pgStatus = programStatus,
                    selectedFranchiseIDs = currentSelectedFranchiseIds.toList() // Pass the list of selected IDs
                )
                val response = apiService.updateProgram(updateProgramRequest)

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse != null && apiResponse.status == "success") {
                            Toast.makeText(this@UpdateProgramActivity, apiResponse.message, Toast.LENGTH_SHORT).show()
                            Log.d(TAG, "Program '${programName}' (ID: $programId) updated successfully.")
                            setResult(Activity.RESULT_OK) // Indicate success to previous activity
                            finish() // Close activity
                        } else {
                            val message = apiResponse?.message ?: "Unknown error updating program."
                            Toast.makeText(this@UpdateProgramActivity, "Failed to update program: $message", Toast.LENGTH_LONG).show()
                            Log.e(TAG, "Failed to update program: ${response.code()} - ${message}")
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "Failed to update program.")
                        } catch (e: Exception) {
                            "Error parsing error body for program update."
                        }
                        Toast.makeText(this@UpdateProgramActivity, "Error updating program: $serverMessage", Toast.LENGTH_LONG).show()
                        Log.e(TAG, "Error updating program: ${response.code()} - $serverMessage")
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@UpdateProgramActivity, "Network error: Cannot connect to server. ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Network error updating program: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@UpdateProgramActivity, "An unexpected error occurred: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Unexpected error updating program: ${e.message}", e)
                }
            }
        }
    }
}