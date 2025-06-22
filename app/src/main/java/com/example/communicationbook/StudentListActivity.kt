package com.example.communicationbook

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.example.communicationbook.databinding.ActivityStudentListBinding
import com.example.communicationbook.databinding.ItemStudentBinding
import com.example.communicationbook.network.ApiService
import com.example.communicationbook.network.Student
import com.google.android.material.button.MaterialButton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException

class StudentListActivity : AppCompatActivity() {

    private lateinit var binding: ActivityStudentListBinding
    private val apiService = ApiService.create()

    private var adminId: String? = null
    private var schoolId: String? = null

    private lateinit var studentAdapter: StudentAdapter

    companion object {
        private const val TAG = "StudentListActivity"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityStudentListBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Retrieve IDs from intent
        adminId = intent.getStringExtra("admin_id")
        schoolId = intent.getStringExtra("school_id")

        if (adminId == null || schoolId == null) {
            Toast.makeText(this, "Admin ID or School ID not found. Cannot load students.", Toast.LENGTH_LONG).show()
            Log.e(TAG, "Admin ID or School ID is null. Finishing activity.")
            finish()
            return
        }

        setupToolbar()
        loadSchoolThemeColor()
        setupRecyclerView()
        loadStudents() // Initial load of students
    }

    override fun onResume() {
        super.onResume()
        // Reload students every time the activity comes to the foreground

        loadStudents()
    }

