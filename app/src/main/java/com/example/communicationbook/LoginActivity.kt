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
import com.example.communicationbook.network.TeacherLoginResponse
import com.example.communicationbook.network.ParentLoginResponse
import com.example.communicationbook.network.StudentLoginResponse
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


    companion object {
        private const val TAG = "LoginActivity"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityLoginBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnLogin.setOnClickListener {
            val email = binding.txtEmail.text.toString().trim()
            val password = binding.txtPassword.text.toString().trim()

            if (email.isEmpty() || password.isEmpty()) {
                Toast.makeText(this, "Please enter email and password", Toast.LENGTH_SHORT).show()
                Log.e(TAG, "Email or password empty.")
            } else {
                Log.d(TAG, "Attempting login for email: $email")
                attemptLogin(email, password)
            }
        }
    }

    private fun attemptLogin(email: String, password: String) {
        // Using GlobalScope for simplicity, but lifecycleScope is recommended in real apps
        // to tie coroutine lifecycle to Activity/Fragment.
        GlobalScope.launch(Dispatchers.IO) {
            try {
                val loginRequest = LoginRequest(email, password)

                // 1. Attempt Main Admin Login
                Log.d(TAG, "Calling mainAdminLogin API...")
                val mainAdminResponse: Response<MainAdminLoginResponse> = apiService.mainAdminLogin(loginRequest)
                if (mainAdminResponse.isSuccessful) {
                    val mainAdminBody = mainAdminResponse.body()
                    if (mainAdminBody != null && mainAdminBody.success) {
                        Log.d(TAG, "Main Admin Login Successful. Message: ${mainAdminBody.message}")
                        withContext(Dispatchers.Main) {
                            Toast.makeText(this@LoginActivity, mainAdminBody.message, Toast.LENGTH_LONG).show()
                            navigateToMainAdminDashboard(mainAdminBody.userId, mainAdminBody.email)
                        }
                        return@launch // Exit coroutine as login is successful
                    }
                }
                Log.d(TAG, "Main Admin Login failed, attempting Admin Login...")

                // 2. Attempt Regular Admin Login
                val adminResponse: Response<AdminLoginResponse> = apiService.adminLogin(loginRequest)
                if (adminResponse.isSuccessful) {
                    val adminBody = adminResponse.body()
                    if (adminBody != null && adminBody.success) {
                        Log.d(TAG, "Admin Login Successful. Message: ${adminBody.message}")
                        withContext(Dispatchers.Main) {
                            Toast.makeText(this@LoginActivity, adminBody.message, Toast.LENGTH_LONG).show()
                            adminBody.adminInfo?.let { adminInfo ->
                                navigateToAdminDashboard(adminInfo.adminId, adminInfo.email, adminInfo.name, adminInfo.schoolId)
                            } ?: run {
                                Toast.makeText(this@LoginActivity, "Admin info missing after successful login.", Toast.LENGTH_LONG).show()
                                Log.e(TAG, "Admin info is null after successful admin login.")
                            }
                        }
                        return@launch // Exit coroutine as login is successful
                    }
                }
                Log.d(TAG, "Admin Login failed, attempting Teacher Login...")

                // 3. Attempt Teacher Login (NEW)
                val teacherResponse: Response<TeacherLoginResponse> = apiService.teacherLogin(loginRequest)
                if (teacherResponse.isSuccessful) {
                    val teacherBody = teacherResponse.body()
                    if (teacherBody != null && teacherBody.success) {
                        Log.d(TAG, "Teacher Login Successful. Message: ${teacherBody.message}")
                        withContext(Dispatchers.Main) {
                            Toast.makeText(this@LoginActivity, teacherBody.message, Toast.LENGTH_LONG).show()
                            teacherBody.teacherInfo?.let { teacherInfo ->
                                navigateToTeacherDashboard(teacherInfo.trID, teacherInfo.trName, teacherInfo.trMail, teacherInfo.schID)
                            } ?: run {
                                Toast.makeText(this@LoginActivity, "Teacher info missing after successful login.", Toast.LENGTH_LONG).show()
                                Log.e(TAG, "Teacher info is null after successful teacher login.")
                            }
                        }
                        return@launch // Exit coroutine as login is successful
                    }
                }
                Log.d(TAG, "Teacher Login failed, attempting Parent Login...")

                // 4. Attempt Parent Login (NEW)
                val parentResponse: Response<ParentLoginResponse> = apiService.parentLogin(loginRequest)
                if (parentResponse.isSuccessful) {
                    val parentBody = parentResponse.body()
                    if (parentBody != null && parentBody.success) {
                        Log.d(TAG, "Parent Login Successful. Message: ${parentBody.message}")
                        withContext(Dispatchers.Main) {
                            Toast.makeText(this@LoginActivity, parentBody.message, Toast.LENGTH_LONG).show()
                            parentBody.parentInfo?.let { parentInfo ->
                                navigateToParentDashboard(parentInfo.parID, parentInfo.parName, parentInfo.parGmail, parentInfo.schID)
                            } ?: run {
                                Toast.makeText(this@LoginActivity, "Parent info missing after successful login.", Toast.LENGTH_LONG).show()
                                Log.e(TAG, "Parent info is null after successful parent login.")
                            }
                        }
                        return@launch // Exit coroutine as login is successful
                    }
                }
                Log.d(TAG, "Parent Login failed, attempting Student Login...")

                // 5. Attempt Student Login (NEW)
                val studentResponse: Response<StudentLoginResponse> = apiService.studentLogin(loginRequest)
                if (studentResponse.isSuccessful) {
                    val studentBody = studentResponse.body()
                    if (studentBody != null && studentBody.success) {
                        Log.d(TAG, "Student Login Successful. Message: ${studentBody.message}")
                        withContext(Dispatchers.Main) {
                            Toast.makeText(this@LoginActivity, studentBody.message, Toast.LENGTH_LONG).show()
                            studentBody.studentInfo?.let { studentInfo ->
                                navigateToStudentDashboard(studentInfo.stID, studentInfo.stName, studentInfo.stGmail, studentInfo.parID, studentInfo.schID)
                            } ?: run {
                                Toast.makeText(this@LoginActivity, "Student info missing after successful login.", Toast.LENGTH_LONG).show()
                                Log.e(TAG, "Student info is null after successful student login.")
                            }
                        }
                        return@launch // Exit coroutine as login is successful
                    }
                }
                Log.d(TAG, "Student Login failed.")


                // If all attempts fail
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@LoginActivity, "Login failed: Invalid credentials or unrecognized account type.", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "All login attempts failed for email: $email")
                }

            } catch (e: IOException) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@LoginActivity, "Network error: Cannot connect to server. Check URL and server status.", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Network error during login: ${e.message}", e)
                }
            } catch (e: Exception) {
                withContext(Dispatchers.Main) {
                    Toast.makeText(this@LoginActivity, "An unexpected error occurred: ${e.message}", Toast.LENGTH_LONG).show()
                    Log.e(TAG, "Unexpected error during login: ${e.message}", e)
                }
            }
        }
    }

    // --- Navigation Functions ---
    private fun navigateToMainAdminDashboard(userId: String?, email: String?) {
        val intent = Intent(this@LoginActivity, SchoolListActivity::class.java).apply {
            putExtra("user_id", userId)
            putExtra("email", email)
            putExtra("user_role", "main_admin")
        }
        startActivity(intent)
        finish()
    }

    private fun navigateToAdminDashboard(adminId: String, email: String, name: String, schoolId: String) {
        val intent = Intent(this@LoginActivity, AdminDashboardActivity::class.java).apply {
            putExtra("admin_id", adminId)
            putExtra("email", email)
            putExtra("name", name)
            putExtra("school_id", schoolId)
            putExtra("user_role", "admin")
        }
        startActivity(intent)
        finish()
    }

    // Placeholder navigation for Teacher
    private fun navigateToTeacherDashboard(trID: String, trName: String, trMail: String, schID: String) {
        // TODO: Create TeacherDashboardActivity
        val intent = Intent(this@LoginActivity, TeacherDashboardActivity::class.java).apply {
            putExtra("trID", trID)
            putExtra("trName", trName)
            putExtra("trMail", trMail)
            putExtra("schID", schID)
            putExtra("user_role", "teacher")
        }
        startActivity(intent)
        finish()
        Toast.makeText(this, "Navigating to Teacher Dashboard (TODO)", Toast.LENGTH_SHORT).show()
    }

    // Placeholder navigation for Parent
    private fun navigateToParentDashboard(parID: String, parName: String, parGmail: String, schID: String) {
        // TODO: Create ParentDashboardActivity
        val intent = Intent(this@LoginActivity, ParentDashboardActivity::class.java).apply {
            putExtra("parID", parID)
            putExtra("parName", parName)
            putExtra("parGmail", parGmail)
            putExtra("schID", schID)
            putExtra("user_role", "parent")
        }
        startActivity(intent)
        finish()
        Toast.makeText(this, "Navigating to Parent Dashboard (TODO)", Toast.LENGTH_SHORT).show()
    }

    // Placeholder navigation for Student
    private fun navigateToStudentDashboard(stID: String, stName: String, stGmail: String, parID: String, schID: String) {
        // TODO: Create StudentDashboardActivity
        val intent = Intent(this@LoginActivity, StudentDashboardActivity::class.java).apply {
            putExtra("stID", stID)
            putExtra("stName", stName)
            putExtra("stGmail", stGmail)
            putExtra("parID", parID)
            putExtra("schID", schID)
            putExtra("user_role", "student")
        }
        startActivity(intent)
        finish()
        Toast.makeText(this, "Navigating to Student Dashboard (TODO)", Toast.LENGTH_SHORT).show()
    }
}
