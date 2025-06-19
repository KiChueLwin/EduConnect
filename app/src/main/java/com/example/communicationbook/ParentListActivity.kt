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
import com.example.communicationbook.network.Parent // Import the Parent data class
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import retrofit2.Response // <--- IMPORTANT: Ensure this import is present!
import java.io.IOException

class ParentListActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var progressBar: ProgressBar
    private lateinit var tvEmptyList: TextView
    private lateinit var ivBack: ImageView
    private lateinit var tvToolbarTitle: TextView
    private lateinit var toolbarContentLayout: ConstraintLayout

    private lateinit var parentAdapter: ParentAdapter
    private val apiService = ApiService.create()
    private var schoolId: String? = null
    private var adminId: String? = null

    // Best practice for TAG declaration as a compile-time constant
    companion object {
        private const val TAG = "ParentListActivity"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_parent_list)

        schoolId = intent.getStringExtra("school_id")
        adminId = intent.getStringExtra("admin_id")

        if (schoolId.isNullOrEmpty()) {
            Toast.makeText(this, "School ID not provided. Cannot load parents.", Toast.LENGTH_LONG).show()
            Log.e(TAG, "School ID is null or empty. Finishing activity.")
            finish()
            return
        }

        Log.d(TAG, "Received School ID: '$schoolId', Admin ID: '$adminId'")

        // Initialize UI elements using findViewById
        recyclerView = findViewById(R.id.rv_parent_list)
        progressBar = findViewById(R.id.progress_bar)
        tvEmptyList = findViewById(R.id.tv_empty_list)
        ivBack = findViewById(R.id.iv_back)
        tvToolbarTitle = findViewById(R.id.tv_title_toolbar)
        toolbarContentLayout = findViewById(R.id.toolbar_content_layout)

        // Set up toolbar
        ivBack.setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }
        tvToolbarTitle.text = "Parent List" // Consider moving this string to strings.xml for localization

        // Setup RecyclerView
        recyclerView.layoutManager = LinearLayoutManager(this)
        parentAdapter = ParentAdapter(
            emptyList(),
            onUpdateClick = { parent ->
                // This section is commented out in your provided "working" code.
                // Uncomment and implement UpdateParentActivity when ready.
                // val intent = Intent(this, UpdateParentActivity::class.java).apply {
                //     putExtra("parID", parent.parID)
                //     putExtra("school_id", schoolId)
                //     putExtra("admin_id", adminId)
                // }
                // startActivity(intent)
                Log.d(TAG, "Navigating to UpdateParentActivity (stub) for parent ID: ${parent.parID}")
                Toast.makeText(this, "Update Parent functionality (TODO)", Toast.LENGTH_SHORT).show()
            },
            onResetPasswordClick = { parentId ->
                showResetPasswordConfirmationDialog(parentId) // Calls the new reset password dialog
            },
            onDeleteClick = { parentId ->
                showDeleteConfirmationDialog(parentId) // Calls the deactivate dialog
            }
        )
        recyclerView.adapter = parentAdapter

        // Load school theme color
        loadSchoolThemeColor()
    }

    override fun onResume() {
        super.onResume()
        // Refresh the parent list every time this activity comes to the foreground
        loadParents()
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
                                        toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@ParentListActivity, R.color.defaultSchoolColor))
                                    }
                                } else {
                                    Log.d(TAG, "Theme color is null or empty for school ID: $id. Using default.")
                                    toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@ParentListActivity, R.color.defaultSchoolColor))
                                }
                            } else {
                                Log.e(TAG, "Failed to get school details for theme: ${schoolDetailsResponse?.message}. Using default color.")
                                toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@ParentListActivity, R.color.defaultSchoolColor))
                            }
                        } else {
                            Log.e(TAG, "API call for school details failed for theme: ${response.code()}. Using default color.")
                            toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@ParentListActivity, R.color.defaultSchoolColor))
                        }
                    }
                } catch (e: IOException) {
                    Log.e(TAG, "Network error fetching school theme color: ${e.message}", e)
                    withContext(Dispatchers.Main) {
                        toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@ParentListActivity, R.color.defaultSchoolColor))
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error fetching school theme color: ${e.message}", e)
                    withContext(Dispatchers.Main) {
                        toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@ParentListActivity, R.color.defaultSchoolColor))
                    }
                }
            }
        } ?: run {
            Log.d(TAG, "School ID is null when trying to load theme color. Using default.")
            toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@ParentListActivity, R.color.defaultSchoolColor))
        }
    }


    private fun loadParents() {
        if (schoolId.isNullOrEmpty()) {
            Toast.makeText(this, "School ID is missing. Cannot load parents.", Toast.LENGTH_LONG).show()
            progressBar.visibility = View.GONE
            tvEmptyList.visibility = View.VISIBLE
            tvEmptyList.text = "Error: School ID missing." // Consider moving to string resources
            return
        }

        progressBar.visibility = View.VISIBLE
        tvEmptyList.visibility = View.GONE
        recyclerView.visibility = View.GONE

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val schIdToSend = schoolId!!
                val parStatusToSend = "Active"

                Log.d(TAG, "Calling getParents with schID: '$schIdToSend', parStatus: '$parStatusToSend'")

                val response: Response<com.example.communicationbook.network.ParentListResponse> = apiService.getParents( // Explicitly typed
                    schID = schIdToSend,
                    parStatus = parStatusToSend
                )

                withContext(Dispatchers.Main) {
                    progressBar.visibility = View.GONE

                    if (response.isSuccessful) {
                        val apiResponse = response.body() // Correct variable name
                        if (apiResponse != null && apiResponse.status == "success" && !apiResponse.parents.isNullOrEmpty()) {
                            parentAdapter.updateData(apiResponse.parents)
                            recyclerView.visibility = View.VISIBLE
                            Log.d(TAG, "Parents loaded successfully: ${apiResponse.parents.size} items for school ID: $schoolId")
                        } else {
                            tvEmptyList.visibility = View.VISIBLE
                            tvEmptyList.text = apiResponse?.message ?: "No active parents found for this school." // Consider moving to string resources
                            Log.d(TAG, "No active parents found or API message: ${apiResponse?.message}")
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "Failed to load parents.") // Consider moving to string resources
                        } catch (e: Exception) {
                            "Error parsing server error message." // Consider moving to string resources
                        }
                        Toast.makeText(this@ParentListActivity, "Error loading parents: $serverMessage", Toast.LENGTH_LONG).show() // Consider moving to string resources
                        tvEmptyList.visibility = View.VISIBLE
                        tvEmptyList.text = "Error loading parents: ${response.code()}" // Consider moving to string resources
                        Log.e(TAG, "API call failed: ${response.code()} - $serverMessage")
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@ParentListActivity, "Network error: Cannot connect to server. ${e.message}", Toast.LENGTH_LONG).show() // Consider moving to string resources
                    tvEmptyList.visibility = View.VISIBLE
                    tvEmptyList.text = "Network error: ${e.message}" // Consider moving to string resources
                    Log.e(TAG, "Network error fetching parents: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@ParentListActivity, "An unexpected error occurred: ${e.message}", Toast.LENGTH_LONG).show() // Consider moving to string resources
                    tvEmptyList.visibility = View.VISIBLE
                    tvEmptyList.text = "Error: ${e.message}" // Consider moving to string resources
                    Log.e(TAG, "Unexpected error fetching parents: ${e.message}", e)
                }
            }
        }
    }

    private fun showResetPasswordConfirmationDialog(parentId: String) {
        AlertDialog.Builder(this)
            .setTitle("Confirm Password Reset") // Consider moving to string resources
            .setMessage("Are you sure you want to reset this parent's password to the default?") // Consider moving to string resources
            .setPositiveButton("Reset") { dialog, _ -> // Consider moving to string resources
                resetParentPassword(parentId) // Call the actual password reset function
                dialog.dismiss()
            }
            .setNegativeButton("Cancel") { dialog, _ -> // Consider moving to string resources
                dialog.dismiss()
            }
            .show()
    }

    private fun resetParentPassword(parentId: String) {
        progressBar.visibility = View.VISIBLE
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val response: Response<com.example.communicationbook.network.ApiResponse> = apiService.resetParentPassword(parID = parentId)

                withContext(Dispatchers.Main) {
                    progressBar.visibility = View.GONE

                    if (response.isSuccessful) {
                        val apiResponse = response.body() // Correct variable name
                        if (apiResponse != null && apiResponse.status == "success") {
                            Toast.makeText(this@ParentListActivity, apiResponse.message, Toast.LENGTH_SHORT).show()
                            Log.d(TAG, "Parent ID '$parentId' password reset successfully.")
                            // No need to reload the list here as status doesn't change
                        } else {
                            val message = apiResponse?.message ?: "Failed to reset password: Unknown error." // Consider moving to string resources
                            Toast.makeText(this@ParentListActivity, message, Toast.LENGTH_LONG).show()
                            Log.e(TAG, "Password reset failed for ID '$parentId': ${response.code()} - $message")
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "Server error during password reset.") // Consider moving to string resources
                        } catch (e: Exception) {
                            "Error parsing server error response." // Consider moving to string resources
                        }
                        Toast.makeText(this@ParentListActivity, "Error resetting password: $serverMessage", Toast.LENGTH_LONG).show() // Consider moving to string resources
                        Log.e(TAG, "API call to reset password failed: ${response.code()} - $serverMessage")
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    progressBar.visibility = View.GONE
                    Toast.makeText(this@ParentListActivity, "Network error: Cannot connect to server for password reset. ${e.message}", Toast.LENGTH_LONG).show() // Consider moving to string resources
                    Log.e(TAG, "Network error during password reset: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    progressBar.visibility = View.GONE
                    Toast.makeText(this@ParentListActivity, "An unexpected error occurred during password reset: ${e.message}", Toast.LENGTH_LONG).show() // Consider moving to string resources
                    Log.e(TAG, "Unexpected error during password reset: ${e.message}", e)
                }
            }
        }
    }

    private fun showDeleteConfirmationDialog(parentId: String) {
        AlertDialog.Builder(this)
            .setTitle("Confirm Deactivation") // Consider moving to string resources
            .setMessage("Are you sure you want to deactivate this parent account? They will no longer be able to log in.") // Consider moving to string resources
            .setPositiveButton("Deactivate") { dialog, _ -> // Consider moving to string resources
                updateParentStatus(parentId, "Inactive") // Call the actual update function
                dialog.dismiss()
            }
            .setNegativeButton("Cancel") { dialog, _ -> // Consider moving to string resources
                dialog.dismiss()
            }
            .show()
    }

    private fun updateParentStatus(parentId: String, status: String) {
        progressBar.visibility = View.VISIBLE
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val response: Response<com.example.communicationbook.network.ApiResponse> = apiService.updateParentStatus(parID = parentId, parStatus = status) // Explicitly typed

                withContext(Dispatchers.Main) {
                    progressBar.visibility = View.GONE

                    if (response.isSuccessful) {
                        val apiResponse = response.body() // Correct variable name
                        if (apiResponse != null && apiResponse.status == "success") {
                            Toast.makeText(this@ParentListActivity, apiResponse.message, Toast.LENGTH_SHORT).show()
                            Log.d(TAG, "Parent ID '$parentId' status changed to '$status' successfully.")
                            loadParents() // Reload the list to reflect the change (parent should disappear)
                        } else {
                            val message = apiResponse?.message ?: "Failed to update parent status: Unknown error." // Consider moving to string resources
                            Toast.makeText(this@ParentListActivity, message, Toast.LENGTH_LONG).show()
                            Log.e(TAG, "Parent status update failed for ID '$parentId': ${response.code()} - $message")
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "Server error during status update.") // Consider moving to string resources
                        } catch (e: Exception) {
                            "Error parsing server error response." // Consider moving to string resources
                        }
                        Toast.makeText(this@ParentListActivity, "Error updating parent status: $serverMessage", Toast.LENGTH_LONG).show() // Consider moving to string resources
                        Log.e(TAG, "API call to update parent status failed: ${response.code()} - $serverMessage")
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    progressBar.visibility = View.GONE
                    Toast.makeText(this@ParentListActivity, "Network error: Cannot connect to server to update parent status. ${e.message}", Toast.LENGTH_LONG).show() // Consider moving to string resources
                    Log.e(TAG, "Network error during parent status update: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    progressBar.visibility = View.GONE
                    Toast.makeText(this@ParentListActivity, "An unexpected error occurred during status update: ${e.message}", Toast.LENGTH_LONG).show() // Consider moving to string resources
                    Log.e(TAG, "Unexpected error during status update: ${e.message}", e)
                }
            }
        }
    }

    // Adapter for RecyclerView for Parents
    private inner class ParentAdapter(
        private var parents: List<Parent>,
        private val onUpdateClick: (Parent) -> Unit,
        private val onResetPasswordClick: (String) -> Unit,
        private val onDeleteClick: (String) -> Unit
    ) : RecyclerView.Adapter<ParentAdapter.ParentViewHolder>() {

        inner class ParentViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            val ivParentProfile: ImageView = itemView.findViewById(R.id.iv_parent_profile)
            val tvParentName: TextView = itemView.findViewById(R.id.tv_parent_name)
            val tvParentPhone: TextView = itemView.findViewById(R.id.tv_parent_phone)
            val tvParentEmail: TextView = itemView.findViewById(R.id.tv_parent_email)
            val btnResetPassword: Button = itemView.findViewById(R.id.btn_reset_password)
            val btnDelete: Button = itemView.findViewById(R.id.btn_delete_parent)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ParentViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_parent, parent, false)
            return ParentViewHolder(view)
        }

        override fun onBindViewHolder(holder: ParentViewHolder, position: Int) {
            val parent = parents[position]
            holder.tvParentName.text = parent.parName
            // Recommend using string resources with placeholders for these:
            holder.tvParentPhone.text = "Phone: ${parent.parPhone}"
            holder.tvParentEmail.text = "Email: ${parent.parGmail}"

            // Load profile image using Glide
            if (!parent.parProfileUrl.isNullOrEmpty()) {
                Glide.with(holder.itemView.context)
                    .load(parent.parProfileUrl)
                    .placeholder(R.drawable.ic_image_placeholder)
                    .error(R.drawable.ic_image_placeholder)
                    .into(holder.ivParentProfile)
            } else {
                holder.ivParentProfile.setImageResource(R.drawable.ic_image_placeholder)
            }

            holder.itemView.setOnClickListener {
                onUpdateClick(parent)
            }

            holder.btnResetPassword.setOnClickListener {
                onResetPasswordClick(parent.parID)
            }

            holder.btnDelete.setOnClickListener {
                onDeleteClick(parent.parID)
            }
        }

        override fun getItemCount(): Int = parents.size

        fun updateData(newParents: List<Parent>) {
            parents = newParents
            notifyDataSetChanged() // Keep notifyDataSetChanged for simplicity with full list reload
        }
    }
}