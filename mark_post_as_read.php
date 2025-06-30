<?php

ini_set('display_errors', 0); // Disable display of errors for production
ini_set('display_startup_errors', 0); // Disable display of startup errors
error_reporting(E_ALL); // Report all errors for logging purposes

header("Content-Type: application/json"); // Set content type to JSON

// Include your database connection file
include 'db_connect.php';

$response = array(); // Initialize response array

// Create a new database connection
$conn = new mysqli($servername, $username, $password, $dbname);

// Check database connection
if ($conn->connect_error) {
    // Log the error for debugging purposes (won't be displayed to the user)
    error_log("DB Connection Failed: " . $conn->connect_error);
    $response['status'] = "error";
    $response['message'] = "Database connection failed.";
    echo json_encode($response);
    exit(); // Terminate script execution
}

// Check if the request method is POST
if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    // Get raw POST data (JSON payload)
    $data = json_decode(file_get_contents("php://input"), true);

    // Extract parameters, providing empty strings as defaults if not present
    $userID = $data['userID'] ?? '';
    $userType = $data['userType'] ?? ''; // e.g., "Teacher", "Student", "Parent"
    $postID = $data['postID'] ?? '';

    // Validate required parameters
    if (empty($userID) || empty($userType) || empty($postID)) {
        $response['status'] = "error";
        $response['message'] = "Missing required parameters: userID, userType, or postID.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // --- Start Application-Level User Validation ---
    $userTable = '';
    $userIDColumn = '';

    switch ($userType) {
        case 'Teacher':
            $userTable = 'teacher';
            $userIDColumn = 'trID';
            break;
        case 'Student':
            $userTable = 'student';
            $userIDColumn = 'stID';
            break;
        case 'Parent':
            $userTable = 'parent';
            $userIDColumn = 'parID'; // Assuming 'parID' is the ID column in your 'parent' table
            break;
        default:
            $response['status'] = "error";
            $response['message'] = "Invalid userType provided. Must be 'Teacher', 'Student', or 'Parent'.";
            echo json_encode($response);
            $conn->close();
            exit();
    }

    // Prepare and execute statement to check if the user exists in the specified table
    $checkUserSql = "SELECT COUNT(*) FROM $userTable WHERE $userIDColumn = ?";
    $checkUserStmt = $conn->prepare($checkUserSql);

    if ($checkUserStmt === false) {
        error_log("mark_post_as_read.php: Failed to prepare user check statement: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare user validation query.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $checkUserStmt->bind_param("s", $userID);
    $checkUserStmt->execute();
    $checkUserResult = $checkUserStmt->get_result();
    $row = $checkUserResult->fetch_row();
    $userExists = $row[0] > 0;
    $checkUserStmt->close();

    if (!$userExists) {
        $response['status'] = "error";
        $response['message'] = "The provided " . $userType . " ID does not exist.";
        echo json_encode($response);
        $conn->close();
        exit();
    }
    // --- End Application-Level User Validation ---


    // Check if the post is already marked as read by this user
    $checkReadSql = "SELECT COUNT(*) FROM user_post_read_status WHERE userID = ? AND userType = ? AND postID = ?";
    $checkReadStmt = $conn->prepare($checkReadSql);

    if ($checkReadStmt === false) {
        error_log("mark_post_as_read.php: Failed to prepare read status check statement: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare read status check query.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $checkReadStmt->bind_param("sss", $userID, $userType, $postID);
    $checkReadStmt->execute();
    $checkReadResult = $checkReadStmt->get_result();
    $row = $checkReadResult->fetch_row();
    $isAlreadyRead = $row[0] > 0;
    $checkReadStmt->close();

    if ($isAlreadyRead) {
        $response['status'] = "success"; // Consider it a success if already marked
        $response['message'] = "Post already marked as read by this user.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Insert the new read status record
    $sql = "INSERT INTO user_post_read_status (userID, userType, postID, read_at) VALUES (?, ?, ?, NOW())";
    $stmt = $conn->prepare($sql);

    if ($stmt === false) {
        error_log("mark_post_as_read.php: Failed to prepare insert statement: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare query for marking post as read.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $stmt->bind_param("sss", $userID, $userType, $postID);

    if ($stmt->execute()) {
        $response['status'] = "success";
        $response['message'] = "Post marked as read successfully.";
    } else {
        // Log the exact error from the statement execution
        error_log("mark_post_as_read.php: Execute failed: " . $stmt->error);
        $response['status'] = "error";
        $response['message'] = "Failed to mark post as read: " . $stmt->error;
    }

    $stmt->close();

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only POST is allowed.";
}

echo json_encode($response); // Encode and send the final JSON response
$conn->close(); // Close the database connection

?>
