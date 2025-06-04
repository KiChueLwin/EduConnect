package com.example.communicationbook

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.ImageView
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.communicationbook.network.AddFraProRequest
import com.example.communicationbook.network.AddProgramRequest
import com.example.communicationbook.network.ApiService
import com.example.communicationbook.network.Franchise
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException

class AddProgramActivity : AppCompatActivity() {

    private lateinit var ivBack: ImageView
    private lateinit var etProgramName: TextInputEditText
    private lateinit var spinnerProgramStatus: Spinner
    private lateinit var btnSelectFranchises: Button
    private lateinit var tvSelectedFranchises: TextView
    private lateinit var btnAddProgram: Button
    private lateinit var btnViewProgramList: Button // Added for navigation to ProgramListActivity

    private val apiService = ApiService.create()
    private var adminId: String? = null
    private var schoolId: String? = null

    private var allFranchises: List<Franchise> = emptyList()
    private val selectedFranchiseIds = mutableListOf<String>()
    private val selectedFranchiseNames = mutableListOf<String>()

    // Define a TAG for logging
    private val TAG = "AddProgramActivity"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Log.d(TAG, "onCreate: AddProgramActivity started.") // NEW LOG
        setContentView(R.layout.activity_add_program)
        Log.d(TAG, "onCreate: Layout set.") // NEW LOG

        // Initialize UI elements
        ivBack = findViewById(R.id.iv_back)
        etProgramName = findViewById(R.id.et_program_name)
        spinnerProgramStatus = findViewById(R.id.spinner_program_status)
        btnSelectFranchises = findViewById(R.id.btn_select_franchises)
        tvSelectedFranchises = findViewById(R.id.tv_selected_franchises)
        btnAddProgram = findViewById(R.id.btn_add_program)
        btnViewProgramList = findViewById(R.id.btn_view_program_list) // Initialize the new button
        Log.d(TAG, "onCreate: UI elements initialized.") // NEW LOG

        // Get adminId and schoolId from intent
        adminId = intent.getStringExtra("admin_id")
        schoolId = intent.getStringExtra("school_id")
        Log.d(TAG, "onCreate: Received schoolId=$schoolId, adminId=$adminId") // NEW LOG

        if (schoolId.isNullOrEmpty()) {
            Toast.makeText(this, "School ID not found. Cannot add program.", Toast.LENGTH_SHORT).show()
            Log.e(TAG, "School ID is null or empty from Intent extras. Cannot add program. Finishing.")
            finish()
            return
        }
        Log.d(TAG, "onCreate: School ID is valid.") // NEW LOG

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

        // Fetch franchises when activity starts
        fetchFranchises()

        // Setup Select Franchises Button
        btnSelectFranchises.setOnClickListener {
            showFranchiseMultiSelectDialog()
        }

        // Setup Add Program Button
        btnAddProgram.setOnClickListener {
            addNewProgram()
        }

