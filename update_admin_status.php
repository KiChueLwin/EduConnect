<?php
header("Content-Type: application/json"); // Indicate that the response is JSON
ini_set('display_errors', 1); // For debugging: display errors during development
error_reporting(E_ALL); // For debugging: report all errors
ini_set('log_errors', 1);
ini_set('error_log', 'C:/xampp/apache/logs/error.log'); // Adjust this path as needed

include 'db_connect.php'; // Ensure this file exists and defines your DB credentials

// Create connection
$conn = new mysqli($servername, $username, $password, $dbname);

// Check connection
if ($conn->connect_error) {
    error_log("DB Connection Failed: " . $conn->connect_error);
    echo json_encode(["status" => "error", "message" => "Connection failed: " . $conn->connect_error]);
    exit();
}

// --- Receive Data from Android ---
// For @FormUrlEncoded, data comes as POST fields, not raw JSON body
$adminId = $_POST['admin_id'] ?? ''; // Changed from school_id to admin_id
$status = $_POST['status'] ?? '';     // Expected to be 'Active' or 'Inactive'

// Trim quotes and whitespace from inputs to prevent database issues
$adminId = trim($adminId, "\"'\t\n\r\0\x0B");
$status = trim($status, "\"'\t\n\r\0\x0B");

error_log("DEBUG: update_admin_status.php - Received adminId: '" . ($_POST['admin_id'] ?? 'NULL') . "'");
error_log("DEBUG: update_admin_status.php - Cleaned adminId: '" . $adminId . "'");
error_log("DEBUG: update_admin_status.php - Received status: '" . ($_POST['status'] ?? 'NULL') . "'");
error_log("DEBUG: update_admin_status.php - Cleaned status: '" . $status . "'");


// --- Input Validation ---
if (empty($adminId) || empty($status)) {
    error_log("ERROR: update_admin_status.php - Admin ID or status is missing.");
    echo json_encode(["status" => "error", "message" => "Admin ID and status are required."]);
    $conn->close();
    exit();
}

// --- SQL Query to Update Admin Status ---
// Update the 'admin' table, 'adminStatus' column, using 'adminID' as WHERE clause
$sql = "UPDATE admin SET adminStatus = ? WHERE adminID = ?";

// Prepare statement
$stmt = $conn->prepare($sql);

if ($stmt === false) {
    error_log("ERROR: update_admin_status.php - Prepare failed: " . $conn->error . " SQL: " . $sql);
    echo json_encode(["status" => "error", "message" => "Prepare failed: " . $conn->error . " SQL: " . $sql]);
    $conn->close();
    exit();
}

// Bind parameters (s for string status, s for string adminId)
$stmt->bind_param("ss", $status, $adminId);

// Execute statement
if ($stmt->execute()) {
    if ($stmt->affected_rows > 0) {
        error_log("DEBUG: update_admin_status.php - Admin ID '$adminId' status updated successfully to '$status'.");
        echo json_encode(["status" => "success", "message" => "Admin status updated successfully to '$status'."]);
    } else {
        // No rows affected might mean the ID doesn't exist or status was already the same
        error_log("INFO: update_admin_status.php - No changes made. Admin ID '$adminId' might not exist or status was already '$status'.");
        echo json_encode(["status" => "info", "message" => "No changes made. Admin ID might not exist or status was already '$status'."]);
    }
} else {
    error_log("ERROR: update_admin_status.php - Failed to update admin status: " . $stmt->error);
    echo json_encode(["status" => "error", "message" => "Failed to update admin status: " . $stmt->error]);
}

// --- Close Connections ---
$stmt->close();
$conn->close();

?>