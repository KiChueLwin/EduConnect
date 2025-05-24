package com.example.communicationbook

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.communicationbook.databinding.ActivityLoginBinding // Ensure this import is correct
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import okhttp3.*
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.IOException

class LoginActivity : AppCompatActivity() {

    private lateinit var binding: ActivityLoginBinding
    // IMPORTANT: Use your exact API URL, including the port if specified
    private val API_URL = "http://10.0.2.2:8080/CommunicationBookAPI/madmin_login.php"

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Initialize ViewBinding (ensure you have ViewBinding enabled in build.gradle)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnLogin.setOnClickListener {
            val email = binding.txtEmail.text.toString().trim()
            val password = binding.txtPassword.text.toString().trim()

            if (email.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Please enter email and password", Toast.LENGTH_SHORT).show()
            } else {
                attemptLogin(email, password)
            }
        }
    }

    private fun attemptLogin(email: String, password: String) {
        val client = OkHttpClient()

        val json = JSONObject()
        json.put("email", email)
        json.put("password", password)

        val requestBody = json.toString().toRequestBody("application/json; charset=utf-8".toMediaTypeOrNull())

        val request = Request.Builder()
            .url(API_URL)
            .post(requestBody)
            .build()

        // Execute network request on a background thread using Coroutines
        GlobalScope.launch(Dispatchers.IO) {
            try {
                val response = client.newCall(request).execute()
                val responseBody = response.body?.string()

                // Switch back to Main thread for UI updates
                launch(Dispatchers.Main) {
                    if (response.isSuccessful && responseBody != null) {
                        try {
                            val jsonResponse = JSONObject(responseBody)
                            val success = jsonResponse.getBoolean("success")
                            val message = jsonResponse.getString("message")

                            if (success) {
                                // Login successful message
                                Toast.makeText(this@LoginActivity, message, Toast.LENGTH_LONG).show()
                                // TODO: Navigate to next activity (e.g., Dashboard)
                                 val intent = Intent(this@LoginActivity, SchoolListActivity::class.java)
                                 startActivity(intent)
                                // finish()
                            } else {
                                // Login failed message
                                Toast.makeText(this@LoginActivity, message, Toast.LENGTH_LONG).show()
                            }
                        } catch (jsonException: Exception) {
                            Toast.makeText(this@LoginActivity, "Failed to parse server response: ${jsonException.message}", Toast.LENGTH_LONG).show()
                            jsonException.printStackTrace()
                        }
                    } else {
                        Toast.makeText(this@LoginActivity, "Server returned an error: ${response.code} - ${response.message}", Toast.LENGTH_LONG).show()
                        // Optional: Log the full response body for debugging server errors
                        // Log.e("LoginActivity", "Error Body: $responseBody")
                    }
                }
            } catch (e: IOException) {
                // Handle network connectivity issues
                launch(Dispatchers.Main) {
                    Toast.makeText(this@LoginActivity, "Network error: Cannot connect to server. Check URL and server status.", Toast.LENGTH_LONG).show()
                    e.printStackTrace() // Print stack trace for debugging
                }
            }
        }
    }
}