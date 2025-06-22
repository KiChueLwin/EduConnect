<?php

ini_set('display_errors', 0);
ini_set('display_startup_errors', 0);
error_reporting(E_ALL);

header("Content-Type: application/json");

include 'db_connect.php'; // Include your database connection details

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

    error_log("DEBUG PHP (reset_student_password.php): Received stID: '" . $stID . "'");

    if (empty($stID)) {
        $response['status'] = "error";
        $response['message'] = "Student ID (stID) is required to reset password.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $plainTextDefaultPassword = "student123!@#"; // Define your default password for students
    $hashedPasswordToStore = password_hash($plainTextDefaultPassword, PASSWORD_DEFAULT);

    $stmt = $conn->prepare("UPDATE student SET stPassword = ? WHERE stID = ?");

    if ($stmt === false) {
        error_log("Failed to prepare statement for student password reset: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare the update statement for password reset.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $stmt->bind_param("ss", $hashedPasswordToStore, $stID);

    if ($stmt->execute()) {
        if ($stmt->affected_rows > 0) {
            $response['status'] = "success";
            $response['message'] = "Student password reset to default successfully!";
            error_log("DEBUG PHP (reset_student_password.php): Student ID '" . $stID . "' password reset.");
        } else {
            $response['status'] = "error";
            $response['message'] = "No student found with the provided ID, or password is already the default.";
            error_log("DEBUG PHP (reset_student_password.php): No student password updated for ID '" . $stID . "'. Password already default or ID not found.");
        }
    } else {
        error_log("Failed to execute student password reset: " . $stmt->error);
        $response['status'] = "error";
        $response['message'] = "Failed to reset student password: " . $stmt->error;
    }

    $stmt->close();
} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only POST requests are allowed.";
}

echo json_encode($response);
$conn->close();

?>