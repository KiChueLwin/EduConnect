<?php

// For production: set display_errors to 0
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

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    $postID = unquoteAndTrimString($_POST['postID'] ?? '');
    $newStatus = "Inactive"; // Hardcode to Inactive for deletion logic

    error_log("update_post_status.php: Received data - postID: $postID, newStatus: $newStatus");

    if (empty($postID)) {
        $response['status'] = "error";
        $response['message'] = "Post ID is required.";
        error_log("update_post_status.php: Validation failed - Missing postID.");
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Prepare and execute the UPDATE statement
    $stmt = $conn->prepare("UPDATE posts SET postStatus = ? WHERE postID = ?");
    if ($stmt === false) {
        error_log("update_post_status.php: Failed to prepare statement: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare update statement.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $stmt->bind_param("ss", $newStatus, $postID);
    error_log("update_post_status.php: Binding parameters: newStatus=$newStatus, postID=$postID");

    if ($stmt->execute()) {
        if ($stmt->affected_rows > 0) {
            $response['status'] = "success";
            $response['message'] = "Post status updated to Inactive successfully.";
            error_log("update_post_status.php: Post $postID status updated to Inactive.");
        } else {
            $response['status'] = "error";
            $response['message'] = "Post not found or status already Inactive.";
            error_log("update_post_status.php: No rows affected for postID $postID. Possibly not found or already Inactive.");
        }
    } else {
        $response['status'] = "error";
        $response['message'] = "Failed to update post status: " . $stmt->error;
        error_log("update_post_status.php: Error executing statement: " . $stmt->error);
    }

    $stmt->close();

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only POST is allowed.";
    error_log("update_post_status.php: Invalid request method: " . $_SERVER['REQUEST_METHOD']);
}

echo json_encode($response);
$conn->close();

?>
