package com.example.communicationbook

import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.View
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.Button
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.content.ContextCompat
import com.example.communicationbook.network.ApiService
import com.example.communicationbook.network.FranchiseUpdateRequest
import com.google.android.material.textfield.TextInputEditText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException

class UpdateFranchiseActivity : AppCompatActivity() {

    private lateinit var etFranchiseName: TextInputEditText
    private lateinit var etFranchiseAddress: TextInputEditText
    private lateinit var etFranchisePhone: TextInputEditText
    private lateinit var etFranchiseGmail: TextInputEditText
    private lateinit var actFranchiseStatus: AutoCompleteTextView
    private lateinit var btnUpdateFranchise: Button // Renamed button
    private lateinit var ivBack: ImageView
    private lateinit var tvToolbarTitle: TextView
    private lateinit var toolbarContentLayout: ConstraintLayout

    private val apiService = ApiService.create()
    private var franchiseId: String? = null
    private var schoolId: String? = null // To fetch theme color if needed for toolbar

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_update_franchise) // Use the new layout

        franchiseId = intent.getStringExtra("frID") // Get franchise ID from intent
        schoolId = intent.getStringExtra("school_id") // Get school ID for theme color

        if (franchiseId == null) {
            Toast.makeText(this, "Franchise ID not provided. Cannot update.", Toast.LENGTH_LONG).show()
            finish()
            return
        }

        Log.d("UpdateFranchiseActivity", "Received Franchise ID: $franchiseId, School ID: $schoolId")

        // Initialize UI elements
        ivBack = findViewById(R.id.iv_back)
        tvToolbarTitle = findViewById(R.id.tv_title_toolbar)
        toolbarContentLayout = findViewById(R.id.toolbar_content_layout)
        etFranchiseName = findViewById(R.id.et_franchise_name)
        etFranchiseAddress = findViewById(R.id.et_franchise_address)
        etFranchisePhone = findViewById(R.id.et_franchise_phone)
        etFranchiseGmail = findViewById(R.id.et_franchise_gmail)
        actFranchiseStatus = findViewById(R.id.act_franchise_status)
        btnUpdateFranchise = findViewById(R.id.btn_update_franchise) // Initialize new button ID

        tvToolbarTitle.text = "Update Franchise"

        // Set up status dropdown
        val statusOptions = arrayOf("Active", "Inactive")
        val adapter = ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, statusOptions)
        actFranchiseStatus.setAdapter(adapter)

        ivBack.setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }

        btnUpdateFranchise.setOnClickListener {
            updateFranchise()
        }

        loadFranchiseDetails(franchiseId!!)
        loadSchoolThemeColor()
    }

    private fun loadSchoolThemeColor() {
        schoolId?.let { id ->
            GlobalScope.launch(Dispatchers.IO) {
                try {
                    val response = apiService.getSchoolDetailsById(id)
                    withContext(Dispatchers.Main) {
                        if (response.isSuccessful) {
                            val schoolDetailsResponse = response.body()
                            if (schoolDetailsResponse?.status == "success" && schoolDetailsResponse.school != null) {
                                val themeColorHex = schoolDetailsResponse.school.themeColor
                                if (!themeColorHex.isNullOrEmpty()) {
                                    try {
                                        val color = Color.parseColor(themeColorHex)
                                        toolbarContentLayout.setBackgroundColor(color)
                                        btnUpdateFranchise.backgroundTintList = ContextCompat.getColorStateList(this@UpdateFranchiseActivity, color)
                                    } catch (e: IllegalArgumentException) {
                                        Log.e("UpdateFranchiseActivity", "Invalid theme color hex: $themeColorHex", e)
                                        toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@UpdateFranchiseActivity, R.color.defaultSchoolColor))
                                    }
                                } else {
                                    Log.d("UpdateFranchiseActivity", "Theme color is null or empty for school ID: $id")
                                    toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@UpdateFranchiseActivity, R.color.defaultSchoolColor))
                                }
                            } else {
                                Log.e("UpdateFranchiseActivity", "Failed to get school details: ${schoolDetailsResponse?.message}")
                                toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@UpdateFranchiseActivity, R.color.defaultSchoolColor))
                            }
                        } else {
                            Log.e("UpdateFranchiseActivity", "API call for school details failed: ${response.code()}")
                            toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@UpdateFranchiseActivity, R.color.defaultSchoolColor))
                        }
                    }
                } catch (e: IOException) {
                    Log.e("UpdateFranchiseActivity", "Network error fetching school theme color: ${e.message}")
                    withContext(Dispatchers.Main) {
                        toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@UpdateFranchiseActivity, R.color.defaultSchoolColor))
                    }
                } catch (e: Exception) {
                    Log.e("UpdateFranchiseActivity", "Error fetching school theme color: ${e.message}")
                    withContext(Dispatchers.Main) {
                        toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@UpdateFranchiseActivity, R.color.defaultSchoolColor))
                    }
                }
            }
        }
    }


    private fun loadFranchiseDetails(frID: String) {
        GlobalScope.launch(Dispatchers.IO) {
            try {
                val response = apiService.getFranchiseDetails(frID)
                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse != null && apiResponse.status == "success" && apiResponse.franchise != null) {
                            val franchise = apiResponse.franchise
                            etFranchiseName.setText(franchise.frName)
                            etFranchiseAddress.setText(franchise.frAddress)
                            etFranchisePhone.setText(franchise.frPhone)
                            etFranchiseGmail.setText(franchise.frGmail)
                            actFranchiseStatus.setText(franchise.frStatus, false) // Set text and hide dropdown
                        } else {
                            val errorMessage = apiResponse?.message ?: "Unknown error"
                            Toast.makeText(this@UpdateFranchiseActivity, "Failed to load franchise details: $errorMessage", Toast.LENGTH_LONG).show()
                            Log.e("UpdateFranchiseActivity", "API returned status error: ${apiResponse?.status}, Message: $errorMessage")
                            finish() // Go back if details cannot be loaded
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "No specific server message.")
                        } catch (e: Exception) {
                            "Error parsing error body."
                        }
                        val errorMessage = "API call failed. Code: ${response.code()} - $serverMessage"
                        Toast.makeText(this@UpdateFranchiseActivity, errorMessage, Toast.LENGTH_LONG).show()
                        Log.e("UpdateFranchiseActivity", "API call failed: $errorMessage, Raw error: $errorBody")
                        finish() // Go back if API call fails
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@UpdateFranchiseActivity, "Network error: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e("UpdateFranchiseActivity", "Network error loading franchise: ${e.message}", e)
                    finish()
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@UpdateFranchiseActivity, "An unexpected error occurred: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e("UpdateFranchiseActivity", "Unexpected error loading franchise: ${e.message}", e)
                    finish()
                }
            }
        }
    }

    private fun updateFranchise() {
        val frID = franchiseId!!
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

        GlobalScope.launch(Dispatchers.IO) {
            try {
                val request = FranchiseUpdateRequest(frID, frName, frAddress, frPhone, frGmail, frStatus)
                Log.d("UpdateFranchiseActivity", "Sending update request: $request")
                val response = apiService.updateFranchiseDetails(request)

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse != null && apiResponse.status == "success") {
                            Toast.makeText(this@UpdateFranchiseActivity, apiResponse.message, Toast.LENGTH_LONG).show()
                            Log.d("UpdateFranchiseActivity", "Franchise updated successfully: ${apiResponse.message}")
                            setResult(RESULT_OK) // Indicate success to the calling activity
                            finish() // Go back to FranchiseListActivity
                        } else {
                            val errorMessage = apiResponse?.message ?: "Unknown error"
                            Toast.makeText(this@UpdateFranchiseActivity, "Failed to update franchise: $errorMessage", Toast.LENGTH_LONG).show()
                            Log.e("UpdateFranchiseActivity", "API returned status error: ${apiResponse?.status}, Message: $errorMessage")
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "No specific server message.")
                        } catch (e: Exception) {
                            "Error parsing error body."
                        }
                        val errorMessage = "API call failed. Code: ${response.code()} - $serverMessage"
                        Toast.makeText(this@UpdateFranchiseActivity, errorMessage, Toast.LENGTH_LONG).show()
                        Log.e("UpdateFranchiseActivity", "API call failed: $errorMessage, Raw error: $errorBody")
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@UpdateFranchiseActivity, "Network error: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e("UpdateFranchiseActivity", "Network error updating franchise: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@UpdateFranchiseActivity, "An unexpected error occurred: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e("UpdateFranchiseActivity", "Unexpected error updating franchise: ${e.message}", e)
                }
            }
        }
    }
}