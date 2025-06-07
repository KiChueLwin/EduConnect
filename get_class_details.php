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

if ($_SERVER['REQUEST_METHOD'] === 'GET') {
    $clID = $_GET['clID'] ?? '';

    if (empty($clID)) {
        $response['status'] = "error";
        $response['message'] = "Class ID (clID) is required.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Fetch class details along with its associated program details
    $sql = "
        SELECT c.clID, c.clName, c.clStatus, c.created_at AS classCreatedAt,
               p.pgID, p.pgName AS pgName, p.pgStatus AS pgStatus
        FROM class c
        JOIN program p ON c.pgID = p.pgID
        WHERE c.clID = ?;
    ";

    $stmt = $conn->prepare($sql);
    if ($stmt === false) {
        $response['status'] = "error";
        $response['message'] = "Failed to prepare statement: " . $conn->error;
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $stmt->bind_param("s", $clID);
    $stmt->execute();
    $result = $stmt->get_result();

    if ($result->num_rows > 0) {
        $class_data = $result->fetch_assoc();
        $response['status'] = "success";
        $response['message'] = "Class details retrieved successfully.";
        $response['classObj'] = $class_data; // Naming it classObj to avoid conflict with 'class' keyword in PHP
    } else {
        $response['status'] = "error";
        $response['message'] = "Class not found.";
    }

    $stmt->close();

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only GET is allowed.";
}

echo json_encode($response);
$conn->close();

?>