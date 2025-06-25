<?php
ini_set('display_errors', 0); // Crucial: Disable error display to prevent warnings/errors in JSON output
error_reporting(0); // Optional: Disable all error reporting for production, or specify levels to log to a file
ini_set('log_errors', 1);
ini_set('error_log', 'C:/xampp/apache/logs/php_error.log'); // Adjust this path as needed

header("Content-Type: application/json"); // Indicate that the response is JSON

include 'db_connect.php'; // Ensure this file exists and defines your DB credentials

// Create connection
$conn = new mysqli($servername, $username, $password, $dbname);

// Check connection
if ($conn->connect_error) {
    error_log("DB Connection Failed: " . $conn->connect_error);
    echo json_encode(["status" => "error", "message" => "Database connection failed: " . $conn->connect_error]);
    exit();
}

// --- Receive Data from Android (JSON POST Body) ---
$json = file_get_contents('php://input');
$data = json_decode($json, true);

// Check if JSON decoding was successful
if ($data === null) {
    error_log("Invalid JSON input: " . $json);
    echo json_encode(["status" => "error", "message" => "Invalid JSON input."]);
    exit();
}

// Extract data fields - Adjusted for Admin fields
$adminId = $data['admin_id'] ?? '';
$adminName = $data['admin_name'] ?? '';
$adminGmail = $data['admin_gmail'] ?? '';
$adminPhone = $data['admin_phone'] ?? '';
$adminStatus = $data['admin_status'] ?? '';
$adminProfileBase64 = $data['admin_profile_base64'] ?? ''; // Optional: for new image upload

error_log("DEBUG: update_admin_details.php - Received data: " . print_r($data, true));

// --- Input Validation ---
if (empty($adminId) || empty($adminName) || empty($adminGmail) || empty($adminPhone) || empty($adminStatus)) {
    error_log("Missing required fields for admin update. Admin ID, Name, Gmail, Phone, and Status are required.");
    echo json_encode(["status" => "error", "message" => "Missing required fields for update. Admin ID, Name, Gmail, Phone, and Status are required."]);
    exit();
}

// --- Handle Image Upload (if a new image is provided) ---
$adminProfilePath = null;
$updateProfile = false; // Flag to check if profile image needs updating

if (!empty($adminProfileBase64)) {
    $adminProfileBase64 = preg_replace('/^data:image\/\w+;base64,/', '', $adminProfileBase64);
    $adminProfileBase64 = str_replace(' ', '+', $adminProfileBase64);

    $decodedImage = base64_decode($adminProfileBase64);

    if ($decodedImage === false) {
        error_log("Failed to decode base64 admin profile image for update.");
        echo json_encode(["status" => "error", "message" => "Failed to decode base64 image for update."]);
        $conn->close();
        exit();
    }

    $finfo = new finfo(FILEINFO_MIME_TYPE);
    $mimeType = $finfo->buffer($decodedImage);
    $extension = '';

    switch ($mimeType) {
        case 'image/jpeg': $extension = 'jpg'; break;
        case 'image/png': $extension = 'png'; break;
        case 'image/gif': $extension = 'gif'; break;
        default:
            error_log("Unsupported image format for admin profile update: " . $mimeType);
            echo json_encode(["status" => "error", "message" => "Unsupported image format for update: " . $mimeType]);
            $conn->close();
            exit();
    }

    $filename = 'admin_' . $adminId . '_' . time() . '.' . $extension; // More specific filename
    $upload_dir = 'uploads/admin_profiles/'; // Dedicated directory for admin profiles

    if (!is_dir($upload_dir)) {
        if (!mkdir($upload_dir, 0755, true)) {
            error_log("Failed to create upload directory for admin profiles.");
            echo json_encode(["status" => "error", "message" => "Failed to create upload directory for update."]);
            $conn->close();
            exit();
        }
    }

    $adminProfilePath = $upload_dir . $filename;

    if (!file_put_contents($adminProfilePath, $decodedImage)) {
        error_log("Failed to save new admin profile image file on server.");
        echo json_encode(["status" => "error", "message" => "Failed to save new image file on server."]);
        $conn->close();
        exit();
    }
    $updateProfile = true; // Set flag to update profile path in DB
}

// --- Update Data in Database ---
// Adjusted column names to match your 'admin' table
$sql_fields = "adminName = ?, adminPhone = ?, adminGmail = ?, adminStatus = ?";
$bind_types = "ssss"; // For adminName, adminPhone, adminGmail, adminStatus
$bind_params = [$adminName, $adminPhone, $adminGmail, $adminStatus]; // Initialize with core params

if ($updateProfile) {
    $sql_fields .= ", adminProfile = ?"; // Column for admin profile image path
    $bind_types .= "s"; // For adminProfile
    $bind_params[] = $adminProfilePath; // Add profile path to bind params
}

$sql = "UPDATE admin SET $sql_fields WHERE adminID = ?"; // Table name 'admin'
$bind_types .= "s"; // For adminID (last parameter)
$bind_params[] = $adminId; // Add adminId to bind params

$stmt = $conn->prepare($sql);

if ($stmt === false) {
    error_log("Prepare failed for admin update: " . $conn->error . " SQL: " . $sql);
    echo json_encode(["status" => "error", "message" => "Failed to prepare statement for update: " . $conn->error]);
    $conn->close();
    exit();
}

// Dynamically bind parameters
call_user_func_array([$stmt, 'bind_param'], array_merge([$bind_types], $bind_params));


// Execute statement
if ($stmt->execute()) {
    if ($stmt->affected_rows > 0) {
        error_log("Admin details updated successfully for ID: " . $adminId);
        echo json_encode(["status" => "success", "message" => "Admin details updated successfully!"]);
    } else {
        error_log("No changes detected or admin ID not found: " . $adminId);
        echo json_encode(["status" => "info", "message" => "No changes detected or admin ID not found."]);
    }
} else {
    error_log("Failed to update admin details for ID: " . $adminId . " Error: " . $stmt->error);
    echo json_encode(["status" => "error", "message" => "Failed to update admin details: " . $stmt->error]);
}

// --- Close Connections ---
$stmt->close();
$conn->close();

?>