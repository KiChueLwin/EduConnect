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
    $schID = $_GET['schID'] ?? '';

    if (empty($schID)) {
        $response['status'] = "error";
        $response['message'] = "School ID (schID) is required.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Corrected the column name from 'c.clPGID' back to 'c.pgID'
    // And confirmed 'frapro' is correct for the table name.
    $sql = "
        SELECT COUNT(DISTINCT c.clID) AS class_count
        FROM class c
        JOIN program p ON c.pgID = p.pgID    -- Corrected this line
        JOIN frapro fp ON p.pgID = fp.pgID
        JOIN franchise f ON fp.frID = f.frID
        WHERE f.schID = ?;
    ";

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
        $response['status'] = "success";
        $response['message'] = "Class count retrieved successfully.";
        $response['count'] = (int)$row['class_count'];
    } else {
        $response['status'] = "success";
        $response['message'] = "No classes found for this school.";
        $response['count'] = 0;
    }

    $stmt->close();

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only GET is allowed.";
}

echo json_encode($response);
$conn->close();

?>