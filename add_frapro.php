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

    $frID = $data['frID'] ?? '';
    $pgID = $data['pgID'] ?? '';

    if (empty($frID) || empty($pgID)) {
        $response['status'] = "error";
        $response['message'] = "Missing required fields (frID, pgID).";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Check if the link already exists to prevent duplicates (though PRIMARY KEY should handle this)
    $check_stmt = $conn->prepare("SELECT COUNT(*) FROM frapro WHERE frID = ? AND pgID = ?");
    $check_stmt->bind_param("ss", $frID, $pgID);
    $check_stmt->execute();
    $check_result = $check_stmt->get_result()->fetch_row()[0];
    $check_stmt->close();

    if ($check_result > 0) {
        $response['status'] = "info";
        $response['message'] = "Program is already linked to this franchise.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $stmt = $conn->prepare("INSERT INTO frapro (frID, pgID) VALUES (?, ?)");
    if ($stmt === false) {
        $response['status'] = "error";
        $response['message'] = "Failed to prepare statement: " . $conn->error;
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $stmt->bind_param("ss", $frID, $pgID);

    if ($stmt->execute()) {
        $response['status'] = "success";
        $response['message'] = "Program linked to franchise successfully.";
    } else {
        $response['status'] = "error";
        $response['message'] = "Failed to link program to franchise: " . $stmt->error;
    }

    $stmt->close();

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only POST is allowed.";
}

echo json_encode($response);
$conn->close();

?>