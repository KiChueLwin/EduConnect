<?php
header("Content-Type: application/json");
header("Access-Control-Allow-Origin: *");
header("Access-Control-Allow-Methods: POST, GET, OPTIONS");
header("Access-Control-Allow-Headers: Content-Type, Access-Control-Allow-Headers, Authorization, X-Requested-With");

require_once 'db_connect.php'; // Include your database connection file

global $conn; 

$response = array();

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    $json_data = file_get_contents("php://input");
    $data = json_decode($json_data, true);

    if (json_last_error() !== JSON_ERROR_NONE || $data === null) {
        $response['status'] = "error";
        $response['message'] = "Invalid JSON input.";
        echo json_encode($response);
        exit();
    }

    // Extract data for parent
    $parID = $data['parID'] ?? ''; // CHANGED from stID
    $currentPassword = $data['currentPassword'] ?? '';
    $newPassword = $data['newPassword'] ?? '';

    if (empty($parID) || empty($currentPassword) || empty($newPassword)) {
        $response['status'] = "error";
        $response['message'] = "Missing required fields (parent ID, current password, or new password)."; // UPDATED message
        echo json_encode($response);
        exit();
    }

    // Ensure this matches your Android app's MIN_PASSWORD_LENGTH
    if (strlen($newPassword) < 6) { 
        $response['status'] = "error";
        $response['message'] = "New password must be at least 6 characters long.";
        echo json_encode($response);
        exit();
    }

    // 1. Verify current password
    // Select from 'parents' table, using 'parID' and 'parPassword'
    $stmt = $conn->prepare("SELECT parPassword FROM parents WHERE parID = ?"); // UPDATED table and column
    $stmt->bind_param("s", $parID); // Use parID
    $stmt->execute();
    $result = $stmt->get_result();

    if ($result->num_rows > 0) {
        $row = $result->fetch_assoc();
        $hashedCurrentPasswordFromDB = $row['parPassword']; // UPDATED column name

        if (password_verify($currentPassword, $hashedCurrentPasswordFromDB)) {
            // Current password is correct, proceed to update
            $hashedNewPassword = password_hash($newPassword, PASSWORD_DEFAULT);

            // Update 'parents' table, 'parPassword' column
            $update_stmt = $conn->prepare("UPDATE parents SET parPassword = ? WHERE parID = ?"); // UPDATED table and column
            $update_stmt->bind_param("ss", $hashedNewPassword, $parID); // Use parID

            if ($update_stmt->execute()) {
                if ($update_stmt->affected_rows > 0) {
                    $response['status'] = "success";
                    $response['message'] = "Parent password changed successfully."; // UPDATED message
                } else {
                    $response['status'] = "error";
                    $response['message'] = "Parent password is the same as current password or no changes were made."; // UPDATED message
                }
            } else {
                $response['status'] = "error";
                $response['message'] = "Failed to update parent password: " . $update_stmt->error; // UPDATED message
            }
            $update_stmt->close();
        } else {
            $response['status'] = "error";
            $response['message'] = "Incorrect current password for parent."; // UPDATED message
        }
    } else {
        $response['status'] = "error";
        $response['message'] = "Parent not found."; // UPDATED message
    }

    $stmt->close();
    $conn->close();

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only POST is allowed.";
}

echo json_encode($response);
?>