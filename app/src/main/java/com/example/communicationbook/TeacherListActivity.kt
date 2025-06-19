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
import com.example.communicationbook.network.ApiResponse // Ensure this is imported for reset password
import com.example.communicationbook.network.SchoolDetailsResponse // Crucial: Ensure this is imported for school theme color
import com.example.communicationbook.network.TeacherListResponse // Ensure this is imported for loading teachers
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject // Added for parsing error body
import retrofit2.Response // IMPORTANT: Make sure this is present!
import java.io.IOException

class TeacherListActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var progressBar: ProgressBar
    private lateinit var tvEmptyList: TextView
    private lateinit var ivBack: ImageView
    private lateinit var tvToolbarTitle: TextView
    private lateinit var toolbarContentLayout: ConstraintLayout

    private lateinit var teacherAdapter: TeacherAdapter
    private val apiService = ApiService.create()
    private var schoolId: String? = null
    private var adminId: String? = null

    companion object {
        private const val TAG = "TeacherListActivity"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_teacher_list)

        schoolId = intent.getStringExtra("school_id")
        adminId = intent.getStringExtra("admin_id")

        if (schoolId.isNullOrEmpty()) {
            Toast.makeText(this, "School ID not provided. Cannot load teachers.", Toast.LENGTH_LONG).show()
            Log.e(TAG, "School ID is null or empty. Finishing activity.")
            finish()
            return
        }

        Log.d(TAG, "Received School ID: '$schoolId', Admin ID: '$adminId'")

        recyclerView = findViewById(R.id.rv_teacher_list)
        progressBar = findViewById(R.id.progress_bar)
        tvEmptyList = findViewById(R.id.tv_empty_list)
        ivBack = findViewById(R.id.iv_back)
        tvToolbarTitle = findViewById(R.id.tv_title_toolbar)
        toolbarContentLayout = findViewById(R.id.toolbar_content_layout)

        ivBack.setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }
        tvToolbarTitle.text = "Teacher List"

        recyclerView.layoutManager = LinearLayoutManager(this)
        teacherAdapter = TeacherAdapter(
            emptyList(),
            onResetPasswordClick = { teacherId ->
                showResetPasswordConfirmationDialogTeacher(teacherId)
            },
            onDeactivateClick = { teacherId ->
                showDeactivationConfirmationDialog(teacherId)
            }
        )
        recyclerView.adapter = teacherAdapter

        loadSchoolThemeColor()
    }

    override fun onResume() {
        super.onResume()
        loadTeachers()
    }

    private fun loadSchoolThemeColor() {
        schoolId?.let { id ->
            lifecycleScope.launch(Dispatchers.IO) {
                try {
                    val response: Response<SchoolDetailsResponse> = apiService.getSchoolDetailsById(id)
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
                val schIdToSend = schoolId!!
                val trStatusToSend = "Active"

                Log.d(TAG, "Calling getTeachers with schID: '$schIdToSend', trStatus: '$trStatusToSend'")

                val response: Response<TeacherListResponse> = apiService.getTeachers(
                    schID = schIdToSend,
                    trStatus = trStatusToSend
                )

                withContext(Dispatchers.Main) {
                    progressBar.visibility = View.GONE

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
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "Failed to load teachers.")
                        } catch (e: Exception) {
                            "Error parsing server error message."
                        }
                        Toast.makeText(this@TeacherListActivity, "Error loading teachers: $serverMessage", Toast.LENGTH_LONG).show()
                        tvEmptyList.visibility = View.VISIBLE
                        tvEmptyList.text = "Error loading teachers: ${response.code()}"
                        Log.e(TAG, "API call failed: ${response.code()} - $serverMessage")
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

    private fun showResetPasswordConfirmationDialogTeacher(teacherId: String) {
        AlertDialog.Builder(this)
            .setTitle("Confirm Password Reset")
            .setMessage("Are you sure you want to reset this teacher's password to the default?")
            .setPositiveButton("Reset") { dialog, _ ->
                resetTeacherPassword(teacherId)
                dialog.dismiss()
            }
            .setNegativeButton("Cancel") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    private fun resetTeacherPassword(teacherId: String) {
        progressBar.visibility = View.VISIBLE
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val response: Response<ApiResponse> = apiService.resetTeacherPassword(trID = teacherId)

                withContext(Dispatchers.Main) {
                    progressBar.visibility = View.GONE

                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse != null && apiResponse.status == "success") {
                            Toast.makeText(this@TeacherListActivity, apiResponse.message, Toast.LENGTH_SHORT).show()
                            Log.d(TAG, "Teacher ID '$teacherId' password reset successfully.")
                        } else {
                            val message = apiResponse?.message ?: "Failed to reset password: Unknown error."
                            Toast.makeText(this@TeacherListActivity, message, Toast.LENGTH_LONG).show()
                            Log.e(TAG, "Password reset failed for ID '$teacherId': ${response.code()} - $message")
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "Server error during password reset.")
                        } catch (e: Exception) {
                            "Error parsing server error response."
                        }
                        Toast.makeText(this@TeacherListActivity, "Error resetting password: $serverMessage", Toast.LENGTH_LONG).show()
                        Log.e(TAG, "API call to reset password failed: ${response.code()} - $serverMessage")
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    progressBar.visibility = View.GONE
                    Toast.makeText(this@TeacherListActivity, "Network error: Cannot connect to server for password reset. ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Network error during password reset: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    progressBar.visibility = View.GONE
                    Toast.makeText(this@TeacherListActivity, "An unexpected error occurred during password reset: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Unexpected error during password reset: ${e.message}", e)
                }
            }
        }
    }

    private fun showDeactivationConfirmationDialog(teacherId: String) {
        AlertDialog.Builder(this)
            .setTitle("Confirm Deactivation")
            .setMessage("Are you sure you want to deactivate this teacher account? They will no longer be able to log in.")
            .setPositiveButton("Deactivate") { dialog, _ ->
                deactivateTeacher(teacherId)
                dialog.dismiss()
            }
            .setNegativeButton("Cancel") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    private fun deactivateTeacher(teacherId: String) {
        progressBar.visibility = View.VISIBLE
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val response: Response<ApiResponse> = apiService.updateTeacherStatus(trID = teacherId, trStatus = "Inactive")

                withContext(Dispatchers.Main) {
                    progressBar.visibility = View.GONE

                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse != null && apiResponse.status == "success") {
                            Toast.makeText(this@TeacherListActivity, apiResponse.message, Toast.LENGTH_SHORT).show()
                            Log.d(TAG, "Teacher ID '$teacherId' deactivated successfully.")
                            loadTeachers()
                        } else {
                            val message = apiResponse?.message ?: "Failed to deactivate teacher: Unknown error."
                            Toast.makeText(this@TeacherListActivity, message, Toast.LENGTH_LONG).show()
                            Log.e(TAG, "Deactivation failed for teacher ID '$teacherId': ${response.code()} - $message")
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "Server error during deactivation.")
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
        private val onResetPasswordClick: (String) -> Unit,
        private val onDeactivateClick: (String) -> Unit
    ) : RecyclerView.Adapter<TeacherAdapter.TeacherViewHolder>() {

        inner class TeacherViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            val ivTeacherProfile: ImageView = itemView.findViewById(R.id.iv_teacher_profile)
            val tvTeacherName: TextView = itemView.findViewById(R.id.tv_teacher_name)
            val tvTeacherPosition: TextView = itemView.findViewById(R.id.tv_teacher_position)
            val tvTeacherEmail: TextView = itemView.findViewById(R.id.tv_teacher_email)
            val btnResetPassword: Button = itemView.findViewById(R.id.btn_reset_password_teacher) // ID from item_teacher.xml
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

            if (!teacher.trProfileUrl.isNullOrEmpty()) {
                Glide.with(holder.itemView.context)
                    .load(teacher.trProfileUrl)
                    .placeholder(R.drawable.ic_image_placeholder)
                    .error(R.drawable.ic_image_placeholder)
                    .into(holder.ivTeacherProfile)
            } else {
                holder.ivTeacherProfile.setImageResource(R.drawable.ic_image_placeholder)
            }

            holder.btnResetPassword.setOnClickListener {
                onResetPasswordClick(teacher.trID)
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