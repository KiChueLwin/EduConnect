package com.example.communicationbook

import android.content.Intent
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.communicationbook.adapter.SchoolAdapter
import com.example.communicationbook.databinding.ActivitySchoolListBinding
import com.example.communicationbook.network.ApiService
import com.example.communicationbook.network.School
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

class SchoolListActivity : AppCompatActivity() {

    private lateinit var binding: ActivitySchoolListBinding
    private lateinit var schoolAdapter: SchoolAdapter
    private val schoolsList = mutableListOf<School>()
    private val apiService: ApiService by lazy {
        ApiService.create()
    }

    private var searchJob: Job? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySchoolListBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupRecyclerView()
        setupListeners()
        fetchSchools() // Initial fetch of all schools
    }

    private fun setupRecyclerView() {
        // --- CORRECTION HERE ---
        // The SchoolAdapter now handles clicks internally, so no lambda is needed in the constructor.
        schoolAdapter = SchoolAdapter(schoolsList) // Remove the { school -> ... } lambda
        // -----------------------

        binding.recyclerViewSchools.apply {
            layoutManager = LinearLayoutManager(this@SchoolListActivity)
            adapter = schoolAdapter
        }
    }

    private fun setupListeners() {
        binding.btnAddSchoolFloating.setOnClickListener {
            val intent = Intent(this, AddSchoolActivity::class.java)
            startActivity(intent)
        }

        binding.txtSearchSchool.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                searchJob?.cancel()
                searchJob = lifecycleScope.launch {
                    delay(500)
                    fetchSchools(s.toString())
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        // Add click listener for the profile icon
        binding.iconProfileSchoolList.setOnClickListener {
            val intent = Intent(this, MainAdminDetailsActivity::class.java)
            // TODO: Pass the main admin ID to the MainAdminDetailsActivity
            // Based on your database, the main admin ID is 'MA0001'
            intent.putExtra("MAIN_ADMIN_ID", "MA0001") // Pass the fixed ID
            startActivity(intent)
        }
    }

    private fun fetchSchools(searchQuery: String? = null) {
        lifecycleScope.launch {
            binding.progressBarSchoolList.visibility = View.VISIBLE
            binding.recyclerViewSchools.visibility = View.GONE
            binding.tvNoSchoolsMessage.visibility = View.GONE

            try {
                val response = withContext(Dispatchers.IO) {
                    apiService.getSchools(searchQuery)
                }

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val schoolListResponse = response.body()
                        if (schoolListResponse != null && schoolListResponse.status == "success") {
                            if (schoolListResponse.schools.isNotEmpty()) {
                                schoolAdapter.updateSchools(schoolListResponse.schools)
                                binding.recyclerViewSchools.visibility = View.VISIBLE
                                binding.tvNoSchoolsMessage.visibility = View.GONE
                            } else {
                                binding.recyclerViewSchools.visibility = View.GONE
                                binding.tvNoSchoolsMessage.visibility = View.VISIBLE
                                binding.tvNoSchoolsMessage.text = if (searchQuery.isNullOrEmpty()) {
                                    "No schools created yet."
                                } else {
                                    "No schools matching \"$searchQuery\" found."
                                }
                                schoolAdapter.updateSchools(emptyList())
                            }
                        } else {
                            Toast.makeText(this@SchoolListActivity, "API Error: ${schoolListResponse?.message ?: "Unknown API error"}", Toast.LENGTH_LONG).show()
                            binding.tvNoSchoolsMessage.visibility = View.VISIBLE
                            binding.tvNoSchoolsMessage.text = "Error loading schools: ${schoolListResponse?.message}"
                            schoolAdapter.updateSchools(emptyList())
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        Toast.makeText(this@SchoolListActivity, "Network Error (${response.code()}): $errorBody", Toast.LENGTH_LONG).show()
                        binding.tvNoSchoolsMessage.visibility = View.VISIBLE
                        binding.tvNoSchoolsMessage.text = "Network error: ${response.code()}"
                        schoolAdapter.updateSchools(emptyList())
                    }
                }
            } catch (e: IOException) { // This catch block was misplaced
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@SchoolListActivity, "Network connection error: ${e.message}", Toast.LENGTH_LONG).show()
                    binding.tvNoSchoolsMessage.visibility = View.VISIBLE
                    binding.tvNoSchoolsMessage.text = "Connection error. Please check your internet."
                    schoolAdapter.updateSchools(emptyList())
                }
            } catch (e: Exception) { // This catch block was misplaced
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@SchoolListActivity, "An unexpected error occurred: ${e.message}", Toast.LENGTH_LONG).show()
                    binding.tvNoSchoolsMessage.visibility = View.VISIBLE
                    binding.tvNoSchoolsMessage.text = "An unexpected error occurred."
                    schoolAdapter.updateSchools(emptyList())
                }
            } finally {
                withContext(Dispatchers.Main) {
                    binding.progressBarSchoolList.visibility = View.GONE
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        fetchSchools()
    }
}