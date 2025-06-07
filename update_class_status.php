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

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    $data = json_decode(file_get_contents("php://input"), true);

    $clID = $data['clID'] ?? '';
    $clStatus = $data['clStatus'] ?? ''; // Expected to be "Inactive" or "Active"

    if (empty($clID) || empty($clStatus)) {
        $response['status'] = "error";
        $response['message'] = "Class ID (clID) and Status (clStatus) are required.";
        echo json_encode($response);
        exit();
    }

    $stmt = $conn->prepare("UPDATE class SET clStatus = ? WHERE clID = ?");
    if ($stmt === false) {
        $response['status'] = "error";
        $response['message'] = "Failed to prepare statement: " . $conn->error;
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $stmt->bind_param("ss", $clStatus, $clID);

    if ($stmt->execute()) {
        if ($stmt->affected_rows > 0) {
            $response['status'] = "success";
            $response['message'] = "Class status updated successfully.";
        } else {
            $response['status'] = "success";
            $response['message'] = "No changes made or class not found.";
        }
    } else {
        $response['status'] = "error";
        $response['message'] = "Failed to update class status: " . $stmt->error;
    }

    $stmt->close();
} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only POST requests are allowed.";
}

echo json_encode($response);
$conn->close();
?>