    private fun setupToolbar() {
        binding.ivBack.setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }
        binding.tvToolbarTitle.text = "Student List"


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
                                        binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@StudentListActivity, R.color.defaultSchoolColor))
                                    }
                                } else {
                                    Log.d(TAG, "Theme color is null or empty for school ID: $id. Using default.")
                                    binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@StudentListActivity, R.color.defaultSchoolColor))
                                }
                            } else {
                                Log.e(TAG, "Failed to get school details for theme: ${schoolDetailsResponse?.message}. Using default color.")
                                binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@StudentListActivity, R.color.defaultSchoolColor))
                            }
                        } else {
                            Log.e(TAG, "API call for school details failed for theme: ${response.code()}. Using default color.")
                            binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@StudentListActivity, R.color.defaultSchoolColor))
                        }
                    }
                } catch (e: IOException) {
                    Log.e(TAG, "Network error fetching school theme color: ${e.message}", e)
                    withContext(Dispatchers.Main) {
                        binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@StudentListActivity, R.color.defaultSchoolColor))
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error fetching school theme color: ${e.message}", e)
                    withContext(Dispatchers.Main) {
                        binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@StudentListActivity, R.color.defaultSchoolColor))
                    }
                }
            }
        } ?: run {
            Log.d(TAG, "School ID is null when trying to load theme color. Using default.")
            binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@StudentListActivity, R.color.defaultSchoolColor))
        }
    }

    private fun setupRecyclerView() {
        studentAdapter = StudentAdapter(
            onResetPasswordClick = { studentId ->
                confirmResetPassword(studentId)
            },
            onChangeStatusClick = { student ->
                confirmChangeStatus(student)
            }
            // Add an onItemClick listener for viewing/editing student details if needed
        )
        binding.rvStudents.apply {
            layoutManager = LinearLayoutManager(this@StudentListActivity)
            adapter = studentAdapter
        }
    }

    private fun loadStudents() {
        binding.progressBar.visibility = View.VISIBLE
        binding.rvStudents.visibility = View.GONE
        binding.tvEmptyList.visibility = View.GONE

        schoolId?.let { schId ->
            lifecycleScope.launch(Dispatchers.IO) {
                try {
                    val response = apiService.getStudents(
                        schoolId = schId,
                        studentStatus = "Active" // Only fetch active students
                    )

                    withContext(Dispatchers.Main) {
                        binding.progressBar.visibility = View.GONE
                        if (response.isSuccessful) {
                            val apiResponse = response.body()
                            if (apiResponse?.status == "success" && !apiResponse.students.isNullOrEmpty()) {
                                studentAdapter.submitList(apiResponse.students)
                                binding.rvStudents.visibility = View.VISIBLE
                                binding.tvEmptyList.visibility = View.GONE
                                Log.d(TAG, "Students loaded: ${apiResponse.students.size}")
                            } else {
                                studentAdapter.submitList(emptyList()) // Clear the list
                                binding.rvStudents.visibility = View.GONE
                                binding.tvEmptyList.visibility = View.VISIBLE
                                binding.tvEmptyList.text = apiResponse?.message ?: "No active students found."
                                Log.d(TAG, "No active students found or API message: ${apiResponse?.message}")
                            }
                        } else {
                            val errorBody = response.errorBody()?.string()
                            val serverMessage = try {
                                JSONObject(errorBody ?: "{}").optString("message", "Failed to load students.")
                            } catch (e: Exception) {
                                "Error parsing server error message."
                            }
                            binding.tvEmptyList.visibility = View.VISIBLE
                            binding.tvEmptyList.text = "Error: $serverMessage"
                            Toast.makeText(this@StudentListActivity, "Error loading students: $serverMessage", Toast.LENGTH_LONG).show()
                            Log.e(TAG, "API call failed for students: ${response.code()} - $serverMessage")
                        }
                    }
                } catch (e: IOException) {
                    withContext(Dispatchers.Main) {
                        binding.progressBar.visibility = View.GONE
                        binding.tvEmptyList.visibility = View.VISIBLE
                        binding.tvEmptyList.text = "Network error. Please check your connection."
                        Toast.makeText(this@StudentListActivity, "Network error: Cannot connect to server to load students.", Toast.LENGTH_LONG).show()
                        Log.e(TAG, "Network exception loading students: ${e.message}", e)
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        binding.progressBar.visibility = View.GONE
                        binding.tvEmptyList.visibility = View.VISIBLE
                        binding.tvEmptyList.text = "An unexpected error occurred."
                        Toast.makeText(this@StudentListActivity, "An unexpected error occurred while loading students.", Toast.LENGTH_LONG).show()
                        Log.e(TAG, "General exception loading students: ${e.message}", e)
                    }
                }
            }
        } ?: run {
            binding.progressBar.visibility = View.GONE
            binding.tvEmptyList.visibility = View.VISIBLE
            binding.tvEmptyList.text = "School ID is missing."
            Toast.makeText(this, "School ID is missing. Cannot load students.", Toast.LENGTH_LONG).show()
        }
    }

    private fun confirmResetPassword(studentId: String) {
        AlertDialog.Builder(this)
            .setTitle("Reset Password")
            .setMessage("Are you sure you want to reset the password for this student? The password will be set to a default value.")
            .setPositiveButton("Reset") { dialog, _ ->
                resetStudentPassword(studentId)
                dialog.dismiss()
            }
            .setNegativeButton("Cancel") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    private fun resetStudentPassword(studentId: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val response = apiService.resetStudentPassword(studentId)
                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse?.status == "success") {
                            Toast.makeText(this@StudentListActivity, apiResponse.message, Toast.LENGTH_SHORT).show()
                            Log.i(TAG, "Student password reset for ID: $studentId")
                            // No need to reload list, only password changed
                        } else {
                            val message = apiResponse?.message ?: "Failed to reset password."
                            Toast.makeText(this@StudentListActivity, message, Toast.LENGTH_LONG).show()
                            Log.e(TAG, "API failed response for password reset: ${response.code()} - $message")
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "Failed to reset password.")
                        } catch (e: Exception) {
                            "Error parsing server error message."
                        }
                        Toast.makeText(this@StudentListActivity, "Error resetting password: $serverMessage", Toast.LENGTH_LONG).show()
                        Log.e(TAG, "HTTP error for password reset: ${response.code()} - $serverMessage")
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@StudentListActivity, "Network error: Cannot connect to server to reset password.", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Network exception for password reset: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@StudentListActivity, "An unexpected error occurred while resetting password.", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "General exception for password reset: ${e.message}", e)
                }
            }
        }
    }

    private fun confirmChangeStatus(student: Student) {
        val currentStatus = student.stStatus
        // The prompt below implies 'Delete' means 'Inactive'. The button text is also 'Delete'.
        // If the student is already 'Inactive', we could offer 'Activate' but the request implies 'Delete' only.
        // For simplicity and matching 'item_student.xml', we assume 'Delete' always means 'Inactive' state change.
        val newStatus = "Inactive"
        val actionText = "Deactivate" // Or "Delete" to match button if desired in message
        val message = "Are you sure you want to $actionText ${student.stName}? Their status will be changed to '$newStatus'."

        AlertDialog.Builder(this)
            .setTitle("$actionText Student")
            .setMessage(message)
            .setPositiveButton(actionText) { dialog, _ ->
                updateStudentStatus(student.stID, newStatus)
                dialog.dismiss()
            }
            .setNegativeButton("Cancel") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    private fun updateStudentStatus(studentId: String, newStatus: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val response = apiService.updateStudentStatus(studentId, newStatus)
                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse?.status == "success") {
                            Toast.makeText(this@StudentListActivity, apiResponse.message, Toast.LENGTH_SHORT).show()
                            Log.i(TAG, "Student status updated for ID: $studentId to $newStatus")
                            loadStudents() // Reload the list to reflect the change (student should disappear if filtered by "Active")
                        } else {
                            val message = apiResponse?.message ?: "Failed to update status."
                            Toast.makeText(this@StudentListActivity, message, Toast.LENGTH_LONG).show()
                            Log.e(TAG, "API failed response for status update: ${response.code()} - $message")
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "Failed to update status.")
                        } catch (e: Exception) {
                            "Error parsing server error message."
                        }
                        Toast.makeText(this@StudentListActivity, "Error updating status: $serverMessage", Toast.LENGTH_LONG).show()
                        Log.e(TAG, "HTTP error for status update: ${response.code()} - $serverMessage")
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@StudentListActivity, "Network error: Cannot connect to server to update status.", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Network exception for status update: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@StudentListActivity, "An unexpected error occurred while updating status.", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "General exception for status update: ${e.message}", e)
                }
            }
        }
    }

    // RecyclerView Adapter
    class StudentAdapter(
        private val onResetPasswordClick: (String) -> Unit,
        private val onChangeStatusClick: (Student) -> Unit
    ) : RecyclerView.Adapter<StudentAdapter.StudentViewHolder>() {

        private var students: List<Student> = emptyList()

        fun submitList(newStudents: List<Student>) {
            students = newStudents
            notifyDataSetChanged()
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): StudentViewHolder {
            val binding = ItemStudentBinding.inflate(LayoutInflater.from(parent.context), parent, false)
            return StudentViewHolder(binding)
        }

        override fun onBindViewHolder(holder: StudentViewHolder, position: Int) {
            val student = students[position]
            holder.bind(student)
        }

        override fun getItemCount(): Int = students.size

        inner class StudentViewHolder(private val binding: ItemStudentBinding) : RecyclerView.ViewHolder(binding.root) {
            fun bind(student: Student) {
                binding.tvStudentName.text = student.stName
                binding.tvStudentStatus.text = "Status: ${student.stStatus}" // Display actual status
                binding.tvStudentEmail.text = "Email: ${student.stGmail}"

                // Load profile image using Glide
                Glide.with(binding.ivStudentProfile.context)
                    .load(student.stProfile) // This should be the full URL
                    .placeholder(R.drawable.ic_image_placeholder) // Placeholder image
                    .error(R.drawable.ic_image_placeholder) // Error image
                    .into(binding.ivStudentProfile)

                // No dynamic button color change or text change as per request.
                // The text "Delete" is hardcoded in item_student.xml and remains.
                // If you later want to change "Delete" to "Deactivate", update item_student.xml directly.

                binding.btnResetStudentPassword.setOnClickListener {
                    onResetPasswordClick(student.stID)
                }

                binding.btnChangeStudentStatus.setOnClickListener {
                    onChangeStatusClick(student)
                }

                // TODO: Add an item click listener for the entire card if you want to view/edit details
                // binding.root.setOnClickListener {
                //    onItemClick(student)
                // }
            }
        }
    }
}
