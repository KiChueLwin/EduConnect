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
import android.os.Parcelable



interface ApiService {

    // --- School Management Endpoints
    @POST("add_school.php")
    suspend fun addSchool(@Body request: SchoolRequest): Response<ApiResponse>

    @GET("get_schools.php")
    suspend fun getSchools(@Query("query") searchQuery: String? = null): Response<SchoolListResponse>

    @GET("get_school_details.php")
    suspend fun getSchoolDetails(@Query("school_id") schoolId: String): Response<SchoolDetailsResponse>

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

    // --- Admin (Non-Main Admin) Management Endpoints
    @GET("get_admins_by_school.php")
    suspend fun getAdminsBySchool(
        @Query("schID") schID: String,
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

    @GET("get_admin_details.php")
    suspend fun getAdminDetails(@Query("admin_id") adminId: String): Response<AdminDetailsResponse>

    @GET("get_admin_profile.php")
    suspend fun getAdminProfile(@Query("admin_id") adminId: String): Response<AdminDetailsResponse>

    @POST("update_admin_profile.php")
    suspend fun updateAdminDetails(@Body request: AdminUpdateRequest): Response<ApiResponse>

    @POST("change_admin_password.php")
    suspend fun changeAdminPassword(@Body request: AdminPasswordChangeRequest): Response<ApiResponse>

    @POST("change_password_by_admin.php") // For Admin changing THEIR OWN password
    suspend fun changePasswordForAdmin(@Body request: AdminPasswordChangeRequest): Response<ApiResponse>

    // --- Main Admin Management Endpoints
    @GET("get_main_admin_details.php")
    suspend fun getMainAdminDetails(@Query("madminID") madminID: String): Response<MainAdminDetailsResponse>

    @POST("update_main_admin.php")
    suspend fun updateMainAdmin(@Body request: MainAdminUpdateRequest): Response<ApiResponse>

    @POST("change_main_admin_password.php")
    suspend fun changeMainAdminPassword(@Body request: MainAdminPasswordChangeRequest): Response<ApiResponse>

    // --- Login Endpoints
    @POST("madmin_login.php")
    suspend fun mainAdminLogin(@Body request: LoginRequest): Response<MainAdminLoginResponse>

    @POST("admin_login.php")
    suspend fun adminLogin(@Body request: LoginRequest): Response<AdminLoginResponse>

    // --- Franchise Endpoints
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

    @GET("get_class_details.php")
    suspend fun getClassDetailsById(@Query("clID") clID: String): Response<ClassDetailsResponse>

    @POST("update_class_status.php")
    suspend fun updateClassStatus(@Body request: ClassStatusUpdateRequest): Response<UpdateClassResponse>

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
        @Part trProfile: MultipartBody.Part?
    ): Response<AddTeacherResponse>

    @GET("get_teachers.php")
    suspend fun getTeachers(
        @Query("schID") schID: String,
        @Query("trStatus") trStatus: String = "Active"
    ): Response<TeacherListResponse>

    @GET("get_teacher_details.php")
    suspend fun getTeacherDetails(@Query("trID") trID: String): Response<TeacherDetailsResponse>

    @FormUrlEncoded
    @POST("update_teacher_status.php")
    suspend fun updateTeacherStatus(
        @Field("trID") trID: String,
        @Field("trStatus") trStatus: String
    ): Response<ApiResponse>

    @Multipart
    @POST("update_teacher.php")
    suspend fun updateTeacher(
        @Part("trID") trID: String,
        @Part("trName") trName: String,
        @Part("trPosition") trPosition: String,
        @Part("trMail") trMail: String,
        @Part("trStatus") trStatus: String,
        @Part trProfile: MultipartBody.Part?
    ): Response<ApiResponse>

    @POST("change_teacher_password.php")
    suspend fun changeTeacherPassword(@Body request: TeacherPasswordChangeRequest): Response<ApiResponse>

