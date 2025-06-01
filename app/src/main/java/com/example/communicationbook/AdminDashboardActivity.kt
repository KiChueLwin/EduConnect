package com.example.communicationbook

import android.content.Intent // Import for Intent
import android.os.Bundle
import android.util.Log
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.bumptech.glide.Glide
import com.example.communicationbook.network.ApiService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope // Consider using lifecycleScope for better lifecycle management
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject // Added for better error body parsing
import java.io.IOException

class AdminDashboardActivity : AppCompatActivity() {

    // Toolbar elements
    private lateinit var tvSchoolNameToolbar: TextView
    private lateinit var ivBackOrHome: ImageView
    private lateinit var ivAdminProfileToolbar: ImageView

    // School Details Card elements
    private lateinit var tvSchoolNameDetails: TextView
    private lateinit var tvSchoolAddress: TextView
    private lateinit var tvSchoolContact: TextView
    private lateinit var tvSchoolCreatedDate: TextView
    private lateinit var ivSchoolLogo: ImageView

    private val apiService = ApiService.create()

    // Store admin and school IDs to pass to other activities
    private var schoolId: String? = null
    private var adminId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_admin_dashboard)

        // Initialize Toolbar UI elements by their IDs from XML
        tvSchoolNameToolbar = findViewById(R.id.tv_school_name_toolbar)
        ivBackOrHome = findViewById(R.id.iv_back_or_home)
        ivAdminProfileToolbar = findViewById(R.id.iv_admin_profile_toolbar)

        // Initialize School Details Card UI elements by their IDs from XML
        tvSchoolNameDetails = findViewById(R.id.tv_school_name_details)
        tvSchoolAddress = findViewById(R.id.tv_school_address)
        tvSchoolContact = findViewById(R.id.tv_school_contact)
        tvSchoolCreatedDate = findViewById(R.id.tv_school_created_date)
        ivSchoolLogo = findViewById(R.id.iv_school_logo)

        // Set up the back button (you might want to customize its behavior or icon)
        ivBackOrHome.setOnClickListener {
            onBackPressedDispatcher.onBackPressed()
        }

        // Get school_id and admin_id from the Intent that started this activity
        schoolId = intent.getStringExtra("school_id")
        adminId = intent.getStringExtra("admin_id") // Retrieve admin ID
        val adminName = intent.getStringExtra("name") // Retrieve admin name for logging/future use

        Log.d("AdminDashboardActivity", "Logged in Admin Name: $adminName (ID: $adminId), School ID received: $schoolId")

        if (schoolId != null && schoolId!!.isNotEmpty()) {
            fetchSchoolDetails(schoolId!!) // Use non-null asserted call
        } else {
            Toast.makeText(this, "School ID not found for admin.", Toast.LENGTH_LONG).show()
            Log.e("AdminDashboardActivity", "School ID is null or empty from Intent extras. Cannot fetch school details.")

            // Consider adding a finish() or redirecting to an error/login screen if school ID is crucial
            // finish()
        }

        // Add Program/Franchise click listeners
        findViewById<ImageView>(R.id.iv_add_program).setOnClickListener {
            Toast.makeText(this, "Add Program clicked! Implement your navigation here.", Toast.LENGTH_SHORT).show()
            // TODO: Start an activity for adding programs (e.g., Intent(this, AddProgramActivity::class.java))
        }

        findViewById<ImageView>(R.id.iv_add_franchise).setOnClickListener {
            if (schoolId != null && adminId != null) {
                val intent = Intent(this, AddFranchiseActivity::class.java).apply {
                    // Pass schoolId and adminId to the AddFranchiseActivity
                    putExtra("school_id", schoolId)
                    putExtra("admin_id", adminId)
                }
                startActivity(intent)
            } else {
                Toast.makeText(this, "Cannot add franchise: Missing school or admin ID.", Toast.LENGTH_SHORT).show()
                Log.e("AdminDashboardActivity", "Attempted to add franchise without schoolId ($schoolId) or adminId ($adminId).")
            }
        }
    }

    private fun fetchSchoolDetails(schoolId: String) {
        GlobalScope.launch(Dispatchers.IO) { // Consider using lifecycleScope
            try {
                Log.d("AdminDashboardActivity", "Fetching school details for schID: $schoolId using getSchoolDetails...")
                // Calling getSchoolDetails as per the updated ApiService to match PHP filename.
                val response = apiService.getSchoolDetails(schoolId) // Or getSchoolDetailsById if that's what you decided to use

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val schoolDetailsResponse = response.body()
                        if (schoolDetailsResponse != null && schoolDetailsResponse.status == "success") {
                            val school = schoolDetailsResponse.school
                            if (school != null) {
                                // Update toolbar school name TextView
                                tvSchoolNameToolbar.text = school.name
                                // Update details card TextViews with fetched data
                                tvSchoolNameDetails.text = school.name
                                tvSchoolCreatedDate.text = "Created: ${school.createDate ?: "N/A"}"

                                // Load school logo using Glide
                                if (!school.logoUrl.isNullOrEmpty()) {
                                    Glide.with(this@AdminDashboardActivity)
                                        .load(school.logoUrl)
                                        .placeholder(R.drawable.ic_image_placeholder) // Ensure this drawable exists
                                        .error(R.drawable.ic_error) // Ensure this drawable exists
                                        .into(ivSchoolLogo)
                                } else {
                                    ivSchoolLogo.setImageResource(R.drawable.ic_image_placeholder)
                                }
                                Log.d("AdminDashboardActivity", "School details loaded successfully for ID: $schoolId")
                            } else {
                                Toast.makeText(this@AdminDashboardActivity, "School data is null in response.", Toast.LENGTH_LONG).show()
                                Log.e("AdminDashboardActivity", "School data object is null within successful response for ID: $schoolId")
                            }
                        } else {
                            val errorMessage = schoolDetailsResponse?.message ?: "Unknown error"
                            Toast.makeText(this@AdminDashboardActivity, "Failed to load school details: $errorMessage", Toast.LENGTH_LONG).show()
                            Log.e("AdminDashboardActivity", "API returned status error for ID: $schoolId: ${schoolDetailsResponse?.status}, Message: $errorMessage")
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "No specific server message.")
                        } catch (e: Exception) {
                            "Error parsing error body."
                        }
                        val errorMessage = "API call failed for ID: $schoolId. Code: ${response.code()} - $serverMessage"
                        Toast.makeText(this@AdminDashboardActivity, errorMessage, Toast.LENGTH_LONG).show()
                        Log.e("AdminDashboardActivity", errorMessage)
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@AdminDashboardActivity, "Network error: Cannot connect to server. Check URL and server status. ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e("AdminDashboardActivity", "Network error fetching school details for ID: $schoolId: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@AdminDashboardActivity, "An unexpected error occurred: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e("AdminDashboardActivity", "Unexpected error fetching school details for ID: $schoolId: ${e.message}", e)
                }
            }
        }
    }
}