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

/**
 * Function to safely unquote and trim a string.
 * This is crucial for handling potential quotes and extra spaces that Android's
 * multipart/form-data might sometimes add, or if data was manually entered incorrectly.
 *
 * @param string $str The input string.
 * @return string The unquoted and trimmed string.
 */
function unquoteAndTrimString($str) {
    if (is_string($str)) {
        
        if (strlen($str) >= 2 && $str[0] == '"' && $str[strlen($str) - 1] == '"') {
            $str = substr($str, 1, -1);
        }
        return trim($str); 
    }
    return $str;
}

// Check if the request method is POST
if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    // Get data from $_POST superglobal and clean it
    $parID = unquoteAndTrimString($_POST['parID'] ?? '');
    $parStatus = unquoteAndTrimString($_POST['parStatus'] ?? ''); 

    // --- DEBUGGING LOGS ---
    error_log("DEBUG PHP (update_parent_status.php): Received parID: '" . $parID . "'");
    error_log("DEBUG PHP (update_parent_status.php): Received parStatus: '" . $parStatus . "'");
    

    // Validate required fields
    if (empty($parID) || empty($parStatus)) {
        $response['status'] = "error";
        $response['message'] = "Parent ID (parID) and Status (parStatus) are required.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    
    $stmt = $conn->prepare("UPDATE parents SET parStatus = ? WHERE parID = ?");

    if ($stmt === false) {
        error_log("Failed to prepare statement for parent status update: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare the update statement.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Bind parameters: 'ss' 
    $stmt->bind_param("ss", $parStatus, $parID);

    // Execute the statement
    if ($stmt->execute()) {
        if ($stmt->affected_rows > 0) {
            $response['status'] = "success";
            $response['message'] = "Parent status updated successfully!";
            error_log("DEBUG PHP (update_parent_status.php): Parent ID '" . $parID . "' status changed to '" . $parStatus . "'.");
        } else {
            
            $response['status'] = "error";
            $response['message'] = "No parent found with the provided ID, or status is already '$parStatus'.";
            error_log("DEBUG PHP (update_parent_status.php): No parent updated for ID '" . $parID . "'. Status already '" . $parStatus . "' or ID not found.");
        }
    } else {
        error_log("Failed to execute parent status update: " . $stmt->error);
        $response['status'] = "error";
        $response['message'] = "Failed to update parent status: " . $stmt->error;
    }

    $stmt->close(); 

} else {

    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only POST requests are allowed.";
}

echo json_encode($response);
$conn->close(); 

?>