    // --- PARENT MANAGEMENT ENDPOINTS ---
    @Multipart
    @POST("add_parent.php")
    suspend fun addParent(
        @Part("parName") parName: String,
        @Part("parPhone") parPhone: String,
        @Part("parNRC") parNRC: String,
        @Part("parAddress") parAddress: String,
        @Part("parGmail") parGmail: String,
        @Part("parPassword") parPassword: String,
        @Part("parStatus") parStatus: String,
        @Part("schID") schID: String,
        @Part parProfile: MultipartBody.Part?
    ): Response<AddParentResponse>

    @GET("get_parents.php")
    suspend fun getParents(
        @Query("schID") schID: String,
        @Query("parStatus") parStatus: String = "Active"
    ): Response<ParentListResponse>

    @GET("get_parent_details.php")
    suspend fun getParentDetails(@Query("parID") parID: String): Response<ParentDetailsResponse>

    @FormUrlEncoded
    @POST("update_parent_status.php")
    suspend fun updateParentStatus(
        @Field("parID") parID: String,
        @Field("parStatus") parStatus: String
    ): Response<ApiResponse>

    @FormUrlEncoded
    @POST("reset_teacher_password.php")
    suspend fun resetTeacherPassword(
        @Field("trID") trID: String
    ): Response<ApiResponse>

    @FormUrlEncoded
    @POST("reset_parent_password.php")
    suspend fun resetParentPassword(
        @Field("parID") parID: String
    ): Response<ApiResponse>

    @Multipart
    @POST("add_student.php")
    suspend fun addStudent(
        @Part("stName") stName: String,
        @Part("stDob") stDob: String,
        @Part("stAddress") stAddress: String,
        @Part("stGmail") stGmail: String,
        @Part("stPassword") stPassword: String,
        @Part("stStatus") stStatus: String,
        @Part("parID") parID: String,
        @Part("schID") schID: String,
        @Part stProfile: MultipartBody.Part?
    ): Response<AddStudentResponse>


    @GET("get_students.php")
    suspend fun getStudents(
        @Query("schID") schoolId: String,
        @Query("stStatus") studentStatus: String = "Active"
    ): Response<GetStudentsResponse>

    @FormUrlEncoded
    @POST("update_student_status.php")
    suspend fun updateStudentStatus(
        @Field("stID") stID: String,
        @Field("stStatus") stStatus: String
    ): Response<AddStudentResponse>

    @FormUrlEncoded
    @POST("reset_student_password.php")
    suspend fun resetStudentPassword(
        @Field("stID") stID: String
    ): Response<AddStudentResponse>



