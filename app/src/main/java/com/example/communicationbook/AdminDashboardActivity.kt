package com.example.communicationbook

import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.cardview.widget.CardView
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.example.communicationbook.databinding.ActivityAdminDashboardBinding // Import the generated binding class
import com.example.communicationbook.network.ApiService
import com.google.android.material.bottomnavigation.BottomNavigationView // Import BottomNavigationView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException

class AdminDashboardActivity : AppCompatActivity() {

    // Use View Binding for easier access to UI elements
    private lateinit var binding: ActivityAdminDashboardBinding

    private val apiService = ApiService.create()

    // Store admin and school IDs to pass to other activities
    private var schoolId: String? = null
    private var adminId: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Initialize View Binding
        binding = ActivityAdminDashboardBinding.inflate(layoutInflater)
        setContentView(binding.root)

        // Initialize UI elements using binding
        // Toolbar elements (already accessed via binding now)
        // tvSchoolNameToolbar = binding.tvSchoolNameToolbar
        // ivAdminProfileToolbar = binding.ivAdminProfileToolbar

        // School Details Card elements
        // tvSchoolNameDetails = binding.tvSchoolNameDetails
        // tvSchoolCreatedDate = binding.tvSchoolCreatedDate
        // ivSchoolLogo = binding.ivSchoolLogo

        // Count TextViews
        // tvFranchisesCount = binding.tvFranchisesCount
        // tvProgramsCount = binding.tvProgramsCount
        // tvClassesCount = binding.tvClassesCount

        // CardView for Classes
        // cardClasses = binding.cardClasses // Already initialized via binding

        // Get school_id and admin_id from the Intent that started this activity
        schoolId = intent.getStringExtra("school_id")
        adminId = intent.getStringExtra("admin_id")
        val adminName = intent.getStringExtra("name")

        Log.d("AdminDashboardActivity", "Logged in Admin Name: $adminName (ID: $adminId), School ID received: $schoolId")

        if (schoolId != null && schoolId!!.isNotEmpty()) {
            fetchSchoolDetails(schoolId!!)
            fetchFranchiseCount(schoolId!!)
            fetchProgramCount(schoolId!!)
            fetchClassCount(schoolId!!)
        } else {
            Toast.makeText(this, "School ID not found for admin. Please log in again.", Toast.LENGTH_LONG).show()
            Log.e("AdminDashboardActivity", "School ID is null or empty from Intent extras. Cannot fetch school details.")
            // Optionally redirect to login or show an error
            // finish()
        }

