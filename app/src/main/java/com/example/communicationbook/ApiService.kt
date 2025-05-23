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

// Add these two new imports for OkHttp and the logging interceptor
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor


interface ApiService {

    @POST("add_school.php")
    suspend fun addSchool(@Body request: SchoolRequest): Response<ApiResponse>

    // Endpoint to get the list of schools
    @GET("get_schools.php")
    suspend fun getSchools(@Query("query") searchQuery: String? = null): Response<SchoolListResponse>

    // Endpoint to get a single school's details
    // Now correctly includes theme_color as retrieved from 'schColor' column
    @GET("get_school_details.php")
    suspend fun getSchoolDetails(@Query("school_id") schoolId: String): Response<SchoolDetailsResponse>

    // Endpoint for updating school status (for delete functionality)
    @FormUrlEncoded
    @POST("update_school_status.php")
    suspend fun updateSchoolStatus(
        @Field("school_id") schoolId: String,
        @Field("status") status: String
    ): Response<ApiResponse>

    @POST("update_school_details.php") // New PHP file
    suspend fun updateSchoolDetails(@Body request: SchoolUpdateRequest): Response<ApiResponse>

    @GET("get_admins_by_school.php") // New PHP file
    suspend fun getAdminsBySchool(@Query("school_id") schoolId: String): Response<AdminListResponse>

    companion object {
        // Correct BASE_URL for emulator to access localhost within CommunicationBookAPI directory
        private const val BASE_URL = "http://10.0.2.2:8080/CommunicationBookAPI/"

        fun create(): ApiService {
            // STEP 1: Create a logging interceptor
            val logging = HttpLoggingInterceptor().apply {
                setLevel(HttpLoggingInterceptor.Level.BODY) // Logs request and response bodies
            }

            // STEP 2: Create an OkHttpClient and add the interceptor
            val httpClient = OkHttpClient.Builder()
                .addInterceptor(logging) // Add the interceptor here
                .build()

            // STEP 3: Build Retrofit using the custom OkHttpClient
            val retrofit = Retrofit.Builder()
                .baseUrl(BASE_URL)
                .addConverterFactory(GsonConverterFactory.create())
                .client(httpClient) // Use the client with the interceptor
                .build()
            return retrofit.create(ApiService::class.java)
        }
    }
}

// Data classes remain the same
data class SchoolRequest(
    @SerializedName("school_id") val schoolId: String,
    @SerializedName("school_name") val schoolName: String,
    @SerializedName("school_status") val schoolStatus: String,
    @SerializedName("date") val date: String, // This corresponds to schCreateDate in DB
    @SerializedName("theme_color") val themeColor: String, // This corresponds to schColor in DB
    @SerializedName("school_logo_base64") val schoolLogoBase64: String
)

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

data class SchoolUpdateRequest(
    @SerializedName("school_id") val schoolId: String,
    @SerializedName("school_name") val schoolName: String,
    @SerializedName("school_status") val schoolStatus: String,
    @SerializedName("date") val date: String,
    @SerializedName("theme_color") val themeColor: String,
    @SerializedName("school_logo_base64") val schoolLogoBase64: String? = null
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
    @SerializedName("profile_url") val profileUrl: String? // Nullable if profile might not exist
)