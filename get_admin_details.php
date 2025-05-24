<?php
// TEMPORARY: Enable full error reporting for debugging
ini_set('display_errors', 1);
error_reporting(E_ALL);
ini_set('log_errors', 1);
ini_set('error_log', 'C:/xampp/apache/logs/error.log'); // Adjust this path as needed

header("Content-Type: application/json");

include 'db_connect.php'; // Your database connection file

$conn = new mysqli($servername, $username, $password, $dbname);

if ($conn->connect_error) {
    error_log("DB Connection Failed: " . $conn->connect_error);
    echo json_encode(["status" => "error", "message" => "Database connection failed: " . $conn->connect_error]);
    exit();
}

// Get admin_id from GET parameters
$adminId = $_GET['admin_id'] ?? '';

// Clean adminId, removing potential quotes and whitespace
$adminId = trim($adminId, "\"'\t\n\r\0\x0B");

error_log("DEBUG: get_admin_details.php - Received adminId: '" . ($_GET['admin_id'] ?? 'NULL') . "'");
error_log("DEBUG: get_admin_details.php - Cleaned adminId for query: '" . $adminId . "'");

if (empty($adminId)) {
    echo json_encode(["status" => "error", "message" => "Admin ID is missing."]);
    $conn->close();
    exit();
}

// Prepare SQL statement to fetch all details for the given admin ID
// Ensure you select all columns you want to display in the app
$sql = "SELECT adminID, adminName, adminPhone, adminGmail, adminProfile, adminStatus, schID FROM admin WHERE adminID = ?";
$stmt = $conn->prepare($sql);

if ($stmt === false) {
    error_log("Prepare failed for admin details: " . $conn->error);
    echo json_encode(["status" => "error", "message" => "Failed to prepare statement: " . $conn->error]);
    $conn->close();
    exit();
}

$stmt->bind_param("s", $adminId);
$stmt->execute();
$result = $stmt->get_result();

if ($result->num_rows > 0) {
    $row = $result->fetch_assoc();
    $admin = [
        "id" => $row['adminID'],
        "name" => $row['adminName'],
        "phone" => $row['adminPhone'],
        "gmail" => $row['adminGmail'],
        "status" => $row['adminStatus'],
        // Prepend base URL to profile path if it's not null/empty
        "profile_url" => ($row['adminProfile'] ? "http://10.0.2.2:8080/CommunicationBookAPI/" . $row['adminProfile'] : null),
        "school_id" => $row['schID'] // Include school_id if needed for future logic (e.g., updating school relation)
    ];
    error_log("DEBUG: get_admin_details.php - Admin found: " . json_encode($admin));
    echo json_encode(["status" => "success", "message" => "Admin details retrieved successfully.", "admin" => $admin]);
} else {
    error_log("DEBUG: get_admin_details.php - Admin ID '" . $adminId . "' not found.");
    echo json_encode(["status" => "error", "message" => "Admin not found."]);
}

$stmt->close();
$conn->close();

?>