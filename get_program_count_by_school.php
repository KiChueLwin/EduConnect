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

// Query to count distinct programs linked to franchises within a specific school
// This assumes a program is "for" a school if it's linked to any of that school's franchises.
$sql = "SELECT COUNT(DISTINCT p.pgID) AS program_count
        FROM program p
        INNER JOIN frapro fp ON p.pgID = fp.pgID
        INNER JOIN franchise f ON fp.frID = f.frID
        WHERE f.schID = ?";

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
    $response['message'] = "Program count fetched successfully.";
    $response['count'] = $count;
} else {
    $response['status'] = "info";
    $response['message'] = "No programs found for this school.";
    $response['count'] = 0;
}

$stmt->close();
$conn->close();

echo json_encode($response);

?>