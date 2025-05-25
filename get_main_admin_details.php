<?php
// TEMPORARY: Enable full error reporting for debugging
ini_set('display_errors', 1);
error_reporting(E_ALL);
ini_set('log_errors', 1);
ini_set('error_log', 'C:/xampp/apache/logs/error.log'); // Adjust this path as needed

header("Content-Type: application/json");

include 'db_connect.php'; 

$conn = new mysqli($servername, $username, $password, $dbname);

if ($conn->connect_error) {
    error_log("DB Connection Failed: " . $conn->connect_error);
    echo json_encode(["status" => "error", "message" => "Database connection failed: " . $conn->connect_error]);
    exit();
}

// Get main admin ID from GET request
$madminID = trim($_GET['madminID'] ?? '');

if (empty($madminID)) {
    echo json_encode(["status" => "error", "message" => "Main Admin ID is missing."]);
    $conn->close();
    exit();
}

// Prepare SQL statement to fetch main admin details
$sql = "SELECT madminID, madminName, madminGmail, madminPassword FROM mainadmin WHERE madminID = ?";
$stmt = $conn->prepare($sql);

if ($stmt === false) {
    error_log("Prepare failed for get_main_admin_details: " . $conn->error);
    echo json_encode(["status" => "error", "message" => "Failed to prepare statement: " . $conn->error]);
    $conn->close();
    exit();
}

$stmt->bind_param("s", $madminID);
$stmt->execute();
$result = $stmt->get_result();

if ($result->num_rows > 0) {
    $row = $result->fetch_assoc();
    // Do NOT send the password directly in the response for a live app
    // For debugging, we are sending it for now, but remove madminPassword for production
    $mainAdmin = [
        "madminID" => $row['madminID'],
        "madminName" => $row['madminName'],
        "madminGmail" => $row['madminGmail'],
        "madminPassword" => $row['madminPassword'] // WARNING: Sending plain text password. Remove for production!
    ];
    echo json_encode(["status" => "success", "message" => "Main Admin details fetched successfully.", "mainAdmin" => $mainAdmin]);
} else {
    echo json_encode(["status" => "error", "message" => "Main Admin not found."]);
}

$stmt->close();
$conn->close();
?>