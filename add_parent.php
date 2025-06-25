<?php


ini_set('display_errors', 0); 
ini_set('display_startup_errors', 0); 
error_reporting(E_ALL); 

header("Content-Type: application/json"); 


include 'db_connect.php';

$response = array();


$conn = new mysqli($servername, $username, $password, $dbname);


if ($conn->connect_error) {
    error_log("DB Connection Failed: " . $conn->connect_error); // Log the actual error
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
    
    $parName = unquoteAndTrimString($_POST['parName'] ?? '');
    $parPhone = unquoteAndTrimString($_POST['parPhone'] ?? '');
    $parNRC = unquoteAndTrimString($_POST['parNRC'] ?? '');
    $parAddress = unquoteAndTrimString($_POST['parAddress'] ?? '');
    $parGmail = unquoteAndTrimString($_POST['parGmail'] ?? ''); 
    $parPassword = unquoteAndTrimString($_POST['parPassword'] ?? '');
    $parStatus = unquoteAndTrimString($_POST['parStatus'] ?? 'Active');
    $schID = unquoteAndTrimString($_POST['schID'] ?? '');

    
    if (empty($parName) || empty($parPhone) || empty($parNRC) || empty($parAddress) || empty($parGmail) || empty($parPassword) || empty($schID)) {
        $response['status'] = "error";
        $response['message'] = "All parent details (name, phone, NRC, address, gmail, password) and School ID are required.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    
    if (!filter_var($parGmail, FILTER_VALIDATE_EMAIL)) { 
        $response['status'] = "error";
        $response['message'] = "Invalid email format.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Hash the password
    $hashedPassword = password_hash($parPassword, PASSWORD_DEFAULT);
    if ($hashedPassword === false) {
        $response['status'] = "error";
        $response['message'] = "Failed to hash password.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Generate a new unique parID
    $conn->begin_transaction();
    try {
        $sql_last_id = "SELECT parID FROM parents ORDER BY parID DESC LIMIT 1 FOR UPDATE";
        $result_last_id = $conn->query($sql_last_id);
        $last_id_num = 0;
        if ($result_last_id && $result_last_id->num_rows > 0) {
            $row = $result_last_id->fetch_assoc();
            $last_id_num = (int) substr($row['parID'], 2);
        }
        $new_par_id = "PA" . str_pad($last_id_num + 1, 6, '0', STR_PAD_LEFT);
    } catch (Exception $e) {
        $conn->rollback();
        error_log("Error generating parID: " . $e->getMessage()); 
        $response['status'] = "error";
        $response['message'] = "Failed to generate unique parent ID.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    
    $parProfilePath = NULL;
    $upload_dir = "uploads/parent_profiles/"; 

    // Create directory if it doesn't exist
    if (!is_dir($upload_dir)) {
        if (!mkdir($upload_dir, 0755, true)) {
            error_log("Failed to create upload directory: " . $upload_dir);
            $response['status'] = "error";
            $response['message'] = "Failed to create upload directory for parent profiles.";
            echo json_encode($response);
            $conn->close();
            exit();
        }
    }

    if (isset($_FILES['parProfile']) && $_FILES['parProfile']['error'] == UPLOAD_ERR_OK) {
        $file_tmp_name = $_FILES['parProfile']['tmp_name'];
        $file_name = $_FILES['parProfile']['name'];
        $file_ext = strtolower(pathinfo($file_name, PATHINFO_EXTENSION));
        $allowed_extensions = array('jpg', 'jpeg', 'png', 'gif');

        if (!in_array($file_ext, $allowed_extensions)) {
            $response['status'] = "error";
            $response['message'] = "Invalid image file type. Only JPG, JPEG, PNG, GIF are allowed.";
            echo json_encode($response);
            $conn->close();
            exit();
        }

        $unique_file_name = $new_par_id . "_" . time() . "." . $file_ext;
        $destination_path = $upload_dir . $unique_file_name;

        if (move_uploaded_file($file_tmp_name, $destination_path)) {
            $parProfilePath = $destination_path; // Store the relative path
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
   
    $stmt = $conn->prepare("INSERT INTO parents (parID, parName, parPhone, parNRC, parAddress, parGmail, parPassword, parStatus, parProfile, schID) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?)");
    if ($stmt === false) {
        $conn->rollback();
        error_log("Failed to prepare statement for parent insertion: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare parent insertion statement.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Bind parameters
    $stmt->bind_param("ssssssssss", $new_par_id, $parName, $parPhone, $parNRC, $parAddress, $parGmail, $hashedPassword, $parStatus, $parProfilePath, $schID);

    try {
        if ($stmt->execute()) {
            $conn->commit();
            $response['status'] = "success";
            $response['message'] = "Parent added successfully.";
            $response['parID'] = $new_par_id;
            $response['profile_url'] = ($parProfilePath !== NULL) ? $base_url . $parProfilePath : NULL;
        } else {
            $conn->rollback();
            // Delete orphaned image if DB insert failed
            if ($parProfilePath !== NULL && file_exists($parProfilePath)) {
                unlink($parProfilePath);
            }
            error_log("Error executing parent insertion: " . $stmt->error); // Log database error
            $response['status'] = "error";
            $response['message'] = "Failed to add parent: " . $stmt->error;
        }
    } catch (mysqli_sql_exception $e) {
        $conn->rollback();
        if ($parProfilePath !== NULL && file_exists($parProfilePath)) {
            unlink($parProfilePath);
        }
        error_log("SQL Exception in add_parent.php: " . $e->getMessage() . " Code: " . $e->getCode());
        if ($e->getCode() == 1452) {
            $response['status'] = "error";
            $response['message'] = "Invalid School ID. The provided school does not exist in the database.";
        } elseif ($e->getCode() == 1062) {
            $response['status'] = "error";
            $response['message'] = "A parent with this email already exists.";
        } else {
            $response['status'] = "error";
            $response['message'] = "Database error: " . $e->getMessage();
        }
    } catch (Exception $e) {
        $conn->rollback();
        if ($parProfilePath !== NULL && file_exists($parProfilePath)) {
            unlink($parProfilePath);
        }
        error_log("General Exception in add_parent.php: " . $e->getMessage()); // Log unexpected errors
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