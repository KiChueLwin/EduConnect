<?php

// For production: set display_errors to 0
ini_set('display_errors', 0);
ini_set('display_startup_errors', 0);
error_reporting(E_ALL);

header("Content-Type: application/json");

include 'db_connect.php'; // Include your database connection details

$response = array();

$conn = new mysqli($servername, $username, $password, $dbname);

if ($conn->connect_error) {
    $response['status'] = "error";
    $response['message'] = "Database connection failed: " . $conn->connect_error;
    echo json_encode($response);
    exit();
}

if ($_SERVER['REQUEST_METHOD'] == 'GET') {
    $trID = $_GET['trID'] ?? '';

    if (empty($trID)) {
        $response['status'] = "error";
        $response['message'] = "Teacher ID is required.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $stmt = $conn->prepare("SELECT trID, trName, trPosition, trMail, trStatus, trProfile, schID FROM teacher WHERE trID = ?");
    if ($stmt === false) {
        $response['status'] = "error";
        $response['message'] = "Failed to prepare statement: " . $conn->error;
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $stmt->bind_param("s", $trID);
    $stmt->execute();
    $result = $stmt->get_result();

    if ($result->num_rows > 0) {
        $teacher = $result->fetch_assoc();

        // --- IMPORTANT CHANGE ---
        // Prepend your base URL to the relative image path
        $base_url = "http://10.0.2.2:8080/CommunicationBookAPI/"; 
        $full_profile_url = null;
        if (!empty($teacher['trProfile'])) {
            // Ensure forward slashes for URLs, even if database stored backslashes
            $full_profile_url = $base_url . str_replace('\\', '/', $teacher['trProfile']); 
        }
        $teacher['trProfileUrl'] = $full_profile_url; // Assign to a new key for clarity in Android
        unset($teacher['trProfile']); // Remove the old relative path, as trProfileUrl is now the canonical one for the app
        // --- END IMPORTANT CHANGE ---

        $response['status'] = "success";
        $response['message'] = "Teacher profile fetched successfully.";
        $response['teacher'] = $teacher;
    } else {
        $response['status'] = "error";
        $response['message'] = "Teacher not found.";
    }

    $stmt->close();
} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method.";
}

echo json_encode($response);
$conn->close();

?>