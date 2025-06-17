package com.example.communicationbook.network

import com.example.communicationbook.data.SchoolRequest
import com.google.gson.annotations.SerializedName
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.POST
import retrofit2.http.Part
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

interface ApiService {

    // --- School Management Endpoints ---
    @POST("add_school.php")
    suspend fun addSchool(@Body request: SchoolRequest): Response<ApiResponse>

    @GET("get_schools.php")
    suspend fun getSchools(@Query("query") searchQuery: String? = null): Response<SchoolListResponse>

    // Existing method (keep if used elsewhere)
    @GET("get_school_details.php")
    suspend fun getSchoolDetails(@Query("school_id") schoolId: String): Response<SchoolDetailsResponse>

    // NEW ENDPOINT: For fetching school details specifically by ID from the new PHP file
    @GET("get_school_details_by_id.php")
    suspend fun getSchoolDetailsById(@Query("schID") schoolId: String): Response<SchoolDetailsResponse>

    @FormUrlEncoded
    @POST("update_school_status.php")
    suspend fun updateSchoolStatus(
        @Field("school_id") schoolId: String,
        @Field("status") status: String
    ): Response<ApiResponse>

    @POST("update_school_details.php")
    suspend fun updateSchoolDetails(@Body request: SchoolUpdateRequest): Response<ApiResponse>

    // --- Admin (Non-Main Admin) Management Endpoints ---
    @GET("get_admins_by_school.php")
    suspend fun getAdminsBySchool(
        @Query("schID") schID: String, // Corrected to schID to match PHP
        @Query("search_query") searchQuery: String? = null
    ): Response<AdminListResponse>

    @Multipart
    @POST("add_admin.php")
    suspend fun addAdmin(
        @Part("adminID") adminID: String,
        @Part("schID") schID: String,
        @Part("adminName") adminName: String,
        @Part("adminPhone") adminPhone: String,
        @Part("adminGmail") adminGmail: String,
        @Part("adminPassword") adminPassword: String,
        @Part("adminStatus") adminStatus: String,
        @Part adminProfile: MultipartBody.Part?
    ): Response<ApiResponse>

    @FormUrlEncoded
    @POST("update_admin_status.php")
    suspend fun updateAdminStatus(
        @Field("admin_id") adminId: String,
        @Field("status") status: String
    ): Response<ApiResponse>

    // Existing getAdminDetails (keep if used elsewhere for a different purpose)
    @GET("get_admin_details.php")
    suspend fun getAdminDetails(@Query("admin_id") adminId: String): Response<AdminDetailsResponse>

    // NEW: Get Admin Profile Endpoint (if it's different from general details)
    @GET("get_admin_profile.php")
    suspend fun getAdminProfile(@Query("admin_id") adminId: String): Response<AdminDetailsResponse>

    @POST("update_admin_profile.php")
    suspend fun updateAdminDetails(@Body request: AdminUpdateRequest): Response<ApiResponse>

    // Existing: This is likely for Main Admin interacting with Admin passwords
    @POST("change_admin_password.php")
    suspend fun changeAdminPassword(@Body request: AdminPasswordChangeRequest): Response<ApiResponse>

    // NEW: For an Admin changing THEIR OWN password
    @POST("change_password_by_admin.php") // <--- NEW ENDPOINT for Admin's self-password change
    suspend fun changePasswordForAdmin(@Body request: AdminPasswordChangeRequest): Response<ApiResponse>


    // --- Main Admin Management Endpoints ---
    @GET("get_main_admin_details.php")
    suspend fun getMainAdminDetails(@Query("madminID") madminID: String): Response<MainAdminDetailsResponse>

    @POST("update_main_admin.php")
    suspend fun updateMainAdmin(@Body request: MainAdminUpdateRequest): Response<ApiResponse>

    @POST("change_main_admin_password.php")
    suspend fun changeMainAdminPassword(@Body request: MainAdminPasswordChangeRequest): Response<ApiResponse>

    // --- Login Endpoints ---
    @POST("madmin_login.php")
    suspend fun mainAdminLogin(@Body request: LoginRequest): Response<MainAdminLoginResponse>

