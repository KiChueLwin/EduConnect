package com.example.communicationbook

import android.content.Intent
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
import androidx.lifecycle.lifecycleScope
import com.example.communicationbook.network.AddClassRequest
import com.example.communicationbook.network.ApiService
import com.example.communicationbook.network.Program
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException

class AddClassActivity : AppCompatActivity() {

    private lateinit var ivBack: ImageView
    private lateinit var tvToolbarTitle: TextView
    private lateinit var etClassName: TextInputEditText
    private lateinit var spinnerClassStatus: Spinner
    private lateinit var spinnerProgram: Spinner
    private lateinit var btnAddClass: Button
    private lateinit var btnViewClassList: Button // This button

    private val apiService = ApiService.create()
    private var adminId: String? = null
    private var schoolId: String? = null

    private var allPrograms: List<Program> = emptyList()
    private var selectedProgramId: String? = null

    private val TAG = "AddClassActivity"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_class)

        // Initialize UI elements
        ivBack = findViewById(R.id.iv_back)
        tvToolbarTitle = findViewById(R.id.tv_toolbar_title)
        etClassName = findViewById(R.id.et_class_name)
        spinnerClassStatus = findViewById(R.id.spinner_class_status)
        spinnerProgram = findViewById(R.id.spinner_program)
        btnAddClass = findViewById(R.id.btn_add_class)
        btnViewClassList = findViewById(R.id.btn_view_class_list) // Initialize the button

        // Set toolbar title
        tvToolbarTitle.text = "Add New Class"

        // Get adminId and schoolId from intent
        adminId = intent.getStringExtra("admin_id")
        schoolId = intent.getStringExtra("school_id")

        if (schoolId.isNullOrEmpty()) {
            Toast.makeText(this, "School ID not found. Cannot add class.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        // Setup Back Button
        ivBack.setOnClickListener {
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

        // Fetch programs when activity starts
        fetchPrograms()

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

        // Setup Add Class Button
        btnAddClass.setOnClickListener {
            addNewClass()
        }

        // MODIFIED: Setup View Class List Button
        btnViewClassList.setOnClickListener {
            val intent = Intent(this, ClassListActivity::class.java).apply {
                putExtra("school_id", schoolId)
            }
            startActivity(intent)
        }
    }

    private fun fetchPrograms() {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val response = apiService.getProgramsBySchoolId(schoolId!!)
                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse != null && apiResponse.status == "success" && !apiResponse.programs.isNullOrEmpty()) {
                            allPrograms = apiResponse.programs

                            val programNames = mutableListOf("Select Program") // Add a default hint
                            programNames.addAll(allPrograms.map { it.pgName })

                            val adapter = ArrayAdapter(
                                this@AddClassActivity,
                                android.R.layout.simple_spinner_item,
                                programNames
                            )
                            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                            spinnerProgram.adapter = adapter
                            Log.d(TAG, "Fetched ${allPrograms.size} programs for school $schoolId")
                        } else {
                            allPrograms = emptyList()
                            val msg = apiResponse?.message ?: "No programs found for this school."
                            Toast.makeText(this@AddClassActivity, msg, Toast.LENGTH_SHORT).show()
                            Log.d(TAG, msg)
                            val adapter = ArrayAdapter(
                                this@AddClassActivity,
                                android.R.layout.simple_spinner_item,
                                listOf("No Programs Available")
                            )
                            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                            spinnerProgram.adapter = adapter
                            spinnerProgram.isEnabled = false
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "Failed to load programs.")
                        } catch (e: Exception) {
                            "Error parsing error body."
                        }
                        Toast.makeText(this@AddClassActivity, "Error loading programs: $serverMessage", Toast.LENGTH_LONG).show()
                        Log.e(TAG, "Error loading programs: ${response.code()} - $serverMessage")
                        val adapter = ArrayAdapter(
                            this@AddClassActivity,
                            android.R.layout.simple_spinner_item,
                            listOf("Error Loading Programs")
                        )
                        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                        spinnerProgram.adapter = adapter
                        spinnerProgram.isEnabled = false
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@AddClassActivity, "Network error: Cannot load programs. ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Network error fetching programs: ${e.message}", e)
                    val adapter = ArrayAdapter(
                        this@AddClassActivity,
                        android.R.layout.simple_spinner_item,
                        listOf("Network Error")
                    )
                    adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                    spinnerProgram.adapter = adapter
                    spinnerProgram.isEnabled = false
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@AddClassActivity, "An unexpected error occurred while loading programs: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Unexpected error fetching programs: ${e.message}", e)
                    val adapter = ArrayAdapter(
                        this@AddClassActivity,
                        android.R.layout.simple_spinner_item,
                        listOf("Error")
                    )
                    adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
                    spinnerProgram.adapter = adapter
                    spinnerProgram.isEnabled = false
                }
            }
        }
    }

    private fun addNewClass() {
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
                val addClassRequest = AddClassRequest(
                    clName = className,
                    clStatus = classStatus,
                    pgID = selectedProgramId!!
                )
                val response = apiService.addClass(addClassRequest)

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse != null && apiResponse.status == "success") {
                            Toast.makeText(this@AddClassActivity, apiResponse.message, Toast.LENGTH_LONG).show()
                            Log.d(TAG, "Class '${className}' added successfully.")
                            etClassName.text?.clear()
                            spinnerClassStatus.setSelection(0)
                            spinnerProgram.setSelection(0) // Reset program spinner
                            // Optionally, refresh the dashboard class count if you implement a mechanism for it,
                            // or just let onResume of AdminDashboardActivity handle it.
                        } else {
                            val message = apiResponse?.message ?: "Unknown error adding class."
                            Toast.makeText(this@AddClassActivity, "Failed to add class: $message", Toast.LENGTH_LONG).show()
                            Log.e(TAG, "Failed to add class: ${response.code()} - ${message}")
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "Failed to add class.")
                        } catch (e: Exception) {
                            "Error parsing error body."
                        }
                        Toast.makeText(this@AddClassActivity, "Error adding class: $serverMessage", Toast.LENGTH_LONG).show()
                        Log.e(TAG, "Error adding class: ${response.code()} - $serverMessage")
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@AddClassActivity, "Network error: Cannot connect to server. ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Network error adding class: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@AddClassActivity, "An unexpected error occurred: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Unexpected error adding class: ${e.message}", e)
                }
            }
        }
    }
}