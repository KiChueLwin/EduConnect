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

    $clName = $data['clName'] ?? '';
    $clStatus = $data['clStatus'] ?? 'Active'; // Default status
    $pgID = $data['pgID'] ?? ''; // Program ID to link the class to

    // Basic validation
    if (empty($clName) || empty($pgID)) {
        $response['status'] = "error";
        $response['message'] = "Class name and Program ID are required.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Generate a new unique clID (e.g., CL000001)
    
    $sql_last_id = "SELECT clID FROM class ORDER BY clID DESC LIMIT 1";
    $result_last_id = $conn->query($sql_last_id);
    $last_id_num = 0;
    if ($result_last_id && $result_last_id->num_rows > 0) {
        $row = $result_last_id->fetch_assoc();
        
        $last_id_num = (int) substr($row['clID'], 2);
    }
    $new_cl_id = "CL" . str_pad($last_id_num + 1, 6, '0', STR_PAD_LEFT);

    // Prepare and execute the INSERT statement
    
    $stmt = $conn->prepare("INSERT INTO class (clID, clName, clStatus, pgID) VALUES (?, ?, ?, ?)");
    if ($stmt === false) {
        $response['status'] = "error";
        $response['message'] = "Failed to prepare statement: " . $conn->error;
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $stmt->bind_param("ssss", $new_cl_id, $clName, $clStatus, $pgID);

    if ($stmt->execute()) {
        $response['status'] = "success";
        $response['message'] = "Class added successfully.";
        $response['clID'] = $new_cl_id; // Return the newly generated class ID
    } else {
        $response['status'] = "error";
        $response['message'] = "Failed to add class: " . $stmt->error;
    }

    $stmt->close();

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only POST is allowed.";
}

echo json_encode($response);
$conn->close();

?>