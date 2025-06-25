<?php

// For production: set display_errors to 0 to prevent sensitive error information from being exposed.
ini_set('display_errors', 0); // Set to 0 for production, 1 for debugging
ini_set('display_startup_errors', 0); // Set to 0 for production, 1 for debugging
error_reporting(E_ALL); // Log all errors

header("Content-Type: application/json"); // Always send JSON header

include 'db_connect.php'; // Include your database connection details

$response = array();

// Establish database connection
$conn = new mysqli($servername, $username, $password, $dbname);

// Check database connection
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

// Check if the request method is POST
if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    // Sanitize and retrieve POST data
    $trID = unquoteAndTrimString($_POST['trID'] ?? '');
    $catID = unquoteAndTrimString($_POST['catID'] ?? '');
    $postTitle = unquoteAndTrimString($_POST['postTitle'] ?? '');
    $postDesc = unquoteAndTrimString($_POST['postDesc'] ?? '');
    $schID = unquoteAndTrimString($_POST['schID'] ?? '');

    error_log("create_post.php: Received data - trID: $trID, catID: $catID, postTitle: $postTitle, postDesc: " . substr($postDesc, 0, 50) . "..., schID: $schID"); // Log received data

    // Validate required fields
    if (empty($trID) || empty($catID) || empty($postTitle) || empty($schID)) {
        $response['status'] = "error";
        $response['message'] = "Teacher ID, Category ID, Post Title, and School ID are required.";
        error_log("create_post.php: Validation failed - Missing required fields.");
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Set default values for other fields
    $postStatus = "Active"; // Default status for new posts
    $postCreated = date('Y-m-d H:i:s'); // Current timestamp

    // Generate a new unique postID (e.g., POS000001)
    $conn->begin_transaction(); // Start transaction for safe ID generation
    try {
        $sql_last_id = "SELECT postID FROM posts ORDER BY postID DESC LIMIT 1 FOR UPDATE";
        $result_last_id = $conn->query($sql_last_id);

        $last_id_num = 0;
        if ($result_last_id === false) {
             throw new Exception("SQL query for last postID failed: " . $conn->error);
        }

        if ($result_last_id->num_rows > 0) {
            $row = $result_last_id->fetch_assoc();
            if (!empty($row['postID'])) {
                $last_id_num = (int) substr($row['postID'], 3); // Assuming format POSXXXXXX
            }
        }
        $new_post_id = "POS" . str_pad($last_id_num + 1, 6, '0', STR_PAD_LEFT);
        error_log("create_post.php: Generated new postID: $new_post_id");

    } catch (Exception $e) {
        $conn->rollback();
        error_log("create_post.php: Error generating postID: " . $e->getMessage());
        $response['status'] = "error";
        $response['message'] = "Failed to generate unique post ID.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Prepare and execute the INSERT statement
    $stmt = $conn->prepare("INSERT INTO posts (postID, trID, catID, postTitle, postDesc, postStatus, postCreated, schID) VALUES (?, ?, ?, ?, ?, ?, ?, ?)");
    if ($stmt === false) {
        $conn->rollback();
        error_log("create_post.php: Failed to prepare statement for post insertion: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare post insertion statement.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Bind parameters: ssssssss (all strings)
    $stmt->bind_param("ssssssss", $new_post_id, $trID, $catID, $postTitle, $postDesc, $postStatus, $postCreated, $schID);
    error_log("create_post.php: Binding parameters for post insertion.");

    try {
        if ($stmt->execute()) {
            $conn->commit();
            $response['status'] = "success";
            $response['message'] = "Post created successfully!";
            $response['postID'] = $new_post_id; // Return the new post ID
            error_log("create_post.php: Post inserted successfully. New PostID: $new_post_id");
        } else {
            $conn->rollback();
            error_log("create_post.php: Error executing post insertion: " . $stmt->error);
            $response['status'] = "error";
            $response['message'] = "Failed to create post: " . $stmt->error;
        }
    } catch (mysqli_sql_exception $e) {
        $conn->rollback();
        error_log("create_post.php: SQL Exception: " . $e->getMessage() . " Code: " . $e->getCode());
        $response['status'] = "error";
        $response['message'] = "Database error during post creation: " . $e->getMessage();
    } catch (Exception $e) {
        $conn->rollback();
        error_log("create_post.php: General Exception: " . $e->getMessage());
        $response['status'] = "error";
        $response['message'] = "An unexpected server error occurred.";
    } finally {
        if ($stmt) {
            $stmt->close();
        }
    }

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only POST is allowed.";
    error_log("create_post.php: Invalid request method: " . $_SERVER['REQUEST_METHOD']);
}

echo json_encode($response);
$conn->close();

?>
