// In file: app/src/main/java/com/example/communicationbook/ChangeAdminPasswordActivity.kt
package com.example.communicationbook

import android.app.Activity
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.communicationbook.databinding.ActivityChangeAdminPasswordBinding
import com.example.communicationbook.network.AdminPasswordChangeRequest
import com.example.communicationbook.network.ApiService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class ChangeAdminPasswordActivity : AppCompatActivity() {

    private lateinit var binding: ActivityChangeAdminPasswordBinding
    private val apiService = ApiService.create()
    private var adminId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityChangeAdminPasswordBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Get admin ID from the intent
        adminId = intent.getStringExtra("ADMIN_ID") ?: run {
            Toast.makeText(this, "Admin ID not provided.", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        binding.iconBackChangePassword.setOnClickListener {
            onBackPressedDispatcher.onBackPressed() // Go back
        }

        binding.btnBack.setOnClickListener {
            onBackPressedDispatcher.onBackPressed() // Go back
        }

        binding.btnChangePassword.setOnClickListener {
            changePassword()
        }
    }

    private fun changePassword() {
        val currentPassword = binding.txtCurrentPassword.text.toString().trim()
        val newPassword = binding.txtNewPassword.text.toString().trim()
        val confirmPassword = binding.txtConfirmPassword.text.toString().trim()

        // --- Input Validation ---
        if (currentPassword.isEmpty() || newPassword.isEmpty() || confirmPassword.isEmpty()) {
            Toast.makeText(this, "Please fill all password fields.", Toast.LENGTH_SHORT).show()
            return
        }

        // It's good practice to have some minimum password length for new passwords
        if (newPassword.length < 6) { // Example: Minimum 6 characters
            Toast.makeText(this, "New password must be at least 6 characters long.", Toast.LENGTH_SHORT).show()
            return
        }

        if (newPassword != confirmPassword) {
            Toast.makeText(this, "New password and confirm password do not match.", Toast.LENGTH_SHORT).show()
            return
        }

        if (newPassword == currentPassword) {
            Toast.makeText(this, "New password cannot be the same as the current password.", Toast.LENGTH_SHORT).show()
            return
        }

        binding.progressBarChangePassword.visibility = View.VISIBLE

        lifecycleScope.launch {
            try {
                val request = AdminPasswordChangeRequest(
                    adminId = adminId!!, // adminId is guaranteed non-null by now
                    currentPassword = currentPassword,
                    newPassword = newPassword
                )

                // --- NEW: Debugging Logs for Android side ---
                Log.d("ChangePassActivity", "Attempting to change password for Admin ID: ${adminId!!}")
                Log.d("ChangePassActivity", "Current Password (trimmed from input): '$currentPassword'")
                Log.d("ChangePassActivity", "Length of current password input: ${currentPassword.length}") // ADDED
                // Do NOT log the newPassword for security reasons in production
                // Log.d("ChangePassActivity", "New Password (trimmed from input): '$newPassword'")
                // --- End Debugging Logs ---

                val response = withContext(Dispatchers.IO) {
                    apiService.changeAdminPassword(request)
                }

                if (response.isSuccessful) {
                    val apiResponse = response.body()
                    if (apiResponse?.status == "success") {
                        Toast.makeText(this@ChangeAdminPasswordActivity, apiResponse.message, Toast.LENGTH_LONG).show()
                        setResult(Activity.RESULT_OK) // Indicate success
                        finish() // Close activity on success
                    } else {
                        val errorMessage = apiResponse?.message ?: "Password change failed."
                        Toast.makeText(this@ChangeAdminPasswordActivity, errorMessage, Toast.LENGTH_LONG).show()
                        Log.e("ChangePassActivity", "API Error: $errorMessage")
                    }
                } else {
                    val errorBody = response.errorBody()?.string()
                    Log.e("ChangePassActivity", "HTTP Error: ${response.code()} - $errorBody")
                    Toast.makeText(this@ChangeAdminPasswordActivity, "Error changing password: ${response.code()}", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                Log.e("ChangePassActivity", "Network/API Error changing password: ${e.message}", e)
                Toast.makeText(this@ChangeAdminPasswordActivity, "Network error: ${e.message}", Toast.LENGTH_LONG).show()
            } finally {
                binding.progressBarChangePassword.visibility = View.GONE
            }
        }
    }
}