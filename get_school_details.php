<?php
header("Content-Type: application/json"); // Ensure JSON header is sent
ini_set('display_errors', 1);             // Display errors for debugging
error_reporting(E_ALL);                   // Report all errors

// Include your database connection details
// This file should define: $servername, $username, $password, $dbname
include 'db_connect.php';

// Create database connection
$conn = new mysqli($servername, $username, $password, $dbname);

// Check connection
if ($conn->connect_error) {
    // Return specific error for database connection failure
    echo json_encode(["status" => "error", "message" => "Database connection failed: " . $conn->connect_error]);
    exit();
}

// --- Receive School ID ---
// Get 'school_id' from the GET request. Use null coalescing operator (??) for safety.
$schoolId = $_GET['school_id'] ?? '';

// Validate if schoolId is provided
if (empty($schoolId)) {
    echo json_encode(["status" => "error", "message" => "School ID is required."]);
    $conn->close();
    exit();
}

// --- Build SQL Query ---
// SELECT query is updated to include 'schColor'
// The table name is set to 'school' (singular) as per your confirmation
$sql = "SELECT schID, schName, schStatus, schCreateDate, schColor, schLogo FROM school WHERE schID = ?";

// Prepare the SQL statement to prevent SQL injection
$stmt = $conn->prepare($sql);

// Check if statement preparation was successful
if ($stmt === false) {
    // Return specific error if SQL prepare fails
    echo json_encode(["status" => "error", "message" => "SQL prepare failed: " . $conn->error . " SQL: " . $sql]);
    $conn->close();
    exit();
}

// Bind the schoolId parameter to the prepared statement
$stmt->bind_param("s", $schoolId); // "s" indicates that $schoolId is a string

// Execute the statement
if (!$stmt->execute()) {
    // Return specific error if SQL execution fails
    echo json_encode(["status" => "error", "message" => "SQL execute failed: " . $stmt->error]);
    $stmt->close();
    $conn->close();
    exit();
}

// Get the result set from the executed statement
$result = $stmt->get_result();
$schoolDetails = null; // Initialize to null

// Check if a school was found
if ($result->num_rows > 0) {
    $row = $result->fetch_assoc(); // Fetch the row as an associative array

    // !!! IMPORTANT: Adjust this base URL if your image hosting location changes !!!
    // This is the base URL for your school logos. It should point to the directory
    // where your 'schLogo' column stores relative paths.
    // For emulator accessing localhost:
    $base_logo_url = "http://10.0.2.2:8080/CommunicationBookAPI/";
    $logo_full_url = null;

    // Construct the full URL for the logo if schLogo is not empty
    if (!empty($row['schLogo'])) {
        $logo_full_url = $base_logo_url . $row['schLogo'];
    }

    // Prepare the school details array to match the Kotlin SchoolDetail data class.
    // 'theme_color' is now included, mapped from 'schColor' from the database.
    $schoolDetail = [
        "id" => $row['schID'],
        "name" => $row['schName'],
        "status" => $row['schStatus'],
        "create_date" => $row['schCreateDate'],
        "theme_color" => $row['schColor'], // Mapping schColor from DB to theme_color for Android
        "logo_url" => $logo_full_url
    ];

    // Return success JSON response with school details
    echo json_encode([
        "status" => "success",
        "message" => "School details retrieved successfully.",
        "school" => $schoolDetail
    ]);
} else {
    // Return error JSON response if no school found with the given ID
    echo json_encode(["status" => "error", "message" => "School not found."]);
}

// --- Close Connections ---
$stmt->close(); // Close the prepared statement
$conn->close(); // Close the database connection

?>