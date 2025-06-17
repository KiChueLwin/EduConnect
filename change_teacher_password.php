<?php

header("Content-Type: application/json");
include 'db_connect.php'; // Your database connection file

$response = array();

// Establish database connection
$conn = new mysqli($servername, $username, $password, $dbname);

if ($conn->connect_error) {
    echo json_encode(["status" => "error", "message" => "Database connection failed."]);
    exit();
}

/**
 * Function to safely unquote and trim a string.
 * This function cleans string inputs by removing outer quotes and trimming whitespace.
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
    // Decode JSON input
    $data = json_decode(file_get_contents("php://input"), true);

    if ($data === null) {
        echo json_encode(["status" => "error", "message" => "Invalid JSON input."]);
        exit();
    }

    $trID = unquoteAndTrimString($data['trID'] ?? '');
    $currentPassword = unquoteAndTrimString($data['currentPassword'] ?? ''); // Clean current password input
    $newPassword = unquoteAndTrimString($data['newPassword'] ?? '');

    // Input validation
    if (empty($trID) || empty($currentPassword) || empty($newPassword)) {
        $response['status'] = "error";
        $response['message'] = "Missing required fields (trID, currentPassword, newPassword).";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // 1. Verify current password
    // Fetch the hashed password from the database for the given trID
    $stmt = $conn->prepare("SELECT trPassword FROM teacher WHERE trID = ?");
    if ($stmt === false) {
        $response['status'] = "error";
        $response['message'] = "Failed to prepare statement for password verification: " . $conn->error;
        echo json_encode($response);
        $conn->close();
        exit();
    }
    $stmt->bind_param("s", $trID);
    $stmt->execute();
    $result = $stmt->get_result();

    if ($result->num_rows === 0) {
        $response['status'] = "error";
        $response['message'] = "Teacher not found.";
        echo json_encode($response);
        $stmt->close();
        $conn->close();
        exit();
    }

    $teacher = $result->fetch_assoc();
    $hashedCurrentPasswordFromDb = $teacher['trPassword']; // The stored hash
    $stmt->close();

    // Verify the provided current password against the hashed password from the database
    if (!password_verify($currentPassword, $hashedCurrentPasswordFromDb)) {
        $response['status'] = "error";
        $response['message'] = "Incorrect current password.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // 2. Hash the new password before storing it
    $hashedNewPassword = password_hash($newPassword, PASSWORD_DEFAULT);
    if ($hashedNewPassword === false) {
        $response['status'] = "error";
        $response['message'] = "Failed to hash new password.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // 3. Update password in the database
    $stmt = $conn->prepare("UPDATE teacher SET trPassword = ? WHERE trID = ?");
    if ($stmt === false) {
        $response['status'] = "error";
        $response['message'] = "Failed to prepare statement for password update: " . $conn->error;
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $stmt->bind_param("ss", $hashedNewPassword, $trID);

    if ($stmt->execute()) {
        if ($stmt->affected_rows > 0) {
            $response['status'] = "success";
            $response['message'] = "Password changed successfully.";
        } else {
            $response['status'] = "info"; // Use "info" for non-error, non-success
            $response['message'] = "No changes made to password (new password might be the same, or teacher ID not found).";
        }
    } else {
        $response['status'] = "error";
        $response['message'] = "Failed to update password: " . $stmt->error;
    }

    $stmt->close();

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only POST is allowed.";
}

echo json_encode($response);
$conn->close();

?>