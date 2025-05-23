<?php

ini_set('display_errors', 0); // Crucial: Disable error display to prevent warnings/errors in JSON output
error_reporting(0); // Optional: Disable all error reporting for production, or specify levels to log to a file

header("Content-Type: application/json"); // Indicate that the response is JSON

include 'db_connect.php'; // Ensure this file exists and defines your DB credentials

// Create connection
$conn = new mysqli($servername, $username, $password, $dbname);

// Check connection
if ($conn->connect_error) {
    echo json_encode(["status" => "error", "message" => "Database connection failed: " . $conn->connect_error]);
    exit();
}

// --- Receive Data from Android (JSON POST Body) ---
$json = file_get_contents('php://input');
$data = json_decode($json, true);

// Check if JSON decoding was successful
if ($data === null) {
    echo json_encode(["status" => "error", "message" => "Invalid JSON input."]);
    exit();
}

// Extract data fields
$schId = $data['school_id'] ?? '';
$schName = $data['school_name'] ?? '';
$schStatus = $data['school_status'] ?? '';
$schCreateDate = $data['date'] ?? '';
$schColor = $data['theme_color'] ?? '';
$schLogoBase64 = $data['school_logo_base64'] ?? ''; // Optional: for new image upload

// --- Input Validation ---
if (empty($schId) || empty($schName) || empty($schStatus) || empty($schCreateDate) || empty($schColor)) {
    echo json_encode(["status" => "error", "message" => "Missing required fields for update. School ID, Name, Status, Date, and Theme Color are required."]);
    exit();
}

// --- Handle Image Upload (if a new image is provided) ---
$schLogoPath = null;
$updateLogo = false; // Flag to check if logo needs updating

if (!empty($schLogoBase64)) {
    $schLogoBase64 = preg_replace('/^data:image\/\w+;base64,/', '', $schLogoBase64);
    $schLogoBase64 = str_replace(' ', '+', $schLogoBase64);

    $decodedImage = base64_decode($schLogoBase64);

    if ($decodedImage === false) {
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
            echo json_encode(["status" => "error", "message" => "Unsupported image format for update: " . $mimeType]);
            $conn->close();
            exit();
    }

    $filename = $schId . '_' . time() . '.' . $extension;
    $upload_dir = 'uploads/school_logos/';

    if (!is_dir($upload_dir)) {
        if (!mkdir($upload_dir, 0755, true)) {
            echo json_encode(["status" => "error", "message" => "Failed to create upload directory for update."]);
            $conn->close();
            exit();
        }
    }

    $schLogoPath = $upload_dir . $filename;

    if (!file_put_contents($schLogoPath, $decodedImage)) {
        echo json_encode(["status" => "error", "message" => "Failed to save new image file on server."]);
        $conn->close();
        exit();
    }
    $updateLogo = true; // Set flag to update logo path in DB
}

// --- Update Data in Database ---
$sql_fields = "schName = ?, schStatus = ?, schCreateDate = ?, schColor = ?";
$bind_types = "ssss"; // For schName, schStatus, schCreateDate, schColor
$bind_params = [$schName, $schStatus, $schCreateDate, $schColor]; // Initialize with core params

if ($updateLogo) {
    $sql_fields .= ", schLogo = ?";
    $bind_types .= "s"; // For schLogo
    $bind_params[] = $schLogoPath; // Add logo path to bind params
}

$sql = "UPDATE school SET $sql_fields WHERE schID = ?"; // Table name 'school' (singular)
$bind_types .= "s"; // For schID (last parameter)
$bind_params[] = $schId; // Add schId to bind params

$stmt = $conn->prepare($sql);

if ($stmt === false) {
    echo json_encode(["status" => "error", "message" => "Prepare failed for update: " . $conn->error . " SQL: " . $sql]);
    $conn->close();
    exit();
}

// Dynamically bind parameters using call_user_func_array
// All values in $bind_params are already variables, so this should work without reference issues.
// The warning you saw earlier was likely due to PHP's specific behavior with call_user_func_array
// and arguments that aren't strict variables from the source.
// This approach (populating an array and then merging) is common.
call_user_func_array([$stmt, 'bind_param'], array_merge([$bind_types], $bind_params));


// Execute statement
if ($stmt->execute()) {
    if ($stmt->affected_rows > 0) {
        echo json_encode(["status" => "success", "message" => "School details updated successfully!"]);
    } else {
        echo json_encode(["status" => "info", "message" => "No changes detected or school ID not found."]);
    }
} else {
    echo json_encode(["status" => "error", "message" => "Failed to update school details: " . $stmt->error]);
}

// --- Close Connections ---
$stmt->close();
$conn->close();

?>