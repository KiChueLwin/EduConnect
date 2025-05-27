<?php
// TEMPORARY: Enable full error reporting for debugging
ini_set('display_errors', 1);
error_reporting(E_ALL);
ini_set('log_errors', 1);
ini_set('error_log', 'C:/xampp/apache/logs/error.log'); // Adjust this path as needed

header("Content-Type: application/json"); // Indicate that the response is JSON

include 'db_connect.php'; // Your database connection file

$conn = new mysqli($servername, $username, $password, $dbname);

if ($conn->connect_error) {
    error_log("DB Connection Failed: " . $conn->connect_error);
    echo json_encode(["status" => "error", "message" => "Database connection failed."]);
    exit();
}

// --- Receive Data from Android (JSON POST Body) ---
$json = file_get_contents('php://input');
$data = json_decode($json, true);

// Check if JSON decoding was successful
if ($data === null) {
    error_log("Invalid JSON input for main admin password change: " . $json);
    echo json_encode(["status" => "error", "message" => "Invalid JSON input."]);
    exit();
}

// Extract and TRIM data fields
$madminID = trim($data['madminID'] ?? '');
$currentPassword = trim($data['currentPassword'] ?? '');
$newPassword = trim($data['newPassword'] ?? '');

error_log("DEBUG PHP (change_main_admin_password.php): Received Main Admin ID: '" . $madminID . "'");
error_log("DEBUG PHP (change_main_admin_password.php): Received Current Password: '" . $currentPassword . "'");
error_log("DEBUG PHP (change_main_admin_password.php): Received New Password: '" . $newPassword . "'");


// --- Input Validation ---
if (empty($madminID) || empty($currentPassword) || empty($newPassword)) {
    error_log("DEBUG PHP (change_main_admin_password.php): Missing required fields for password change.");
    echo json_encode(["status" => "error", "message" => "All fields are required."]);
    $conn->close();
    exit();
}

// --- Step 1: Verify current password (plain text comparison) ---
$sql_check = "SELECT madminPassword FROM mainadmin WHERE madminID = ?";
$stmt_check = $conn->prepare($sql_check);

if ($stmt_check === false) {
    error_log("DEBUG PHP (change_main_admin_password.php): Prepare check failed: " . $conn->error);
    echo json_encode(["status" => "error", "message" => "Failed to prepare verification statement."]);
    $conn->close();
    exit();
}

$stmt_check->bind_param("s", $madminID);
$stmt_check->execute();
$result_check = $stmt_check->get_result();

if ($result_check->num_rows === 0) {
    error_log("DEBUG PHP (change_main_admin_password.php): Main Admin ID not found: " . $madminID);
    echo json_encode(["status" => "error", "message" => "Main Admin not found."]);
    $stmt_check->close();
    $conn->close();
    exit();
}

$row = $result_check->fetch_assoc();
$storedPassword = $row['madminPassword'];
$stmt_check->close();

// Direct plain text comparison
if ($currentPassword !== $storedPassword) {
    error_log("DEBUG PHP (change_main_admin_password.php): Incorrect current password for ID: " . $madminID);
    echo json_encode(["status" => "error", "message" => "Incorrect current password."]);
    $conn->close();
    exit();
}

// --- Step 2: Update password (plain text update) ---
$sql_update = "UPDATE mainadmin SET madminPassword = ? WHERE madminID = ?";
$stmt_update = $conn->prepare($sql_update);

if ($stmt_update === false) {
    error_log("DEBUG PHP (change_main_admin_password.php): Prepare update failed: " . $conn->error);
    echo json_encode(["status" => "error", "message" => "Failed to prepare update statement."]);
    $conn->close();
    exit();
}

$stmt_update->bind_param("ss", $newPassword, $madminID);

if ($stmt_update->execute()) {
    if ($stmt_update->affected_rows > 0) {
        error_log("DEBUG PHP (change_main_admin_password.php): Main Admin password updated successfully for ID: " . $madminID);
        echo json_encode(["status" => "success", "message" => "Password changed successfully!"]);
    } else {
        error_log("DEBUG PHP (change_main_admin_password.php): No changes made or password is same for ID: " . $madminID);
        echo json_encode(["status" => "info", "message" => "New password is the same as the current password or no changes made."]);
    }
} else {
    error_log("DEBUG PHP (change_main_admin_password.php): Failed to update password for ID: " . $madminID . " Error: " . $stmt_update->error);
    echo json_encode(["status" => "error", "message" => "Failed to change password: " . $stmt_update->error]);
}

$stmt_update->close();
$conn->close();
?>