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
    error_log("DB Connection Failed in get_student_profile.php: " . $conn->connect_error);
    $response['status'] = "error";
    $response['message'] = "Database connection failed.";
    echo json_encode($response);
    exit();
}

// Base URL for profile images (ADJUST THIS TO YOUR ACTUAL BASE URL)
// For emulator, use 10.0.2.2. For physical device, use your computer's local IP.
$base_url = "http://10.0.2.2:8080/CommunicationBookAPI/";

if ($_SERVER['REQUEST_METHOD'] === 'GET') {
    // Get the student ID from the GET request
    $stID = isset($_GET['stID']) ? trim($_GET['stID']) : '';

    if (empty($stID)) {
        $response['status'] = "error";
        $response['message'] = "Student ID (stID) is required.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Prepare and execute the SELECT statement
    // Now selecting only: stID, stName, stDob, stAddress, stGmail, stProfile, stStatus
    $stmt = $conn->prepare("SELECT stID, stName, stDob, stAddress, stGmail, stProfile, stStatus FROM student WHERE stID = ?");
    if ($stmt === false) {
        error_log("Failed to prepare statement in get_student_profile.php: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare statement.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $stmt->bind_param("s", $stID);
    $stmt->execute();
    $result = $stmt->get_result();

    if ($result->num_rows > 0) {
        $studentData = $result->fetch_assoc();

        // Construct the full URL for the profile picture if it exists
        if (!empty($studentData['stProfile'])) {
            // Replace backslashes with forward slashes for URL compatibility
            $profilePath = str_replace('\\', '/', $studentData['stProfile']);
            $studentData['stProfile'] = $base_url . $profilePath;
        } else {
            $studentData['stProfile'] = null; // Ensure null if empty or not set
        }

        $response['status'] = "success";
        $response['message'] = "Student profile retrieved successfully.";
        $response['student'] = $studentData; // Return the associative array as a student object
    } else {
        $response['status'] = "error";
        $response['message'] = "Student with ID '$stID' not found.";
    }

    $stmt->close();

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only GET is allowed.";
}

echo json_encode($response);
$conn->close();

?>