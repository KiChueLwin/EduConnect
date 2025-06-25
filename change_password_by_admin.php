<?php

header("Content-Type: application/json");
include 'db_connect.php'; // Your database connection file

$response = array();

// Establish database connection
$conn = new mysqli($servername, $username, $password, $dbname);

if ($conn->connect_error) {
    error_log("DB Connection Failed: " . $conn->connect_error);
    echo json_encode(["status" => "error", "message" => "Database connection failed."]);
    exit();
}

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    // Decode JSON input
    $data = json_decode(file_get_contents("php://input"), true);

    $adminId = $data['admin_id'] ?? '';
    $currentPassword = $data['current_password'] ?? '';
    $newPassword = $data['new_password'] ?? '';

    // Input validation
    if (empty($adminId) || empty($currentPassword) || empty($newPassword)) {
        $response['status'] = "error";
        $response['message'] = "Missing required fields (admin_id, current_password, new_password).";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // 1. Verify current password
    // Fetch the hashed password from the database for the given adminId
    $stmt = $conn->prepare("SELECT adminPassword FROM admin WHERE adminID = ?");
    if ($stmt === false) {
        $response['status'] = "error";
        $response['message'] = "Failed to prepare statement for password verification: " . $conn->error;
        echo json_encode($response);
        $conn->close();
        exit();
    }
    $stmt->bind_param("s", $adminId);
    $stmt->execute();
    $result = $stmt->get_result();

    if ($result->num_rows === 0) {
        $response['status'] = "error";
        $response['message'] = "Admin not found.";
        echo json_encode($response);
        $stmt->close();
        $conn->close();
        exit();
    }

    $admin = $result->fetch_assoc();
    $hashedCurrentPasswordFromDb = $admin['adminPassword'];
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
    // PASSWORD_DEFAULT is currently bcrypt, a strong hashing algorithm.
    $hashedNewPassword = password_hash($newPassword, PASSWORD_DEFAULT);

    // 3. Update password in the database
    $stmt = $conn->prepare("UPDATE admin SET adminPassword = ? WHERE adminID = ?");
    if ($stmt === false) {
        $response['status'] = "error";
        $response['message'] = "Failed to prepare statement for password update: " . $conn->error;
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $stmt->bind_param("ss", $hashedNewPassword, $adminId);

    if ($stmt->execute()) {
        if ($stmt->affected_rows > 0) {
            $response['status'] = "success";
            $response['message'] = "Password changed successfully.";
        } else {
            // This might happen if the new password hashes to the same value as the old one,
            // or if the adminId is valid but no change was technically made.
            $response['status'] = "info";
            $response['message'] = "No changes made to password (new password might be the same, or admin ID not found).";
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