<?php
ini_set('display_errors', 0); // Disable error display
error_reporting(0); // Disable all error reporting for API endpoints

header("Content-Type: application/json"); // Indicate that the response is JSON

include 'db_connect.php'; // Your database connection file

$conn = new mysqli($servername, $username, $password, $dbname);

if ($conn->connect_error) {
    echo json_encode(["status" => "error", "message" => "Database connection failed: " . $conn->connect_error]);
    exit();
}

// Get the school_id from the GET request
$schoolId = $_GET['school_id'] ?? '';

if (empty($schoolId)) {
    echo json_encode(["status" => "error", "message" => "School ID is required."]);
    exit();
}

// Prepare SQL statement to select admins for the given school_id and 'Active' status
$sql = "SELECT adminID, adminName, adminGmail, adminProfile FROM admin WHERE schID = ? AND adminStatus = 'Active'";
$stmt = $conn->prepare($sql);

if ($stmt === false) {
    echo json_encode(["status" => "error", "message" => "Prepare failed: " . $conn->error]);
    $conn->close();
    exit();
}

// Bind parameter
$stmt->bind_param("s", $schoolId);

// Execute statement
if ($stmt->execute()) {
    $result = $stmt->get_result();
    $admins = [];
    while ($row = $result->fetch_assoc()) {
        // Construct the full URL for adminProfile (assuming it stores relative path)
        // Adjust the base URL as per your server configuration
        $profileUrl = null;
        if (!empty($row['adminProfile'])) {
            $profileUrl = "http://10.0.2.2:8080/CommunicationBookAPI/" . $row['adminProfile'];
        }

        $admins[] = [
            "id" => $row['adminID'],
            "name" => $row['adminName'],
            "gmail" => $row['adminGmail'],
            "profile_url" => $profileUrl
        ];
    }
    echo json_encode(["status" => "success", "message" => "Admins retrieved successfully.", "admins" => $admins]);
} else {
    echo json_encode(["status" => "error", "message" => "Failed to retrieve admins: " . $stmt->error]);
}

$stmt->close();
$conn->close();

?>