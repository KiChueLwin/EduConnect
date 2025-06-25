<?php

ini_set('display_errors', 0);
ini_set('display_startup_errors', 0);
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

function unquoteAndTrimString($str) {
    if (is_string($str)) {
        if (strlen($str) >= 2 && $str[0] == '"' && $str[strlen($str) - 1] == '"') {
            $str = substr($str, 1, -1);
        }
        return trim($str);
    }
    return $str;
}

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    $stID = unquoteAndTrimString($_POST['stID'] ?? '');
    $stStatus = unquoteAndTrimString($_POST['stStatus'] ?? '');

    error_log("DEBUG PHP (update_student_status.php): Received stID: '" . $stID . "'");
    error_log("DEBUG PHP (update_student_status.php): Received stStatus: '" . $stStatus . "'");

    if (empty($stID) || empty($stStatus)) {
        $response['status'] = "error";
        $response['message'] = "Student ID (stID) and Status (stStatus) are required.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $stmt = $conn->prepare("UPDATE student SET stStatus = ? WHERE stID = ?");

    if ($stmt === false) {
        error_log("Failed to prepare statement for student status update: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare the update statement.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $stmt->bind_param("ss", $stStatus, $stID);

    if ($stmt->execute()) {
        if ($stmt->affected_rows > 0) {
            $response['status'] = "success";
            $response['message'] = "Student status updated successfully!";
            error_log("DEBUG PHP (update_student_status.php): Student ID '" . $stID . "' status changed to '" . $stStatus . "'.");
        } else {
            $response['status'] = "error";
            $response['message'] = "No student found with the provided ID, or status is already '$stStatus'.";
            error_log("DEBUG PHP (update_student_status.php): No student updated for ID '" . $stID . "'. Status already '" . $stStatus . "' or ID not found.");
        }
    } else {
        error_log("Failed to execute student status update: " . $stmt->error);
        $response['status'] = "error";
        $response['message'] = "Failed to update student status: " . $stmt->error;
    }

    $stmt->close();
} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only POST is allowed.";
}

echo json_encode($response);
$conn->close();

?>