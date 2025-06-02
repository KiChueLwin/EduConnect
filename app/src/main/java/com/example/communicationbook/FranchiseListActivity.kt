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
import androidx.activity.result.contract.ActivityResultContracts // Import for ActivityResultLauncher
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.ContextCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.communicationbook.network.ApiService
import com.example.communicationbook.network.Franchise
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

class FranchiseListActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var progressBar: ProgressBar
    private lateinit var tvEmptyList: TextView
    private lateinit var ivBack: ImageView
    private lateinit var tvToolbarTitle: TextView
    private lateinit var toolbarContentLayout: ConstraintLayout

    private lateinit var franchiseAdapter: FranchiseAdapter
    private val apiService = ApiService.create()
    private var schoolId: String? = null
    private var adminId: String? = null

    // ActivityResultLauncher for starting UpdateFranchiseActivity and getting a result
    private val updateFranchiseLauncher = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            // Franchise was successfully updated, refresh the list
            loadFranchises()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_franchise_list)

        schoolId = intent.getStringExtra("school_id")
        adminId = intent.getStringExtra("admin_id")

        if (schoolId == null) {
            Toast.makeText(this, "School ID not provided. Cannot load franchises.", Toast.LENGTH_LONG).show()
            Log.e("FranchiseListActivity", "School ID is null. Finishing activity.")
            finish()
            return
        }

        Log.d("FranchiseListActivity", "Received School ID: $schoolId, Admin ID: $adminId")

        // Initialize UI elements
        recyclerView = findViewById(R.id.rv_franchise_list)
        progressBar = findViewById(R.id.progress_bar)
        tvEmptyList = findViewById(R.id.tv_empty_list)
        ivBack = findViewById(R.id.iv_back)
        tvToolbarTitle = findViewById(R.id.tv_title_toolbar)
        toolbarContentLayout = findViewById(R.id.toolbar_content_layout)

        tvToolbarTitle.text = "Franchise List"

        recyclerView.layoutManager = LinearLayoutManager(this)
        franchiseAdapter = FranchiseAdapter(
            emptyList(),
            onDeleteClick = { franchiseId ->
                showDeleteConfirmationDialog(franchiseId)
            },
            onUpdateClick = { franchise ->
                // Call the new lambda for update click
                navigateToUpdateFranchise(franchise.frID, franchise.schID) // Pass frID and schID
            }
        )
        recyclerView.adapter = franchiseAdapter

        ivBack.setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }

        loadFranchises()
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
                                        Log.e("FranchiseListActivity", "Invalid theme color hex: $themeColorHex", e)
                                        toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@FranchiseListActivity, R.color.defaultSchoolColor))
                                    }
                                } else {
                                    Log.d("FranchiseListActivity", "Theme color is null or empty for school ID: $id")
                                    toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@FranchiseListActivity, R.color.defaultSchoolColor))
                                }
                            } else {
                                Log.e("FranchiseListActivity", "Failed to get school details: ${schoolDetailsResponse?.message}")
                                toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@FranchiseListActivity, R.color.defaultSchoolColor))
                            }
                        } else {
                            Log.e("FranchiseListActivity", "API call for school details failed: ${response.code()}")
                            toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@FranchiseListActivity, R.color.defaultSchoolColor))
                        }
                    }
                } catch (e: IOException) {
                    Log.e("FranchiseListActivity", "Network error fetching school theme color: ${e.message}")
                    withContext(Dispatchers.Main) {
                        toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@FranchiseListActivity, R.color.defaultSchoolColor))
                    }
                } catch (e: Exception) {
                    Log.e("FranchiseListActivity", "Error fetching school theme color: ${e.message}")
                    withContext(Dispatchers.Main) {
                        toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@FranchiseListActivity, R.color.defaultSchoolColor))
                    }
                }
            }
        }
    }


    private fun loadFranchises() {
        schoolId?.let { schID ->
            progressBar.visibility = View.VISIBLE
            tvEmptyList.visibility = View.GONE
            recyclerView.visibility = View.GONE

            GlobalScope.launch(Dispatchers.IO) {
                try {
                    val response = apiService.getFranchisesBySchoolAndStatus(schID, "Active")

                    withContext(Dispatchers.Main) {
                        progressBar.visibility = View.GONE
                        if (response.isSuccessful) {
                            val apiResponse = response.body()
                            if (apiResponse != null && apiResponse.status == "success" && !apiResponse.franchises.isNullOrEmpty()) {
                                franchiseAdapter.updateData(apiResponse.franchises)
                                recyclerView.visibility = View.VISIBLE
                                tvEmptyList.visibility = View.GONE
                                Log.d("FranchiseListActivity", "Franchises loaded successfully: ${apiResponse.franchises.size} items")
                            } else {
                                tvEmptyList.visibility = View.VISIBLE
                                tvEmptyList.text = apiResponse?.message ?: "No active franchises found."
                                Log.d("FranchiseListActivity", "No active franchises found or API message: ${apiResponse?.message}")
                            }
                        } else {
                            val errorBody = response.errorBody()?.string()
                            val errorMessage = "Failed to load franchises. Code: ${response.code()} - $errorBody"
                            Toast.makeText(this@FranchiseListActivity, errorMessage, Toast.LENGTH_LONG).show()
                            tvEmptyList.visibility = View.VISIBLE
                            tvEmptyList.text = "Error loading franchises: ${response.code()}"
                            Log.e("FranchiseListActivity", "API call failed: $errorMessage")
                        }
                    }
                } catch (e: IOException) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@FranchiseListActivity, "Network error: ${e.message}", Toast.LENGTH_LONG).show()
                        tvEmptyList.visibility = View.VISIBLE
                        tvEmptyList.text = "Network error: ${e.message}"
                        Log.e("FranchiseListActivity", "Network error fetching franchises: ${e.message}", e)
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@FranchiseListActivity, "An unexpected error occurred: ${e.message}", Toast.LENGTH_LONG).show()
                        tvEmptyList.visibility = View.VISIBLE
                        tvEmptyList.text = "Error: ${e.message}"
                        Log.e("FranchiseListActivity", "Unexpected error fetching franchises: ${e.message}", e)
                    }
                }
            }
        }
    }

    private fun showDeleteConfirmationDialog(frID: String) {
        AlertDialog.Builder(this)
            .setTitle("Confirm Deactivation") // Changed title for clarity
            .setMessage("Are you sure you want to deactivate this franchise? It will no longer appear in the active list.")
            .setPositiveButton("Deactivate") { dialog, _ ->
                deactivateFranchise(frID)
                dialog.dismiss()
            }
            .setNegativeButton("Cancel") { dialog, _ ->
                dialog.dismiss()
            }
            .show()
    }

    private fun deactivateFranchise(frID: String) {
        GlobalScope.launch(Dispatchers.IO) {
            try {
                val response = apiService.updateFranchiseStatus(frID, "Inactive")
                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse != null && apiResponse.status == "success") {
                            Toast.makeText(this@FranchiseListActivity, apiResponse.message, Toast.LENGTH_SHORT).show()
                            loadFranchises() // Refresh the list after deactivation
                        } else {
                            val errorMessage = apiResponse?.message ?: "Unknown error"
                            Toast.makeText(this@FranchiseListActivity, "Failed to deactivate franchise: $errorMessage", Toast.LENGTH_LONG).show()
                            Log.e("FranchiseListActivity", "API returned status error on deactivation: ${apiResponse?.status}, Message: $errorMessage")
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            org.json.JSONObject(errorBody ?: "{}").optString("message", "No specific server message.")
                        } catch (e: Exception) {
                            "Error parsing error body."
                        }
                        val errorMessage = "API call failed. Code: ${response.code()} - $serverMessage"
                        Toast.makeText(this@FranchiseListActivity, errorMessage, Toast.LENGTH_LONG).show()
                        Log.e("FranchiseListActivity", "API call failed during deactivation: $errorMessage, Raw error: $errorBody")
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@FranchiseListActivity, "Network error during deactivation: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e("FranchiseListActivity", "Network error deactivating franchise: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@FranchiseListActivity, "An unexpected error occurred during deactivation: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e("FranchiseListActivity", "Unexpected error deactivating franchise: ${e.message}", e)
                }
            }
        }
    }

    private fun navigateToUpdateFranchise(frID: String, schID: String) {
        val intent = Intent(this, UpdateFranchiseActivity::class.java).apply {
            putExtra("frID", frID)
            putExtra("school_id", schID) // Pass school ID for theme color
        }
        updateFranchiseLauncher.launch(intent) // Launch for result
    }

    // Adapter for RecyclerView
    private inner class FranchiseAdapter(
        private var franchises: List<Franchise>,
        private val onDeleteClick: (String) -> Unit, // Lambda to handle delete click
        private val onUpdateClick: (Franchise) -> Unit // New lambda to handle update click
    ) : RecyclerView.Adapter<FranchiseAdapter.FranchiseViewHolder>() {

        inner class FranchiseViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            val tvFranchiseName: TextView = itemView.findViewById(R.id.tv_franchise_name)
            val tvFranchiseAddress: TextView = itemView.findViewById(R.id.tv_franchise_address)
            val tvFranchisePhone: TextView = itemView.findViewById(R.id.tv_franchise_phone)
            val tvFranchiseGmail: TextView = itemView.findViewById(R.id.tv_franchise_gmail)
            val tvFranchiseStatus: TextView = itemView.findViewById(R.id.tv_franchise_status)
            val btnUpdate: Button = itemView.findViewById(R.id.btn_update)
            val btnDelete: Button = itemView.findViewById(R.id.btn_delete)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FranchiseViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_franchise, parent, false)
            return FranchiseViewHolder(view)
        }

        override fun onBindViewHolder(holder: FranchiseViewHolder, position: Int) {
            val franchise = franchises[position]
            holder.tvFranchiseName.text = franchise.frName
            holder.tvFranchiseAddress.text = "Address: ${franchise.frAddress}"
            holder.tvFranchisePhone.text = "Phone: ${franchise.frPhone}"
            holder.tvFranchiseGmail.text = "Gmail: ${franchise.frGmail}"
            holder.tvFranchiseStatus.text = "Status: ${franchise.frStatus}"

            if (franchise.frStatus == "Active") {
                holder.tvFranchiseStatus.setTextColor(ContextCompat.getColor(holder.itemView.context, android.R.color.holo_green_dark))
            } else {
                holder.tvFranchiseStatus.setTextColor(ContextCompat.getColor(holder.itemView.context, android.R.color.holo_red_dark))
            }

            holder.btnUpdate.setOnClickListener {
                onUpdateClick(franchise) // Pass the entire franchise object or just its ID and schID
            }

            holder.btnDelete.setOnClickListener {
                onDeleteClick(franchise.frID) // Trigger the lambda in the activity
            }
        }

        override fun getItemCount(): Int = franchises.size

        fun updateData(newFranchises: List<Franchise>) {
            franchises = newFranchises
            notifyDataSetChanged()
        }
    }
}