<?php
header("Content-Type: application/json"); // Indicate that the response is JSON
ini_set('display_errors', 1); // For debugging: display errors during development
error_reporting(E_ALL); // For debugging: report all errors

include 'db_connect.php'; // Ensure this file exists and defines your DB credentials

// Create connection
$conn = new mysqli($servername, $username, $password, $dbname);

// Check connection
if ($conn->connect_error) {
    echo json_encode(["status" => "error", "message" => "Connection failed: " . $conn->connect_error]);
    exit();
}

// --- Receive Data from Android ---
// Get the raw POST data (JSON body)
$json = file_get_contents('php://input');
$data = json_decode($json, true); // Decode JSON into an associative array

// Check if JSON decoding was successful
if ($data === null) {
    echo json_encode(["status" => "error", "message" => "Invalid JSON input."]);
    exit();
}

// Extract data fields, using names sent from Android
$schId = $data['school_id'] ?? '';
$schName = $data['school_name'] ?? '';
$schStatus = $data['school_status'] ?? '';
$schCreateDate = $data['date'] ?? '';
$schColor = $data['theme_color'] ?? ''; // This is your schColor in DB
$schLogoBase64 = $data['school_logo_base64'] ?? '';

// --- Input Validation (Basic) ---
if (empty($schId) || empty($schName) || empty($schStatus) || empty($schCreateDate) || empty($schColor) || empty($schLogoBase64)) {
    echo json_encode(["status" => "error", "message" => "All fields (except logo if optional) are required. Missing: " .
        (empty($schId) ? 'schId ' : '') .
        (empty($schName) ? 'schName ' : '') .
        (empty($schStatus) ? 'schStatus ' : '') .
        (empty($schCreateDate) ? 'schCreateDate ' : '') .
        (empty($schColor) ? 'schColor ' : '') .
        (empty($schLogoBase64) ? 'schLogoBase64 ' : '')
    ]);
    exit();
}

// --- Handle Image Upload (Base64) ---
$schLogoPath = null;
if (!empty($schLogoBase64)) {
    // Remove "data:image/png;base64," or "data:image/jpeg;base64," prefix if present
    $schLogoBase64 = preg_replace('/^data:image\/\w+;base64,/', '', $schLogoBase64);
    $schLogoBase64 = str_replace(' ', '+', $schLogoBase64); // Replace spaces with pluses for correct decoding

    $decodedImage = base64_decode($schLogoBase64);

    if ($decodedImage === false) {
        echo json_encode(["status" => "error", "message" => "Failed to decode base64 image."]);
        $conn->close();
        exit();
    }

    // Determine image type and extension using finfo
    $finfo = new finfo(FILEINFO_MIME_TYPE);
    $mimeType = $finfo->buffer($decodedImage);
    $extension = '';

    switch ($mimeType) {
        case 'image/jpeg':
            $extension = 'jpg';
            break;
        case 'image/png':
            $extension = 'png';
            break;
        case 'image/gif':
            $extension = 'gif';
            break;
        default:
            echo json_encode(["status" => "error", "message" => "Unsupported image format: " . $mimeType]);
            $conn->close();
            exit();
    }

    // Generate a unique filename using school ID and timestamp for better uniqueness
    $filename = $schId . '_' . time() . '.' . $extension;
    // !!! IMPORTANT: Set your image upload directory here !!!
    // This path should be relative to your PHP script, or an absolute path
    $upload_dir = 'uploads/school_logos/';
    // Make sure this directory exists and is writable by the web server (e.g., chmod 755 or 777)

    if (!is_dir($upload_dir)) {
        if (!mkdir($upload_dir, 0755, true)) { // Create directory recursively if it doesn't exist
            echo json_encode(["status" => "error", "message" => "Failed to create upload directory."]);
            $conn->close();
            exit();
        }
    }

    $schLogoPath = $upload_dir . $filename; // This is the path to store in the DB

    if (!file_put_contents($schLogoPath, $decodedImage)) {
        echo json_encode(["status" => "error", "message" => "Failed to save image file on server."]);
        $conn->close();
        exit();
    }
} else {
    echo json_encode(["status" => "error", "message" => "School logo base64 data is empty."]);
    exit();
}

// --- Insert Data into Database ---
// SQL query to insert data.
// Column names adjusted to match your 'school' table: schID, schName, schStatus, schCreateDate, schColor, schLogo
$sql = "INSERT INTO school (schID, schName, schStatus, schCreateDate, schColor, schLogo)
         VALUES (?, ?, ?, ?, ?, ?)"; // 6 placeholders for 6 columns

// Prepare statement
$stmt = $conn->prepare($sql);

if ($stmt === false) {
    echo json_encode(["status" => "error", "message" => "Prepare failed: " . $conn->error . " SQL: " . $sql]);
    $conn->close();
    exit();
}

// Bind parameters
// 'ssssss' corresponds to:
// 1. schID (string) - $schId
// 2. schName (string) - $schName
// 3. schStatus (string) - $schStatus
// 4. schCreateDate (string) - $schCreateDate
// 5. schColor (string) - $schColor (from Android's theme_color)
// 6. schLogo (string - path to file) - $schLogoPath
$stmt->bind_param("ssssss", $schId, $schName, $schStatus, $schCreateDate, $schColor, $schLogoPath);

// Execute statement
if ($stmt->execute()) {
    echo json_encode(["status" => "success", "message" => "School added successfully!", "logo_url" => $schLogoPath]);
} else {
    // Check for duplicate entry error (e.g., if schID is UNIQUE)
    if ($stmt->errno == 1062) { // MySQL error code for duplicate entry
        echo json_encode(["status" => "error", "message" => "Failed to add school: Duplicate School ID. Please use a unique ID."]);
    } else {
        echo json_encode(["status" => "error", "message" => "Failed to add school: " . $stmt->error]);
    }
}

// --- Close Connections ---
$stmt->close();
$conn->close();

?>