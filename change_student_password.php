<?php
header("Content-Type: application/json");
header("Access-Control-Allow-Origin: *");
header("Access-Control-Allow-Methods: POST, GET, OPTIONS");
header("Access-Control-Allow-Headers: Content-Type, Access-Control-Allow-Headers, Authorization, X-Requested-With");

require_once 'db_connect.php'; // Include your database connection file

// Since db_connect.php directly establishes $conn, we just need to declare it global here.
// db_connect.php will handle the exit() if connection fails, so if we reach here, $conn is valid.
global $conn; 

$response = array();

// Check if the request method is POST
if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    // Get the raw POST data
    $json_data = file_get_contents("php://input");
    $data = json_decode($json_data, true);

    // Check if JSON decoding was successful and data is not null
    if (json_last_error() !== JSON_ERROR_NONE || $data === null) {
        $response['status'] = "error";
        $response['message'] = "Invalid JSON input.";
        echo json_encode($response);
        exit();
    }

    // Extract data
    $stID = $data['stID'] ?? '';
    $currentPassword = $data['currentPassword'] ?? '';
    $newPassword = $data['newPassword'] ?? '';

    // Basic validation
    if (empty($stID) || empty($currentPassword) || empty($newPassword)) {
        $response['status'] = "error";
        $response['message'] = "Missing required fields (student ID, current password, or new password).";
        echo json_encode($response);
        exit();
    }

    // You might want to add more robust password policy checks here (e.g., minimum length, complexity)
    // For example:
    if (strlen($newPassword) < 6) { // Ensure this matches your Android app's MIN_PASSWORD_LENGTH
        $response['status'] = "error";
        $response['message'] = "New password must be at least 6 characters long.";
        echo json_encode($response);
        exit();
    }


    // 1. Verify current password
    // Use prepared statements to prevent SQL injection
    $stmt = $conn->prepare("SELECT stPassword FROM student WHERE stID = ?");
    $stmt->bind_param("s", $stID);
    $stmt->execute();
    $result = $stmt->get_result();

    if ($result->num_rows > 0) {
        $row = $result->fetch_assoc();
        $hashedCurrentPasswordFromDB = $row['stPassword'];

        // Verify the provided current password against the hashed password in the database
        if (password_verify($currentPassword, $hashedCurrentPasswordFromDB)) {
            // Current password is correct, proceed to update
            // Hash the new password before storing it
            $hashedNewPassword = password_hash($newPassword, PASSWORD_DEFAULT);

            $update_stmt = $conn->prepare("UPDATE student SET stPassword = ? WHERE stID = ?");
            $update_stmt->bind_param("ss", $hashedNewPassword, $stID);

            if ($update_stmt->execute()) {
                if ($update_stmt->affected_rows > 0) {
                    $response['status'] = "success";
                    $response['message'] = "Password changed successfully.";
                } else {
                    $response['status'] = "error";
                    $response['message'] = "Password is the same as current password or no changes were made.";
                }
            } else {
                $response['status'] = "error";
                $response['message'] = "Failed to update password: " . $update_stmt->error;
            }
            $update_stmt->close();
        } else {
            $response['status'] = "error";
            $response['message'] = "Incorrect current password.";
        }
    } else {
        $response['status'] = "error";
        $response['message'] = "Student not found.";
    }

    $stmt->close();
    $conn->close();

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only POST is allowed.";
}

echo json_encode($response);
?>