    @POST("admin_login.php")
    suspend fun adminLogin(@Body request: LoginRequest): Response<AdminLoginResponse>

    // --- Franchise Endpoints ---
    @POST("add_franchise.php")
    suspend fun addFranchise(@Body request: FranchiseRequest): Response<ApiResponse>

    @GET("get_franchises.php")
    suspend fun getFranchisesBySchoolAndStatus(
        @Query("schID") schID: String,
        @Query("frStatus") frStatus: String = "Active"
    ): Response<FranchiseListResponse>

    @FormUrlEncoded
    @POST("update_franchise_status.php")
    suspend fun updateFranchiseStatus(
        @Field("frID") frID: String,
        @Field("frStatus") frStatus: String
    ): Response<ApiResponse>

    @GET("get_franchise_details.php")
    suspend fun getFranchiseDetails(@Query("frID") frID: String): Response<FranchiseDetailsResponse>

    @POST("update_franchise_details.php")
    suspend fun updateFranchiseDetails(@Body request: FranchiseUpdateRequest): Response<ApiResponse>

    @POST("add_program.php")
    suspend fun addProgram(@Body request: AddProgramRequest): Response<ProgramAddResponse>


    @POST("add_frapro.php")
    suspend fun addFraPro(@Body request: AddFraProRequest): Response<ApiResponse>

    @GET("get_program_count_by_school.php")
    suspend fun getProgramCountBySchool(@Query("schID") schID: String): Response<ProgramCountResponse>

    @GET("get_programs_by_school.php")
    suspend fun getProgramsBySchoolId(
        @Query("schID") schID: String
    ): Response<ProgramListResponse>

    @GET("get_class_count_by_school.php")
    suspend fun getClassCountBySchool(@Query("schID") schID: String): Response<ClassCountResponse>

    @POST("update_program_status.php")
    suspend fun updateProgramStatus(
        @Body request: ProgramStatusUpdateRequest
    ): Response<ApiResponse>



    @GET("get_program_details_by_id.php")
    suspend fun getProgramDetailsById(@Query("pgID") programId: String): Response<ProgramDetailsResponse>

    @POST("update_program.php")
    suspend fun updateProgram(@Body request: UpdateProgramRequest): Response<ApiResponse>

    @POST("add_class.php")
    suspend fun addClass(@Body request: AddClassRequest): Response<AddClassResponse>

    @GET("get_classes_by_school.php")
    suspend fun getClassesBySchoolId(@Query("schID") schID: String): Response<ClassesResponse>

    // New endpoint to fetch class details by class ID
    @GET("get_class_details.php")
    suspend fun getClassDetailsById(@Query("clID") clID: String): Response<ClassDetailsResponse>

    // New endpoint to update class status (deactivate)
    @POST("update_class_status.php")
    suspend fun updateClassStatus(@Body request: ClassStatusUpdateRequest): Response<UpdateClassResponse>

    // New endpoint to update class details
    @POST("update_class.php")
    suspend fun updateClass(@Body request: UpdateClassRequest): Response<UpdateClassResponse>

    @Multipart
    @POST("add_teacher.php")
    suspend fun addTeacher(
        @Part("trName") trName: String,
        @Part("trPosition") trPosition: String,
        @Part("trMail") trMail: String,
        @Part("trPassword") trPassword: String,
        @Part("trStatus") trStatus: String,
        @Part("schID") schID: String,
        @Part trProfile: MultipartBody.Part? // Optional image part
    ): Response<AddTeacherResponse>

    @GET("get_teachers.php")
    suspend fun getTeachers(
        @Query("schID") schID: String,
        @Query("trStatus") trStatus: String = "Active"

    ): Response<TeacherListResponse>

    // Endpoint to get details of a single teacher
    @GET("get_teacher_details.php")
    suspend fun getTeacherDetails(@Query("trID") trID: String): Response<TeacherDetailsResponse>

