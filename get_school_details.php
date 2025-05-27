<?php
header("Content-Type: application/json"); 
ini_set('display_errors', 1);             
error_reporting(E_ALL);                


include 'db_connect.php';

// Create database connection
$conn = new mysqli($servername, $username, $password, $dbname);

// Check connection
if ($conn->connect_error) {
    // Return error for database connection failure
    echo json_encode(["status" => "error", "message" => "Database connection failed: " . $conn->connect_error]);
    exit();
}

// --- Receive School ID ---

$schoolId = $_GET['school_id'] ?? '';

// Validate if schoolId is provided
if (empty($schoolId)) {
    echo json_encode(["status" => "error", "message" => "School ID is required."]);
    $conn->close();
    exit();
}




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

    
    // For emulator accessing localhost:
    $base_logo_url = "http://10.0.2.2:8080/CommunicationBookAPI/";
    $logo_full_url = null;

    // Construct the full URL for the logo if schLogo is not empty
    if (!empty($row['schLogo'])) {
        $logo_full_url = $base_logo_url . $row['schLogo'];
    }

    // Prepare the school details array to match the Kotlin SchoolDetail data class.
    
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

//
$stmt->close(); 
$conn->close(); 

?>
