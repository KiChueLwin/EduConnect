package com.example.communicationbook

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.ImageView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.communicationbook.network.ApiService
import com.example.communicationbook.network.Class // You'll define this data class
import com.example.communicationbook.network.ClassStatusUpdateRequest // You'll define this data class
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

class ClassListActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var progressBar: ProgressBar
    private lateinit var tvEmptyList: TextView
    private lateinit var ivBack: ImageView
    private lateinit var tvToolbarTitle: TextView
    private lateinit var toolbarContentLayout: ConstraintLayout

    private lateinit var classAdapter: ClassAdapter
    private val apiService = ApiService.create()
    private var schoolId: String? = null

    // ActivityResultLauncher for updating class
    private val updateClassLauncher: ActivityResultLauncher<Intent> =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                // If update was successful, reload the list
                loadClasses()
                Toast.makeText(this, "Class updated successfully!", Toast.LENGTH_SHORT).show()
            } else if (result.resultCode == Activity.RESULT_CANCELED) {
                Toast.makeText(this, "Class update cancelled or failed.", Toast.LENGTH_SHORT).show()
            }
        }

    private val TAG = "ClassListActivity"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_class_list)

        schoolId = intent.getStringExtra("school_id")

        if (schoolId == null) {
            Toast.makeText(this, "School ID not provided. Cannot load classes.", Toast.LENGTH_LONG).show()
            Log.e(TAG, "School ID is null. Finishing activity.")
            finish()
            return
        }

        Log.d(TAG, "Received School ID: $schoolId")

        // Initialize UI elements
        recyclerView = findViewById(R.id.rv_class_list)
        progressBar = findViewById(R.id.progress_bar)
        tvEmptyList = findViewById(R.id.tv_empty_list)
        ivBack = findViewById(R.id.iv_back)
        tvToolbarTitle = findViewById(R.id.tv_title_toolbar)
        toolbarContentLayout = findViewById(R.id.toolbar_content_layout)

        tvToolbarTitle.text = "Class List"

        recyclerView.layoutManager = LinearLayoutManager(this)
        classAdapter = ClassAdapter(
            emptyList(),
            onDeleteClick = { classId ->
                showDeactivationConfirmationDialog(classId)
            },
            onUpdateClick = { classObj ->
                // Launch UpdateClassActivity
                val intent = Intent(this, UpdateClassActivity::class.java).apply {
                    putExtra("class_id", classObj.clID)
                    putExtra("school_id", schoolId) // Pass school ID to UpdateClassActivity
                }
                updateClassLauncher.launch(intent)
            }
        )
        recyclerView.adapter = classAdapter

        ivBack.setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }

        loadClasses()
        loadSchoolThemeColor()
    }

    private fun loadSchoolThemeColor() {
        schoolId?.let { id ->
            GlobalScope.launch(Dispatchers.IO) {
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
                                        toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@ClassListActivity, R.color.defaultSchoolColor))
                                    }
                                } else {
                                    Log.d(TAG, "Theme color is null or empty for school ID: $id")
                                    toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@ClassListActivity, R.color.defaultSchoolColor))
                                }
                            } else {
                                Log.e(TAG, "Failed to get school details: ${schoolDetailsResponse?.message}")
                                toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@ClassListActivity, R.color.defaultSchoolColor))
                            }
                        } else {
                            Log.e(TAG, "API call for school details failed: ${response.code()}")
                            toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@ClassListActivity, R.color.defaultSchoolColor))
                        }
                    }
                } catch (e: IOException) {
                    Log.e(TAG, "Network error fetching school theme color: ${e.message}")
                    withContext(Dispatchers.Main) {
                        toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@ClassListActivity, R.color.defaultSchoolColor))
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error fetching school theme color: ${e.message}")
                    withContext(Dispatchers.Main) {
                        toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@ClassListActivity, R.color.defaultSchoolColor))
                    }
                }
            }
        }
    }

    private fun loadClasses() {
        schoolId?.let { schID ->
            progressBar.visibility = View.VISIBLE
            tvEmptyList.visibility = View.GONE
            recyclerView.visibility = View.GONE

            GlobalScope.launch(Dispatchers.IO) {
                try {
                    // Call the new API endpoint to get classes by school ID
                    val response = apiService.getClassesBySchoolId(schID)

                    withContext(Dispatchers.Main) {
                        progressBar.visibility = View.GONE
                        if (response.isSuccessful) {
                            val apiResponse = response.body()
                            if (apiResponse != null && apiResponse.status == "success" && !apiResponse.classes.isNullOrEmpty()) {
                                classAdapter.updateData(apiResponse.classes)
                                recyclerView.visibility = View.VISIBLE
                                tvEmptyList.visibility = View.GONE
                                Log.d(TAG, "Classes loaded successfully: ${apiResponse.classes.size} items")
                            } else {
                                tvEmptyList.visibility = View.VISIBLE
                                tvEmptyList.text = apiResponse?.message ?: "No classes found for this school."
                                Log.d(TAG, "No classes found or API message: ${apiResponse?.message}")
                            }
                        } else {
                            val errorBody = response.errorBody()?.string()
                            val errorMessage = "Failed to load classes. Code: ${response.code()} - $errorBody"
                            Toast.makeText(this@ClassListActivity, errorMessage, Toast.LENGTH_LONG).show()
                            tvEmptyList.visibility = View.VISIBLE
                            tvEmptyList.text = "Error loading classes: ${response.code()}"
                            Log.e(TAG, "API call failed: $errorMessage")
                        }
                    }
                } catch (e: IOException) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@ClassListActivity, "Network error: ${e.message}", Toast.LENGTH_LONG).show()
                        tvEmptyList.visibility = View.VISIBLE
                        tvEmptyList.text = "Network error: ${e.message}"
                        Log.e(TAG, "Network error fetching classes: ${e.message}", e)
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@ClassListActivity, "An unexpected error occurred: ${e.message}", Toast.LENGTH_LONG).show()
                        tvEmptyList.visibility = View.VISIBLE
                        tvEmptyList.text = "Error: ${e.message}"
                        Log.e(TAG, "Unexpected error fetching classes: ${e.message}", e)
                    }
                }
            }
        }
    }

    private fun showDeactivationConfirmationDialog(classId: String) {
        AlertDialog.Builder(this)
            .setTitle("Confirm Deactivation")
            .setMessage("Are you sure you want to deactivate this class? Its status will change to 'Inactive'.")
            .setPositiveButton("Deactivate") { dialog, _ ->
                deactivateClass(classId)
                dialog.dismiss()
            }
            .setNegativeButton("Cancel") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    private fun deactivateClass(classId: String) {
        GlobalScope.launch(Dispatchers.IO) {
            try {
                val request = ClassStatusUpdateRequest(clID = classId, clStatus = "Inactive")
                val response = apiService.updateClassStatus(request)

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse != null && apiResponse.status == "success") {
                            Toast.makeText(this@ClassListActivity, apiResponse.message, Toast.LENGTH_SHORT).show()
                            loadClasses() // Reload the list after deactivation
                        } else {
                            val errorMessage = apiResponse?.message ?: "Failed to deactivate class."
                            Toast.makeText(this@ClassListActivity, errorMessage, Toast.LENGTH_LONG).show()
                            Log.e(TAG, "Deactivation failed: $errorMessage")
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            org.json.JSONObject(errorBody ?: "{}").optString("message", "No specific server message.")
                        } catch (e: Exception) {
                            "Error parsing error body."
                        }
                        val errorMessage = "API call failed. Code: ${response.code()} - $serverMessage"
                        Toast.makeText(this@ClassListActivity, errorMessage, Toast.LENGTH_LONG).show()
                        Log.e(TAG, "Deactivation API call failed: $errorMessage, Raw error: $errorBody")
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@ClassListActivity, "Network error: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Network error during deactivation: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@ClassListActivity, "An unexpected error occurred: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Unexpected error during deactivation: ${e.message}", e)
                }
            }
        }
    }

    // Adapter for RecyclerView
    private inner class ClassAdapter(
        private var classes: List<Class>, // Use the new Class data class
        private val onDeleteClick: (String) -> Unit,
        private val onUpdateClick: (Class) -> Unit
    ) : RecyclerView.Adapter<ClassAdapter.ClassViewHolder>() {

        inner class ClassViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            val tvClassName: TextView = itemView.findViewById(R.id.tv_class_name)
            val tvClassStatus: TextView = itemView.findViewById(R.id.tv_class_status)
            val tvProgramName: TextView = itemView.findViewById(R.id.tv_program_name)
            val tvClassCreatedAt: TextView = itemView.findViewById(R.id.tv_class_created_at)
            val btnUpdate: Button = itemView.findViewById(R.id.btn_update)
            val btnDelete: Button = itemView.findViewById(R.id.btn_delete)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ClassViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_class, parent, false)
            return ClassViewHolder(view)
        }

        override fun onBindViewHolder(holder: ClassViewHolder, position: Int) {
            val classObj = classes[position]
            holder.tvClassName.text = classObj.clName
            holder.tvClassStatus.text = "Status: ${classObj.clStatus}"
            holder.tvProgramName.text = "Program: ${classObj.pgName ?: "N/A"}" // Display program name
            holder.tvClassCreatedAt.text = "Created: ${classObj.classCreatedAt ?: "N/A"}" // Display created at

            // Set color based on status
            if (classObj.clStatus == "Active") {
                holder.tvClassStatus.setTextColor(ContextCompat.getColor(holder.itemView.context, android.R.color.holo_green_dark))
                holder.btnDelete.setBackgroundColor(ContextCompat.getColor(holder.itemView.context, android.R.color.holo_red_light)) // Red for deactivation
            } else {
                holder.tvClassStatus.setTextColor(ContextCompat.getColor(holder.itemView.context, android.R.color.holo_red_dark))
                holder.btnDelete.setBackgroundColor(ContextCompat.getColor(holder.itemView.context, android.R.color.darker_gray)) // Grey out if already inactive
            }
            holder.btnDelete.text = "Delete" // Keep button text consistently "Delete"

            holder.btnUpdate.setOnClickListener {
                onUpdateClick(classObj)
            }

            holder.btnDelete.setOnClickListener {
                onDeleteClick(classObj.clID)
            }
        }

        override fun getItemCount(): Int = classes.size

        fun updateData(newClasses: List<Class>) {
            classes = newClasses
            notifyDataSetChanged()
        }
    }
}