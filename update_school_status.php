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
// For @FormUrlEncoded, data comes as POST fields, not raw JSON body
$schoolId = $_POST['school_id'] ?? '';
$status = $_POST['status'] ?? ''; // Expected to be 'Active' or 'Inactive'

// --- Input Validation ---
if (empty($schoolId) || empty($status)) {
    echo json_encode(["status" => "error", "message" => "School ID and status are required."]);
    $conn->close();
    exit();
}

// --- Update Data in Database ---
// Update the 'school' table, setting 'schStatus' for the given 'schID'
// Table name is 'school' (singular) as confirmed
$sql = "UPDATE school SET schStatus = ? WHERE schID = ?";

// Prepare statement
$stmt = $conn->prepare($sql);

if ($stmt === false) {
    echo json_encode(["status" => "error", "message" => "Prepare failed: " . $conn->error . " SQL: " . $sql]);
    $conn->close();
    exit();
}

// Bind parameters
// 'ss' corresponds to:
// 1. status (string) - $status
// 2. schoolId (string) - $schoolId
$stmt->bind_param("ss", $status, $schoolId);

// Execute statement
if ($stmt->execute()) {
    if ($stmt->affected_rows > 0) {
        echo json_encode(["status" => "success", "message" => "School status updated successfully to '$status'."]);
    } else {
        // No rows affected might mean the ID doesn't exist or status was already the same
        echo json_encode(["status" => "info", "message" => "No changes made. School ID might not exist or status was already '$status'."]);
    }
} else {
    echo json_encode(["status" => "error", "message" => "Failed to update school status: " . $stmt->error]);
}

// --- Close Connections ---
$stmt->close();
$conn->close();

?>