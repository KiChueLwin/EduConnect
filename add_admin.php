<?php
// TEMPORARY: Enable full error reporting for debugging
ini_set('display_errors', 1);
error_reporting(E_ALL);
ini_set('log_errors', 1);

ini_set('error_log', 'C:/xampp/apache/logs/error.log'); 

header("Content-Type: application/json");

include 'db_connect.php'; 

$conn = new mysqli($servername, $username, $password, $dbname);

if ($conn->connect_error) {
    error_log("DB Connection Failed: " . $conn->connect_error);
    echo json_encode(["status" => "error", "message" => "Database connection failed: " . $conn->connect_error]);
    exit();
}


$adminID = trim($_POST['adminID'] ?? '', "\"'\t\n\r\0\x0B"); 
$schID = trim($_POST['schID'] ?? '', "\"'\t\n\r\0\x0B");     
$adminName = trim($_POST['adminName'] ?? '', "\"'\t\n\r\0\x0B"); 
$adminPhone = trim($_POST['adminPhone'] ?? '', "\"'\t\n\r\0\x0B"); 
$adminGmail = trim($_POST['adminGmail'] ?? '', "\"'\t\n\r\0\x0B"); 
$adminPassword = trim($_POST['adminPassword'] ?? '', "\"'\t\n\r\0\x0B"); 
$adminStatus = trim($_POST['adminStatus'] ?? 'Active', "\"'\t\n\r\0\x0B"); 

// Log received and cleaned IDs for debugging
error_log("DEBUG: add_admin.php - Received adminID: '" . ($_POST['adminID'] ?? 'NULL') . "'");
error_log("DEBUG: add_admin.php - Cleaned adminID: '" . $adminID . "'");
error_log("DEBUG: add_admin.php - Cleaned schID: '" . $schID . "'");


// Basic validation for required fields
if (empty($adminID) || empty($schID) || empty($adminName) || empty($adminGmail) || empty($adminPassword)) {
    echo json_encode(["status" => "error", "message" => "Required fields (Admin ID, School ID, Name, Gmail, Password) are missing."]);
    $conn->close();
    exit();
}

// Handle profile image upload
$adminProfilePath = null;
if (isset($_FILES['adminProfile']) && $_FILES['adminProfile']['error'] == UPLOAD_ERR_OK) {
    $target_dir = "uploads/admin_profiles/";
    if (!is_dir($target_dir)) {
        
        if (!mkdir($target_dir, 0755, true)) { 
            error_log("Failed to create upload directory: " . $target_dir);
            echo json_encode(["status" => "error", "message" => "Failed to create upload directory."]);
            $conn->close();
            exit();
        }
    }

    $file_extension = pathinfo($_FILES['adminProfile']['name'], PATHINFO_EXTENSION);
    $file_name = uniqid('admin_profile_') . '.' . $file_extension; // Unique file name
    $target_file = $target_dir . $file_name;

    // File size check (5MB max)
    if ($_FILES['adminProfile']['size'] > 5 * 1024 * 1024) {
        echo json_encode(["status" => "error", "message" => "File is too large (max 5MB)."]);
        $conn->close();
        exit();
    }

    // Allowed file types
    $allowed_types = ['jpg', 'jpeg', 'png', 'gif'];
    if (!in_array(strtolower($file_extension), $allowed_types)) {
        echo json_encode(["status" => "error", "message" => "Sorry, only JPG, JPEG, PNG & GIF files are allowed."]);
        $conn->close();
        exit();
    }

    if (move_uploaded_file($_FILES['adminProfile']['tmp_name'], $target_file)) {
        $adminProfilePath = $target_file; // Store the relative path
    } else {
        error_log("Failed to move uploaded file. Error: " . $_FILES['adminProfile']['error'] . " | Temp name: " . $_FILES['adminProfile']['tmp_name'] . " | Target file: " . $target_file);
        echo json_encode(["status" => "error", "message" => "Failed to upload profile image. Check server permissions and file size settings."]);
        $conn->close();
        exit();
    }
}

$hashedPassword = password_hash($adminPassword, PASSWORD_DEFAULT);


$check_adminID_sql = "SELECT adminID FROM admin WHERE adminID = ?";
$stmt_check_admin = $conn->prepare($check_adminID_sql);
if ($stmt_check_admin === false) {
    error_log("Prepare failed for adminID check: " . $conn->error);
    echo json_encode(["status" => "error", "message" => "Internal server error (adminID check prepare)."]);
    $conn->close();
    exit();
}
$stmt_check_admin->bind_param("s", $adminID);
$stmt_check_admin->execute();
$result_check_admin = $stmt_check_admin->get_result();

if ($result_check_admin->num_rows > 0) {
    error_log("DEBUG: Admin ID '" . $adminID . "' already exists.");
    echo json_encode(["status" => "error", "message" => "Admin ID '" . $adminID . "' already exists. Please choose a different one."]);
    $stmt_check_admin->close();
    $conn->close();
    exit();
}
$stmt_check_admin->close();

// --- Check if schID exists in the school table ---
$check_schID_sql = "SELECT schID FROM school WHERE schID = ?";
$stmt_check_school = $conn->prepare($check_schID_sql);

if ($stmt_check_school === false) {
    error_log("Prepare failed for schID check: " . $conn->error);
    echo json_encode(["status" => "error", "message" => "Internal server error (schID check prepare)."]);
    $conn->close();
    exit();
}

$stmt_check_school->bind_param("s", $schID);
$stmt_check_school->execute();
$result_check_school = $stmt_check_school->get_result();

if ($result_check_school->num_rows == 0) {
    error_log("DEBUG: School ID '" . $schID . "' not found in 'school' table.");
    echo json_encode(["status" => "error", "message" => "School ID '" . $schID . "' not found. Cannot add admin."]);
    $stmt_check_school->close();
    $conn->close();
    exit();
} else {
    error_log("DEBUG: School ID '" . $schID . "' found. Proceeding with admin insertion.");
}
$stmt_check_school->close();



$sql = "INSERT INTO admin (adminID, adminName, adminPhone, adminGmail, adminPassword, adminProfile, adminStatus, schID) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
$stmt = $conn->prepare($sql);

if ($stmt === false) {
    error_log("Prepare failed for admin insert: " . $conn->error);
    echo json_encode(["status" => "error", "message" => "Failed to prepare statement: " . $conn->error]);
    $conn->close();
    exit();
}

// Bind parameters

$stmt->bind_param("ssssssss", $adminID, $adminName, $adminPhone, $adminGmail, $hashedPassword, $adminProfilePath, $adminStatus, $schID);

// Execute statement
if ($stmt->execute()) {
    echo json_encode(["status" => "success", "message" => "Admin added successfully!"]);
} else {
    // Check for duplicate entry error specifically 
    if ($stmt->errno == 1062) { // MySQL error code for duplicate entry
        error_log("Failed to add admin: Duplicate entry for Admin ID '" . $adminID . "'.");
        echo json_encode(["status" => "error", "message" => "Failed to add admin: Duplicate Admin ID. Please use a unique ID."]);
    } else {
        error_log("Execute failed for admin insert: " . $stmt->error);
        echo json_encode(["status" => "error", "message" => "Failed to add admin: " . $stmt->error]);
    }
}

$stmt->close();
$conn->close();

?>