<?php

ini_set('display_errors', 1);
ini_set('display_startup_errors', 1);
error_reporting(E_ALL);

header("Content-Type: application/json");

include 'db_connect.php';

$response = array();

$conn = new mysqli($servername, $username, $password, $dbname);

if ($conn->connect_error) {
    error_log("DB Connection Failed: " . $conn->connect_error);
    $response['status'] = "error";
    $response['message'] = "Database connection failed.";
    echo json_encode($response);
    exit();
}

if ($_SERVER['REQUEST_METHOD'] === 'GET') {
    $stID = $_GET['stID'] ?? '';

    if (empty($stID)) {
        $response['status'] = "error";
        $response['message'] = "Student ID is required.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // REMOVED frID and pgID from the SELECT statement
    $sql = "SELECT stID, stName, stGmail, parID, schID, clID FROM student WHERE stID = ?";
    $stmt = $conn->prepare($sql);

    if ($stmt === false) {
        error_log("get_student_profile.php: Failed to prepare statement: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare query.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $stmt->bind_param("s", $stID);
    $stmt->execute();
    $result = $stmt->get_result();

    if ($result->num_rows > 0) {
        $student = $result->fetch_assoc();
        // Ensure frID and pgID are present as null in the response, to match Android's Student data class
        // Even though they are not selected from DB, Android expects these fields as nullable.
        $student['frID'] = null;
        $student['pgID'] = null;

        $response['status'] = "success";
        $response['message'] = "Student profile fetched successfully.";
        $response['student'] = $student;
    } else {
        $response['status'] = "error";
        $response['message'] = "Student not found.";
    }

    $stmt->close();
} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only GET is allowed.";
}

echo json_encode($response);
$conn->close();

?>
