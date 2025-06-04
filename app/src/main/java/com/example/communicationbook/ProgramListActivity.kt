package com.example.communicationbook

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
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.communicationbook.network.ApiService
import com.example.communicationbook.network.Program
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

class ProgramListActivity : AppCompatActivity() {

    private lateinit var recyclerView: RecyclerView
    private lateinit var progressBar: ProgressBar
    private lateinit var tvEmptyList: TextView
    private lateinit var ivBack: ImageView
    private lateinit var tvToolbarTitle: TextView
    private lateinit var toolbarContentLayout: ConstraintLayout

    private lateinit var programAdapter: ProgramAdapter
    private val apiService = ApiService.create()
    private var schoolId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_program_list)

        schoolId = intent.getStringExtra("school_id")

        if (schoolId == null) {
            Toast.makeText(this, "School ID not provided. Cannot load programs.", Toast.LENGTH_LONG).show()
            Log.e("ProgramListActivity", "School ID is null. Finishing activity.")
            finish()
            return
        }

        Log.d("ProgramListActivity", "Received School ID: $schoolId")

        // Initialize UI elements
        recyclerView = findViewById(R.id.rv_program_list)
        progressBar = findViewById(R.id.progress_bar)
        tvEmptyList = findViewById(R.id.tv_empty_list)
        ivBack = findViewById(R.id.iv_back)
        tvToolbarTitle = findViewById(R.id.tv_title_toolbar)
        toolbarContentLayout = findViewById(R.id.toolbar_content_layout)

        tvToolbarTitle.text = "Program List"

        recyclerView.layoutManager = LinearLayoutManager(this)
        programAdapter = ProgramAdapter(
            emptyList(),
            onDeleteClick = { programId ->
                // For now, just show a toast for delete
                Toast.makeText(this, "Delete Program ID: $programId (Not implemented)", Toast.LENGTH_SHORT).show()
                // In a real app, you would call showDeleteConfirmationDialog(programId) and then delete the program
            },
            onUpdateClick = { program ->
                // For now, just show a toast for update
                Toast.makeText(this, "Update Program: ${program.pgName} (Not implemented)", Toast.LENGTH_SHORT).show()
                // In a real app, you would navigate to an UpdateProgramActivity
            }
        )
        recyclerView.adapter = programAdapter

        ivBack.setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }

        loadPrograms()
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
                                        Log.e("ProgramListActivity", "Invalid theme color hex: $themeColorHex", e)
                                        toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@ProgramListActivity, R.color.defaultSchoolColor))
                                    }
                                } else {
                                    Log.d("ProgramListActivity", "Theme color is null or empty for school ID: $id")
                                    toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@ProgramListActivity, R.color.defaultSchoolColor))
                                }
                            } else {
                                Log.e("ProgramListActivity", "Failed to get school details: ${schoolDetailsResponse?.message}")
                                toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@ProgramListActivity, R.color.defaultSchoolColor))
                            }
                        } else {
                            Log.e("ProgramListActivity", "API call for school details failed: ${response.code()}")
                            toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@ProgramListActivity, R.color.defaultSchoolColor))
                        }
                    }
                } catch (e: IOException) {
                    Log.e("ProgramListActivity", "Network error fetching school theme color: ${e.message}")
                    withContext(Dispatchers.Main) {
                        toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@ProgramListActivity, R.color.defaultSchoolColor))
                    }
                } catch (e: Exception) {
                    Log.e("ProgramListActivity", "Error fetching school theme color: ${e.message}")
                    withContext(Dispatchers.Main) {
                        toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@ProgramListActivity, R.color.defaultSchoolColor))
                    }
                }
            }
        }
    }

    private fun loadPrograms() {
        schoolId?.let { schID ->
            progressBar.visibility = View.VISIBLE
            tvEmptyList.visibility = View.GONE
            recyclerView.visibility = View.GONE

            GlobalScope.launch(Dispatchers.IO) {
                try {
                    // NEW: Call the new API endpoint to get programs by school ID
                    val response = apiService.getProgramsBySchoolId(schID)

                    withContext(Dispatchers.Main) {
                        progressBar.visibility = View.GONE
                        if (response.isSuccessful) {
                            val apiResponse = response.body()
                            if (apiResponse != null && apiResponse.status == "success" && !apiResponse.programs.isNullOrEmpty()) {
                                programAdapter.updateData(apiResponse.programs)
                                recyclerView.visibility = View.VISIBLE
                                tvEmptyList.visibility = View.GONE
                                Log.d("ProgramListActivity", "Programs loaded successfully: ${apiResponse.programs.size} items")
                            } else {
                                tvEmptyList.visibility = View.VISIBLE
                                tvEmptyList.text = apiResponse?.message ?: "No programs found for this school."
                                Log.d("ProgramListActivity", "No programs found or API message: ${apiResponse?.message}")
                            }
                        } else {
                            val errorBody = response.errorBody()?.string()
                            val errorMessage = "Failed to load programs. Code: ${response.code()} - $errorBody"
                            Toast.makeText(this@ProgramListActivity, errorMessage, Toast.LENGTH_LONG).show()
                            tvEmptyList.visibility = View.VISIBLE
                            tvEmptyList.text = "Error loading programs: ${response.code()}"
                            Log.e("ProgramListActivity", "API call failed: $errorMessage")
                        }
                    }
                } catch (e: IOException) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@ProgramListActivity, "Network error: ${e.message}", Toast.LENGTH_LONG).show()
                        tvEmptyList.visibility = View.VISIBLE
                        tvEmptyList.text = "Network error: ${e.message}"
                        Log.e("ProgramListActivity", "Network error fetching programs: ${e.message}", e)
                    }
                } catch (e: Exception) {
                    withContext(Dispatchers.Main) {
                        Toast.makeText(this@ProgramListActivity, "An unexpected error occurred: ${e.message}", Toast.LENGTH_LONG).show()
                        tvEmptyList.visibility = View.VISIBLE
                        tvEmptyList.text = "Error: ${e.message}"
                        Log.e("ProgramListActivity", "Unexpected error fetching programs: ${e.message}", e)
                    }
                }
            }
        }
    }

    // Adapter for RecyclerView
    private inner class ProgramAdapter(
        private var programs: List<Program>,
        private val onDeleteClick: (String) -> Unit, // Lambda to handle delete click
        private val onUpdateClick: (Program) -> Unit // Lambda to handle update click
    ) : RecyclerView.Adapter<ProgramAdapter.ProgramViewHolder>() {

        inner class ProgramViewHolder(itemView: View) : RecyclerView.ViewHolder(itemView) {
            val tvProgramName: TextView = itemView.findViewById(R.id.tv_program_name)
            val tvProgramStatus: TextView = itemView.findViewById(R.id.tv_program_status)
            val btnUpdate: Button = itemView.findViewById(R.id.btn_update)
            val btnDelete: Button = itemView.findViewById(R.id.btn_delete)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ProgramViewHolder {
            val view = LayoutInflater.from(parent.context).inflate(R.layout.item_program, parent, false)
            return ProgramViewHolder(view)
        }

        override fun onBindViewHolder(holder: ProgramViewHolder, position: Int) {
            val program = programs[position]
            holder.tvProgramName.text = program.pgName
            holder.tvProgramStatus.text = "Status: ${program.pgStatus}"

            if (program.pgStatus == "Active") {
                holder.tvProgramStatus.setTextColor(ContextCompat.getColor(holder.itemView.context, android.R.color.holo_green_dark))
            } else {
                holder.tvProgramStatus.setTextColor(ContextCompat.getColor(holder.itemView.context, android.R.color.holo_red_dark))
            }

            holder.btnUpdate.setOnClickListener {
                onUpdateClick(program)
            }

            holder.btnDelete.setOnClickListener {
                onDeleteClick(program.pgID)
            }
        }

        override fun getItemCount(): Int = programs.size

        fun updateData(newPrograms: List<Program>) {
            programs = newPrograms
            notifyDataSetChanged()
        }
    }
}