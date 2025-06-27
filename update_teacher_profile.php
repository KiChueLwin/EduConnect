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

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    // Collect data from POST fields (which come from Multipart form)
    $trID = $_POST['trID'] ?? '';
    $trName = $_POST['trName'] ?? '';
    $trPosition = $_POST['trPosition'] ?? '';
    $trMail = $_POST['trMail'] ?? '';
    $trStatus = $_POST['trStatus'] ?? '';

    // Validate required fields
    if (empty($trID) || empty($trName) || empty($trPosition) || empty($trMail) || empty($trStatus)) {
        $response['status'] = "error";
        $response['message'] = "Required fields (trID, trName, trPosition, trMail, trStatus) are missing.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $profile_url = null; // Initialize profile URL
    $update_profile_image_sql = ""; // SQL part for image update
    $profile_param_type = ""; // Parameter type for profile image (s for string or empty)
    $profile_param_value = []; // Parameter value for profile image

    // Handle profile image upload if provided
    if (isset($_FILES['trProfile']) && $_FILES['trProfile']['error'] === UPLOAD_ERR_OK) {
        $uploadDir = '../uploads/teacher_profiles/'; // Ensure this directory exists and is writable
        if (!is_dir($uploadDir)) {
            mkdir($uploadDir, 0777, true);
        }

        $fileTmpPath = $_FILES['trProfile']['tmp_name'];
        $fileName = basename($_FILES['trProfile']['name']);
        $fileSize = $_FILES['trProfile']['size'];
        $fileType = $_FILES['trProfile']['type'];
        $fileNameCmps = explode(".", $fileName);
        $fileExtension = strtolower(end($fileNameCmps));

        $newFileName = md5(time() . $fileName) . '.' . $fileExtension;
        $destPath = $uploadDir . $newFileName;

        $allowedfileExtensions = array('jpg', 'gif', 'png', 'jpeg');
        if (in_array($fileExtension, $allowedfileExtensions)) {
            if (move_uploaded_file($fileTmpPath, $destPath)) {
                $profile_url = "http://10.0.2.2:8080/CommunicationBookAPI/uploads/teacher_profiles/" . $newFileName; // IMPORTANT: Update with your actual base URL
                $update_profile_image_sql = ", trProfile = ?";
                $profile_param_type = "s";
                $profile_param_value = [$profile_url];
                error_log("Profile image uploaded to: " . $profile_url);
            } else {
                error_log("Failed to move uploaded file: " . $_FILES['trProfile']['error']);
                $response['status'] = "error";
                $response['message'] = "Failed to upload profile image.";
                echo json_encode($response);
                $conn->close();
                exit();
            }
        } else {
            $response['status'] = "error";
            $response['message'] = "Invalid file type for profile image. Only JPG, JPEG, PNG, GIF are allowed.";
            echo json_encode($response);
            $conn->close();
            exit();
        }
    }

    // Prepare SQL statement
    $sql = "UPDATE teacher SET trName = ?, trPosition = ?, trMail = ?, trStatus = ?{$update_profile_image_sql} WHERE trID = ?";
    $stmt = $conn->prepare($sql);

    if ($stmt === false) {
        error_log("update_teacher_profile.php: Failed to prepare statement: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare update query.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Bind parameters
    $param_types = "ssss" . $profile_param_type . "s";
    $params = array_merge([$trName, $trPosition, $trMail, $trStatus], $profile_param_value, [$trID]);

    $stmt->bind_param($param_types, ...$params);

    if ($stmt->execute()) {
        if ($stmt->affected_rows > 0) {
            $response['status'] = "success";
            $response['message'] = "Teacher profile updated successfully.";
            if ($profile_url !== null) {
                $response['profile_url'] = $profile_url; // Return the new profile URL
            } else {
                // If no new image was uploaded, fetch the current profile URL from DB
                $currentProfileSql = "SELECT trProfile FROM teacher WHERE trID = ?";
                $currentProfileStmt = $conn->prepare($currentProfileSql);
                $currentProfileStmt->bind_param("s", $trID);
                $currentProfileStmt->execute();
                $currentProfileResult = $currentProfileStmt->get_result();
                if ($currentProfileResult->num_rows > 0) {
                    $row = $currentProfileResult->fetch_assoc();
                    $response['profile_url'] = $row['trProfile']; // Return existing URL
                } else {
                    $response['profile_url'] = null; // Should not happen if trID is valid
                }
                $currentProfileStmt->close();
            }
        } else {
            // No rows affected might mean data was the same or trID not found
            $response['status'] = "info"; // Changed to info, not error, if no changes
            $response['message'] = "Teacher profile found but no changes were applied or trID not found.";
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
