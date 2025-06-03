package com.example.communicationbook

import android.os.Bundle
import android.widget.Button
import android.widget.ImageView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.example.communicationbook.network.AdminPasswordChangeRequest
import com.example.communicationbook.network.ApiService
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException

class ChangePasswordByAdminActivity : AppCompatActivity() {

    private lateinit var ivBack: ImageView
    private lateinit var etCurrentPassword: TextInputEditText
    private lateinit var etNewPassword: TextInputEditText
    private lateinit var etConfirmNewPassword: TextInputEditText
    private lateinit var btnSavePassword: Button

    private val apiService = ApiService.create()
    private var adminId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_change_password_by_admin)

        // Initialize UI elements
        ivBack = findViewById(R.id.iv_back)
        etCurrentPassword = findViewById(R.id.et_current_password)
        etNewPassword = findViewById(R.id.et_new_password)
        etConfirmNewPassword = findViewById(R.id.et_confirm_new_password)
        btnSavePassword = findViewById(R.id.btn_save_password)

        // Get admin ID from intent
        adminId = intent.getStringExtra("admin_id")

        if (adminId.isNullOrEmpty()) {
            Toast.makeText(this, "Admin ID not found. Cannot change password.", Toast.LENGTH_SHORT).show()
            finish()
            return
        }

        // Set up back button
        ivBack.setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }

        // Set up save password button
        btnSavePassword.setOnClickListener {
            changePassword()
        }
    }

    private fun changePassword() {
        val currentPassword = etCurrentPassword.text.toString().trim()
        val newPassword = etNewPassword.text.toString().trim()
        val confirmNewPassword = etConfirmNewPassword.text.toString().trim()

        // --- Input Validation ---
        if (currentPassword.isEmpty() || newPassword.isEmpty() || confirmNewPassword.isEmpty()) {
            Toast.makeText(this, "Please fill all fields.", Toast.LENGTH_SHORT).show()
            return
        }

        if (newPassword != confirmNewPassword) {
            Toast.makeText(this, "New passwords do not match.", Toast.LENGTH_SHORT).show()
            etConfirmNewPassword.error = "Passwords do not match"
            return
        }

        if (newPassword.length < 6) { // Example: Minimum password length
            Toast.makeText(this, "New password must be at least 6 characters long.", Toast.LENGTH_SHORT).show()
            etNewPassword.error = "Minimum 6 characters"
            return
        }

        // Prevent current and new passwords from being the same
        if (currentPassword == newPassword) {
            Toast.makeText(this, "New password cannot be the same as current password.", Toast.LENGTH_SHORT).show()
            return
        }
        // --- End Input Validation ---

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val request = AdminPasswordChangeRequest(
                    adminId = adminId!!,
                    currentPassword = currentPassword,
                    newPassword = newPassword
                )
                // *** CHANGE: Call the new API service method ***
                val response = apiService.changePasswordForAdmin(request)

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse != null && apiResponse.status == "success") {
                            Toast.makeText(this@ChangePasswordByAdminActivity, apiResponse.message, Toast.LENGTH_LONG).show()
                            // Clear fields and finish the activity
                            etCurrentPassword.text?.clear()
                            etNewPassword.text?.clear()
                            etConfirmNewPassword.text?.clear()
                            finish()
                        } else {
                            val message = apiResponse?.message ?: "Unknown error"
                            Toast.makeText(this@ChangePasswordByAdminActivity, "Password change failed: $message", Toast.LENGTH_LONG).show()
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "No specific server message.")
                        } catch (e: Exception) {
                            "Error parsing error body."
                        }
                        Toast.makeText(this@ChangePasswordByAdminActivity, "API call failed. Code: ${response.code()} - $serverMessage", Toast.LENGTH_LONG).show()
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@ChangePasswordByAdminActivity, "Network error: Cannot connect to server. ${e.message}", Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@ChangePasswordByAdminActivity, "An unexpected error occurred: ${e.message}", Toast.LENGTH_LONG).show()
                }
            }
        }
    }
}