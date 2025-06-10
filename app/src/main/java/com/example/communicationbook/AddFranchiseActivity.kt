package com.example.communicationbook

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.example.communicationbook.network.ApiService
import com.example.communicationbook.network.FranchiseRequest // New data class
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException

class AddFranchiseActivity : AppCompatActivity() {

    private lateinit var etFranchiseName: TextInputEditText
    private lateinit var etFranchiseAddress: TextInputEditText
    private lateinit var etFranchisePhone: TextInputEditText
    private lateinit var etFranchiseGmail: TextInputEditText
    private lateinit var actFranchiseStatus: AutoCompleteTextView
    private lateinit var btnAddFranchise: Button
    private lateinit var btnViewFranchiseList: Button
    private lateinit var ivBack: ImageView
    private lateinit var tvToolbarTitle: TextView

    private val apiService = ApiService.create()
    private var adminId: String? = null
    private var schoolId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_franchise)

        // Retrieve adminId and schoolId from intent
        adminId = intent.getStringExtra("admin_id")
        schoolId = intent.getStringExtra("school_id")

        if (adminId == null || schoolId == null) {
            Toast.makeText(this, "Admin ID or School ID not provided. Cannot add franchise.", Toast.LENGTH_LONG).show()
            Log.e("AddFranchiseActivity", "Admin ID or School ID is null. Finishing activity.")
            finish()
            return
        }

        Log.d("AddFranchiseActivity", "Received Admin ID: $adminId, School ID: $schoolId")

        // Initialize UI elements
        ivBack = findViewById(R.id.iv_back)
        tvToolbarTitle = findViewById(R.id.tv_title_toolbar)
        etFranchiseName = findViewById(R.id.et_franchise_name)
        etFranchiseAddress = findViewById(R.id.et_franchise_address)
        etFranchisePhone = findViewById(R.id.et_franchise_phone)
        etFranchiseGmail = findViewById(R.id.et_franchise_gmail)
        actFranchiseStatus = findViewById(R.id.act_franchise_status)
        btnAddFranchise = findViewById(R.id.btn_add_franchise)
        btnViewFranchiseList = findViewById(R.id.btn_view_franchise_list)

        tvToolbarTitle.text = "Add New Franchise"

        // Set up status dropdown
        val statusOptions = arrayOf("Active", "Inactive")
        val adapter = ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, statusOptions)
        actFranchiseStatus.setAdapter(adapter)

        ivBack.setOnClickListener {
            // This goes back to the previous activity on the stack, which might be AdminDashboardActivity
            onBackPressedDispatcher.onBackPressed()
        }

        btnAddFranchise.setOnClickListener {
            addFranchise()
        }

        btnViewFranchiseList.setOnClickListener {
            // Navigate to FranchiseListActivity
            val intent = Intent(this, FranchiseListActivity::class.java).apply {
                putExtra("admin_id", adminId)
                putExtra("school_id", schoolId)
            }
            startActivity(intent)
        }
    }

    private fun addFranchise() {
        val frName = etFranchiseName.text.toString().trim()
        val frAddress = etFranchiseAddress.text.toString().trim()
        val frPhone = etFranchisePhone.text.toString().trim()
        val frGmail = etFranchiseGmail.text.toString().trim()
        val frStatus = actFranchiseStatus.text.toString().trim()

        if (frName.isEmpty() || frAddress.isEmpty() || frPhone.isEmpty() || frGmail.isEmpty() || frStatus.isEmpty()) {
            Toast.makeText(this, "Please fill all fields.", Toast.LENGTH_SHORT).show()
            return
        }

        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(frGmail).matches()) {
            Toast.makeText(this, "Please enter a valid Gmail address.", Toast.LENGTH_SHORT).show()
            return
        }

        val schID = schoolId!!
        val adminID = adminId!!

        GlobalScope.launch(Dispatchers.IO) {
            try {
                val request = FranchiseRequest(frName, frAddress, frPhone, frGmail, frStatus, schID, adminID)
                Log.d("AddFranchiseActivity", "Sending franchise request: $request")
                val response = apiService.addFranchise(request)

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse != null && apiResponse.status == "success") {
                            Toast.makeText(this@AddFranchiseActivity, apiResponse.message, Toast.LENGTH_LONG).show()
                            Log.d("AddFranchiseActivity", "Franchise added successfully: ${apiResponse.message}")

                            // --- ADD THIS NAVIGATION LOGIC HERE ---
                            // 1. Finish the current AddFranchiseActivity
                            finish()
                            // 2. Start AdminDashboardActivity
                            val intent = Intent(this@AddFranchiseActivity, AdminDashboardActivity::class.java).apply {
                                // Optionally, pass back any data to the dashboard if needed
                                // e.g., putExtra("franchise_added", true)
                                // If AdminDashboardActivity needs admin_id/school_id, pass them back
                                putExtra("admin_id", adminId)
                                putExtra("school_id", schoolId)
                                // Flags to clear the back stack if AdminDashboardActivity should be the only activity
                                // on the stack, preventing users from going back to AddFranchiseActivity with back button.
                                // Use these flags if AdminDashboardActivity is intended as a 'home' screen.
                                // addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            startActivity(intent)
                            // --- END NAVIGATION LOGIC ---

                        } else {
                            val errorMessage = apiResponse?.message ?: "Unknown error"
                            Toast.makeText(this@AddFranchiseActivity, "Failed to add franchise: $errorMessage", Toast.LENGTH_LONG).show()
                            Log.e("AddFranchiseActivity", "API returned status error: ${apiResponse?.status}, Message: $errorMessage")
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "No specific server message.")
                        } catch (e: Exception) {
                            "Error parsing error body."
                        }
                        val errorMessage = "API call failed. Code: ${response.code()} - $serverMessage"
                        Toast.makeText(this@AddFranchiseActivity, errorMessage, Toast.LENGTH_LONG).show()
                        Log.e("AddFranchiseActivity", "API call failed: $errorMessage, Raw error: $errorBody")
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@AddFranchiseActivity, "Network error: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e("AddFranchiseActivity", "Network error adding franchise: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@AddFranchiseActivity, "An unexpected error occurred: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e("AddFranchiseActivity", "Unexpected error adding franchise: ${e.message}", e)
                }
            }
        }
    }
}