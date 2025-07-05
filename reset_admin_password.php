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
    // Get admin ID and the new password from POST request
    $adminID = unquoteAndTrimString($_POST['adminID'] ?? '');
    $newPassword = unquoteAndTrimString($_POST['new_password'] ?? ''); // This will be "admin123!@#"

    error_log("DEBUG PHP (reset_admin_password.php): Received adminID: '" . $adminID . "', new_password: '" . $newPassword . "'");

    if (empty($adminID)) {
        $response['status'] = "error";
        $response['message'] = "Admin ID (adminID) is required to reset password.";
        echo json_encode($response);
        $conn->close();
        exit();
    }
    
    if (empty($newPassword)) {
        $response['status'] = "error";
        $response['message'] = "New password is required.";
        echo json_encode($response);
        $conn->close();
        exit();
    }


    $hashedPasswordToStore = password_hash($newPassword, PASSWORD_DEFAULT);

    
    $stmt = $conn->prepare("UPDATE admin SET adminPassword = ? WHERE adminID = ?");

    if ($stmt === false) {
        error_log("Failed to prepare statement for admin password reset: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare the update statement for admin password reset.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

   
    $stmt->bind_param("ss", $hashedPasswordToStore, $adminID);

    
    if ($stmt->execute()) {
        if ($stmt->affected_rows > 0) {
            $response['status'] = "success";
            $response['message'] = "Admin password reset to default successfully!";
            error_log("DEBUG PHP (reset_admin_password.php): Admin ID '" . $adminID . "' password reset.");
        } else {
            
            $response['status'] = "error";
            $response['message'] = "No admin found with the provided ID, or password is already the default.";
            error_log("DEBUG PHP (reset_admin_password.php): No admin password updated for ID '" . $adminID . "'. Password already default or ID not found.");
        }
    } else {
        
        error_log("Failed to execute admin password reset: " . $stmt->error);
        $response['status'] = "error";
        $response['message'] = "Failed to reset admin password: " . $stmt->error;
    }

   
    $stmt->close();

} else {
    
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only POST requests are allowed.";
}

echo json_encode($response);

$conn->close();

?>