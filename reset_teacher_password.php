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
    
    $trID = unquoteAndTrimString($_POST['trID'] ?? '');

    
    error_log("DEBUG PHP (reset_teacher_password.php): Received trID: '" . $trID . "'");
    
   
    if (empty($trID)) {
        $response['status'] = "error";
        $response['message'] = "Teacher ID (trID) is required to reset password.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    
    $plainTextDefaultPassword = "teacher123!@#"; 
    
    
    $hashedPasswordToStore = password_hash($plainTextDefaultPassword, PASSWORD_DEFAULT); 
    
    
    $stmt = $conn->prepare("UPDATE teacher SET trPassword = ? WHERE trID = ?");

    
    if ($stmt === false) {
        error_log("Failed to prepare statement for teacher password reset: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare the update statement for teacher password reset.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    
    $stmt->bind_param("ss", $hashedPasswordToStore, $trID); 

   
    if ($stmt->execute()) {
        if ($stmt->affected_rows > 0) {
            
            $response['status'] = "success";
            $response['message'] = "Teacher password reset to default successfully!";
            error_log("DEBUG PHP (reset_teacher_password.php): Teacher ID '" . $trID . "' password reset.");
        } else {
           
            $response['status'] = "error";
            $response['message'] = "No teacher found with the provided ID, or password is already the default.";
            error_log("DEBUG PHP (reset_teacher_password.php): No teacher password updated for ID '" . $trID . "'. Password already default or ID not found.");
        }
    } else {
        
        error_log("Failed to execute teacher password reset: " . $stmt->error);
        $response['status'] = "error";
        $response['message'] = "Failed to reset teacher password: " . $stmt->error;
    }

   
    $stmt->close();

} else {
    
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only POST requests are allowed.";
}


echo json_encode($response);
$conn->close();

?>