    // Endpoint to update teacher status (deactivate/activate)
    @FormUrlEncoded
    @POST("update_teacher_status.php")
    suspend fun updateTeacherStatus(
        @Field("trID") trID: String,
        @Field("trStatus") trStatus: String
    ): Response<ApiResponse>

    // Endpoint to update teacher details (name, position, email, profile)
    @Multipart
    @POST("update_teacher.php")
    suspend fun updateTeacher(
        @Part("trID") trID: String,
        @Part("trName") trName: String,
        @Part("trPosition") trPosition: String,
        @Part("trMail") trMail: String,
        @Part("trStatus") trStatus: String, // Ensure status is passed, e.g., keep it "Active"
        @Part trProfile: MultipartBody.Part? // Optional new profile image
    ): Response<ApiResponse>

    // --- NEW ENDPOINT FOR TEACHER PASSWORD CHANGE ---
    @POST("change_teacher_password.php")
    suspend fun changeTeacherPassword(@Body request: TeacherPasswordChangeRequest): Response<ApiResponse>
    // --- END NEW ENDPOINT ---

    companion object {
        const val BASE_URL = "http://10.0.2.2:8080/CommunicationBookAPI/"

        fun create(): ApiService {
            val logging = HttpLoggingInterceptor().apply {
                setLevel(HttpLoggingInterceptor.Level.BODY)
            }

            val httpClient = OkHttpClient.Builder()
                .addInterceptor(logging)
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(30, TimeUnit.SECONDS)
                .build()

            val retrofit = Retrofit.Builder()
                .baseUrl(BASE_URL)
                .addConverterFactory(GsonConverterFactory.create())
                .client(httpClient)
                .build()
            return retrofit.create(ApiService::class.java)
        }
    }
}

// --- NEW DATA CLASS FOR TEACHER PASSWORD CHANGE REQUEST ---
data class TeacherPasswordChangeRequest(
    @SerializedName("trID") val trID: String,
    @SerializedName("currentPassword") val currentPassword: String,
    @SerializedName("newPassword") val newPassword: String
)
// --- END NEW DATA CLASS ---


// --- Existing Data Classes (provided for completeness, ensure they are in ApiService.kt or imported) ---

// Generic response for simple success/failure messages
data class ApiResponse(
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String,
    @SerializedName("logo_url") val logoUrl: String? = null
)

// --- School Related Data Classes ---
data class SchoolListResponse(
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String,
    @SerializedName("schools") val schools: List<School>
)

data class School(
    @SerializedName("id") val id: String,
    @SerializedName("name") val name: String,
    @SerializedName("logo_url") val logoUrl: String?
)

data class SchoolDetail(
    @SerializedName("id") val id: String,
    @SerializedName("name") val name: String,
    @SerializedName("logo_url") val logoUrl: String?,
    @SerializedName("status") val status: String? = null,
    @SerializedName("create_date") val createDate: String? = null,
    @SerializedName("theme_color") val themeColor: String? = null
)

data class SchoolDetailsResponse(
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String,
    @SerializedName("school") val school: SchoolDetail?
)

data class SchoolUpdateRequest(
    @SerializedName("school_id") val schoolId: String,
    @SerializedName("school_name") val schoolName: String,
    @SerializedName("school_status") val schoolStatus: String,
    @SerializedName("date") val date: String,
    @SerializedName("theme_color") val themeColor: String,
    @SerializedName("school_logo_base64") val schoolLogoBase64: String? = null
)

// --- Admin Related Data Classes ---
data class AdminListResponse(
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String,
    @SerializedName("admins") val admins: List<Admin>
)

data class Admin(
    @SerializedName("id") val id: String,
    @SerializedName("name") val name: String,
    @SerializedName("gmail") val gmail: String,
    @SerializedName("phone") val phone: String,
    @SerializedName("profile_url") val profileUrl: String?,
    @SerializedName("status") val status: String,
    @SerializedName("school_id") val schoolId: String?
)

data class AdminDetailsResponse(
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String,
    @SerializedName("admin") val admin: Admin?
)

