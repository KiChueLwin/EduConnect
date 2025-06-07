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
    $clName = $data['clName'] ?? '';
    $clStatus = $data['clStatus'] ?? 'Active'; // Default to Active if not provided
    $pgID = $data['pgID'] ?? ''; // New program ID for the class

    if (empty($clID) || empty($clName) || empty($pgID)) {
        $response['status'] = "error";
        $response['message'] = "Class ID, Class Name, and Program ID are required for update.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Prepare and execute the UPDATE statement
    // Ensure the column names (clName, clStatus, pgID) match your 'class' table
    $stmt = $conn->prepare("UPDATE class SET clName = ?, clStatus = ?, pgID = ? WHERE clID = ?");
    if ($stmt === false) {
        $response['status'] = "error";
        $response['message'] = "Failed to prepare statement: " . $conn->error;
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $stmt->bind_param("ssss", $clName, $clStatus, $pgID, $clID);

    if ($stmt->execute()) {
        if ($stmt->affected_rows > 0) {
            $response['status'] = "success";
            $response['message'] = "Class updated successfully.";
        } else {
            $response['status'] = "success";
            $response['message'] = "No changes made or class not found.";
        }
    } else {
        $response['status'] = "error";
        $response['message'] = "Failed to update class: " . $stmt->error;
    }

    $stmt->close();

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only POST is allowed.";
}

echo json_encode($response);
$conn->close();
?>