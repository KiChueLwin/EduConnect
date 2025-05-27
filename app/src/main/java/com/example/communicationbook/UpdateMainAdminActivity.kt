package com.example.communicationbook

import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.communicationbook.databinding.ActivityUpdateMainAdminBinding
import com.example.communicationbook.network.ApiService
import com.example.communicationbook.network.MainAdmin
import com.example.communicationbook.network.MainAdminUpdateRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

class UpdateMainAdminActivity : AppCompatActivity() {

    private lateinit var binding: ActivityUpdateMainAdminBinding
    private val apiService = ApiService.create()
    private var mainAdminId: String? = null // To hold the ID passed from previous activity

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityUpdateMainAdminBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Get main admin ID from the intent
        mainAdminId = intent.getStringExtra("MAIN_ADMIN_ID")
        if (mainAdminId.isNullOrEmpty()) {
            Toast.makeText(this, "Main Admin ID not provided.", Toast.LENGTH_LONG).show()
            finish() // Close if no ID is passed
            return
        }

        setupListeners()
        fetchAndPopulateMainAdminDetails(mainAdminId!!) // Fetch details and populate fields
    }

    private fun setupListeners() {
        binding.iconBackUpdateMainAdmin.setOnClickListener {
            onBackPressedDispatcher.onBackPressed() // Go back
        }

        binding.btnSaveMainAdmin.setOnClickListener {
            updateMainAdminDetails()
        }
    }

    private fun fetchAndPopulateMainAdminDetails(id: String) {
        binding.progressBarUpdateMainAdmin.visibility = View.VISIBLE
        // Hide form fields while loading
        binding.tilMainAdminId.visibility = View.GONE
        binding.tilMainAdminName.visibility = View.GONE
        binding.tilMainAdminGmail.visibility = View.GONE
        binding.btnSaveMainAdmin.visibility = View.GONE

        lifecycleScope.launch {
            try {
                val response = withContext(Dispatchers.IO) {
                    apiService.getMainAdminDetails(id) // Reusing the fetch API
                }

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse != null && apiResponse.status == "success") {
                            val mainAdmin = apiResponse.mainAdmin
                            if (mainAdmin != null) {
                                binding.txtMainAdminId.setText(mainAdmin.madminID)
                                binding.txtMainAdminName.setText(mainAdmin.madminName)
                                binding.txtMainAdminGmail.setText(mainAdmin.madminGmail)

                                // Show form fields after populating
                                binding.tilMainAdminId.visibility = View.VISIBLE
                                binding.tilMainAdminName.visibility = View.VISIBLE
                                binding.tilMainAdminGmail.visibility = View.VISIBLE
                                binding.btnSaveMainAdmin.visibility = View.VISIBLE
                            } else {
                                Toast.makeText(this@UpdateMainAdminActivity, "Main Admin details not found.", Toast.LENGTH_LONG).show()
                                finish() // Close if details not found
                            }
                        } else {
                            val errorMessage = apiResponse?.message ?: "Unknown API error"
                            Toast.makeText(this@UpdateMainAdminActivity, "API Error: $errorMessage", Toast.LENGTH_LONG).show()
                            Log.e("UpdateMainAdmin", "API Error: $errorMessage")
                            finish()
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val errorMessage = "HTTP Error: ${response.code()} - $errorBody"
                        Toast.makeText(this@UpdateMainAdminActivity, errorMessage, Toast.LENGTH_LONG).show()
                        Log.e("UpdateMainAdmin", errorMessage)
                        finish()
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@UpdateMainAdminActivity, "Network connection error: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e("UpdateMainAdmin", "Network error: ${e.message}", e)
                    finish()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@UpdateMainAdminActivity, "An unexpected error occurred: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e("UpdateMainAdmin", "Unexpected error: ${e.message}", e)
                    finish()
                }
            } finally {
                withContext(Dispatchers.Main) {
                    binding.progressBarUpdateMainAdmin.visibility = View.GONE
                }
            }
        }
    }

    private fun updateMainAdminDetails() {
        val name = binding.txtMainAdminName.text.toString().trim()
        val gmail = binding.txtMainAdminGmail.text.toString().trim()

        if (name.isEmpty() || gmail.isEmpty()) {
            Toast.makeText(this, "Name and Gmail cannot be empty.", Toast.LENGTH_SHORT).show()
            return
        }

        binding.progressBarUpdateMainAdmin.visibility = View.VISIBLE
        binding.btnSaveMainAdmin.isEnabled = false // Disable button during update

        lifecycleScope.launch {
            try {
                // CORRECTED: Create MainAdminUpdateRequest object
                val request = MainAdminUpdateRequest(
                    madminID = mainAdminId!!, // Use the ID we got from the intent
                    madminName = name,
                    madminGmail = gmail
                )

                val response = withContext(Dispatchers.IO) {
                    apiService.updateMainAdmin(request) // Pass the request object
                }

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse?.status == "success") {
                            Toast.makeText(this@UpdateMainAdminActivity, apiResponse.message, Toast.LENGTH_LONG).show()
                            finish() // Close activity after successful update
                        } else {
                            val errorMessage = apiResponse?.message ?: "Update failed."
                            Toast.makeText(this@UpdateMainAdminActivity, errorMessage, Toast.LENGTH_LONG).show()
                            Log.e("UpdateMainAdmin", "API Error: $errorMessage")
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        Log.e("UpdateMainAdmin", "HTTP Error: ${response.code()} - $errorBody")
                        Toast.makeText(this@UpdateMainAdminActivity, "Network Error (${response.code()}): $errorBody", Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: Exception) {
                Log.e("UpdateMainAdmin", "Network/API Error updating main admin: ${e.message}", e)
                Toast.makeText(this@UpdateMainAdminActivity, "Network error: ${e.message}", Toast.LENGTH_LONG).show()
            } finally {
                binding.progressBarUpdateMainAdmin.visibility = View.GONE
                binding.btnSaveMainAdmin.isEnabled = true
            }
        }
    }
}