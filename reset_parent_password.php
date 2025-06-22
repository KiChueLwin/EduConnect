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
    
    $parID = unquoteAndTrimString($_POST['parID'] ?? '');

    // Log the received parent ID for debugging
    error_log("DEBUG PHP (reset_parent_password.php): Received parID: '" . $parID . "'");
    
    // Validate that parent ID is not empty
    if (empty($parID)) {
        $response['status'] = "error";
        $response['message'] = "Parent ID (parID) is required to reset password.";
        echo json_encode($response);
        $conn->close();
        exit();
    }


    $plainTextDefaultPassword = "parent123!@#"; 
    
    
    $hashedPasswordToStore = password_hash($plainTextDefaultPassword, PASSWORD_DEFAULT); 
    
    
    
    $stmt = $conn->prepare("UPDATE parents SET parPassword = ? WHERE parID = ?");

    
    if ($stmt === false) {
        error_log("Failed to prepare statement for password reset: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare the update statement for password reset.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    
    $stmt->bind_param("ss", $hashedPasswordToStore, $parID); 

    
    if ($stmt->execute()) {
        if ($stmt->affected_rows > 0) {
            
            $response['status'] = "success";
            $response['message'] = "Parent password reset to default successfully!";
            error_log("DEBUG PHP (reset_parent_password.php): Parent ID '" . $parID . "' password reset.");
        } else {
            
            $response['status'] = "error";
            $response['message'] = "No parent found with the provided ID, or password is already the default.";
            error_log("DEBUG PHP (reset_parent_password.php): No parent password updated for ID '" . $parID . "'. Password already default or ID not found.");
        }
    } else {
        
        error_log("Failed to execute parent password reset: " . $stmt->error);
        $response['status'] = "error";
        $response['message'] = "Failed to reset parent password: " . $stmt->error;
    }

    
    $stmt->close();

} else {
    
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only POST requests are allowed.";
}


echo json_encode($response);
$conn->close();

?>