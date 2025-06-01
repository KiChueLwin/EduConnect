package com.example.communicationbook

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.communicationbook.databinding.ActivityLoginBinding
import com.example.communicationbook.network.AdminLoginResponse
import com.example.communicationbook.network.ApiService
import com.example.communicationbook.network.MainAdminLoginResponse
import com.example.communicationbook.network.LoginRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import retrofit2.Response
import android.util.Log

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    private val apiService = ApiService.create()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnLogin.setOnClickListener {
            val email = binding.txtEmail.text.toString().trim()
            val password = binding.txtPassword.text.toString().trim()

            if (email.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Please enter email and password", Toast.LENGTH_SHORT).show()
                Log.e("LoginActivity", "Email or password empty.")
            } else {
                Log.d("LoginActivity", "Attempting login for email: $email")
                attemptLogin(email, password)
            }
        }
    }

    private fun attemptLogin(email: String, password: String) {
        GlobalScope.launch(Dispatchers.IO) {
            try {
                val loginRequest = LoginRequest(email, password)

                // --- Attempt Main Admin Login First ---
                Log.d("LoginActivity", "Calling mainAdminLogin API...")
                val mainAdminResponse: Response<MainAdminLoginResponse> = apiService.mainAdminLogin(loginRequest)
                Log.d("LoginActivity", "mainAdminLogin response received: ${mainAdminResponse.code()}")

                if (mainAdminResponse.isSuccessful) {
                    val mainAdminBody = mainAdminResponse.body()
                    if (mainAdminBody != null && mainAdminBody.success) {
                        Log.d("LoginActivity", "Main Admin Login Successful. Message: ${mainAdminBody.message}")
                        withContext(Dispatchers.Main) {
                            Toast.makeText(this@LoginActivity, mainAdminBody.message, Toast.LENGTH_LONG).show()
                            val intent = Intent(this@LoginActivity, SchoolListActivity::class.java).apply {
                                putExtra("user_id", mainAdminBody.userId)
                                putExtra("email", mainAdminBody.email)
                                putExtra("user_role", "main_admin")
                            }
                            startActivity(intent)
                            finish()
                        }
                        return@launch
                    } else {
                        val errorBodyString = mainAdminResponse.errorBody()?.string()
                        Log.e("LoginActivity", "Main Admin Login Failed: success=${mainAdminBody?.success} or body is null. Message: ${mainAdminBody?.message}. Error body: ${errorBodyString ?: "N/A"}")
                        errorBodyString?.let {
                            try {
                                val jsonError = JSONObject(it)
                                val serverMessage = jsonError.optString("message", "No specific error message from server.")
                                withContext(Dispatchers.Main) {
                                    if (serverMessage != "No specific error message from server.") {
                                        Toast.makeText(this@LoginActivity, "Main Admin Error: $serverMessage", Toast.LENGTH_LONG).show()
                                    }
                                }
                            } catch (jsonE: Exception) {
                                Log.e("LoginActivity", "Failed to parse main admin error body as JSON: ${jsonE.message}")
                            }
                        }
                    }
                } else {
                    val errorBodyString = mainAdminResponse.errorBody()?.string()
                    Log.e("LoginActivity", "Main Admin Login API call not successful. Code: ${mainAdminResponse.code()}. Error body: ${errorBodyString ?: "N/A"}")
                    errorBodyString?.let {
                        try {
                            val jsonError = JSONObject(it)
                            val serverMessage = jsonError.optString("message", "Server error.")
                            withContext(Dispatchers.Main) {
                                Toast.makeText(this@LoginActivity, "Main Admin Server Error (${mainAdminResponse.code()}): $serverMessage", Toast.LENGTH_LONG).show()
                            }
                        } catch (jsonE: Exception) {
                            Log.e("LoginActivity", "Failed to parse main admin error body as JSON: ${jsonE.message}")
                        }
                    }
                }

                Log.d("LoginActivity", "Main Admin Login failed, attempting Admin Login...")
                // --- If Main Admin Login Failed, Attempt Regular Admin Login ---
                val adminResponse: Response<AdminLoginResponse> = apiService.adminLogin(loginRequest)
                Log.d("LoginActivity", "Admin Login response received: ${adminResponse.code()}")

                if (adminResponse.isSuccessful) {
                    val adminBody = adminResponse.body()
                    if (adminBody != null && adminBody.success) {
                        Log.d("LoginActivity", "Admin Login Successful. Message: ${adminBody.message}")
                        withContext(Dispatchers.Main) {
                            Toast.makeText(this@LoginActivity, adminBody.message, Toast.LENGTH_LONG).show()
                            val intent = Intent(this@LoginActivity, AdminDashboardActivity::class.java).apply {
                                adminBody.adminInfo?.let { adminInfo ->
                                    putExtra("admin_id", adminInfo.adminId)
                                    putExtra("email", adminInfo.email)
                                    putExtra("name", adminInfo.name)
                                    putExtra("school_id", adminInfo.schoolId)
                                    putExtra("user_role", "admin")
                                }
                            }
                            startActivity(intent)
                            finish()
                        }
                        return@launch
                    } else {
                        val errorBodyString = adminResponse.errorBody()?.string()
                        Log.e("LoginActivity", "Admin Login Failed: success=${adminBody?.success} or body is null. Message: ${adminBody?.message}. Error body: ${errorBodyString ?: "N/A"}")
                        errorBodyString?.let {
                            try {
                                val jsonError = JSONObject(it)
                                val serverMessage = jsonError.optString("message", "No specific error message from server.")
                                withContext(Dispatchers.Main) {
                                    if (serverMessage != "No specific error message from server.") {
                                        Toast.makeText(this@LoginActivity, "Admin Error: $serverMessage", Toast.LENGTH_LONG).show()
                                    }
                                }
                            } catch (jsonE: Exception) {
                                Log.e("LoginActivity", "Failed to parse admin error body as JSON: ${jsonE.message}")
                            }
                        }
                    }
                } else {
                    val errorBodyString = adminResponse.errorBody()?.string()
                    Log.e("LoginActivity", "Admin Login API call not successful. Code: ${adminResponse.code()}. Error body: ${errorBodyString ?: "N/A"}")
                    errorBodyString?.let {
                        try {
                            val jsonError = JSONObject(it)
                            val serverMessage = jsonError.optString("message", "Server error.")
                            withContext(Dispatchers.Main) {
                                Toast.makeText(this@LoginActivity, "Admin Server Error (${adminResponse.code()}): $serverMessage", Toast.LENGTH_LONG).show()
                            }
                        } catch (jsonE: Exception) {
                            Log.e("LoginActivity", "Failed to parse admin error body as JSON: ${jsonE.message}")
                        }
                    }
                }

                withContext(Dispatchers.Main) {
                    Toast.makeText(this@LoginActivity, "Login failed: Invalid credentials or account type.", Toast.LENGTH_LONG).show()
                    Log.e("LoginActivity", "Both main admin and admin login attempts failed.")
                }

            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@LoginActivity, "Network error: Cannot connect to server. Check URL and server status.", Toast.LENGTH_LONG).show()
                    Log.e("LoginActivity", "Network error during login: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@LoginActivity, "An unexpected error occurred: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e("LoginActivity", "Unexpected error during login: ${e.message}", e)
                }
            }
        }
    }
}