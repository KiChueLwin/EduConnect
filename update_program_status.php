<?php
header("Content-Type: application/json");
include 'db_connect.php'; // Your database connection file

$response = array();

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    $data = json_decode(file_get_contents("php://input"), true);

    $pgID = $data['pgID'] ?? '';
    $pgStatus = $data['pgStatus'] ?? ''; // Expected to be "Inactive" or "Active"

    if (empty($pgID) || empty($pgStatus)) {
        $response['status'] = "error";
        $response['message'] = "Program ID (pgID) and Status (pgStatus) are required.";
        echo json_encode($response);
        exit();
    }

    $stmt = $conn->prepare("UPDATE program SET pgStatus = ? WHERE pgID = ?");
    if ($stmt === false) {
        $response['status'] = "error";
        $response['message'] = "Failed to prepare statement: " . $conn->error;
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $stmt->bind_param("ss", $pgStatus, $pgID);

    if ($stmt->execute()) {
        if ($stmt->affected_rows > 0) {
            $response['status'] = "success";
            $response['message'] = "Program status updated successfully.";
        } else {
            $response['status'] = "success";
            $response['message'] = "No changes made or program not found.";
        }
    } else {
        $response['status'] = "error";
        $response['message'] = "Failed to update program status: " . $stmt->error;
    }

    $stmt->close();
} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only POST requests are allowed.";
}

echo json_encode($response);
$conn->close();
?>