        // Setup View Program List Button
        btnViewProgramList.setOnClickListener {
            val intent = Intent(this, ProgramListActivity::class.java).apply {
                putExtra("school_id", schoolId)
            }
            startActivity(intent)
        }
    }

    private fun fetchFranchises() {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                // Fetch only active franchises for the current school
                val response = apiService.getFranchisesBySchoolAndStatus(schoolId!!, "Active")
                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse != null && apiResponse.status == "success" && !apiResponse.franchises.isNullOrEmpty()) {
                            allFranchises = apiResponse.franchises
                            Log.d(TAG, "Fetched ${allFranchises.size} active franchises for school $schoolId")
                        } else {
                            allFranchises = emptyList() // No active franchises found
                            val msg = apiResponse?.message ?: "No active franchises found."
                            Toast.makeText(this@AddProgramActivity, msg, Toast.LENGTH_SHORT).show()
                            Log.d(TAG, msg)
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "Failed to load franchises.")
                        } catch (e: Exception) {
                            "Error parsing error body."
                        }
                        Toast.makeText(this@AddProgramActivity, "Error loading franchises: $serverMessage", Toast.LENGTH_LONG).show()
                        Log.e(TAG, "Error loading franchises: ${response.code()} - $serverMessage")
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@AddProgramActivity, "Network error: Cannot load franchises. ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Network error fetching franchises: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@AddProgramActivity, "An unexpected error occurred while loading franchises: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Unexpected error fetching franchises: ${e.message}", e)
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
            selectedFranchiseIds.contains(allFranchises[i].frID)
        }

        AlertDialog.Builder(this)
            .setTitle("Select Franchises")
            .setMultiChoiceItems(franchiseNames, checkedItems) { dialog, which, isChecked ->
                val selectedFranchise = allFranchises[which]
                if (isChecked) {
                    if (!selectedFranchiseIds.contains(selectedFranchise.frID)) {
                        selectedFranchiseIds.add(selectedFranchise.frID)
                        selectedFranchiseNames.add(selectedFranchise.frName)
                    }
                } else {
                    selectedFranchiseIds.remove(selectedFranchise.frID)
                    selectedFranchiseNames.remove(selectedFranchise.frName)
                }
                Log.d(TAG, "Selected franchises: ${selectedFranchiseNames.joinToString(", ")}")
            }
            .setPositiveButton("OK") { dialog, which ->
                tvSelectedFranchises.text = if (selectedFranchiseNames.isEmpty()) "None" else selectedFranchiseNames.joinToString(", ")
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun addNewProgram() {
        val programName = etProgramName.text.toString().trim()
        val programStatus = spinnerProgramStatus.selectedItem.toString()

        // Input validation
        if (programName.isEmpty()) {
            Toast.makeText(this, "Please enter program name.", Toast.LENGTH_SHORT).show()
            etProgramName.error = "Program name is required"
            return
        }
        if (selectedFranchiseIds.isEmpty()) {
            Toast.makeText(this, "Please select at least one franchise.", Toast.LENGTH_SHORT).show()
            return
        }

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                // Step 1: Add the new Program
                val addProgramRequest = AddProgramRequest(
                    pgName = programName,
                    pgStatus = programStatus
                )
                val programResponse = apiService.addProgram(addProgramRequest)

                withContext(Dispatchers.Main) {
                    if (programResponse.isSuccessful) {
                        val programApiResponse = programResponse.body()
                        if (programApiResponse != null && programApiResponse.status == "success" && programApiResponse.pgId != null) {
                            val newProgramId = programApiResponse.pgId
                            Toast.makeText(this@AddProgramActivity, programApiResponse.message, Toast.LENGTH_SHORT).show()
                            Log.d(TAG, "Program '${programName}' added successfully with ID: $newProgramId")

                            // Step 2: Link Program to Selected Franchises (FraPro)
                            linkProgramToFranchises(newProgramId)

                        } else {
                            val message = programApiResponse?.message ?: "Unknown error adding program."
                            Toast.makeText(this@AddProgramActivity, "Failed to add program: $message", Toast.LENGTH_LONG).show()
                            Log.e(TAG, "Failed to add program: ${programResponse.code()} - ${message}")
                        }
                    } else {
                        val errorBody = programResponse.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "Failed to add program.")
                        } catch (e: Exception) {
                            "Error parsing error body for program."
                        }
                        Toast.makeText(this@AddProgramActivity, "Error adding program: $serverMessage", Toast.LENGTH_LONG).show()
                        Log.e(TAG, "Error adding program: ${programResponse.code()} - $serverMessage")
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@AddProgramActivity, "Network error: Cannot connect to server. ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Network error adding program: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@AddProgramActivity, "An unexpected error occurred: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Unexpected error adding program: ${e.message}", e)
                }
            }
        }
    }

    private fun linkProgramToFranchises(pgId: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            var allLinksSuccessful = true
            val failedLinks = mutableListOf<String>()

            for (frId in selectedFranchiseIds) {
                try {
                    val addFraProRequest = AddFraProRequest(frID = frId, pgID = pgId)
                    val response = apiService.addFraPro(addFraProRequest)

                    if (!response.isSuccessful || response.body()?.status != "success") {
                        allLinksSuccessful = false
                        val failedFranchiseName = allFranchises.firstOrNull { it.frID == frId }?.frName ?: frId
                        failedLinks.add(failedFranchiseName)
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "Unknown error linking $failedFranchiseName.")
                        } catch (e: Exception) {
                            "Error parsing error body."
                        }
                        Log.e(TAG, "Failed to link program $pgId to franchise $frId (${failedFranchiseName}): ${response.code()} - $serverMessage")
                    } else {
                        Log.d(TAG, "Successfully linked program $pgId to franchise $frId")
                    }
                } catch (e: IOException) {
                    allLinksSuccessful = false
                    val failedFranchiseName = allFranchises.firstOrNull { it.frID == frId }?.frName ?: frId
                    failedLinks.add(failedFranchiseName)
                    Log.e(TAG, "Network error linking program $pgId to franchise $frId (${failedFranchiseName}): ${e.message}", e)
                } catch (e: Exception) {
                    allLinksSuccessful = false
                    val failedFranchiseName = allFranchises.firstOrNull { it.frID == frId }?.frName ?: frId
                    failedLinks.add(failedFranchiseName)
                    Log.e(TAG, "Unexpected error linking program $pgId to franchise $frId (${failedFranchiseName}): ${e.message}", e)
                }
            }

            withContext(Dispatchers.Main) {
                if (allLinksSuccessful) {
                    Toast.makeText(this@AddProgramActivity, "Program added and linked to all selected franchises.", Toast.LENGTH_LONG).show()
                    finish() // Close activity on success
                } else {
                    val message = "Program added, but failed to link to some franchises: ${failedLinks.joinToString(", ")}. Check Logcat for details."
                    Toast.makeText(this@AddProgramActivity, message, Toast.LENGTH_LONG).show()
                    // You might choose to finish() even with partial failures or keep it open for user to retry.
                    finish()
                }
            }
        }
    }
}