// In a new file: app/src/main/java/com/example/communicationbook/data/SchoolRequest.kt
package com.example.communicationbook.data

import com.google.gson.annotations.SerializedName

data class SchoolRequest(
    @SerializedName("school_id") val schoolId: String,
    @SerializedName("school_name") val schoolName: String,
    @SerializedName("school_status") val schoolStatus: String,
    @SerializedName("date") val date: String,
    @SerializedName("theme_color") val themeColor: String,
    @SerializedName("school_logo_base64") val schoolLogoBase64: String // This will be the base64 image string
)