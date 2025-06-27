<?php


ini_set('display_errors', 1);
ini_set('display_startup_errors', 1);
error_reporting(E_ALL);
ini_set('log_errors', 1);
ini_set('error_log', 'C:/xampp/apache/logs/error.log');

header("Content-Type: application/json");


include 'db_connect.php';

$response = array();


$conn = new mysqli($servername, $username, $password, $dbname);


if ($conn->connect_error) {
    error_log("DB Connection Failed: " . $conn->connect_error);
    $response['status'] = "error";
    $response['message'] = "Database connection failed.";
    echo json_encode($response);
    exit();
}

/**
 * Function to safely unquote and trim a string.
 * This is crucial for handling potential quotes and extra spaces from multipart/form-data.
 *
 * @param string $str The input string.
 * @return string The unquoted and trimmed string.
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

    $stName = unquoteAndTrimString($_POST['stName'] ?? '');
    $stDob = unquoteAndTrimString($_POST['stDob'] ?? '');
    $stAddress = unquoteAndTrimString($_POST['stAddress'] ?? '');
    $stGmail = unquoteAndTrimString($_POST['stGmail'] ?? '');
    $stPassword = unquoteAndTrimString($_POST['stPassword'] ?? '');
    $stStatus = unquoteAndTrimString($_POST['stStatus'] ?? 'Active');
    $parID = unquoteAndTrimString($_POST['parID'] ?? '');
    $schID = unquoteAndTrimString($_POST['schID'] ?? '');
    $clID = unquoteAndTrimString($_POST['clID'] ?? ''); // NEW: Get class ID

    // Base URL for profile images (ADJUST THIS TO YOUR ACTUAL BASE URL)
    $base_url = "http://10.0.2.2:8080/CommunicationBookAPI/";


    if (empty($stName) || empty($stDob) || empty($stAddress) || empty($stGmail) || empty($stPassword) || empty($parID) || empty($schID) || empty($clID)) { // NEW: Validate clID
        $response['status'] = "error";
        $response['message'] = "All student details (name, Dob, address, gmail, password), Parent ID, School ID, AND Class ID are required."; // Updated message
        echo json_encode($response);
        $conn->close();
        exit();
    }

    if (!filter_var($stGmail, FILTER_VALIDATE_EMAIL)) {
        $response['status'] = "error";
        $response['message'] = "Invalid email format.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Hash the password
    $hashedPassword = password_hash($stPassword, PASSWORD_DEFAULT);
    if ($hashedPassword === false) {
        $response['status'] = "error";
        $response['message'] = "Failed to hash password.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Generate a new unique stID
    $conn->begin_transaction();
    try {
        $sql_last_id = "SELECT stID FROM student ORDER BY stID DESC LIMIT 1 FOR UPDATE";
        $result_last_id = $conn->query($sql_last_id);
        $last_id_num = 0;
        if ($result_last_id === false) {
            throw new Exception("SQL query for last stID failed: " . $conn->error);
        }

        if ($result_last_id->num_rows > 0) {
            $row = $result_last_id->fetch_assoc();
            if (!empty($row['stID'])) {
                $last_id_num = (int) substr($row['stID'], 2);
            } else {
                error_log("stID column found empty for last student record.");
            }
        }
        $new_st_id = "ST" . str_pad($last_id_num + 1, 6, '0', STR_PAD_LEFT);
    } catch (Exception $e) {
        $conn->rollback();
        error_log("Error generating stID: " . $e->getMessage());
        $response['status'] = "error";
        $response['message'] = "Failed to generate unique student ID.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Profile Image Upload Handling
    $stProfilePath = NULL;
    $upload_dir = "uploads/student_profiles/";

    if (!is_dir($upload_dir)) {
        if (!mkdir($upload_dir, 0755, true)) {
            error_log("Failed to create upload directory: " . $upload_dir);
            $response['status'] = "error";
            $response['message'] = "Failed to create upload directory for student profiles.";
            echo json_encode($response);
            $conn->close();
            exit();
        }
    }

    if (isset($_FILES['stProfile']) && $_FILES['stProfile']['error'] == UPLOAD_ERR_OK) {
        $file_tmp_name = $_FILES['stProfile']['tmp_name'];
        $file_name = $_FILES['stProfile']['name'];
        $file_ext = strtolower(pathinfo($file_name, PATHINFO_EXTENSION));
        $allowed_extensions = array('jpg', 'jpeg', 'png', 'gif');

        if (!in_array($file_ext, $allowed_extensions)) {
            $response['status'] = "error";
            $response['message'] = "Invalid image file type. Only JPG, JPEG, PNG, GIF are allowed.";
            echo json_encode($response);
            $conn->close();
            exit();
        }

        $unique_file_name = $new_st_id . "_" . time() . "." . $file_ext;
        $destination_path = $upload_dir . $unique_file_name;

        if (move_uploaded_file($file_tmp_name, $destination_path)) {
            $stProfilePath = $destination_path;
        } else {
            error_log("Failed to move uploaded file: " . $file_tmp_name . " to " . $destination_path . " - Error: " . error_get_last()['message']);
            $response['status'] = "error";
            $response['message'] = "Failed to upload profile image.";
            echo json_encode($response);
            $conn->close();
            exit();
        }
    }


    // Prepare and execute the INSERT statement
    $stmt = $conn->prepare("INSERT INTO student (stID, stName, stDob, stAddress, stGmail, stPassword, stStatus, stProfile, parID, schID, clID) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)"); // NEW: Added clID
    if ($stmt === false) {
        $conn->rollback();
        error_log("Failed to prepare statement for student insertion: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare student insertion statement.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Bind parameters - NEW: added 's' for clID
    $stmt->bind_param("sssssssssss", $new_st_id, $stName, $stDob, $stAddress, $stGmail, $hashedPassword, $stStatus, $stProfilePath, $parID, $schID, $clID);

    try {
        if ($stmt->execute()) {
            $conn->commit();
            $response['status'] = "success";
            $response['message'] = "Student added successfully.";
            $response['stID'] = $new_st_id;
            $response['profile_url'] = ($stProfilePath !== NULL) ? $base_url . str_replace('\\', '/', $stProfilePath) : NULL; // Use base_url for response
        } else {
            $conn->rollback();

            // Clean up uploaded file if DB insertion failed
            if ($stProfilePath !== NULL && file_exists($stProfilePath)) {
                unlink($stProfilePath);
            }
            error_log("Error executing student insertion: " . $stmt->error);
            $response['status'] = "error";
            $response['message'] = "Failed to add student: " . $stmt->error;
        }
    } catch (mysqli_sql_exception $e) {
        $conn->rollback();
        // Clean up uploaded file if DB insertion failed
        if ($stProfilePath !== NULL && file_exists($stProfilePath)) {
            unlink($stProfilePath);
        }
        error_log("SQL Exception in add_student.php: " . $e->getMessage() . " Code: " . $e->getCode());
        if ($e->getCode() == 1452) { // Foreign key constraint fails
            $errorMessage = "Invalid Parent ID or School ID or Class ID. Please ensure the selected parent, school, and class exist."; // Updated message
            if (strpos($e->getMessage(), '`student`.`parID`') !== false) {
                $errorMessage = "Invalid Parent ID. The selected parent does not exist.";
            } elseif (strpos($e->getMessage(), '`student`.`schID`') !== false) {
                $errorMessage = "Invalid School ID. The provided school does not exist.";
            } elseif (strpos($e->getMessage(), '`student`.`clID`') !== false) { // NEW: Check for classID foreign key error
                 $errorMessage = "Invalid Class ID. The selected class does not exist.";
            }
            $response['status'] = "error";
            $response['message'] = $errorMessage;
        } elseif ($e->getCode() == 1062) { // Duplicate entry
            $response['status'] = "error";
            $response['message'] = "A student with this email already exists or a duplicate ID was generated.";
        } else {
            $response['status'] = "error";
            $response['message'] = "Database error: " . $e->getMessage();
        }
    } catch (Exception $e) {
        $conn->rollback();
        // Clean up uploaded file if DB insertion failed
        if ($stProfilePath !== NULL && file_exists($stProfilePath)) {
            unlink($stProfilePath);
        }
        error_log("General Exception in add_student.php: " . $e->getMessage());
        $response['status'] = "error";
        $response['message'] = "An unexpected server error occurred.";
    } finally {
        if ($stmt) {
            $stmt->close();
        }
    }

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only POST is allowed.";
}

echo json_encode($response);
$conn->close();

?>
