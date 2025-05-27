package com.example.communicationbook

import android.content.Intent // Import Intent
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.communicationbook.databinding.ActivityChangeMainAdminPasswordBinding
import com.example.communicationbook.network.ApiService
import com.example.communicationbook.network.MainAdminPasswordChangeRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.IOException

class ChangeMainAdminPasswordActivity : AppCompatActivity() {

    private lateinit var binding: ActivityChangeMainAdminPasswordBinding
    private val apiService = ApiService.create()
    private var mainAdminId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityChangeMainAdminPasswordBinding.inflate(layoutInflater)
        setContentView(binding.root)

        mainAdminId = intent.getStringExtra("MAIN_ADMIN_ID")
        if (mainAdminId.isNullOrEmpty()) {
            Toast.makeText(this, "Main Admin ID not provided.", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        setupListeners()
    }

    private fun setupListeners() {
        binding.iconBackChangeMainAdminPassword.setOnClickListener {
            onBackPressedDispatcher.onBackPressed() // Go back
        }

        binding.btnChangeMainAdminPassword.setOnClickListener {
            changeMainAdminPassword()
        }
    }

    private fun changeMainAdminPassword() {
        val currentPassword = binding.txtCurrentMainAdminPassword.text.toString().trim()
        val newPassword = binding.txtNewMainAdminPassword.text.toString().trim()
        val confirmNewPassword = binding.txtConfirmNewMainAdminPassword.text.toString().trim()

        if (currentPassword.isEmpty() || newPassword.isEmpty() || confirmNewPassword.isEmpty()) {
            Toast.makeText(this, "All fields are required.", Toast.LENGTH_SHORT).show()
            return
        }

        if (newPassword != confirmNewPassword) {
            Toast.makeText(this, "New passwords do not match.", Toast.LENGTH_SHORT).show()
            return
        }

        binding.progressBarChangeMainAdminPassword.visibility = View.VISIBLE
        binding.btnChangeMainAdminPassword.isEnabled = false

        lifecycleScope.launch {
            try {
                val request = MainAdminPasswordChangeRequest(
                    madminID = mainAdminId!!,
                    currentPassword = currentPassword,
                    newPassword = newPassword
                )

                val response = withContext(Dispatchers.IO) {
                    apiService.changeMainAdminPassword(request)
                }

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse?.status == "success") {
                            Toast.makeText(this@ChangeMainAdminPasswordActivity, apiResponse.message, Toast.LENGTH_LONG).show()


                            val intent = Intent(this@ChangeMainAdminPasswordActivity, LoginActivity::class.java) // Assuming LoginActivity is your login page
                            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
                            startActivity(intent)
                            finish()


                        } else {
                            val errorMessage = apiResponse?.message ?: "Password change failed."
                            Toast.makeText(this@ChangeMainAdminPasswordActivity, errorMessage, Toast.LENGTH_LONG).show()
                            Log.e("ChangeMainAdminPass", "API Error: $errorMessage")
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        Log.e("ChangeMainAdminPass", "HTTP Error: ${response.code()} - $errorBody")
                        Toast.makeText(this@ChangeMainAdminPasswordActivity, "Network Error (${response.code()}): $errorBody", Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: Exception) {
                Log.e("ChangeMainAdminPass", "Network/API Error changing main admin password: ${e.message}", e)
                Toast.makeText(this@ChangeMainAdminPasswordActivity, "Network error: ${e.message}", Toast.LENGTH_LONG).show()
            } finally {
                binding.progressBarChangeMainAdminPassword.visibility = View.GONE
                binding.btnChangeMainAdminPassword.isEnabled = true
            }
        }
    }
}