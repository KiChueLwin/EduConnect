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
    
    $catID = unquoteAndTrimString($_POST['catID'] ?? '');
    $catStatus = unquoteAndTrimString($_POST['catStatus'] ?? ''); 

    error_log("DEBUG PHP (update_post_category_status.php): Received catID: '" . $catID . "'");
    error_log("DEBUG PHP (update_post_category_status.php): Received catStatus: '" . $catStatus . "'");

    
    if (empty($catID) || empty($catStatus)) {
        $response['status'] = "error";
        $response['message'] = "Category ID (catID) and Status (catStatus) are required.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    
    $stmt = $conn->prepare("UPDATE category SET catStatus = ? WHERE catID = ?");

    if ($stmt === false) {
        error_log("Failed to prepare statement for category status update: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare the update statement.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    
    $stmt->bind_param("ss", $catStatus, $catID);

    if ($stmt->execute()) {
        if ($stmt->affected_rows > 0) {
            $response['status'] = "success";
            $response['message'] = "Post Category status updated successfully!";
            error_log("DEBUG PHP (update_post_category_status.php): Category ID '" . $catID . "' status changed to '" . $catStatus . "'.");
        } else {
            $response['status'] = "error";
            $response['message'] = "No category found with the provided ID, or status is already '$catStatus'.";
            error_log("DEBUG PHP (update_post_category_status.php): No category updated for ID '" . $catID . "'. Status already '" . $catStatus . "' or ID not found.");
        }
    } else {
        error_log("Failed to execute category status update: " . $stmt->error);
        $response['status'] = "error";
        $response['message'] = "Failed to update post category status: " . $stmt->error;
    }

    $stmt->close();
} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only POST is allowed.";
}

echo json_encode($response);
$conn->close();

?>