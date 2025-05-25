package com.example.communicationbook

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.communicationbook.databinding.ActivityMainAdminDetailsBinding
import com.example.communicationbook.network.ApiService
import com.example.communicationbook.network.MainAdmin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

class MainAdminDetailsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainAdminDetailsBinding
    private val apiService = ApiService.create() // Assuming ApiService is already configured
    private var mainAdminId: String = "MA0001" // Default or retrieved Main Admin ID

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainAdminDetailsBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Retrieve mainAdminId from intent if passed, otherwise use default
        mainAdminId = intent.getStringExtra("MAIN_ADMIN_ID") ?: "MA0001"
        Log.d("MainAdminDetails", "Received Main Admin ID: $mainAdminId")

        setupListeners()
        fetchMainAdminDetails()
    }

    private fun setupListeners() {
        binding.iconBackMainAdmin.setOnClickListener {
            onBackPressedDispatcher.onBackPressed() // Go back
        }

        binding.btnUpdateMainAdmin.setOnClickListener {
            // TODO: Implement navigation to Update Main Admin page
            Toast.makeText(this, "Update Main Admin Clicked", Toast.LENGTH_SHORT).show()
        }

        binding.btnChangeMainAdminPassword.setOnClickListener {
            // TODO: Implement navigation to Change Main Admin Password page
            //val intent = Intent(this, ChangeMainAdminPasswordActivity::class.java)
            //intent.putExtra("MAIN_ADMIN_ID", mainAdminId) // Pass the ID
            //startActivity(intent)
            Toast.makeText(this, "Change Password Main Admin Clicked", Toast.LENGTH_SHORT).show()
        }
    }

    private fun fetchMainAdminDetails() {
        binding.progressBarMainAdminDetails.visibility = View.VISIBLE
        binding.layoutMainAdminInfo.visibility = View.GONE
        binding.layoutMainAdminButtons.visibility = View.GONE

        lifecycleScope.launch {
            try {
                val response = withContext(Dispatchers.IO) {
                    apiService.getMainAdminDetails(mainAdminId)
                }

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse != null && apiResponse.status == "success") {
                            val mainAdmin = apiResponse.mainAdmin
                            if (mainAdmin != null) {
                                displayMainAdminDetails(mainAdmin)
                                binding.layoutMainAdminInfo.visibility = View.VISIBLE
                                binding.layoutMainAdminButtons.visibility = View.VISIBLE
                            } else {
                                Toast.makeText(this@MainAdminDetailsActivity, "Main Admin details not found.", Toast.LENGTH_LONG).show()
                                Log.e("MainAdminDetails", "Main Admin object is null in response.")
                            }
                        } else {
                            val errorMessage = apiResponse?.message ?: "Unknown error"
                            Toast.makeText(this@MainAdminDetailsActivity, "API Error: $errorMessage", Toast.LENGTH_LONG).show()
                            Log.e("MainAdminDetails", "API Error: $errorMessage")
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val errorMessage = "HTTP Error: ${response.code()} - $errorBody"
                        Toast.makeText(this@MainAdminDetailsActivity, errorMessage, Toast.LENGTH_LONG).show()
                        Log.e("MainAdminDetails", errorMessage)
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@MainAdminDetailsActivity, "Network connection error: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e("MainAdminDetails", "Network error: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@MainAdminDetailsActivity, "An unexpected error occurred: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e("MainAdminDetails", "Unexpected error: ${e.message}", e)
                }
            } finally {
                withContext(Dispatchers.Main) {
                    binding.progressBarMainAdminDetails.visibility = View.GONE
                }
            }
        }
    }

    private fun displayMainAdminDetails(mainAdmin: MainAdmin) {
        binding.tvMainAdminId.text = "ID: ${mainAdmin.madminID}"
        binding.tvMainAdminName.text = "Name: ${mainAdmin.madminName}"
        binding.tvMainAdminGmail.text = "Gmail: ${mainAdmin.madminGmail}"
        // Note: We are not displaying the password directly for security reasons.
    }
}