data class AdminUpdateRequest(
    @SerializedName("admin_id") val adminId: String,
    @SerializedName("admin_name") val adminName: String,
    @SerializedName("admin_gmail") val adminGmail: String,
    @SerializedName("admin_phone") val adminPhone: String,
    @SerializedName("admin_status") val adminStatus: String,
    @SerializedName("admin_profile_base64") val adminProfileBase64: String? = null
)

// This data class is used for BOTH Admin's self-change and Main Admin's reset/change of an Admin
data class AdminPasswordChangeRequest(
    @SerializedName("admin_id") val adminId: String,
    @SerializedName("current_password") val currentPassword: String,
    @SerializedName("new_password") val newPassword: String
)

// --- Main Admin Related Data Classes ---
data class MainAdmin(
    @SerializedName("madminID") val madminID: String,
    @SerializedName("madminName") val madminName: String,
    @SerializedName("madminGmail") val madminGmail: String,
    @SerializedName("madminPassword") val madminPassword: String
)

data class MainAdminDetailsResponse(
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String,
    @SerializedName("mainAdmin") val mainAdmin: MainAdmin?
)

data class MainAdminUpdateRequest(
    @SerializedName("madminID") val madminID: String,
    @SerializedName("madminName") val madminName: String,
    @SerializedName("madminGmail") val madminGmail: String
)

data class MainAdminPasswordChangeRequest(
    @SerializedName("madminID") val madminID: String,
    @SerializedName("currentPassword") val currentPassword: String,
    @SerializedName("new_password") val newPassword: String
)

// --- Login Endpoints ---
data class LoginRequest(
    @SerializedName("email") val email: String,
    @SerializedName("password") val password: String
)

data class MainAdminLoginResponse(
    @SerializedName("success") val success: Boolean,
    @SerializedName("message") val message: String,
    @SerializedName("user_id") val userId: String? = null,
    @SerializedName("email") val email: String? = null
)

data class AdminLoginResponse(
    @SerializedName("success") val success: Boolean,
    @SerializedName("message") val message: String,
    @SerializedName("admin_info") val adminInfo: AdminLoginInfo?
)

data class AdminLoginInfo(
    @SerializedName("admin_id") val adminId: String,
    @SerializedName("email") val email: String,
    @SerializedName("name") val name: String,
    @SerializedName("school_id") val schoolId: String
)

// --- Franchise Specific Data Classes ---
data class FranchiseRequest(
    @SerializedName("frName") val frName: String,
    @SerializedName("frAddress") val frAddress: String,
    @SerializedName("frPhone") val frPhone: String,
    @SerializedName("frGmail") val frGmail: String,
    @SerializedName("frStatus") val frStatus: String,
    @SerializedName("schID") val schID: String,
    @SerializedName("adminID") val adminID: String
)

data class Franchise(
    @SerializedName("frID") val frID: String,
    @SerializedName("frName") val frName: String,
    @SerializedName("frAddress") val frAddress: String,
    @SerializedName("frPhone") val frPhone: String,
    @SerializedName("frGmail") val frGmail: String,
    @SerializedName("frStatus") val frStatus: String,
    @SerializedName("schID") val schID: String,
    @SerializedName("adminID") val adminID: String
)

data class FranchiseListResponse(
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String,
    @SerializedName("franchises") val franchises: List<Franchise>?
)

data class FranchiseDetailsResponse(
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String,
    @SerializedName("franchise") val franchise: Franchise?
)

data class FranchiseUpdateRequest(
    @SerializedName("frID") val frID: String,
    @SerializedName("frName") val frName: String,
    @SerializedName("frAddress") val frAddress: String,
    @SerializedName("frPhone") val frPhone: String,
    @SerializedName("frGmail") val frGmail: String,
    @SerializedName("frStatus") val frStatus: String

)

// For adding a new program
data class AddProgramRequest(
    @SerializedName("pgName") val pgName: String,
    @SerializedName("pgStatus") val pgStatus: String
)

// Response for adding a program
data class ProgramAddResponse(
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String,
    @SerializedName("pgId") val pgId: String? // Include the newly generated Program ID
)

// For linking a program to a franchise
data class AddFraProRequest(
    @SerializedName("frID") val frID: String,
    @SerializedName("pgID") val pgID: String
)

