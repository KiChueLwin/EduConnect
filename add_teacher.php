<?php

// For development/debugging: set display_errors to 1 to see errors directly in browser/Postman.
// For production: set display_errors to 0 to prevent sensitive error information from being exposed.
ini_set('display_errors', 1); // Set to 1 for debugging, 0 for production
ini_set('display_startup_errors', 1); // Set to 1 for debugging, 0 for production
error_reporting(E_ALL); // Still log all errors, just don't display them to client if display_errors is 0

header("Content-Type: application/json"); // Always send JSON header

// Include your database connection details.
// This file should define $servername, $username, $password, $dbname, and $base_url.
include 'db_connect.php';

$response = array();

// Establish database connection
$conn = new mysqli($servername, $username, $password, $dbname);

// Check database connection
if ($conn->connect_error) {
    error_log("DB Connection Failed: " . $conn->connect_error);
    $response['status'] = "error";
    $response['message'] = "Database connection failed.";
    echo json_encode($response);
    exit(); // Terminate script after sending response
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
        // Remove quotes from both ends if present
        if (strlen($str) >= 2 && $str[0] == '"' && $str[strlen($str) - 1] == '"') {
            $str = substr($str, 1, -1);
        }
        return trim($str); // Then trim whitespace
    }
    return $str;
}

