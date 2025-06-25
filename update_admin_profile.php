<?php

header("Content-Type: application/json");
include 'db_connect.php';

$response = array();

$conn = new mysqli($servername, $username, $password, $dbname);

if ($conn->connect_error) {
    error_log("DB Connection Failed: " . $conn->connect_error);
    echo json_encode(["status" => "error", "message" => "Database connection failed."]);
    exit();
}

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    $data = json_decode(file_get_contents("php://input"), true);

    $adminId = $data['admin_id'] ?? '';
    $adminName = $data['admin_name'] ?? '';
    $adminGmail = $data['admin_gmail'] ?? '';
    $adminPhone = $data['admin_phone'] ?? '';
    $adminStatus = $data['admin_status'] ?? 'Active'; // Default to Active if not provided
    $adminProfileBase64 = $data['admin_profile_base64'] ?? null; // Base64 string of the image

    if (empty($adminId) || empty($adminName) || empty($adminGmail) || empty($adminPhone)) {
        $response['status'] = "error";
        $response['message'] = "Missing required fields (admin_id, admin_name, admin_gmail, admin_phone).";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $uploadDir = 'uploads/admin_profiles/';
    if (!is_dir($uploadDir)) {
        mkdir($uploadDir, 0777, true); // Create directory if it doesn't exist
    }

    $profilePath = null;
    $updateProfileQueryPart = "";
    $bindParams = "ssss"; // For adminName, adminGmail, adminPhone, adminStatus

    // Determine if profile picture needs update
    if ($adminProfileBase64 !== null) {
        $imageName = uniqid() . '.jpeg'; // Using jpeg for consistency
        $decodedImage = base64_decode($adminProfileBase64);
        $filePath = $uploadDir . $imageName;

        if (file_put_contents($filePath, $decodedImage)) {
            $profilePath = $filePath; // Store the relative path
            $updateProfileQueryPart = ", adminProfile = ?";
            $bindParams .= "s"; // Add 's' for profilePath
        } else {
            $response['status'] = "error";
            $response['message'] = "Failed to save profile image.";
            echo json_encode($response);
            $conn->close();
            exit();
        }
    }

    // Append 's' for adminId at the end, as it's always the last parameter in the WHERE clause
    $bindParams .= "s"; 

    $sql = "UPDATE admin SET adminName = ?, adminGmail = ?, adminPhone = ?, adminStatus = ? $updateProfileQueryPart WHERE adminID = ?";
    $stmt = $conn->prepare($sql);

    if ($stmt === false) {
        $response['status'] = "error";
        $response['message'] = "Failed to prepare statement: " . $conn->error;
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Bind parameters based on whether profile image is updated
    if ($adminProfileBase64 !== null) {
        // Order of parameters: adminName, adminGmail, adminPhone, adminStatus, profilePath, adminId
        $stmt->bind_param($bindParams, $adminName, $adminGmail, $adminPhone, $adminStatus, $profilePath, $adminId);
    } else {
        // Order of parameters: adminName, adminGmail, adminPhone, adminStatus, adminId
        $stmt->bind_param($bindParams, $adminName, $adminGmail, $adminPhone, $adminStatus, $adminId);
    }

    if ($stmt->execute()) {
        if ($stmt->affected_rows > 0) {
            $response['status'] = "success";
            $response['message'] = "Admin profile updated successfully.";
        } else {
            // No rows affected means adminId might not exist or no data changed
            $response['status'] = "info";
            $response['message'] = "No changes made or admin ID not found.";
        }
    } else {
        $response['status'] = "error";
        $response['message'] = "Failed to execute statement: " . $stmt->error;
    }

    $stmt->close();
} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only POST is allowed.";
}

echo json_encode($response);
$conn->close();

?>