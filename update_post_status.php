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
    // Android is sending data as form-data, so use $_POST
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

    $affectedRows = 0;
    $tableToUpdate = '';
    $idColumn = '';
    $statusColumn = '';

    // Determine which table to update based on postID prefix
    if (strpos($postID, 'POST') === 0) { // Check if postID starts with 'POST'
        $tableToUpdate = 'posts';
        $idColumn = 'postID';
        $statusColumn = 'postStatus';
        error_log("update_post_status.php: Detected Social Post ID: $postID. Updating 'posts' table.");
    } elseif (strpos($postID, 'ACP') === 0) { // Check if postID starts with 'ACP'
        $tableToUpdate = 'all_categories_post';
        $idColumn = 'acpID';
        $statusColumn = 'acpStatus'; // Assuming the status column in all_categories_post is 'acpStatus'
        error_log("update_post_status.php: Detected Targeted Post ID: $postID. Updating 'all_categories_post' table.");
    } else {
        $response['status'] = "error";
        $response['message'] = "Invalid Post ID format. Cannot determine post type.";
        error_log("update_post_status.php: Invalid Post ID format: $postID.");
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Prepare and execute the UPDATE statement dynamically
    $stmt = $conn->prepare("UPDATE $tableToUpdate SET $statusColumn = ? WHERE $idColumn = ?");
    if ($stmt === false) {
        error_log("update_post_status.php: Failed to prepare statement for $tableToUpdate: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare update statement for $tableToUpdate.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $stmt->bind_param("ss", $newStatus, $postID);
    error_log("update_post_status.php: Binding parameters: newStatus=$newStatus, postID=$postID (for table $tableToUpdate)");

    if ($stmt->execute()) {
        $affectedRows = $stmt->affected_rows;
        if ($affectedRows > 0) {
            $response['status'] = "success";
            $response['message'] = "Post status updated to Inactive successfully in $tableToUpdate.";
            error_log("update_post_status.php: Post $postID status updated to Inactive in $tableToUpdate. Affected rows: $affectedRows.");
        } else {
            $response['status'] = "error";
            $response['message'] = "Post not found in $tableToUpdate or status already Inactive.";
            error_log("update_post_status.php: No rows affected for postID $postID in $tableToUpdate. Possibly not found or already Inactive.");
        }
    } else {
        $response['status'] = "error";
        $response['message'] = "Failed to update post status in $tableToUpdate: " . $stmt->error;
        error_log("update_post_status.php: Error executing statement for $tableToUpdate: " . $stmt->error);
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
