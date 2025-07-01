<?php

ini_set('display_errors', 1);
ini_set('display_startup_errors', 1);
error_reporting(E_ALL);
ini_set('log_errors', 1);
ini_set('error_log', 'C:/xampp/apache/logs/error.log'); // Adjust path if necessary

header("Content-Type: application/json");

// *** IMPORTANT: Adjust this path to your actual db_connect.php file ***
include 'db_connect.php'; // Ensure this file has your database connection details

$response = array();

// Establish database connection
$conn = new mysqli($servername, $username, $password, $dbname);

// Check connection
if ($conn->connect_error) {
    error_log("DB Connection Failed in update_student_profile.php: " . $conn->connect_error);
    $response['status'] = "error";
    $response['message'] = "Database connection failed.";
    echo json_encode($response);
    exit();
}

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    // Check for the 'data' part (text fields as JSON)
    if (!isset($_POST['data'])) {
        $response['status'] = "error";
        $response['message'] = "Missing 'data' part in the request.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $studentDataJson = $_POST['data'];
    $studentData = json_decode($studentDataJson, true); // Decode JSON string to associative array

    // Validate and extract data
    $stID = isset($studentData['stID']) ? trim($studentData['stID']) : '';
    $stName = isset($studentData['stName']) ? trim($studentData['stName']) : '';
    $stDob = isset($studentData['stDob']) ? trim($studentData['stDob']) : '';
    $stAddress = isset($studentData['stAddress']) ? trim($studentData['stAddress']) : '';
    $stGmail = isset($studentData['stGmail']) ? trim($studentData['stGmail']) : '';
    $deleteOldProfileImage = isset($_POST['delete_old_profile_image']) && $_POST['delete_old_profile_image'] === 'true'; // Check the new part


    if (empty($stID) || empty($stName) || empty($stDob) || empty($stAddress) || empty($stGmail)) {
        $response['status'] = "error";
        $response['message'] = "All required text fields (stID, stName, stDob, stAddress, stGmail) are mandatory.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $profileImagePath = null; // Default to null, will be updated if a new image is uploaded or if old one is kept

    // Directory where profile images are stored (relative to this script)
    $uploadDir = __DIR__ . DIRECTORY_SEPARATOR . 'uploads' . DIRECTORY_SEPARATOR . 'student_profiles' . DIRECTORY_SEPARATOR;

    // Create the upload directory if it doesn't exist
    if (!is_dir($uploadDir)) {
        mkdir($uploadDir, 0777, true);
    }

    // --- Handle Profile Image Upload ---
    $newImageUploaded = false;
    if (isset($_FILES['profileImage']) && $_FILES['profileImage']['error'] === UPLOAD_ERR_OK) {
        $fileTmpPath = $_FILES['profileImage']['tmp_name'];
        $fileName = $_FILES['profileImage']['name'];
        $fileSize = $_FILES['profileImage']['size'];
        $fileType = $_FILES['profileImage']['type'];
        $fileNameCmps = explode(".", $fileName);
        $fileExtension = strtolower(end($fileNameCmps));

        $allowedfileExtensions = array('jpg', 'gif', 'png', 'jpeg');
        if (in_array($fileExtension, $allowedfileExtensions)) {
            // Generate a unique filename
            $newFileName = md5(time() . $stID) . '.' . $fileExtension;
            $destPath = $uploadDir . $newFileName;

            if (move_uploaded_file($fileTmpPath, $destPath)) {
                $profileImagePath = 'uploads/student_profiles/' . $newFileName; // Path to store in DB
                $newImageUploaded = true;
                error_log("Successfully moved uploaded file to: " . $destPath);
            } else {
                $response['status'] = "error";
                $response['message'] = "Failed to move uploaded file.";
                error_log("Failed to move uploaded file from {$fileTmpPath} to {$destPath}");
                echo json_encode($response);
                $conn->close();
                exit();
            }
        } else {
            $response['status'] = "error";
            $response['message'] = "Invalid file type. Only JPG, JPEG, PNG, GIF allowed.";
            echo json_encode($response);
            $conn->close();
            exit();
        }
    }

    // Determine the profile image path for the database update
    $sql_select_current_profile = "SELECT stProfile FROM student WHERE stID = ?";
    $stmt_select = $conn->prepare($sql_select_current_profile);
    $stmt_select->bind_param("s", $stID);
    $stmt_select->execute();
    $result_select = $stmt_select->get_result();
    $currentDbProfilePath = null;
    if ($result_select->num_rows > 0) {
        $row = $result_select->fetch_assoc();
        $currentDbProfilePath = $row['stProfile'];
    }
    $stmt_select->close();

    $finalProfilePathForDb = null; // What will be saved in the database

    if ($newImageUploaded) {
        // A new image was uploaded, so use its path
        $finalProfilePathForDb = $profileImagePath;
        // Delete old image if a new one was uploaded and an old one exists
        if (!empty($currentDbProfilePath) && file_exists(__DIR__ . DIRECTORY_SEPARATOR . $currentDbProfilePath)) {
             unlink(__DIR__ . DIRECTORY_SEPARATOR . $currentDbProfilePath);
             error_log("Deleted old profile image: " . __DIR__ . DIRECTORY_SEPARATOR . $currentDbProfilePath);
        }
    } else {
        // No new image was uploaded
        if ($deleteOldProfileImage) {
            // User explicitly requested to delete the existing image
            if (!empty($currentDbProfilePath) && file_exists(__DIR__ . DIRECTORY_SEPARATOR . $currentDbProfilePath)) {
                unlink(__DIR__ . DIRECTORY_SEPARATOR . $currentDbProfilePath);
                error_log("Explicitly deleted old profile image on user request: " . __DIR__ . DIRECTORY_SEPARATOR . $currentDbProfilePath);
            }
            $finalProfilePathForDb = null; // Set profile to NULL in DB
        } else {
            // Keep the current image path from the database if no new image and no delete request
            $finalProfilePathForDb = $currentDbProfilePath;
        }
    }


    // --- Update Database ---
    $sql = "UPDATE student SET stName=?, stDob=?, stAddress=?, stGmail=?, stProfile=? WHERE stID=?";
    $stmt = $conn->prepare($sql);
    if ($stmt === false) {
        error_log("Failed to prepare statement for update in update_student_profile.php: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare update statement.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Bind parameters: 's' for string, 'i' for integer, 'd' for double, 'b' for blob
    $stmt->bind_param("ssssss", $stName, $stDob, $stAddress, $stGmail, $finalProfilePathForDb, $stID);

    if ($stmt->execute()) {
        if ($stmt->affected_rows > 0) {
            $response['status'] = "success";
            $response['message'] = "Student profile updated successfully.";
            error_log("Student ID $stID profile updated successfully.");
        } else {
            $response['status'] = "success"; // Still success, but no rows affected (data might be same)
            $response['message'] = "No changes made to student profile or student not found.";
            error_log("No changes made to student ID $stID profile or student not found.");
        }
    } else {
        $response['status'] = "error";
        $response['message'] = "Error updating student profile: " . $stmt->error;
        error_log("Error updating student ID $stID profile: " . $stmt->error);
    }

    $stmt->close();

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only POST is allowed.";
}

echo json_encode($response);
$conn->close();

?>