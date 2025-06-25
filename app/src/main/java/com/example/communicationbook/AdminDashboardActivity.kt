package com.example.communicationbook

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.widget.EditText
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.bumptech.glide.Glide
import com.example.communicationbook.databinding.ActivityAdminDashboardBinding
import com.example.communicationbook.network.ApiService
import com.example.communicationbook.network.SchoolDetail
import com.google.android.material.bottomnavigation.BottomNavigationView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException

class AdminDashboardActivity : AppCompatActivity() {

    private lateinit var binding: ActivityAdminDashboardBinding
    private val apiService = ApiService.create()

    private var schoolId: String? = null
    private var adminId: String? = null
    private var adminName: String? = null

    companion object {
        private const val TAG = "AdminDashboardActivity"
        // Using ActivityResultLauncher, so no need for explicit request codes in this pattern
    }

    // Launchers for list activities that might return a result (e.g., for refreshing counts)
    private val postCategoryListLauncher: ActivityResultLauncher<Intent> =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                // Refresh the post category count if changes occurred
                schoolId?.let { fetchPostCategoryCount(it) }
            }
        }

    private val programListLauncher: ActivityResultLauncher<Intent> =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                // Refresh programs count if changes occurred
                schoolId?.let { fetchProgramCount(it) }
            }
        }

    private val franchiseListLauncher: ActivityResultLauncher<Intent> =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                // Refresh franchises count if changes occurred
                schoolId?.let { fetchFranchiseCount(it) }
            }
        }

    private val classListLauncher: ActivityResultLauncher<Intent> =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                // Refresh classes count if changes occurred
                schoolId?.let { fetchClassCount(it) }
            }
        }


    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityAdminDashboardBinding.inflate(layoutInflater)
        setContentView(binding.root)

        schoolId = intent.getStringExtra("school_id")
        adminId = intent.getStringExtra("admin_id")
        adminName = intent.getStringExtra("name")

        Log.d(TAG, "Logged in Admin Name: $adminName (ID: $adminId), School ID received: $schoolId")

        if (schoolId.isNullOrEmpty()) {
            Toast.makeText(this, "School ID not found for admin. Please log in again.", Toast.LENGTH_LONG).show()
            Log.e(TAG, "School ID is null or empty from Intent extras. Cannot fetch school details.")
            finish()
            return
        }

        setupToolbar()
        loadSchoolThemeColor()
        setupCardClickListeners()
        setupBottomNavigationView()



        // Initial data fetches (counts, school details)
        fetchSchoolDetails(schoolId!!)
        fetchFranchiseCount(schoolId!!)
        fetchProgramCount(schoolId!!)
        fetchClassCount(schoolId!!)
        fetchPostCategoryCount(schoolId!!)
    }

    override fun onResume() {
        super.onResume()
        // Refresh counts when returning to the dashboard
        schoolId?.let {
            fetchSchoolDetails(it)
            fetchFranchiseCount(it)
            fetchProgramCount(it)
            fetchClassCount(it)
            fetchPostCategoryCount(it)
        }
    }

    private fun setupToolbar() {
        binding.tvSchoolNameToolbar.text = adminName ?: "Admin Dashboard"

        binding.ivAdminProfileToolbar.setOnClickListener {
            if (adminId != null) {
                val intent = Intent(this, AdminProfileActivity::class.java).apply {
                    putExtra("admin_id", adminId)
                    putExtra("school_id", schoolId)
                }
                startActivity(intent)
            } else {
                Toast.makeText(this, "Admin ID not found. Cannot view profile.", Toast.LENGTH_SHORT).show()
                Log.e(TAG, "Attempted to open admin profile without adminId.")
            }
        }
    }

    private fun loadSchoolThemeColor() {
        schoolId?.let { id ->
            lifecycleScope.launch(Dispatchers.IO) {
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
                                        binding.toolbarContentLayout.setBackgroundColor(color)
                                        window.statusBarColor = color
                                        updateCardItemColors(color)
                                    } catch (e: IllegalArgumentException) {
                                        Log.e(TAG, "Invalid theme color hex: $themeColorHex", e)
                                        binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@AdminDashboardActivity, R.color.defaultSchoolColor))
                                        updateCardItemColors(ContextCompat.getColor(this@AdminDashboardActivity, R.color.defaultSchoolColor))
                                    }
                                } else {
                                    Log.d(TAG, "Theme color is null or empty for school ID: $id. Using default.")
                                    binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@AdminDashboardActivity, R.color.defaultSchoolColor))
                                    updateCardItemColors(ContextCompat.getColor(this@AdminDashboardActivity, R.color.defaultSchoolColor))
                                }
                            } else {
                                Log.e(TAG, "Failed to get school details for theme: ${schoolDetailsResponse?.message}. Using default color.")
                                binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@AdminDashboardActivity, R.color.defaultSchoolColor))
                                updateCardItemColors(ContextCompat.getColor(this@AdminDashboardActivity, R.color.defaultSchoolColor))
                            }
                        } else {
                            Log.e(TAG, "API call for school details failed for theme: ${response.code()}. Using default color.")
                            binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@AdminDashboardActivity, R.color.defaultSchoolColor))
                            updateCardItemColors(ContextCompat.getColor(this@AdminDashboardActivity, R.color.defaultSchoolColor))
                        }
                    }
                } catch (e: IOException) {
                    Log.e(TAG, "Network error fetching school theme color: ${e.message}", e)
                    withContext(Dispatchers.Main) {
                        binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@AdminDashboardActivity, R.color.defaultSchoolColor))
                        updateCardItemColors(ContextCompat.getColor(this@AdminDashboardActivity, R.color.defaultSchoolColor))
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error fetching school theme color: ${e.message}", e)
                    withContext(Dispatchers.Main) {
                        binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@AdminDashboardActivity, R.color.defaultSchoolColor))
                        updateCardItemColors(ContextCompat.getColor(this@AdminDashboardActivity, R.color.defaultSchoolColor))
                    }
                }
            }
        } ?: run {
            Log.d(TAG, "School ID is null when trying to load theme color. Using default.")
            binding.toolbarContentLayout.setBackgroundColor(ContextCompat.getColor(this@AdminDashboardActivity, R.color.defaultSchoolColor))
            updateCardItemColors(ContextCompat.getColor(this@AdminDashboardActivity, R.color.defaultSchoolColor))
        }
    }

    private fun updateCardItemColors(color: Int) {
        binding.ivAddProgram.setColorFilter(color)
        binding.tvProgramsCount.setTextColor(color)

        binding.ivAddFranchise.setColorFilter(color)
        binding.tvFranchisesCount.setTextColor(color)

        binding.ivAddClass.setColorFilter(color)
        binding.tvClassesCount.setTextColor(color)

        binding.ivAddPostCategory.setColorFilter(color)
        binding.tvPostCategoryCount.setTextColor(color)
    }

    private fun fetchSchoolDetails(schoolId: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                Log.d(TAG, "Fetching school details for schID: $schoolId using getSchoolDetailsById...")
                val response = apiService.getSchoolDetailsById(schoolId)

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val schoolDetailsResponse = response.body()
                        if (schoolDetailsResponse != null && schoolDetailsResponse.status == "success") {
                            val school = schoolDetailsResponse.school
                            if (school != null) {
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
                                Log.d(TAG, "School details loaded successfully for ID: $schoolId")
                            } else {
                                Toast.makeText(this@AdminDashboardActivity, "School data is null in response.", Toast.LENGTH_LONG).show()
                                Log.e(TAG, "School data object is null within successful response for ID: $schoolId")
                            }
                        } else {
                            val errorMessage = schoolDetailsResponse?.message ?: "Unknown error"
                            Toast.makeText(this@AdminDashboardActivity, "Failed to load school details: $errorMessage", Toast.LENGTH_LONG).show()
                            Log.e(TAG, "API returned status error for ID: $schoolId: ${schoolDetailsResponse?.status}, Message: $errorMessage")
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
                        Log.e(TAG, errorMessage)
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@AdminDashboardActivity, "Network error: Cannot connect to server. Check URL and server status. ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Network error fetching school details for ID: $schoolId: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@AdminDashboardActivity, "An unexpected error occurred: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Unexpected error fetching school details for ID: $schoolId: ${e.message}", e)
                }
            }
        }
    }

    private fun fetchFranchiseCount(schoolId: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                Log.d(TAG, "Fetching franchise count for schID: $schoolId...")
                val response = apiService.getFranchisesBySchoolAndStatus(schoolId, "Active")

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val franchiseListResponse = response.body()
                        if (franchiseListResponse != null && franchiseListResponse.status == "success") {
                            val count = franchiseListResponse.franchises?.size ?: 0
                            binding.tvFranchisesCount.text = count.toString()
                            Log.d(TAG, "Franchise count loaded: $count for School ID: $schoolId")
                        } else {
                            val errorMessage = franchiseListResponse?.message ?: "Unknown error"
                            binding.tvFranchisesCount.text = "0"
                            Toast.makeText(this@AdminDashboardActivity, "Failed to load franchise count: $errorMessage", Toast.LENGTH_SHORT).show()
                            Log.e(TAG, "API returned status error for franchises: ${franchiseListResponse?.status}, Message: $errorMessage")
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
                        Log.e(TAG, "Franchise count API call failed. Code: ${response.code()} - $serverMessage")
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    binding.tvFranchisesCount.text = "!"
                    Toast.makeText(this@AdminDashboardActivity, "Network error fetching franchise count: ${e.message}", Toast.LENGTH_SHORT).show()
                    Log.e(TAG, "Network error fetching franchise count: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    binding.tvFranchisesCount.text = "!"
                    Toast.makeText(this@AdminDashboardActivity, "An unexpected error occurred getting franchise count: ${e.message}", Toast.LENGTH_SHORT).show()
                    Log.e(TAG, "Unexpected error getting franchise count: ${e.message}", e)
                }
            }
        }
    }

    private fun fetchProgramCount(schoolId: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                Log.d(TAG, "Fetching program count for schID: $schoolId...")
                val response = apiService.getProgramCountBySchool(schoolId)

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val programCountResponse = response.body()
                        if (programCountResponse != null && programCountResponse.status == "success") {
                            val count = programCountResponse.count
                            binding.tvProgramsCount.text = count.toString()
                            Log.d(TAG, "Program count loaded: $count for School ID: $schoolId")
                        } else {
                            val errorMessage = programCountResponse?.message ?: "Unknown error"
                            binding.tvProgramsCount.text = "0"
                            Toast.makeText(this@AdminDashboardActivity, "Failed to load program count: $errorMessage", Toast.LENGTH_SHORT).show()
                            Log.e(TAG, "API returned status error for programs: ${programCountResponse?.status}, Message: $errorMessage")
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
                        Log.e(TAG, "Program count API call failed. Code: ${response.code()} - $serverMessage")
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    binding.tvProgramsCount.text = "!"
                    Toast.makeText(this@AdminDashboardActivity, "Network error fetching program count: ${e.message}", Toast.LENGTH_SHORT).show()
                    Log.e(TAG, "Network error fetching program count: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    binding.tvProgramsCount.text = "!"
                    Toast.makeText(this@AdminDashboardActivity, "An unexpected error occurred getting program count: ${e.message}", Toast.LENGTH_SHORT).show()
                    Log.e(TAG, "Unexpected error getting program count: ${e.message}", e)
                }
            }
        }
    }

    private fun fetchClassCount(schoolId: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                Log.d(TAG, "Fetching class count for schID: $schoolId...")
                val response = apiService.getClassCountBySchool(schoolId)

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val classCountResponse = response.body()
                        if (classCountResponse != null && classCountResponse.status == "success") {
                            val count = classCountResponse.count
                            binding.tvClassesCount.text = count.toString()
                            Log.d(TAG, "Class count loaded: $count for School ID: $schoolId")
                        } else {
                            val errorMessage = classCountResponse?.message ?: "Unknown error"
                            binding.tvClassesCount.text = "0"
                            Toast.makeText(this@AdminDashboardActivity, "Failed to load class count: $errorMessage", Toast.LENGTH_SHORT).show()
                            Log.e(TAG, "API returned status error for classes: ${classCountResponse?.status}, Message: $errorMessage")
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
                        Log.e(TAG, "Class count API call failed. Code: ${response.code()} - $serverMessage")
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    binding.tvClassesCount.text = "!"
                    Toast.makeText(this@AdminDashboardActivity, "Network error fetching class count: ${e.message}", Toast.LENGTH_SHORT).show()
                    Log.e(TAG, "Network error fetching class count: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    binding.tvClassesCount.text = "!"
                    Toast.makeText(this@AdminDashboardActivity, "An unexpected error occurred getting class count: ${e.message}", Toast.LENGTH_SHORT).show()
                    Log.e(TAG, "Unexpected error getting class count: ${e.message}", e)
                }
            }
        }
    }

    private fun fetchPostCategoryCount(schoolId: String) {
        lifecycleScope.launch(Dispatchers.IO) {
            try {
                Log.d(TAG, "Fetching post category count for schID: $schoolId...")
                val response = apiService.getPostCategoryCount(schoolId)

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse?.status == "success") {
                            binding.tvPostCategoryCount.text = apiResponse.count.toString()
                            Log.d(TAG, "Post category count loaded: ${apiResponse.count} for School ID: $schoolId")
                        } else {
                            Log.e(TAG, "Failed to get post categories count: ${apiResponse?.message}")
                            binding.tvPostCategoryCount.text = "0"
                            Toast.makeText(this@AdminDashboardActivity, apiResponse?.message ?: "Failed to load post category count.", Toast.LENGTH_SHORT).show()
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "No specific server message.")
                        } catch (e: Exception) {
                            "Error parsing error body."
                        }
                        Log.e(TAG, "API call failed for post categories count: ${response.code()} - $serverMessage")
                        binding.tvPostCategoryCount.text = "!"
                        Toast.makeText(this@AdminDashboardActivity, "Post Category count API failed. Code: ${response.code()} - $serverMessage", Toast.LENGTH_SHORT).show()
                    }
                }
            } catch (e: IOException) {
                Log.e(TAG, "Network error fetching post categories count: ${e.message}", e)
                with(Dispatchers.Main) {
                    binding.tvPostCategoryCount.text = "N/W Err"
                    Toast.makeText(this@AdminDashboardActivity, "Network error fetching post category count: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error fetching post categories count: ${e.message}", e)
                with(Dispatchers.Main) {
                    binding.tvPostCategoryCount.text = "Error"
                    Toast.makeText(this@AdminDashboardActivity, "An unexpected error occurred getting post category count: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    private fun setupCardClickListeners() {
        // Programs: Card click to list, Add icon to add activity
        binding.cardPrograms.setOnClickListener {
            if (schoolId != null && adminId != null) {
                val intent = Intent(this, ProgramListActivity::class.java).apply {
                    putExtra("school_id", schoolId)
                    putExtra("admin_id", adminId)
                }
                programListLauncher.launch(intent) // Using launcher to refresh count on return
            } else {
                Toast.makeText(this, "Cannot view programs: Missing school or admin ID.", Toast.LENGTH_SHORT).show()
            }
        }
        binding.ivAddProgram.setOnClickListener {
            if (schoolId != null && adminId != null) {
                val intent = Intent(this, AddProgramActivity::class.java).apply {
                    putExtra("school_id", schoolId)
                    putExtra("admin_id", adminId)
                }
                startActivity(intent) // No launcher needed if only adding, count refreshes in onResume anyway
            } else {
                Toast.makeText(this, "Cannot add program: Missing school or admin ID.", Toast.LENGTH_SHORT).show()
            }
        }

        // Franchises: Card click to list, Add icon to add activity
        binding.cardFranchises.setOnClickListener {
            if (schoolId != null && adminId != null) {
                val intent = Intent(this, FranchiseListActivity::class.java).apply {
                    putExtra("school_id", schoolId)
                    putExtra("admin_id", adminId)
                }
                franchiseListLauncher.launch(intent) // Using launcher to refresh count on return
            } else {
                Toast.makeText(this, "Cannot view franchises: Missing school or admin ID.", Toast.LENGTH_SHORT).show()
            }
        }
        binding.ivAddFranchise.setOnClickListener {
            if (schoolId != null && adminId != null) {
                val intent = Intent(this, AddFranchiseActivity::class.java).apply {
                    putExtra("school_id", schoolId)
                    putExtra("admin_id", adminId)
                }
                startActivity(intent)
            } else {
                Toast.makeText(this, "Cannot add franchise: Missing school or admin ID.", Toast.LENGTH_SHORT).show()
            }
        }

        // Classes: Card click to list, Add icon to add activity
        binding.cardClasses.setOnClickListener {
            if (schoolId != null && adminId != null) {
                val intent = Intent(this, ClassListActivity::class.java).apply {
                    putExtra("school_id", schoolId)
                    putExtra("admin_id", adminId)
                }
                classListLauncher.launch(intent) // Using launcher to refresh count on return
            } else {
                Toast.makeText(this, "Cannot view classes: Missing school or admin ID.", Toast.LENGTH_SHORT).show()
            }
        }
        binding.ivAddClass.setOnClickListener {
            if (schoolId != null && adminId != null) {
                val intent = Intent(this, AddClassActivity::class.java).apply {
                    putExtra("school_id", schoolId)
                    putExtra("admin_id", adminId)
                }
                startActivity(intent)
            } else {
                Toast.makeText(this, "Cannot add class: Missing school or admin ID.", Toast.LENGTH_SHORT).show()
            }
        }

        // Post Category: Card click to list, Add icon to dialog
        binding.cardPostCategory.setOnClickListener {
            if (schoolId != null && adminId != null) {
                val intent = Intent(this, PostCategoryListActivity::class.java).apply {
                    putExtra("school_id", schoolId)
                    putExtra("admin_id", adminId)
                }
                postCategoryListLauncher.launch(intent) // Using launcher to refresh count on return
            } else {
                Toast.makeText(this, "Cannot view categories: Missing school or admin ID.", Toast.LENGTH_SHORT).show()
            }
        }
        binding.ivAddPostCategory.setOnClickListener {
            showAddPostCategoryDialog() // Dialog for adding category
        }
    }

    private fun showAddPostCategoryDialog() {
        val dialogView = LayoutInflater.from(this).inflate(R.layout.dialog_add_post_category, null)
        val etCategoryName = dialogView.findViewById<EditText>(R.id.et_category_name)

        val dialog = AlertDialog.Builder(this)
            .setTitle("Add New Post Category")
            .setView(dialogView)
            .setPositiveButton("Add") { _, _ ->
                val categoryName = etCategoryName.text.toString().trim()
                if (categoryName.isNotEmpty()) {
                    addPostCategory(categoryName)
                } else {
                    Toast.makeText(this, "Category name cannot be empty.", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel") { dialog, _ ->
                dialog.dismiss()
            }
            .create()

        dialog.show()
    }

    private fun addPostCategory(categoryName: String) {
        val currentSchoolId = schoolId
        if (currentSchoolId == null) {
            Toast.makeText(this, "School ID is missing. Cannot add category.", Toast.LENGTH_LONG).show()
            return
        }

        lifecycleScope.launch(Dispatchers.IO) {
            try {
                val response = apiService.addPostCategory(
                    catName = categoryName,
                    schID = currentSchoolId
                )

                withContext(Dispatchers.Main) {
                    if (response.isSuccessful) {
                        val apiResponse = response.body()
                        if (apiResponse?.status == "success") {
                            Toast.makeText(this@AdminDashboardActivity, apiResponse.message, Toast.LENGTH_SHORT).show()
                            Log.i(TAG, "Post category '${categoryName}' added successfully.")
                            fetchPostCategoryCount(currentSchoolId) // Refresh the count on dashboard
                        } else {
                            val message = apiResponse?.message ?: "Failed to add post category."
                            Toast.makeText(this@AdminDashboardActivity, "Error: $message", Toast.LENGTH_LONG).show()
                            Log.e(TAG, "API failed response: ${response.code()} - $message")
                        }
                    } else {
                        val errorBody = response.errorBody()?.string()
                        val serverMessage = try {
                            JSONObject(errorBody ?: "{}").optString("message", "Failed to add post category due to server error.")
                        } catch (e: Exception) {
                            "Error parsing server error message."
                        }
                        Toast.makeText(this@AdminDashboardActivity, "Server Error: $serverMessage", Toast.LENGTH_LONG).show()
                        Log.e(TAG, "HTTP error: ${response.code()} - $serverMessage")
                    }
                }
            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@AdminDashboardActivity, "Network error: Cannot connect to server.", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Network exception: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@AdminDashboardActivity, "An unexpected error occurred while adding category.", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "General exception: ${e.message}", e)
                }
            }
        }
    }

    private fun setupBottomNavigationView() {
        binding.bottomNavigation.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> {
                    binding.homeContentScrollview.visibility = View.VISIBLE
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
                    Toast.makeText(this, "Navigating to Admin Post Management (TODO)", Toast.LENGTH_SHORT).show()
                    // You will need to create a new activity for managing posts, e.g., AdminPostListActivity
                    // val intent = Intent(this, AdminPostListActivity::class.java).apply {
                    //     putExtra("school_id", schoolId)
                    //     putExtra("admin_id", adminId)
                    // }
                    // startActivity(intent)
                    true
                }
                else -> false
            }
        }
        binding.bottomNavigation.selectedItemId = R.id.nav_home
    }
}
