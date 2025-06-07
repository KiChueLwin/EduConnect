package com.example.communicationbook

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView // Import CardView
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.example.communicationbook.network.ApiService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException

class AdminDashboardActivity : AppCompatActivity() {

    // Toolbar elements
    private lateinit var tvSchoolNameToolbar: TextView
    private lateinit var ivAdminProfileToolbar: ImageView

    // School Details Card elements
    private lateinit var tvSchoolNameDetails: TextView
    private lateinit var tvSchoolCreatedDate: TextView
    private lateinit var ivSchoolLogo: ImageView

    // Count TextView for Franchises (Programs count is managed by XML default/initial state only)
    private lateinit var tvFranchisesCount: TextView
    // NEW: TextView for Programs Count
    private lateinit var tvProgramsCount: TextView
    // NEW: TextView for Classes Count
    private lateinit var tvClassesCount: TextView // Declare tvClassesCount

    // NEW: CardView for Classes
    private lateinit var cardClasses: CardView // Declare cardClasses

    private val apiService = ApiService.create()

    // Store admin and school IDs to pass to other activities
    private var schoolId: String? = null
    private var adminId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_admin_dashboard)

        // Initialize Toolbar UI elements by their IDs from XML
        tvSchoolNameToolbar = findViewById(R.id.tv_school_name_toolbar)
        ivAdminProfileToolbar = findViewById(R.id.iv_admin_profile_toolbar)

        // Initialize School Details Card UI elements by their IDs from XML
        tvSchoolNameDetails = findViewById(R.id.tv_school_name_details)
        tvSchoolCreatedDate = findViewById(R.id.tv_school_created_date)
        ivSchoolLogo = findViewById(R.id.iv_school_logo)

        // Initialize count TextViews
        tvFranchisesCount = findViewById(R.id.tv_franchises_count)
        tvProgramsCount = findViewById(R.id.tv_programs_count) // Initialize programs count TextView
        tvClassesCount = findViewById(R.id.tv_classes_count) // Initialize classes count TextView

        // Initialize CardView for Classes
        cardClasses = findViewById(R.id.card_classes) // Initialize cardClasses

        // Get school_id and admin_id from the Intent that started this activity
        schoolId = intent.getStringExtra("school_id")
        adminId = intent.getStringExtra("admin_id") // Retrieve admin ID
        val adminName = intent.getStringExtra("name") // Retrieve admin name for logging/future use

        Log.d("AdminDashboardActivity", "Logged in Admin Name: $adminName (ID: $adminId), School ID received: $schoolId")

        if (schoolId != null && schoolId!!.isNotEmpty()) {
            fetchSchoolDetails(schoolId!!)
            fetchFranchiseCount(schoolId!!) // Fetch franchise count
            fetchProgramCount(schoolId!!) // NEW: Fetch program count
            fetchClassCount(schoolId!!) // NEW: Fetch class count
        } else {
            Toast.makeText(this, "School ID not found for admin. Please log in again.", Toast.LENGTH_LONG).show()
            Log.e("AdminDashboardActivity", "School ID is null or empty from Intent extras. Cannot fetch school details.")
            // Optionally redirect to login or show an error
            // finish()
        }

        // --- Profile Icon Click Listener ---
        ivAdminProfileToolbar.setOnClickListener {
            if (adminId != null) {
                val intent = Intent(this, AdminProfileActivity::class.java).apply {
                    putExtra("admin_id", adminId)
                }
                startActivity(intent)
            } else {
                Toast.makeText(this, "Admin ID not found. Cannot view profile.", Toast.LENGTH_SHORT).show()
                Log.e("AdminDashboardActivity", "Attempted to open admin profile without adminId.")
            }
        }
        // --- END Profile Icon ---

        findViewById<ImageView>(R.id.iv_add_program).setOnClickListener {
            Log.d("AdminDashboardActivity", "Add Program button clicked.")
            if (schoolId != null && adminId != null) {
                Log.d("AdminDashboardActivity", "School ID: $schoolId, Admin ID: $adminId. Launching AddProgramActivity.")
                val intent = Intent(this, AddProgramActivity::class.java).apply {
                    putExtra("school_id", schoolId)
                    putExtra("admin_id", adminId)
                }
                startActivity(intent)
                Log.d("AdminDashboardActivity", "Intent to AddProgramActivity dispatched.")
            } else {
                Toast.makeText(this, "Cannot add program: Missing school or admin ID.", Toast.LENGTH_SHORT).show()
                Log.e("AdminDashboardActivity", "Attempted to add program without schoolId ($schoolId) or adminId ($adminId).")
            }
        }

        // Add Franchise click listener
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

        // NEW: Add click listener for the "Classes" CardView
        cardClasses.setOnClickListener {
            Log.d("AdminDashboardActivity", "Classes CardView clicked.")
            if (schoolId != null && adminId != null) {
                val intent = Intent(this, AddClassActivity::class.java).apply {
                    putExtra("school_id", schoolId)
                    putExtra("admin_id", adminId)
                }
                startActivity(intent)
            } else {
                Toast.makeText(this, "Cannot add class: Missing school or admin ID.", Toast.LENGTH_SHORT).show()
                Log.e("AdminDashboardActivity", "Attempted to open AddClassActivity without schoolId ($schoolId) or adminId ($adminId).")
            }
        }
        // NEW: Add click listener for the "Add Class" ImageView
        findViewById<ImageView>(R.id.iv_add_class).setOnClickListener {
            Log.d("AdminDashboardActivity", "Add Class button clicked.")
            if (schoolId != null && adminId != null) {
                val intent = Intent(this, AddClassActivity::class.java).apply {
                    putExtra("school_id", schoolId)
                    putExtra("admin_id", adminId)
                }
                startActivity(intent)
            } else {
                Toast.makeText(this, "Cannot add class: Missing school or admin ID.", Toast.LENGTH_SHORT).show()
                Log.e("AdminDashboardActivity", "Attempted to open AddClassActivity via ImageView without schoolId ($schoolId) or adminId ($adminId).")
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Refresh counts when returning to the dashboard
        schoolId?.let {
            fetchFranchiseCount(it)
            fetchProgramCount(it) // NEW: Refresh program count
            fetchClassCount(it) // NEW: Refresh class count
        }
        // You might also want to refresh school details if they can be updated elsewhere
        // schoolId?.let {
        //     fetchSchoolDetails(it)
        // }
    }

    private fun fetchSchoolDetails(schoolId: String) {
        lifecycleScope.launch(Dispatchers.IO) { // Using lifecycleScope for better lifecycle management
            try {
                Log.d("AdminDashboardActivity", "Fetching school details for schID: $schoolId using getSchoolDetailsById...")
                val response = apiService.getSchoolDetailsById(schoolId) // Calling getSchoolDetailsById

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

    private fun fetchFranchiseCount(schoolId: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                Log.d("AdminDashboardActivity", "Fetching franchise count for schID: $schoolId...")
                // Using "Active" as the status filter as per your request
                val response = apiService.getFranchisesBySchoolAndStatus(schoolId, "Active")

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val franchiseListResponse = response.body()
                        if (franchiseListResponse != null && franchiseListResponse.status == "success") {
                            // Check if franchises list is not null, then get its size, otherwise 0
                            val count = franchiseListResponse.franchises?.size ?: 0
                            tvFranchisesCount.text = count.toString()
                            Log.d("AdminDashboardActivity", "Franchise count loaded: $count for School ID: $schoolId")
                        } else {
                            val errorMessage = franchiseListResponse?.message ?: "Unknown error"
                            tvFranchisesCount.text = "0" // Set to 0 on API error/no data status
                            Toast.makeText(this@AdminDashboardActivity, "Failed to load franchise count: $errorMessage", Toast.LENGTH_SHORT).show()
                            Log.e("AdminDashboardActivity", "API returned status error for franchises: ${franchiseListResponse?.status}, Message: $errorMessage")
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "No specific server message.")
                        } catch (e: Exception) {
                            "Error parsing error body."
                        }
                        tvFranchisesCount.text = "!" // Indicate error state
                        Toast.makeText(this@AdminDashboardActivity, "Franchise count API failed. Code: ${response.code()} - $serverMessage", Toast.LENGTH_SHORT).show()
                        Log.e("AdminDashboardActivity", "Franchise count API call failed. Code: ${response.code()} - $serverMessage")
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    tvFranchisesCount.text = "!" // Indicate network error
                    Toast.makeText(this@AdminDashboardActivity, "Network error fetching franchise count: ${e.message}", Toast.LENGTH_SHORT).show()
                    Log.e("AdminDashboardActivity", "Network error fetching franchise count: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    tvFranchisesCount.text = "!" // Indicate unexpected error
                    Toast.makeText(this@AdminDashboardActivity, "An unexpected error occurred getting franchise count: ${e.message}", Toast.LENGTH_SHORT).show()
                    Log.e("AdminDashboardActivity", "Unexpected error getting franchise count: ${e.message}", e)
                }
            }
        }
    }

    // NEW: Function to fetch Program Count
    private fun fetchProgramCount(schoolId: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                Log.d("AdminDashboardActivity", "Fetching program count for schID: $schoolId...")
                val response = apiService.getProgramCountBySchool(schoolId)

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val programCountResponse = response.body()
                        if (programCountResponse != null && programCountResponse.status == "success") {
                            val count = programCountResponse.count // Assuming the response returns a 'count' field
                            tvProgramsCount.text = count.toString()
                            Log.d("AdminDashboardActivity", "Program count loaded: $count for School ID: $schoolId")
                        } else {
                            val errorMessage = programCountResponse?.message ?: "Unknown error"
                            tvProgramsCount.text = "0"
                            Toast.makeText(this@AdminDashboardActivity, "Failed to load program count: $errorMessage", Toast.LENGTH_SHORT).show()
                            Log.e("AdminDashboardActivity", "API returned status error for programs: ${programCountResponse?.status}, Message: $errorMessage")
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "No specific server message.")
                        } catch (e: Exception) {
                            "Error parsing error body."
                        }
                        tvProgramsCount.text = "!"
                        Toast.makeText(this@AdminDashboardActivity, "Program count API failed. Code: ${response.code()} - $serverMessage", Toast.LENGTH_SHORT).show()
                        Log.e("AdminDashboardActivity", "Program count API call failed. Code: ${response.code()} - $serverMessage")
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    tvProgramsCount.text = "!"
                    Toast.makeText(this@AdminDashboardActivity, "Network error fetching program count: ${e.message}", Toast.LENGTH_SHORT).show()
                    Log.e("AdminDashboardActivity", "Network error fetching program count: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    tvProgramsCount.text = "!"
                    Toast.makeText(this@AdminDashboardActivity, "An unexpected error occurred getting program count: ${e.message}", Toast.LENGTH_SHORT).show()
                    Log.e("AdminDashboardActivity", "Unexpected error getting program count: ${e.message}", e)
                }
            }
        }
    }

    // NEW: Function to fetch Class Count (You will need a new API endpoint for this)
    private fun fetchClassCount(schoolId: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                Log.d("AdminDashboardActivity", "Fetching class count for schID: $schoolId...")
                // You will need to implement a new API endpoint in your PHP backend
                // for fetching the class count by school ID.
                // Let's assume you'll create `get_class_count_by_school.php` and a corresponding
                // method `getClassCountBySchool` in `ApiService`.
                val response = apiService.getClassCountBySchool(schoolId)

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val classCountResponse = response.body()
                        if (classCountResponse != null && classCountResponse.status == "success") {
                            val count = classCountResponse.count
                            tvClassesCount.text = count.toString()
                            Log.d("AdminDashboardActivity", "Class count loaded: $count for School ID: $schoolId")
                        } else {
                            val errorMessage = classCountResponse?.message ?: "Unknown error"
                            tvClassesCount.text = "0"
                            Toast.makeText(this@AdminDashboardActivity, "Failed to load class count: $errorMessage", Toast.LENGTH_SHORT).show()
                            Log.e("AdminDashboardActivity", "API returned status error for classes: ${classCountResponse?.status}, Message: $errorMessage")
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "No specific server message.")
                        } catch (e: Exception) {
                            "Error parsing error body."
                        }
                        tvClassesCount.text = "!"
                        Toast.makeText(this@AdminDashboardActivity, "Class count API failed. Code: ${response.code()} - $serverMessage", Toast.LENGTH_SHORT).show()
                        Log.e("AdminDashboardActivity", "Class count API call failed. Code: ${response.code()} - $serverMessage")
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    tvClassesCount.text = "!"
                    Toast.makeText(this@AdminDashboardActivity, "Network error fetching class count: ${e.message}", Toast.LENGTH_SHORT).show()
                    Log.e("AdminDashboardActivity", "Network error fetching class count: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    tvClassesCount.text = "!"
                    Toast.makeText(this@AdminDashboardActivity, "An unexpected error occurred getting class count: ${e.message}", Toast.LENGTH_SHORT).show()
                    Log.e("AdminDashboardActivity", "Unexpected error getting class count: ${e.message}", e)
                }
            }
        }
    }
}