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
    $postTitle = unquoteAndTrimString($_POST['postTitle'] ?? '');
    $postDesc = unquoteAndTrimString($_POST['postDesc'] ?? '');
    $catID = unquoteAndTrimString($_POST['catID'] ?? '');

    error_log("update_post.php: Received data - postID: $postID, postTitle: $postTitle, postDesc: $postDesc, catID: $catID");

    if (empty($postID) || empty($postTitle) || empty($postDesc) || empty($catID)) {
        $response['status'] = "error";
        $response['message'] = "All fields (postID, postTitle, postDesc, catID) are required.";
        error_log("update_post.php: Validation failed - Missing required fields.");
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Prepare and execute the UPDATE statement
    $stmt = $conn->prepare("UPDATE posts SET postTitle = ?, postDesc = ?, catID = ? WHERE postID = ?");
    if ($stmt === false) {
        error_log("update_post.php: Failed to prepare statement: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare update statement.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $stmt->bind_param("ssss", $postTitle, $postDesc, $catID, $postID);
    error_log("update_post.php: Binding parameters: postTitle=$postTitle, postDesc=$postDesc, catID=$catID, postID=$postID");

    if ($stmt->execute()) {
        if ($stmt->affected_rows > 0) {
            $response['status'] = "success";
            $response['message'] = "Post main details updated successfully.";
            error_log("update_post.php: Post $postID main details updated.");
        } else {
            $response['status'] = "error";
            $response['message'] = "Post not found or no changes made to main details.";
            error_log("update_post.php: No rows affected for postID $postID. Possibly not found or no changes.");
        }
    } else {
        $response['status'] = "error";
        $response['message'] = "Failed to update post main details: " . $stmt->error;
        error_log("update_post.php: Error executing statement: " . $stmt->error);
    }

    $stmt->close();

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only POST is allowed.";
    error_log("update_post.php: Invalid request method: " . $_SERVER['REQUEST_METHOD']);
}

echo json_encode($response);
$conn->close();

?>
