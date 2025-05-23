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
    private val schoolsList = mutableListOf<School>() // The actual data list
    private val apiService: ApiService by lazy {
        ApiService.create()
    }

    private var searchJob: Job? = null // To manage debounce for search

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivitySchoolListBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupRecyclerView()
        setupListeners()
        fetchSchools() // Initial fetch of all schools
    }

    private fun setupRecyclerView() {
        schoolAdapter = SchoolAdapter(schoolsList)
        binding.recyclerViewSchools.apply {
            layoutManager = LinearLayoutManager(this@SchoolListActivity)
            adapter = schoolAdapter
        }


    }

    private fun setupListeners() {
        // Floating Action Button for Add School
        binding.btnAddSchoolFloating.setOnClickListener {
            val intent = Intent(this, AddSchoolActivity::class.java)
            startActivity(intent)
        }

        // Search box functionality
        binding.txtSearchSchool.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                // Cancel any previous search job to debounce
                searchJob?.cancel()
                searchJob = lifecycleScope.launch {
                    delay(500) // Debounce delay: wait 500ms after user stops typing
                    fetchSchools(s.toString()) // Trigger search with current text
                }
            }
            override fun afterTextChanged(s: Editable?) {}
        })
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
                                // No schools found (either initially or after search)
                                binding.recyclerViewSchools.visibility = View.GONE
                                binding.tvNoSchoolsMessage.visibility = View.VISIBLE
                                binding.tvNoSchoolsMessage.text = if (searchQuery.isNullOrEmpty()) {
                                    "No schools created yet." // Message when no schools at all
                                } else {
                                    "No schools matching \"$searchQuery\" found." // Message for search
                                }
                                schoolAdapter.updateSchools(emptyList()) // Clear adapter
                            }
                        } else {
                            // API returned success code but with an error message from PHP
                            Toast.makeText(this@SchoolListActivity, "API Error: ${schoolListResponse?.message ?: "Unknown API error"}", Toast.LENGTH_LONG).show()
                            binding.tvNoSchoolsMessage.visibility = View.VISIBLE
                            binding.tvNoSchoolsMessage.text = "Error loading schools: ${schoolListResponse?.message}"
                            schoolAdapter.updateSchools(emptyList())
                        }
                    } else {
                        // HTTP error (e.g., 404, 500, etc.)
                        val errorBody = response.errorBody()?.string()
                        Toast.makeText(this@SchoolListActivity, "Network Error (${response.code()}): $errorBody", Toast.LENGTH_LONG).show()
                        binding.tvNoSchoolsMessage.visibility = View.VISIBLE
                        binding.tvNoSchoolsMessage.text = "Network error: ${response.code()}"
                        schoolAdapter.updateSchools(emptyList())
                    }
                }
            } catch (e: IOException) {
                // Handle network connectivity issues (no internet, server unreachable)
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@SchoolListActivity, "Network connection error: ${e.message}", Toast.LENGTH_LONG).show()
                    binding.tvNoSchoolsMessage.visibility = View.VISIBLE
                    binding.tvNoSchoolsMessage.text = "Connection error. Please check your internet."
                    schoolAdapter.updateSchools(emptyList())
                }
            } catch (e: Exception) {
                // Catch any other unexpected errors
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
        // Refresh the list when returning to this activity (e.g., after adding a new school)
        fetchSchools()
    }
}