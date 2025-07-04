<?php

header("Content-Type: application/json");

// For production: set display_errors to 0
ini_set('display_errors', 0);
ini_set('display_startup_errors', 0);
error_reporting(E_ALL);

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

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    // Read JSON input directly from the request body
    $data = json_decode(file_get_contents("php://input"), true);

    $trID = $data['trID'] ?? '';
    $trName = $data['trName'] ?? '';
    $trPosition = $data['trPosition'] ?? '';
    $trMail = $data['trMail'] ?? '';
    $trProfileBase64 = $data['trProfileBase64'] ?? null; // Base64 string of the image

    // Validate required fields based on your desired update data
    if (empty($trID) || empty($trName) || empty($trPosition) || empty($trMail)) {
        $response['status'] = "error";
        $response['message'] = "Missing required fields (trID, trName, trPosition, trMail).";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $uploadDir = 'uploads/teacher_profiles/';
    // Ensure the upload directory exists
    if (!is_dir($uploadDir)) {
        if (!mkdir($uploadDir, 0777, true)) { // Recursive and readable/writable
            error_log("Failed to create upload directory: " . $uploadDir);
            $response['status'] = "error";
            $response['message'] = "Server error: Failed to create upload directory.";
            echo json_encode($response);
            $conn->close();
            exit();
        }
    }

    $profilePath = null;
    $updateProfileQueryPart = "";
    $bindParams = "sss"; // For trName, trPosition, trMail

    // Determine if profile picture needs update
    if ($trProfileBase64 !== null) {
        // Generate image name with teacher ID prefix and unique ID for better organization
        $imageName = $trID . '_' . uniqid() . '.jpeg'; // Using jpeg for consistency
        $decodedImage = base64_decode($trProfileBase64);

        if ($decodedImage === false) {
            $response['status'] = "error";
            $response['message'] = "Invalid Base64 string for profile image.";
            echo json_encode($response);
            $conn->close();
            exit();
        }

        $filePath = $uploadDir . $imageName;

        if (file_put_contents($filePath, $decodedImage)) {
            // CRITICAL CHANGE: Store the relative path in the database
            $profilePath = $filePath; // Store 'uploads/teacher_profiles/TR000001_uniqueid.jpeg'
            $updateProfileQueryPart = ", trProfile = ?";
            $bindParams .= "s"; // Add 's' for profilePath
            error_log("Teacher profile image saved to: " . $profilePath);
        } else {
            error_log("Failed to save profile image to: " . $filePath);
            $response['status'] = "error";
            $response['message'] = "Failed to save profile image on server.";
            echo json_encode($response);
            $conn->close();
            exit();
        }
    }

    // Append 's' for trID at the end, as it's always the last parameter in the WHERE clause
    $bindParams .= "s"; 

    $sql = "UPDATE teacher SET trName = ?, trPosition = ?, trMail = ? $updateProfileQueryPart WHERE trID = ?";
    $stmt = $conn->prepare($sql);

    if ($stmt === false) {
        error_log("update_teacher_profile.php: Failed to prepare statement: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare update query.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Bind parameters based on whether profile image is updated
    if ($trProfileBase64 !== null) {
        // Order of parameters: trName, trPosition, trMail, profilePath, trID
        $stmt->bind_param($bindParams, $trName, $trPosition, $trMail, $profilePath, $trID);
    } else {
        // Order of parameters: trName, trPosition, trMail, trID
        $stmt->bind_param($bindParams, $trName, $trPosition, $trMail, $trID);
    }

    if ($stmt->execute()) {
        if ($stmt->affected_rows > 0) {
            $response['status'] = "success";
            $response['message'] = "Teacher profile updated successfully.";
            // Return the new profile URL to the app for immediate display if updated, or the existing one
            // This response to the app should be the full URL, even if the DB stores relative.
            if ($profilePath !== null) {
                 $base_url = "http://10.0.2.2:8080/CommunicationBookAPI/"; // Your server's base URL
                $response['profile_url'] = $base_url . $profilePath; // Send full URL to app
            } else {
                // Fetch the current profile URL from DB if no new image was uploaded
                $currentProfileSql = "SELECT trProfile FROM teacher WHERE trID = ?";
                $currentProfileStmt = $conn->prepare($currentProfileSql);
                if ($currentProfileStmt) {
                    $currentProfileStmt->bind_param("s", $trID);
                    $currentProfileStmt->execute();
                    $currentProfileResult = $currentProfileStmt->get_result();
                    if ($currentProfileResult->num_rows > 0) {
                        $row = $currentProfileResult->fetch_assoc();
                        $base_url = "http://10.0.2.2:8080/CommunicationBookAPI/"; // Your server's base URL
                        $response['profile_url'] = $base_url . $row['trProfile']; // Convert to full URL for app
                    } else {
                        $response['profile_url'] = null; 
                    }
                    $currentProfileStmt->close();
                } else {
                    error_log("Failed to prepare current profile URL fetch statement: " . $conn->error);
                    $response['profile_url'] = null;
                }
            }
        } else {
            $response['status'] = "info";
            $response['message'] = "No changes made or teacher ID not found.";
            // If no changes, still try to send back the existing profile URL
            $currentProfileSql = "SELECT trProfile FROM teacher WHERE trID = ?";
            $currentProfileStmt = $conn->prepare($currentProfileSql);
            if ($currentProfileStmt) {
                $currentProfileStmt->bind_param("s", $trID);
                $currentProfileStmt->execute();
                $currentProfileResult = $currentProfileStmt->get_result();
                if ($currentProfileResult->num_rows > 0) {
                    $row = $currentProfileResult->fetch_assoc();
                    $base_url = "http://10.0.2.2:8080/CommunicationBookAPI/"; // Your server's base URL
                    $response['profile_url'] = $base_url . $row['trProfile']; // Convert to full URL for app
                } else {
                    $response['profile_url'] = null;
                }
                $currentProfileStmt->close();
            } else {
                error_log("Failed to prepare current profile URL fetch statement (info branch): " . $conn->error);
                $response['profile_url'] = null;
            }
        }
    } else {
        error_log("update_teacher_profile.php: Execute failed: " . $stmt->error);
        $response['status'] = "error";
        $response['message'] = "Failed to execute update query.";
    }

    $stmt->close();

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only POST is allowed.";
}

echo json_encode($response);
$conn->close();

?>