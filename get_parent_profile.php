<?php

ini_set('display_errors', 1);
ini_set('display_startup_errors', 1);
error_reporting(E_ALL);
ini_set('log_errors', 1);
ini_set('error_log', 'C:/xampp/apache/logs/error.log'); // Adjust path if necessary

header("Content-Type: application/json");

// *** IMPORTANT: Adjust this path to your actual db_connect.php file ***
include 'db_connect.php'; // Ensure this file has your database connection details

$response = array();

// Establish database connection
$conn = new mysqli($servername, $username, $password, $dbname);

// Check connection
if ($conn->connect_error) {
    error_log("DB Connection Failed in get_parent_profile.php: " . $conn->connect_error);
    $response['status'] = "error";
    $response['message'] = "Database connection failed.";
    echo json_encode($response);
    exit();
}

// Base URL for profile images (ADJUST THIS TO YOUR ACTUAL BASE URL)
// For emulator, use 10.0.2.2. For physical device, use your computer's local IP.
$base_url = "http://10.0.2.2:8080/CommunicationBookAPI/"; // Ensure this matches your server's access URL

if ($_SERVER['REQUEST_METHOD'] === 'GET') {
    // Get the parent ID from the GET request
    $parID = isset($_GET['parID']) ? trim($_GET['parID']) : '';

    if (empty($parID)) {
        $response['status'] = "error";
        $response['message'] = "Parent ID (parID) is required.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Prepare and execute the SELECT statement
    // Selecting desired info: parID, parName, parPhone, parNRC, parAddress, parGmail, parProfile
    $stmt = $conn->prepare("SELECT parID, parName, parPhone, parNRC, parAddress, parGmail, parProfile FROM parents WHERE parID = ?");
    if ($stmt === false) {
        error_log("Failed to prepare statement in get_parent_profile.php: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare statement.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $stmt->bind_param("s", $parID);
    $stmt->execute();
    $result = $stmt->get_result();

    if ($result->num_rows > 0) {
        $parentData = $result->fetch_assoc();

        // Construct the full URL for the profile picture if it exists
        // The column in DB is 'parProfile', the key in JSON for app is 'parProfile'
        if (!empty($parentData['parProfile'])) {
            $profilePath = str_replace('\\', '/', $parentData['parProfile']);
            $parentData['parProfile'] = $base_url . $profilePath;
        } else {
            $parentData['parProfile'] = null; // Ensure null if empty or not set
        }

        $response['status'] = "success";
        $response['message'] = "Parent profile retrieved successfully.";
        // The key 'parent' here maps to 'val parent: Parent?' in ParentProfileResponse.kt
        // The keys inside $parentData (e.g., 'parID', 'parName', 'parProfile')
        // map to the @SerializedName annotations in Parent.kt
        $response['parent'] = $parentData;
    } else {
        $response['status'] = "error";
        $response['message'] = "Parent with ID '$parID' not found.";
    }

    $stmt->close();

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only GET is allowed.";
}

echo json_encode($response);
$conn->close();

?>