// Check if the request method is POST
if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    // Sanitize and retrieve POST data using the new unquoteAndTrimString function
    // Applying this to all text fields for robustness against various input methods.
    $trName = unquoteAndTrimString($_POST['trName'] ?? '');
    $trPosition = unquoteAndTrimString($_POST['trPosition'] ?? '');
    $trMail = unquoteAndTrimString($_POST['trMail'] ?? '');
    $trPassword = unquoteAndTrimString($_POST['trPassword'] ?? '');
    $trStatus = unquoteAndTrimString($_POST['trStatus'] ?? 'Active'); // Default to 'Active'
    $schID = unquoteAndTrimString($_POST['schID'] ?? ''); // School ID (Foreign Key)

    // --- DEBUGGING LOGS (keep these during development, remove in production) ---
    error_log("DEBUG PHP (add_teacher.php): Received trName: '" . $trName . "' (length: " . strlen($trName) . ")");
    error_log("DEBUG PHP (add_teacher.php): Received trPosition: '" . $trPosition . "' (length: " . strlen($trPosition) . ")");
    error_log("DEBUG PHP (add_teacher.php): Received trMail: '" . $trMail . "' (length: " . strlen($trMail) . ")");
    error_log("DEBUG PHP (add_teacher.php): Received trStatus: '" . $trStatus . "' (length: " . strlen($trStatus) . ")");
    error_log("DEBUG PHP (add_teacher.php): Received schID: '" . $schID . "' (length: " . strlen($schID) . ")");
    // --- END DEBUGGING LOGS ---

    // Validate required fields
    if (empty($trName) || empty($trMail) || empty($trPassword) || empty($trPosition) || empty($schID)) {
        $response['status'] = "error";
        $response['message'] = "Teacher name, position, email, password, and School ID are required.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Validate email format
    if (!filter_var($trMail, FILTER_VALIDATE_EMAIL)) {
        $response['status'] = "error";
        $response['message'] = "Invalid email format.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Hash the password
    $hashedPassword = password_hash($trPassword, PASSWORD_DEFAULT);
    if ($hashedPassword === false) {
        $response['status'] = "error";
        $response['message'] = "Failed to hash password.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Generate a new unique trID (e.g., TR000001)
    // Using SELECT FOR UPDATE to prevent race conditions if multiple inserts happen simultaneously
    $conn->begin_transaction(); // Start transaction for safe ID generation
    try {
        $sql_last_id = "SELECT trID FROM teacher ORDER BY trID DESC LIMIT 1 FOR UPDATE";
        $result_last_id = $conn->query($sql_last_id);
        $last_id_num = 0;
        if ($result_last_id && $result_last_id->num_rows > 0) {
            $row = $result_last_id->fetch_assoc();
            $last_id_num = (int) substr($row['trID'], 2); // Extract number from "TR000001"
        }
        $new_tr_id = "TR" . str_pad($last_id_num + 1, 6, '0', STR_PAD_LEFT);
        error_log("DEBUG PHP (add_teacher.php): Generated new trID: " . $new_tr_id);
    } catch (Exception $e) {
        $conn->rollback(); // Rollback if ID generation fails
        error_log("Error generating trID: " . $e->getMessage());
        $response['status'] = "error";
        $response['message'] = "Failed to generate unique teacher ID.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // --- Profile Image Upload Handling ---
    $trProfilePath = NULL; // Default to NULL if no image is uploaded
    // Define the relative upload directory. Ensure this path is correct relative to your script.
    // Example: C:\\xampp\\htdocs\\CommunicationBookAPI\\uploads\\teacher_profiles\\
    $upload_dir = "uploads/teacher_profiles/"; // Ensure this matches your server setup

    // Create directory if it doesn't exist
    if (!is_dir($upload_dir)) {
        if (!mkdir($upload_dir, 0755, true)) { // 0755 permissions for directory creation
            error_log("Failed to create upload directory: " . $upload_dir);
            $response['status'] = "error";
            $response['message'] = "Failed to create upload directory for profiles.";
            echo json_encode($response);
            $conn->close();
            exit();
        }
    }

    if (isset($_FILES['trProfile']) && $_FILES['trProfile']['error'] == UPLOAD_ERR_OK) {
        $file_tmp_name = $_FILES['trProfile']['tmp_name'];
        $file_name = $_FILES['trProfile']['name'];
        $file_type = $_FILES['trProfile']['type'];
        $file_size = $_FILES['trProfile']['size'];

        $file_ext = strtolower(pathinfo($file_name, PATHINFO_EXTENSION));
        $allowed_extensions = array('jpg', 'jpeg', 'png', 'gif');

        if (!in_array($file_ext, $allowed_extensions)) {
            $response['status'] = "error";
            $response['message'] = "Invalid image file type. Only JPG, JPEG, PNG, GIF are allowed.";
            echo json_encode($response);
            $conn->close();
            exit();
        }

        // Create a unique file name for the uploaded image using the new teacher ID and timestamp
        $unique_file_name = $new_tr_id . "_" . time() . "." . $file_ext;
        $destination_path = $upload_dir . $unique_file_name;

        if (move_uploaded_file($file_tmp_name, $destination_path)) {
            $trProfilePath = $destination_path; // Store the relative path in the database
            error_log("DEBUG PHP (add_teacher.php): Profile image uploaded to: " . $trProfilePath);
        } else {
            error_log("Failed to move uploaded file: " . $file_tmp_name . " to " . $destination_path . " - Error: " . error_get_last()['message']);
            $response['status'] = "error";
            $response['message'] = "Failed to upload profile image.";
            echo json_encode($response);
            $conn->close();
            exit();
        }
    } else {
        error_log("DEBUG PHP (add_teacher.php): No trProfile file uploaded or an upload error occurred. Error code: " . ($_FILES['trProfile']['error'] ?? 'N/A'));
    }


    // Prepare and execute the INSERT statement with all teacher details
    // Make sure the column names match your database schema exactly
    $stmt = $conn->prepare("INSERT INTO teacher (trID, trName, trPosition, trMail, trPassword, trStatus, trProfile, schID) VALUES (?, ?, ?, ?, ?, ?, ?, ?)");
    if ($stmt === false) {
        $conn->rollback(); // Rollback if statement preparation fails
        error_log("Failed to prepare statement for teacher insertion: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare teacher insertion statement.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Bind parameters: 's' for string. We now have 8 parameters.
    // 'ssssssss' corresponds to trID, trName, trPosition, trMail, trPassword, trStatus, trProfile, schID
    $stmt->bind_param("ssssssss", $new_tr_id, $trName, $trPosition, $trMail, $hashedPassword, $trStatus, $trProfilePath, $schID);

    try {
        if ($stmt->execute()) {
            $conn->commit(); // Commit transaction on success
            $response['status'] = "success";
            $response['message'] = "Teacher added successfully.";
            $response['trID'] = $new_tr_id;
            // Construct the full profile URL for the response (if available)
            // Ensure $base_url is correctly defined in db_connect.php (e.g., "http://10.0.2.2:8080/CommunicationBookAPI/")
            $response['profile_url'] = ($trProfilePath !== NULL) ? $base_url . $trProfilePath : NULL;
            error_log("DEBUG PHP (add_teacher.php): Teacher added successfully: " . $new_tr_id);
        } else {
            $conn->rollback(); // Rollback transaction on execution failure
            // If image was uploaded but DB insert failed, delete the image to avoid orphaned files
            if ($trProfilePath !== NULL && file_exists($trProfilePath)) {
                unlink($trProfilePath);
                error_log("DEBUG PHP (add_teacher.php): Deleted orphaned image: " . $trProfilePath);
            }
            error_log("Error executing teacher insertion: " . $stmt->error);
            $response['status'] = "error";
            $response['message'] = "Failed to add teacher: " . $stmt->error;
        }
    } catch (mysqli_sql_exception $e) {
        $conn->rollback(); // Rollback transaction on SQL exception
        // If image was uploaded but DB insert failed, delete the image
        if ($trProfilePath !== NULL && file_exists($trProfilePath)) {
            unlink($trProfilePath);
        }
        error_log("SQL Exception in add_teacher.php: " . $e->getMessage() . " Code: " . $e->getCode());
        if ($e->getCode() == 1452) { // MySQL error code for foreign key constraint fail
            $response['status'] = "error";
            $response['message'] = "Invalid School ID. The provided school does not exist in the database.";
        } elseif ($e->getCode() == 1062) { // MySQL error code for Duplicate entry (e.g., unique email)
            $response['status'] = "error";
            $response['message'] = "A teacher with this email already exists.";
        } else {
            $response['status'] = "error";
            $response['message'] = "Database error: " . $e->getMessage();
        }
    } catch (Exception $e) {
        $conn->rollback(); // Rollback transaction for other exceptions
        if ($trProfilePath !== NULL && file_exists($trProfilePath)) {
            unlink($trProfilePath);
        }
        error_log("General Exception in add_teacher.php: " . $e->getMessage());
        $response['status'] = "error";
        $response['message'] = "An unexpected server error occurred.";
    } finally {
        if ($stmt) {
            $stmt->close(); // Always close the statement if it was prepared
        }
    }

} else {
    // Handle invalid request method
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only POST is allowed.";
}

echo json_encode($response); // Encode and send the JSON response
$conn->close(); // Close the database connection

?>