        // --- Profile Icon Click Listener ---
        binding.ivAdminProfileToolbar.setOnClickListener {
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

        binding.ivAddProgram.setOnClickListener { // Use binding directly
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
        binding.ivAddFranchise.setOnClickListener { // Use binding directly
            if (schoolId != null && adminId != null) {
                val intent = Intent(this, AddFranchiseActivity::class.java).apply {
                    putExtra("school_id", schoolId)
                    putExtra("admin_id", adminId)
                }
                startActivity(intent)
            } else {
                Toast.makeText(this, "Cannot add franchise: Missing school or admin ID.", Toast.LENGTH_SHORT).show()
                Log.e("AdminDashboardActivity", "Attempted to add franchise without schoolId ($schoolId) or adminId ($adminId).")
            }
        }

        // Add click listener for the "Classes" CardView
        binding.cardClasses.setOnClickListener { // Use binding directly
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
        // Add click listener for the "Add Class" ImageView
        binding.ivAddClass.setOnClickListener { // Use binding directly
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

        // --- Bottom Navigation Bar Setup ---
        setupBottomNavigationView()

        // Initially select the Home tab (which is your current dashboard content)
        // This ensures the correct item is highlighted when the activity starts.
        binding.bottomNavigation.selectedItemId = R.id.nav_home
    }

    override fun onResume() {
        super.onResume()
        // Refresh counts when returning to the dashboard
        schoolId?.let {
            fetchFranchiseCount(it)
            fetchProgramCount(it)
            fetchClassCount(it)
        }
        // You might also want to refresh school details if they can be updated elsewhere
        // schoolId?.let {
        //     fetchSchoolDetails(it)
        // }
    }

    private fun setupBottomNavigationView() {
        binding.bottomNavigation.setOnNavigationItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> {
                    // This is the current AdminDashboardActivity.
                    // Show the content of the "Home" view (your existing dashboard layout).
                    binding.homeContentScrollview.visibility = android.view.View.VISIBLE
                    // You might want to ensure other fragment containers are hidden if you had them
                    // Or, if you fully convert to fragments, you'd load the HomeFragment here.
                    binding.tvSchoolNameToolbar.text = "Admin Dashboard" // Or fetch dynamic name
                    true
                }
                R.id.nav_account -> {
                    val intent = Intent(this, AccountDashboardActivity::class.java).apply {
                        putExtra("admin_id", adminId)
                        putExtra("school_id", schoolId)
                    }
                    startActivity(intent)
                    true
                }
                R.id.nav_post -> {
                    // Navigate to Admin Post management (e.g., announcements, events)
                    Toast.makeText(this, "Post Clicked!", Toast.LENGTH_SHORT).show()
                    // You will need to create a new activity for managing posts, e.g., AdminPostActivity
                    val intent = Intent(this, AddFranchiseActivity::class.java).apply { // Assuming AdminPostActivity exists
                        putExtra("school_id", schoolId)
                        putExtra("admin_id", adminId)
                    }
                    startActivity(intent)
                    // If using Fragments:
                    // supportFragmentManager.beginTransaction().replace(R.id.fragment_container, PostFragment()).commit()
                    // binding.homeContentScrollview.visibility = android.view.View.GONE // Hide original content if using fragments
                    false // Return false as we are starting a new activity
                }
                else -> false
            }
        }
    }


    private fun fetchSchoolDetails(schoolId: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                Log.d("AdminDashboardActivity", "Fetching school details for schID: $schoolId using getSchoolDetailsById...")
                val response = apiService.getSchoolDetailsById(schoolId)

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val schoolDetailsResponse = response.body()
                        if (schoolDetailsResponse != null && schoolDetailsResponse.status == "success") {
                            val school = schoolDetailsResponse.school
                            if (school != null) {
                                binding.tvSchoolNameToolbar.text = school.name
                                binding.tvSchoolNameDetails.text = school.name
                                binding.tvSchoolCreatedDate.text = "Created: ${school.createDate ?: "N/A"}"

                                if (!school.logoUrl.isNullOrEmpty()) {
                                    Glide.with(this@AdminDashboardActivity)
                                        .load(school.logoUrl)
                                        .placeholder(R.drawable.ic_image_placeholder)
                                        .error(R.drawable.ic_error)
                                        .into(binding.ivSchoolLogo)
                                } else {
                                    binding.ivSchoolLogo.setImageResource(R.drawable.ic_image_placeholder)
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
                val response = apiService.getFranchisesBySchoolAndStatus(schoolId, "Active")

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val franchiseListResponse = response.body()
                        if (franchiseListResponse != null && franchiseListResponse.status == "success") {
                            val count = franchiseListResponse.franchises?.size ?: 0
                            binding.tvFranchisesCount.text = count.toString()
                            Log.d("AdminDashboardActivity", "Franchise count loaded: $count for School ID: $schoolId")
                        } else {
                            val errorMessage = franchiseListResponse?.message ?: "Unknown error"
                            binding.tvFranchisesCount.text = "0"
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
                        binding.tvFranchisesCount.text = "!"
                        Toast.makeText(this@AdminDashboardActivity, "Franchise count API failed. Code: ${response.code()} - $serverMessage", Toast.LENGTH_SHORT).show()
                        Log.e("AdminDashboardActivity", "Franchise count API call failed. Code: ${response.code()} - $serverMessage")
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    binding.tvFranchisesCount.text = "!"
                    Toast.makeText(this@AdminDashboardActivity, "Network error fetching franchise count: ${e.message}", Toast.LENGTH_SHORT).show()
                    Log.e("AdminDashboardActivity", "Network error fetching franchise count: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    binding.tvFranchisesCount.text = "!"
                    Toast.makeText(this@AdminDashboardActivity, "An unexpected error occurred getting franchise count: ${e.message}", Toast.LENGTH_SHORT).show()
                    Log.e("AdminDashboardActivity", "Unexpected error getting franchise count: ${e.message}", e)
                }
            }
        }
    }

    private fun fetchProgramCount(schoolId: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                Log.d("AdminDashboardActivity", "Fetching program count for schID: $schoolId...")
                val response = apiService.getProgramCountBySchool(schoolId)

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val programCountResponse = response.body()
                        if (programCountResponse != null && programCountResponse.status == "success") {
                            val count = programCountResponse.count
                            binding.tvProgramsCount.text = count.toString()
                            Log.d("AdminDashboardActivity", "Program count loaded: $count for School ID: $schoolId")
                        } else {
                            val errorMessage = programCountResponse?.message ?: "Unknown error"
                            binding.tvProgramsCount.text = "0"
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
                        binding.tvProgramsCount.text = "!"
                        Toast.makeText(this@AdminDashboardActivity, "Program count API failed. Code: ${response.code()} - $serverMessage", Toast.LENGTH_SHORT).show()
                        Log.e("AdminDashboardActivity", "Program count API call failed. Code: ${response.code()} - $serverMessage")
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    binding.tvProgramsCount.text = "!"
                    Toast.makeText(this@AdminDashboardActivity, "Network error fetching program count: ${e.message}", Toast.LENGTH_SHORT).show()
                    Log.e("AdminDashboardActivity", "Network error fetching program count: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    binding.tvProgramsCount.text = "!"
                    Toast.makeText(this@AdminDashboardActivity, "An unexpected error occurred getting program count: ${e.message}", Toast.LENGTH_SHORT).show()
                    Log.e("AdminDashboardActivity", "Unexpected error getting program count: ${e.message}", e)
                }
            }
        }
    }

    private fun fetchClassCount(schoolId: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                Log.d("AdminDashboardActivity", "Fetching class count for schID: $schoolId...")
                val response = apiService.getClassCountBySchool(schoolId)

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val classCountResponse = response.body()
                        if (classCountResponse != null && classCountResponse.status == "success") {
                            val count = classCountResponse.count
                            binding.tvClassesCount.text = count.toString()
                            Log.d("AdminDashboardActivity", "Class count loaded: $count for School ID: $schoolId")
                        } else {
                            val errorMessage = classCountResponse?.message ?: "Unknown error"
                            binding.tvClassesCount.text = "0"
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
                        binding.tvClassesCount.text = "!"
                        Toast.makeText(this@AdminDashboardActivity, "Class count API failed. Code: ${response.code()} - $serverMessage", Toast.LENGTH_SHORT).show()
                        Log.e("AdminDashboardActivity", "Class count API call failed. Code: ${response.code()} - $serverMessage")
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    binding.tvClassesCount.text = "!"
                    Toast.makeText(this@AdminDashboardActivity, "Network error fetching class count: ${e.message}", Toast.LENGTH_SHORT).show()
                    Log.e("AdminDashboardActivity", "Network error fetching class count: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    binding.tvClassesCount.text = "!"
                    Toast.makeText(this@AdminDashboardActivity, "An unexpected error occurred getting class count: ${e.message}", Toast.LENGTH_SHORT).show()
                    Log.e("AdminDashboardActivity", "Unexpected error getting class count: ${e.message}", e)
                }
            }
        }
    }
}