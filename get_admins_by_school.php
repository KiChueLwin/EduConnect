<?php

// REMOVE TEMPORARY PHP ERROR DISPLAY SETTINGS for production.
// error_reporting(E_ALL);
// ini_set('display_errors', 1);
// ini_set('log_errors', 1);
// ini_set('error_log', 'C:/xampp/apache/logs/error.log');

header("Content-Type: application/json");

include 'db_connect.php';

$conn = new mysqli($servername, $username, $password, $dbname);

if ($conn->connect_error) {
    error_log("DB Connection Failed: " . $conn->connect_error);
    echo json_encode(["status" => "error", "message" => "Database connection failed: " . $conn->connect_error]);
    exit();
}

// Get school_id from GET parameters
// CHANGED: Expecting 'schID' to match the Android @Query parameter name
$schoolId = $_GET['schID'] ?? '';

// Clean schoolId, removing potential quotes and whitespace
$schoolId = trim($schoolId, "\"'\t\n\r\0\x0B");

// Debug logging - Keep these as they are very helpful
error_log("DEBUG: get_admins_by_school.php - Received schoolId (from GET[schID]): '" . ($_GET['schID'] ?? 'NULL') . "'");
error_log("DEBUG: get_admins_by_school.php - Cleaned schoolId for query: '" . $schoolId . "'");

if (empty($schoolId)) {
    echo json_encode(["status" => "error", "message" => "School ID is missing."]);
    $conn->close();
    exit();
}

$sql = "SELECT adminID, adminName, adminGmail, adminProfile FROM admin WHERE schID = ? AND adminStatus = 'Active'";
$stmt = $conn->prepare($sql);

if ($stmt === false) {
    error_log("Prepare failed: " . $conn->error);
    echo json_encode(["status" => "error", "message" => "Failed to prepare statement: " . $conn->error]);
    $conn->close();
    exit();
}

$stmt->bind_param("s", $schoolId);
$stmt->execute();
$result = $stmt->get_result();

$admins = [];
if ($result->num_rows > 0) {
    error_log("DEBUG: get_admins_by_school.php - Rows found: " . $result->num_rows);
    while ($row = $result->fetch_assoc()) {
        $admins[] = [
            "id" => $row['adminID'],
            "name" => $row['adminName'],
            "gmail" => $row['adminGmail'],
            "profile_url" => ($row['adminProfile'] ? "http://10.0.2.2:8080/CommunicationBookAPI/" . $row['adminProfile'] : null)
        ];
    }
    echo json_encode(["status" => "success", "message" => "Admins retrieved successfully.", "admins" => $admins]);
} else {
    error_log("DEBUG: get_admins_by_school.php - Rows found: 0");
    echo json_encode(["status" => "success", "message" => "No admins found for this school.", "admins" => []]);
}

$stmt->close();
$conn->close();

?>