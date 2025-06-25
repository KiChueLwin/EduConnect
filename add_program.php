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

    $pgName = $data['pgName'] ?? '';
    $pgStatus = $data['pgStatus'] ?? 'Active'; 

    if (empty($pgName)) {
        $response['status'] = "error";
        $response['message'] = "Program name is required.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Generate a new unique pgID 
    // You might need a more robust ID generation based on your actual data volume
    $sql_last_id = "SELECT pgID FROM program ORDER BY pgID DESC LIMIT 1";
    $result_last_id = $conn->query($sql_last_id);
    $last_id_num = 0;
    if ($result_last_id && $result_last_id->num_rows > 0) {
        $row = $result_last_id->fetch_assoc();
        $last_id_num = (int) substr($row['pgID'], 2); 
    }
    $new_pg_id = "PG" . str_pad($last_id_num + 1, 6, '0', STR_PAD_LEFT); 

    $stmt = $conn->prepare("INSERT INTO program (pgID, pgName, pgStatus) VALUES (?, ?, ?)");
    if ($stmt === false) {
        $response['status'] = "error";
        $response['message'] = "Failed to prepare statement: " . $conn->error;
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $stmt->bind_param("sss", $new_pg_id, $pgName, $pgStatus);

    if ($stmt->execute()) {
        $response['status'] = "success";
        $response['message'] = "Program added successfully.";
        $response['pgId'] = $new_pg_id; 
    } else {
        $response['status'] = "error";
        $response['message'] = "Failed to add program: " . $stmt->error;
    }

    $stmt->close();

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only POST is allowed.";
}

echo json_encode($response);
$conn->close();

?>