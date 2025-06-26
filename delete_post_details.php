<?php

// For production: set display_errors to 0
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

    error_log("delete_post_details.php: Received postID for deletion: $postID");

    if (empty($postID)) {
        $response['status'] = "error";
        $response['message'] = "Post ID is required.";
        error_log("delete_post_details.php: Validation failed - Missing postID.");
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Prepare and execute the DELETE statement
    $stmt = $conn->prepare("DELETE FROM postdetail WHERE postID = ?");
    if ($stmt === false) {
        error_log("delete_post_details.php: Failed to prepare statement: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare delete statement.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $stmt->bind_param("s", $postID);
    error_log("delete_post_details.php: Binding parameters: postID=$postID");

    if ($stmt->execute()) {
        $affectedRows = $stmt->affected_rows;
        $response['status'] = "success";
        $response['message'] = "$affectedRows post details deleted successfully for postID: $postID.";
        $response['affected_rows'] = $affectedRows;
        error_log("delete_post_details.php: $affectedRows post details deleted for post $postID.");
    } else {
        $response['status'] = "error";
        $response['message'] = "Failed to delete post details: " . $stmt->error;
        error_log("delete_post_details.php: Error executing statement: " . $stmt->error);
    }

    $stmt->close();

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only POST is allowed.";
    error_log("delete_post_details.php: Invalid request method: " . $_SERVER['REQUEST_METHOD']);
}

echo json_encode($response);
$conn->close();

?>