    companion object {
        const val BASE_URL = "http://10.0.2.2:8080/CommunicationBookAPI/"

        fun create(): ApiService {
            val logging = HttpLoggingInterceptor().apply {
                setLevel(HttpLoggingInterceptor.Level.BODY) // Logs request and response bodies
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

// --- ALL DATA CLASSES (CONTINUED) ---

// Generic response for simple success/failure messages
data class ApiResponse(
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String,
    @SerializedName("logo_url") val logoUrl: String? = null // General purpose for any logo/profile url
)

// School Related
// Reconfirm `SchoolRequest` import if it's external, otherwise move its definition here.
// Assuming SchoolRequest is correctly imported from `com.example.communicationbook.data.SchoolRequest`
// If it's a data class that should also be here, then you'd need to define it below.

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

// Admin (Non-Main Admin) Related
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

data class AdminPasswordChangeRequest(
    @SerializedName("admin_id") val adminId: String,
    @SerializedName("current_password") val currentPassword: String,
    @SerializedName("new_password") val newPassword: String
)

// Main Admin Related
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

// Login Related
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

// Franchise Specific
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

// Program Related
data class AddProgramRequest(
    @SerializedName("pgName") val pgName: String,
    @SerializedName("pgStatus") val pgStatus: String
)

data class ProgramAddResponse(
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String,
    @SerializedName("pgId") val pgId: String?
)

data class AddFraProRequest(
    @SerializedName("frID") val frID: String,
    @SerializedName("pgID") val pgID: String
)

data class ProgramCountResponse(
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String,
    @SerializedName("count") val count: Int
)

data class Program(
    @SerializedName("pgID") val pgID: String,
    @SerializedName("pgName") val pgName: String,
    @SerializedName("pgStatus") val pgStatus: String,
    @SerializedName("frName") val frName: String, // Assuming this comes from a join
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

data class ProgramDetailsResponse(
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String,
    @SerializedName("program") val program: ProgramDetail? = null,
    @SerializedName("selected_franchises") val selectedFranchises: List<SelectedFranchise>? = null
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

// Class Related
data class ClassCountResponse(
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String,
    @SerializedName("count") val count: Int
)

data class AddClassRequest(
    @SerializedName("clName") val clName: String,
    @SerializedName("clStatus") val clStatus: String,
    @SerializedName("pgID") val pgID: String
)

data class AddClassResponse(
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String,
    @SerializedName("clID") val clID: String?
)

data class Class(
    @SerializedName("clID") val clID: String,
    @SerializedName("clName") val clName: String,
    @SerializedName("clStatus") val clStatus: String,
    @SerializedName("pgID") val pgID: String,
    @SerializedName("pgName") val pgName: String? = null,
    @SerializedName("classCreatedAt") val classCreatedAt: String? = null
)

data class ClassesResponse(
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String,
    @SerializedName("classes") val classes: List<Class>?
)

data class ClassDetailsResponse(
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String,
    @SerializedName("classObj") val classObj: Class?
)

data class ClassStatusUpdateRequest(
    @SerializedName("clID") val clID: String,
    @SerializedName("clStatus") val clStatus: String
)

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

// Teacher Related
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

data class TeacherPasswordChangeRequest(
    @SerializedName("trID") val trID: String,
    @SerializedName("currentPassword") val currentPassword: String,
    @SerializedName("newPassword") val newPassword: String
)

// Parent Related
data class AddParentResponse( // Note: This might be redundant if ApiResponse can cover it
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String,
    @SerializedName("parID") val parID: String? = null,
    @SerializedName("profile_url") val profileUrl: String? = null
)

data class Parent(
    @SerializedName("parID") val parID: String,
    @SerializedName("parName") val parName: String,
    @SerializedName("parPhone") val parPhone: String,
    @SerializedName("parNRC") val parNRC: String,
    @SerializedName("parAddress") val parAddress: String,
    @SerializedName("parGmail") val parGmail: String,
    @SerializedName("parStatus") val parStatus: String,
    @SerializedName("parProfile") val parProfileUrl: String?,
    @SerializedName("schID") val schID: String
)

data class ParentListResponse(
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String,
    @SerializedName("parents") val parents: List<Parent>?
)

data class ParentDetailsResponse(
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String,
    @SerializedName("parent") val parent: Parent?
)

// --- STUDENT MANAGEMENT DATA CLASSES (NEWLY ADDED) ---

data class Student(
    @SerializedName("stID") val stID: String,
    @SerializedName("stName") val stName: String,
    @SerializedName("stDob") val stDob: String,
    @SerializedName("stAddress") val stAddress: String,
    @SerializedName("stGmail") val stGmail: String,
    @SerializedName("stStatus") val stStatus: String,
    @SerializedName("stProfile") val stProfile: String?,
    @SerializedName("parID") val parID: String,
    @SerializedName("schID") val schID: String
)


data class GetStudentsResponse(
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String,
    @SerializedName("students") val students: List<Student>?
)


data class AddStudentResponse( // Reused for Add/Update/Reset Student response
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String,
    @SerializedName("stID") val stID: String? = null, // Option
    @SerializedName("profile_url") val profileUrl: String? = null
)
// --- END STUDENT MANAGEMENT DATA CLASSES ---