data class ProgramCountResponse(
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String,
    @SerializedName("count") val count: Int // Assuming PHP returns a direct count
)

data class Program(
    @SerializedName("pgID") val pgID: String,
    @SerializedName("pgName") val pgName: String,
    @SerializedName("pgStatus") val pgStatus: String,
    @SerializedName("frName") val frName: String,
    @SerializedName("created_at") val programCreatedAt: String
)

data class ProgramListResponse(
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String,
    @SerializedName("programs") val programs: List<Program>?
)

data class ProgramStatusUpdateRequest(
    @SerializedName("pgID") val pgID: String,
    @SerializedName("pgStatus") val pgStatus: String
)

// Data class for fetching single program details
data class ProgramDetailsResponse(
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String,
    @SerializedName("program") val program: ProgramDetail? = null, // Detail for a single program
    @SerializedName("selected_franchises") val selectedFranchises: List<SelectedFranchise>? = null // List of linked franchises
)

data class ProgramDetail(
    @SerializedName("pgID") val pgID: String,
    @SerializedName("pgName") val pgName: String,
    @SerializedName("pgStatus") val pgStatus: String,
    @SerializedName("created_at") val createdAt: String
)

data class SelectedFranchise(
    @SerializedName("frID") val frID: String,
    @SerializedName("frName") val frName: String
)

data class UpdateProgramRequest(
    @SerializedName("pgID") val pgID: String,
    @SerializedName("pgName") val pgName: String,
    @SerializedName("pgStatus") val pgStatus: String,
    @SerializedName("selectedFranchiseIDs") val selectedFranchiseIDs: List<String>
)

// class
data class ClassCountResponse(
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String,
    @SerializedName("count") val count: Int
)

data class AddClassRequest(
    @SerializedName("clName") val clName: String,
    @SerializedName("clStatus") val clStatus: String,
    @SerializedName("pgID") val pgID: String // Program ID for the class
)

// For adding a class response
data class AddClassResponse(
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String,
    @SerializedName("clID") val clID: String? // Newly generated class ID
)


// For fetching classes
data class Class(
    @SerializedName("clID") val clID: String,
    @SerializedName("clName") val clName: String,
    @SerializedName("clStatus") val clStatus: String,
    @SerializedName("pgID") val pgID: String, // Program ID associated with the class
    @SerializedName("pgName") val pgName: String? = null, // Program Name (optional, fetched via join)
    @SerializedName("classCreatedAt") val classCreatedAt: String? = null // Created at timestamp
)

data class ClassesResponse(
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String,
    @SerializedName("classes") val classes: List<Class>?
)

// For getting class details
data class ClassDetailsResponse(
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String,
    @SerializedName("classObj") val classObj: Class? // Using 'classObj' to avoid Kotlin keyword 'class'
)

// For updating class status (deactivate/activate)
data class ClassStatusUpdateRequest(
    @SerializedName("clID") val clID: String,
    @SerializedName("clStatus") val clStatus: String
)

// For updating class details
data class UpdateClassRequest(
    @SerializedName("clID") val clID: String,
    @SerializedName("clName") val clName: String,
    @SerializedName("clStatus") val clStatus: String,
    @SerializedName("pgID") val pgID: String
)

data class UpdateClassResponse(
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String
)

data class AddTeacherResponse(
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String,
    @SerializedName("trID") val trID: String? = null,
    @SerializedName("profile_url") val profileUrl: String? = null
)

data class Teacher(
    @SerializedName("trID") val trID: String,
    @SerializedName("trName") val trName: String,
    @SerializedName("trPosition") val trPosition: String,
    @SerializedName("trMail") val trMail: String,
    @SerializedName("trStatus") val trStatus: String,
    @SerializedName("trProfile") val trProfileUrl: String?
)

data class TeacherListResponse(
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String,
    @SerializedName("teachers") val teachers: List<Teacher>?
)

data class TeacherDetailsResponse(
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String,
    @SerializedName("teacher") val teacher: Teacher?
)
