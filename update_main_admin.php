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
    error_log("Invalid JSON input for main admin update: " . $json);
    echo json_encode(["status" => "error", "message" => "Invalid JSON input."]);
    exit();
}

// Extract and TRIM data fields to remove any leading/trailing whitespace
$madminID = trim($data['madminID'] ?? '');
$madminName = trim($data['madminName'] ?? '');
$madminGmail = trim($data['madminGmail'] ?? '');

error_log("DEBUG PHP (update_main_admin.php): Received Main Admin ID: '" . $madminID . "'");
error_log("DEBUG PHP (update_main_admin.php): Received Main Admin Name: '" . $madminName . "'");
error_log("DEBUG PHP (update_main_admin.php): Received Main Admin Gmail: '" . $madminGmail . "'");


// --- Input Validation ---
if (empty($madminID) || empty($madminName) || empty($madminGmail)) {
    error_log("DEBUG PHP (update_main_admin.php): Missing required fields for main admin update.");
    echo json_encode(["status" => "error", "message" => "Missing required fields."]);
    $conn->close();
    exit();
}

// Prepare SQL statement to update main admin details
// We are only updating Name and Gmail here. Password is not updated on this page.
$sql = "UPDATE mainadmin SET madminName = ?, madminGmail = ? WHERE madminID = ?";
$stmt = $conn->prepare($sql);

if ($stmt === false) {
    error_log("DEBUG PHP (update_main_admin.php): Prepare failed: " . $conn->error);
    echo json_encode(["status" => "error", "message" => "Failed to prepare statement: " . $conn->error]);
    $conn->close();
    exit();
}

$stmt->bind_param("sss", $madminName, $madminGmail, $madminID);

if ($stmt->execute()) {
    if ($stmt->affected_rows > 0) {
        error_log("DEBUG PHP (update_main_admin.php): Main Admin updated successfully for ID: " . $madminID);
        echo json_encode(["status" => "success", "message" => "Main Admin details updated successfully!"]);
    } else {
        error_log("DEBUG PHP (update_main_admin.php): No changes made or Main Admin ID not found: " . $madminID);
        echo json_encode(["status" => "info", "message" => "No changes were made to Main Admin details or ID not found."]);
    }
} else {
    error_log("DEBUG PHP (update_main_admin.php): Failed to update Main Admin for ID: " . $madminID . " Error: " . $stmt->error);
    echo json_encode(["status" => "error", "message" => "Failed to update Main Admin details: " . $stmt->error]);
}

$stmt->close();
$conn->close();
?>