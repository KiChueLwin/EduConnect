<?php


ini_set('display_errors', 1);
ini_set('display_startup_errors', 1);
error_reporting(E_ALL);

header("Content-Type: application/json"); 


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
    exit();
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
    // Get and clean data from $_POST superglobal
    $trID = unquoteAndTrimString($_POST['trID'] ?? '');
    $trName = unquoteAndTrimString($_POST['trName'] ?? '');
    $trPosition = unquoteAndTrimString($_POST['trPosition'] ?? '');
    $trMail = unquoteAndTrimString($_POST['trMail'] ?? '');
    $trStatus = unquoteAndTrimString($_POST['trStatus'] ?? ''); 

    // --- DEBUGGING LOGS ---
    error_log("DEBUG PHP (update_teacher.php): Received trID: '" . $trID . "'");
    error_log("DEBUG PHP (update_teacher.php): Received trName: '" . $trName . "'");
    error_log("DEBUG PHP (update_teacher.php): Received trPosition: '" . $trPosition . "'");
    error_log("DEBUG PHP (update_teacher.php): Received trMail: '" . $trMail . "'");
    error_log("DEBUG PHP (update_teacher.php): Received trStatus: '" . $trStatus . "'");
    

    // Validate required fields
    if (empty($trID) || empty($trName) || empty($trPosition) || empty($trMail) || empty($trStatus)) {
        $response['status'] = "error";
        $response['message'] = "Teacher ID, Name, Position, Email, and Status are required for update.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Initialize variables for profile update
    $trProfilePath = null; 
    $updateProfileSql = ""; 
    $params = []; 


    if (isset($_FILES['trProfile']) && $_FILES['trProfile']['error'] == UPLOAD_ERR_OK) {
        $file_tmp_name = $_FILES['trProfile']['tmp_name'];
        $file_name = $_FILES['trProfile']['name'];
        $file_ext = strtolower(pathinfo($file_name, PATHINFO_EXTENSION));
        $allowed_extensions = array('jpg', 'jpeg', 'png', 'gif');

        if (!in_array($file_ext, $allowed_extensions)) {
            $response['status'] = "error";
            $response['message'] = "Invalid image file type. Only JPG, JPEG, PNG, GIF are allowed.";
            echo json_encode($response);
            $conn->close();
            exit();
        }

        $upload_dir = "uploads/teacher_profiles/";
        if (!is_dir($upload_dir)) {
            mkdir($upload_dir, 0755, true); 
        }

        
        $unique_file_name = $trID . "_" . time() . "." . $file_ext;
        $destination_path = $upload_dir . $unique_file_name;

        if (move_uploaded_file($file_tmp_name, $destination_path)) {
            $trProfilePath = $destination_path;
            $updateProfileSql = ", trProfile = ?"; 
            array_push($params, $trProfilePath); 
            error_log("DEBUG PHP (update_teacher.php): New profile image uploaded to: " . $trProfilePath);

           
            $sql_old_profile = "SELECT trProfile FROM teacher WHERE trID = ?";
            $stmt_old_profile = $conn->prepare($sql_old_profile);
            $stmt_old_profile->bind_param("s", $trID);
            $stmt_old_profile->execute();
            $result_old_profile = $stmt_old_profile->get_result();
            if ($result_old_profile->num_rows > 0) {
                $old_row = $result_old_profile->fetch_assoc();
                $old_profile_path = $old_row['trProfile'];
                if (!empty($old_profile_path) && file_exists($old_profile_path)) {
                    unlink($old_profile_path); // Delete the old file
                    error_log("DEBUG PHP (update_teacher.php): Deleted old profile image: " . $old_profile_path);
                }
            }
            $stmt_old_profile->close();

        } else {
            error_log("Failed to move uploaded file: " . $file_tmp_name . " to " . $destination_path . " - Error: " . error_get_last()['message']);
            $response['status'] = "error";
            $response['message'] = "Failed to upload new profile image.";
            echo json_encode($response);
            $conn->close();
            exit();
        }
    }


    $sql = "UPDATE teacher 
            SET trName = ?, trPosition = ?, trMail = ?, trStatus = ?
            " . $updateProfileSql . "
            WHERE trID = ?";

    $stmt = $conn->prepare($sql);
    if ($stmt === false) {
        error_log("Failed to prepare statement for teacher update: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare the update statement.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    
    $types = "ssss"; // For trName, trPosition, trMail, trStatus
    $bind_values = [$trName, $trPosition, $trMail, $trStatus];

    if ($updateProfileSql !== "") {
        $types .= "s"; // Add 's' for trProfile
        $bind_values[] = $trProfilePath;
    }
    $types .= "s"; // Add 's' for trID 
    $bind_values[] = $trID;

    
    $refs = [];
    foreach($bind_values as $key => $value) {
        $refs[$key] = &$bind_values[$key];
    }
    call_user_func_array([$stmt, 'bind_param'], array_merge([$types], $refs));


    try {
        if ($stmt->execute()) {
            if ($stmt->affected_rows > 0) {
                $response['status'] = "success";
                $response['message'] = "Teacher details updated successfully!";
                error_log("DEBUG PHP (update_teacher.php): Teacher ID '" . $trID . "' details updated.");
            } else {
                $response['status'] = "success"; // Still success, but no actual change
                $response['message'] = "No changes detected for teacher ID '$trID', or teacher not found.";
                error_log("DEBUG PHP (update_teacher.php): No changes detected for teacher ID '" . $trID . "'.");
            }
        } else {
            error_log("Error executing teacher update: " . $stmt->error);
            $response['status'] = "error";
            $response['message'] = "Failed to update teacher: " . $stmt->error;
        }
    } catch (mysqli_sql_exception $e) {
        error_log("SQL Exception in update_teacher.php: " . $e->getMessage() . " Code: " . $e->getCode());
        if ($e->getCode() == 1062) { 
            $response['status'] = "error";
            $response['message'] = "A teacher with this email already exists.";
        } else {
            $response['status'] = "error";
            $response['message'] = "Database error: " . $e->getMessage();
        }
    } catch (Exception $e) {
        error_log("General Exception in update_teacher.php: " . $e->getMessage());
        $response['status'] = "error";
        $response['message'] = "An unexpected server error occurred.";
    } finally {
        if ($stmt) {
            $stmt->close(); 
        }
    }

} else {
    // Handle invalid request method
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only POST is allowed.";
}

echo json_encode($response); 
$conn->close(); 

?>
