<?php

header("Content-Type: application/json");
include 'db_connect.php';

$response = array();
$conn = new mysqli($servername, $username, $password, $dbname);

if ($conn->connect_error) {
    error_log("DB Connection Failed: " . $conn->connect_error);
    echo json_encode(["status" => "error", "message" => "Database connection failed."]);
    exit();
}

$schID = $_GET['schID'] ?? '';

if (empty($schID)) {
    $response['status'] = "error";
    $response['message'] = "School ID is required.";
    echo json_encode($response);
    $conn->close();
    exit();
}

// Modified Query: Add condition to count only programs where pgStatus is 'Active'
$sql = "SELECT COUNT(DISTINCT p.pgID) AS program_count
        FROM program p
        INNER JOIN frapro fp ON p.pgID = fp.pgID
        INNER JOIN franchise f ON fp.frID = f.frID
        WHERE f.schID = ? AND p.pgStatus = 'Active'"; // <-- Added this condition

$stmt = $conn->prepare($sql);
if ($stmt === false) {
    $response['status'] = "error";
    $response['message'] = "Failed to prepare statement: " . $conn->error;
    echo json_encode($response);
    $conn->close();
    exit();
}

$stmt->bind_param("s", $schID);
$stmt->execute();
$result = $stmt->get_result();

if ($result->num_rows > 0) {
    $row = $result->fetch_assoc();
    $count = $row['program_count'];
    $response['status'] = "success";
    $response['message'] = "Active program count fetched successfully."; 
    $response['count'] = $count;
} else {
    $response['status'] = "info";
    $response['message'] = "No active programs found for this school."; 
    $response['count'] = 0;
}

$stmt->close();
$conn->close();

echo json_encode($response);

?>