package com.example.communicationbook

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
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.communicationbook.network.ApiService
import com.example.communicationbook.network.Teacher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

class TeacherListActivity : AppCompatActivity() {

    // Using findViewById for consistency with FranchiseListActivity
    private lateinit var recyclerView: RecyclerView
    private lateinit var progressBar: ProgressBar
    private lateinit var tvEmptyList: TextView
    private lateinit var ivBack: ImageView
    private lateinit var tvToolbarTitle: TextView
    private lateinit var toolbarContentLayout: ConstraintLayout

    private lateinit var teacherAdapter: TeacherAdapter
    private val apiService = ApiService.create()
    private var schoolId: String? = null // To store the school ID passed
    private var adminId: String? = null

    private val TAG = "TeacherListActivity"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_teacher_list)

        // Retrieve schoolId and adminId from intent
        schoolId = intent.getStringExtra("school_id")
        adminId = intent.getStringExtra("admin_id")

        if (schoolId.isNullOrEmpty()) {
            Toast.makeText(this, "School ID not provided. Cannot load teachers.", Toast.LENGTH_LONG).show()
            Log.e(TAG, "School ID is null or empty. Finishing activity.")
            finish()
            return
        }

        Log.d(TAG, "Received School ID: '$schoolId', Admin ID: '$adminId'") // Added single quotes for visual clarity

        // Initialize UI elements using findViewById
        recyclerView = findViewById(R.id.rv_teacher_list)
        progressBar = findViewById(R.id.progress_bar)
        tvEmptyList = findViewById(R.id.tv_empty_list)
        ivBack = findViewById(R.id.iv_back)
        tvToolbarTitle = findViewById(R.id.tv_title_toolbar)
        toolbarContentLayout = findViewById(R.id.toolbar_content_layout)

        // Set up toolbar
        ivBack.setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }
        tvToolbarTitle.text = "Teacher List"

        // Setup RecyclerView
        recyclerView.layoutManager = LinearLayoutManager(this)
        teacherAdapter = TeacherAdapter(
            emptyList(),
            onUpdateClick = { teacher ->
                // Navigate to UpdateTeacherActivity, passing the teacher's ID and other context IDs
                val intent = Intent(this, UpdateTeacherActivity::class.java).apply {
                    putExtra("trID", teacher.trID)
                    putExtra("school_id", schoolId) // Pass the schoolId that TeacherListActivity received
                    putExtra("admin_id", adminId) // Pass the adminId that TeacherListActivity received
                }
                startActivity(intent)
                Log.d(TAG, "Navigating to UpdateTeacherActivity for teacher ID: ${teacher.trID}")
            },
            onDeactivateClick = { teacherId ->
                showDeactivationConfirmationDialog(teacherId)
            }
        )
        recyclerView.adapter = teacherAdapter

        // Initial load of teachers and theme color
        // loadTeachers() // Moved to onResume for auto-refresh
        loadSchoolThemeColor()
    }

    override fun onResume() {
        super.onResume()
        // Refresh the teacher list every time this activity comes to the foreground
        // This ensures updates from UpdateTeacherActivity are reflected
        loadTeachers()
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
                                        toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@TeacherListActivity, R.color.defaultSchoolColor))
                                    }
                                } else {
                                    Log.d(TAG, "Theme color is null or empty for school ID: $id. Using default.")
                                    toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@TeacherListActivity, R.color.defaultSchoolColor))
                                }
                            } else {
                                Log.e(TAG, "Failed to get school details for theme: ${schoolDetailsResponse?.message}. Using default color.")
                                toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@TeacherListActivity, R.color.defaultSchoolColor))
                            }
                        } else {
                            Log.e(TAG, "API call for school details failed for theme: ${response.code()}. Using default color.")
                            toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@TeacherListActivity, R.color.defaultSchoolColor))
                        }
                    }
                } catch (e: IOException) {
                    Log.e(TAG, "Network error fetching school theme color: ${e.message}", e)
                    withContext(Dispatchers.Main) {
                        toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@TeacherListActivity, R.color.defaultSchoolColor))
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error fetching school theme color: ${e.message}", e)
                    withContext(Dispatchers.Main) {
                        toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@TeacherListActivity, R.color.defaultSchoolColor))
                    }
                }
            }
        } ?: run {
            Log.d(TAG, "School ID is null when trying to load theme color. Using default.")
            toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@TeacherListActivity, R.color.defaultSchoolColor))
        }
    }


    private fun loadTeachers() {

        if (schoolId.isNullOrEmpty()) {
            Toast.makeText(this, "School ID is missing. Cannot load teachers.", Toast.LENGTH_LONG).show()
            progressBar.visibility = View.GONE
            tvEmptyList.visibility = View.VISIBLE
            tvEmptyList.text = "Error: School ID missing."
            return
        }

        progressBar.visibility = View.VISIBLE
        tvEmptyList.visibility = View.GONE
        recyclerView.visibility = View.GONE

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val schIdToSend = schoolId!! // Get the non-null schoolId
                val trStatusToSend = "Active"

                // --- NEW DEBUGGING LOGS ---
                Log.d(TAG, "DEBUG: Calling getTeachers with schID: '$schIdToSend', trStatus: '$trStatusToSend'")
                Log.d(TAG, "DEBUG: schID bytes (UTF-8): " + schIdToSend.toByteArray(Charsets.UTF_8).joinToString(separator = "") { "%02x".format(it) })
                Log.d(TAG, "DEBUG: schID length: " + schIdToSend.length)
                // --- END NEW DEBUGGING LOGS ---

                val response = apiService.getTeachers(
                    schID = schIdToSend,
                    trStatus = trStatusToSend
                )

                withContext(Dispatchers.Main) {
                    progressBar.visibility = View.GONE
                    // --- NEW DEBUGGING LOGS for API Response ---
                    if (response.isSuccessful) {
                        val rawBody = response.body()?.toString() ?: response.errorBody()?.string() ?: "Empty body"
                        Log.d(TAG, "DEBUG: Raw API Response (Success): ${response.code()} - $rawBody")
                    } else {
                        val errorBody = response.errorBody()?.string() ?: "No error body"
                        Log.e(TAG, "DEBUG: Raw API Response (Error): ${response.code()} - $errorBody")
                    }
                    // --- END NEW DEBUGGING LOGS ---

                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse != null && apiResponse.status == "success" && !apiResponse.teachers.isNullOrEmpty()) {
                            teacherAdapter.updateData(apiResponse.teachers)
                            recyclerView.visibility = View.VISIBLE
                            Log.d(TAG, "Teachers loaded successfully: ${apiResponse.teachers.size} items for school ID: $schoolId")
                        } else {
                            tvEmptyList.visibility = View.VISIBLE
                            tvEmptyList.text = apiResponse?.message ?: "No active teachers found for this school."
                            Log.d(TAG, "No active teachers found or API message: ${apiResponse?.message}")
                        }
                    } else {
                        val errorMessage = "Failed to load teachers. Code: ${response.code()} - ${response.errorBody()?.string()}"
                        Toast.makeText(this@TeacherListActivity, errorMessage, Toast.LENGTH_LONG).show()
                        tvEmptyList.visibility = View.VISIBLE
                        tvEmptyList.text = "Error loading teachers: ${response.code()}"
                        Log.e(TAG, "API call failed: $errorMessage")
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@TeacherListActivity, "Network error: Cannot connect to server. ${e.message}", Toast.LENGTH_LONG).show()
                    tvEmptyList.visibility = View.VISIBLE
                    tvEmptyList.text = "Network error: ${e.message}"
                    Log.e(TAG, "Network error fetching teachers: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@TeacherListActivity, "An unexpected error occurred: ${e.message}", Toast.LENGTH_LONG).show()
                    tvEmptyList.visibility = View.VISIBLE
                    tvEmptyList.text = "Error: ${e.message}"
                    Log.e(TAG, "Unexpected error fetching teachers: ${e.message}", e)
                }
            }
        }
    }

    private fun showDeactivationConfirmationDialog(teacherId: String) {
        AlertDialog.Builder(this)
            .setTitle("Confirm Deactivation")
            .setMessage("Are you sure you want to deactivate this teacher account? They will no longer be able to log in.")
            .setPositiveButton("Deactivate") { dialog, _ ->
                deactivateTeacher(teacherId) // Call the new deactivateTeacher function
                dialog.dismiss()
            }
            .setNegativeButton("Cancel") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    private fun deactivateTeacher(teacherId: String) {
        progressBar.visibility = View.VISIBLE // Show progress bar during API call
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                // Call the new API endpoint to update teacher status
                val response = apiService.updateTeacherStatus(trID = teacherId, trStatus = "Inactive")

                withContext(Dispatchers.Main) {
                    progressBar.visibility = View.GONE // Hide progress bar

                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse != null && apiResponse.status == "success") {
                            Toast.makeText(this@TeacherListActivity, apiResponse.message, Toast.LENGTH_SHORT).show()
                            Log.d(TAG, "Teacher ID '$teacherId' deactivated successfully.")
                            loadTeachers() // Reload the list to reflect the change (teacher should disappear)
                        } else {
                            val message = apiResponse?.message ?: "Failed to deactivate teacher: Unknown error."
                            Toast.makeText(this@TeacherListActivity, message, Toast.LENGTH_LONG).show()
                            Log.e(TAG, "Deactivation failed for teacher ID '$teacherId': ${response.code()} - $message")
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            org.json.JSONObject(errorBody ?: "{}").optString("message", "Server error during deactivation.")
                        } catch (e: Exception) {
                            "Error parsing server error response."
                        }
                        Toast.makeText(this@TeacherListActivity, "Error deactivating teacher: $serverMessage", Toast.LENGTH_LONG).show()
                        Log.e(TAG, "API call to deactivate teacher failed: ${response.code()} - $serverMessage")
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    progressBar.visibility = View.GONE
                    Toast.makeText(this@TeacherListActivity, "Network error: Cannot connect to server to deactivate teacher. ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Network error during teacher deactivation: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    progressBar.visibility = View.GONE
                    Toast.makeText(this@TeacherListActivity, "An unexpected error occurred during deactivation: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Unexpected error during teacher deactivation: ${e.message}", e)
                }
            }
        }
    }

    // Adapter for RecyclerView
    private inner class TeacherAdapter(
        private var teachers: List<Teacher>,
        private val onUpdateClick: (Teacher) -> Unit,
        private val onDeactivateClick: (String) -> Unit
    ) : RecyclerView.Adapter<TeacherAdapter.TeacherViewHolder>() {

        inner class TeacherViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            val ivTeacherProfile: ImageView = itemView.findViewById(R.id.iv_teacher_profile)
            val tvTeacherName: TextView = itemView.findViewById(R.id.tv_teacher_name)
            val tvTeacherPosition: TextView = itemView.findViewById(R.id.tv_teacher_position)
            val tvTeacherEmail: TextView = itemView.findViewById(R.id.tv_teacher_email)
            val btnUpdate: Button = itemView.findViewById(R.id.btn_update_teacher)
            val btnDeactivate: Button = itemView.findViewById(R.id.btn_deactivate_teacher)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TeacherViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_teacher, parent, false)
            return TeacherViewHolder(view)
        }

        override fun onBindViewHolder(holder: TeacherViewHolder, position: Int) {
            val teacher = teachers[position]
            holder.tvTeacherName.text = teacher.trName
            holder.tvTeacherPosition.text = "Position: ${teacher.trPosition}"
            holder.tvTeacherEmail.text = "Email: ${teacher.trMail}"

            // Load profile image using Glide
            if (!teacher.trProfileUrl.isNullOrEmpty()) {
                Glide.with(holder.itemView.context)
                    .load(teacher.trProfileUrl)
                    .placeholder(R.drawable.ic_image_placeholder) // Placeholder image
                    .error(R.drawable.ic_image_placeholder) // Error image if loading fails
                    .into(holder.ivTeacherProfile)
            } else {
                holder.ivTeacherProfile.setImageResource(R.drawable.ic_image_placeholder)
            }

            holder.btnUpdate.setOnClickListener {
                onUpdateClick(teacher)
            }

            holder.btnDeactivate.setOnClickListener {
                onDeactivateClick(teacher.trID)
            }
        }

        override fun getItemCount(): Int = teachers.size

        fun updateData(newTeachers: List<Teacher>) {
            teachers = newTeachers
            notifyDataSetChanged()
        }
    }
}
