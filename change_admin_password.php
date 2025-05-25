<?php
// TEMPORARY: Enable full error reporting for debugging
ini_set('display_errors', 1); // Crucial: Enable error display for immediate feedback
error_reporting(E_ALL); // Report all errors
ini_set('log_errors', 1);
ini_set('error_log', 'C:/xampp/apache/logs/error.log'); // Adjust this path as needed

header("Content-Type: application/json"); // Indicate that the response is JSON

include 'db_connect.php'; // Ensure this file exists and defines your DB credentials

// Create connection
$conn = new mysqli($servername, $username, $password, $dbname);

// Check connection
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
    error_log("Invalid JSON input for password change: " . $json);
    echo json_encode(["status" => "error", "message" => "Invalid JSON input."]);
    exit();
}

// Extract and TRIM data fields to remove any leading/trailing whitespace
$adminId = trim($data['admin_id'] ?? '');
$currentPassword = trim($data['current_password'] ?? '');
$newPassword = trim($data['new_password'] ?? '');

error_log("DEBUG PHP (change_admin_password.php): Received Admin ID: '" . $adminId . "'");
error_log("DEBUG PHP (change_admin_password.php): Received current_password (trimmed from Android): '" . $currentPassword . "'");
error_log("DEBUG PHP (change_admin_password.php): Received new_password (trimmed from Android): '" . $newPassword . "'"); // Be cautious logging new password in production

// --- Input Validation ---
if (empty($adminId) || empty($currentPassword) || empty($newPassword)) {
    error_log("DEBUG PHP (change_admin_password.php): Missing required fields for password change. Admin ID: '$adminId', Current Pass: '" . (!empty($currentPassword) ? 'Present' : 'Missing') . "', New Pass: '" . (!empty($newPassword) ? 'Present' : 'Missing') . "'");
    echo json_encode(["status" => "error", "message" => "Missing required fields for password change."]);
    $conn->close();
    exit();
}

// 1. Verify current password
$sql = "SELECT adminPassword FROM admin WHERE adminID = ?";
$stmt = $conn->prepare($sql);
if ($stmt === false) {
    error_log("DEBUG PHP (change_admin_password.php): Prepare failed for current password verification: " . $conn->error);
    echo json_encode(["status" => "error", "message" => "Failed to prepare statement for verification."]);
    $conn->close();
    exit();
}
$stmt->bind_param("s", $adminId);
$stmt->execute();
$result = $stmt->get_result();

if ($result->num_rows === 0) {
    error_log("DEBUG PHP (change_admin_password.php): Admin ID not found during password change attempt: " . $adminId);
    echo json_encode(["status" => "error", "message" => "Admin ID not found."]);
    $stmt->close();
    $conn->close();
    exit();
}

$row = $result->fetch_assoc();
$hashedCurrentPasswordFromDB = $row['adminPassword']; // The stored hash

error_log("DEBUG PHP (change_admin_password.php): Stored hashed password from DB: '" . $hashedCurrentPasswordFromDB . "'");
error_log("DEBUG PHP (change_admin_password.php): Length of stored hash: " . strlen($hashedCurrentPasswordFromDB));
error_log("DEBUG PHP (change_admin_password.php): Attempting password_verify(user_input: '$currentPassword', db_hash: '$hashedCurrentPasswordFromDB')");
error_log("DEBUG PHP (change_admin_password.php): Length of user input password: " . strlen($currentPassword));
// Also try to hash the currentPassword received from Android for comparison (for debugging ONLY)
$debug_hash_of_input = password_hash($currentPassword, PASSWORD_DEFAULT);
error_log("DEBUG PHP (change_admin_password.php): Debug hash of current_password from Android: '" . $debug_hash_of_input . "'");


// Use password_verify to check the current password against the stored hash
if (!password_verify($currentPassword, $hashedCurrentPasswordFromDB)) {
    error_log("DEBUG PHP (change_admin_password.php): Password verification FAILED for Admin ID: " . $adminId);
    // Add specific checks for common issues
    if (strlen($hashedCurrentPasswordFromDB) < 60 || !str_starts_with($hashedCurrentPasswordFromDB, '$2y$')) {
        error_log("DEBUG PHP (change_admin_password.php): Stored password is NOT a valid bcrypt hash format.");
    }
    echo json_encode(["status" => "error", "message" => "Incorrect current password."]);
    $conn->close();
    exit();
}

error_log("DEBUG PHP (change_admin_password.php): Password verification SUCCESS for Admin ID: " . $adminId);

// 2. Hash the new password
$hashedNewPassword = password_hash($newPassword, PASSWORD_DEFAULT);

error_log("DEBUG PHP (change_admin_password.php): Hashed new password: '" . $hashedNewPassword . "'");

// 3. Update the password in the database
$sql = "UPDATE admin SET adminPassword = ? WHERE adminID = ?";
$stmt = $conn->prepare($sql);
if ($stmt === false) {
    error_log("DEBUG PHP (change_admin_password.php): Prepare failed for new password update: " . $conn->error);
    echo json_encode(["status" => "error", "message" => "Failed to prepare statement for update."]);
    $conn->close();
    exit();
}
$stmt->bind_param("ss", $hashedNewPassword, $adminId);

if ($stmt->execute()) {
    if ($stmt->affected_rows > 0) {
        error_log("DEBUG PHP (change_admin_password.php): Admin password updated successfully for ID: " . $adminId);
        echo json_encode(["status" => "success", "message" => "Password changed successfully!"]);
    } else {
        error_log("DEBUG PHP (change_admin_password.php): Password was not changed (possibly same as old or no match) for ID: " . $adminId);
        echo json_encode(["status" => "info", "message" => "Password was not changed. It might be the same as the old one."]);
    }
} else {
    error_log("DEBUG PHP (change_admin_password.php): Failed to update admin password for ID: " . $adminId . " Error: " . $stmt->error);
    echo json_encode(["status" => "error", "message" => "Failed to change password: " . $stmt->error]);
}

// --- Close Connections ---
$stmt->close();
$conn->close();

?>