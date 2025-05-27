// In file: app/src/main/java/com/example/communicationbook/network/ApiService.kt
package com.example.communicationbook.network

import com.example.communicationbook.data.SchoolRequest
import com.google.gson.annotations.SerializedName
import retrofit2.Response
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import retrofit2.http.Body
import retrofit2.http.Field
import retrofit2.http.FormUrlEncoded
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Query

import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor

import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.http.Multipart
import retrofit2.http.Part


interface ApiService {

    @POST("add_school.php")
    suspend fun addSchool(@Body request: SchoolRequest): Response<ApiResponse>

    @GET("get_schools.php")
    suspend fun getSchools(@Query("query") searchQuery: String? = null): Response<SchoolListResponse>

    @GET("get_school_details.php")
    suspend fun getSchoolDetails(@Query("school_id") schoolId: String): Response<SchoolDetailsResponse>

    @FormUrlEncoded
    @POST("update_school_status.php")
    suspend fun updateSchoolStatus(
        @Field("school_id") schoolId: String,
        @Field("status") status: String
    ): Response<ApiResponse>

    @POST("update_school_details.php")
    suspend fun updateSchoolDetails(@Body request: SchoolUpdateRequest): Response<ApiResponse>

    @GET("get_admins_by_school.php")
    suspend fun getAdminsBySchool(@Query("school_id") schoolId: String): Response<AdminListResponse>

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

    @POST("update_admin_details.php")
    suspend fun updateAdminDetails(@Body request: AdminUpdateRequest): Response<ApiResponse>

    @POST("change_admin_password.php") // <--- NEW API ENDPOINT
    suspend fun changeAdminPassword(@Body request: AdminPasswordChangeRequest): Response<ApiResponse>

    @GET("get_main_admin_details.php")
    suspend fun getMainAdminDetails(@Query("madminID") madminID: String): Response<MainAdminDetailsResponse>

    @POST("update_main_admin.php")
    suspend fun updateMainAdmin(@Body request: MainAdminUpdateRequest): Response<ApiResponse>

    @POST("change_main_admin_password.php")
    suspend fun changeMainAdminPassword(@Body request: MainAdminPasswordChangeRequest): Response<ApiResponse>

    @GET("get_admins_by_school.php")
    suspend fun getAdminsBySchool(
        @Query("schID") schID: String,
        @Query("search_query") searchQuery: String? = null
    ): Response<AdminListResponse>

    companion object {
        private const val BASE_URL = "http://10.0.2.2:8080/CommunicationBookAPI/"

        fun create(): ApiService {
            val logging = HttpLoggingInterceptor().apply {
                setLevel(HttpLoggingInterceptor.Level.BODY)
            }

            val httpClient = OkHttpClient.Builder()
                .addInterceptor(logging)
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



data class ApiResponse(
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String,
    @SerializedName("logo_url") val logoUrl: String? = null
)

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
    @SerializedName("status") val status: String,
    @SerializedName("create_date") val createDate: String,
    @SerializedName("theme_color") val themeColor: String,
    @SerializedName("logo_url") val logoUrl: String?
)

data class SchoolDetailsResponse(
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String,
    @SerializedName("school") val school: SchoolDetail?
)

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

// New response for fetching single Admin details
data class AdminDetailsResponse(
    @SerializedName("status") val status: String,
    @SerializedName("message") val message: String,
    @SerializedName("admin") val admin: Admin?
)

// THIS IS THE MISSING DATA CLASS THAT CAUSED THE ERROR
data class SchoolUpdateRequest(
    @SerializedName("school_id") val schoolId: String,
    @SerializedName("school_name") val schoolName: String,
    @SerializedName("school_status") val schoolStatus: String,
    @SerializedName("date") val date: String,
    @SerializedName("theme_color") val themeColor: String,
    @SerializedName("school_logo_base64") val schoolLogoBase64: String? = null // Logo can be optional for update
)

data class AdminUpdateRequest(
    @SerializedName("admin_id") val adminId: String,
    @SerializedName("admin_name") val adminName: String,
    @SerializedName("admin_gmail") val adminGmail: String,
    @SerializedName("admin_phone") val adminPhone: String,
    @SerializedName("admin_status") val adminStatus: String,
    @SerializedName("admin_profile_base64") val adminProfileBase64: String? = null // Optional: for new image
)

data class AdminPasswordChangeRequest(
    @SerializedName("admin_id") val adminId: String,
    @SerializedName("current_password") val currentPassword: String,
    @SerializedName("new_password") val newPassword: String
)

data class MainAdmin(
    val madminID: String,
    val madminName: String,
    val madminGmail: String,
    val madminPassword: String
)

data class MainAdminDetailsResponse(
    val status: String,
    val message: String,
    val mainAdmin: MainAdmin?
)

data class MainAdminUpdateRequest(
    val madminID: String,
    val madminName: String,
    val madminGmail: String
)

data class MainAdminPasswordChangeRequest(
    val madminID: String,
    val currentPassword: String,
    val newPassword: String
)