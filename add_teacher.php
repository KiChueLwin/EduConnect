<?php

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

// Function to safely unquote a string if it's quoted
function unquoteString($str) {
    // Check if the string starts and ends with a double quote
    if (is_string($str) && strlen($str) >= 2 && $str[0] == '"' && $str[strlen($str) - 1] == '"') {
        // If it does, return the string without the quotes
        return substr($str, 1, -1);
    }
    // Otherwise, return the original string
    return $str;
}


if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    $trName = trim($_POST['trName'] ?? '');
    $trPosition = trim($_POST['trPosition'] ?? '');
    $trMail = trim(unquoteString($_POST['trMail'] ?? '')); // APPLY unquoteString AND trim()
    $trPassword = trim($_POST['trPassword'] ?? '');
    $trStatus = trim($_POST['trStatus'] ?? 'Active');

    // --- DEBUGGING LOGS (KEEP THESE FOR NOW) ---
    error_log("DEBUG: Received trMail (before unquote/trim): '" . ($_POST['trMail'] ?? 'NOT_SET') . "'");
    error_log("DEBUG: Received trMail hex (before unquote/trim): " . bin2hex($_POST['trMail'] ?? ''));
    error_log("DEBUG: trMail (after unquote/trim): '" . $trMail . "'");
    error_log("DEBUG: trMail length (after unquote/trim): " . strlen($trMail));
    error_log("DEBUG: trMail hex (after unquote/trim): " . bin2hex($trMail));
    // --- END DEBUGGING LOGS ---

    if (empty($trName) || empty($trMail) || empty($trPassword) || empty($trPosition)) {
        $response['status'] = "error";
        $response['message'] = "Teacher name, position, email, and password are required.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Now, filter_var should receive a clean string
    if (!filter_var($trMail, FILTER_VALIDATE_EMAIL)) {
        $response['status'] = "error";
        $response['message'] = "Invalid email format. (Still failing after unquote/trim)"; // Updated message
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $hashedPassword = password_hash($trPassword, PASSWORD_DEFAULT);
    if ($hashedPassword === false) {
        $response['status'] = "error";
        $response['message'] = "Failed to hash password.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Generate new unique trID (e.g., TR000001)
    $sql_last_id = "SELECT trID FROM teacher ORDER BY trID DESC LIMIT 1";
    $result_last_id = $conn->query($sql_last_id);
    $last_id_num = 0;
    if ($result_last_id && $result_last_id->num_rows > 0) {
        $row = $result_last_id->fetch_assoc();
        $last_id_num = (int) substr($row['trID'], 2);
    }
    $new_tr_id = "TR" . str_pad($last_id_num + 1, 6, '0', STR_PAD_LEFT);

    $trProfilePath = NULL;
    $upload_dir = "images/teacher_profiles/";

    if (!is_dir($upload_dir)) {
        mkdir($upload_dir, 0755, true);
    }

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

        $unique_file_name = $new_tr_id . "_" . time() . "." . $file_ext;
        $destination_path = $upload_dir . $unique_file_name;

        if (move_uploaded_file($file_tmp_name, $destination_path)) {
            $trProfilePath = $destination_path;
        } else {
            $response['status'] = "error";
            $response['message'] = "Failed to upload profile image.";
            echo json_encode($response);
            $conn->close();
            exit();
        }
    }

    $stmt = $conn->prepare("INSERT INTO teacher (trID, trName, trPosition, trMail, trPassword, trStatus, trProfile) VALUES (?, ?, ?, ?, ?, ?, ?)");
    if ($stmt === false) {
        $response['status'] = "error";
        $response['message'] = "Failed to prepare statement for teacher insertion: " . $conn->error;
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $stmt->bind_param("sssssss", $new_tr_id, $trName, $trPosition, $trMail, $hashedPassword, $trStatus, $trProfilePath);

    if ($stmt->execute()) {
        $response['status'] = "success";
        $response['message'] = "Teacher added successfully.";
        $response['trID'] = $new_tr_id;
        $response['profile_url'] = ($trProfilePath !== NULL) ? $base_url . $trProfilePath : NULL;
    } else {
        if ($trProfilePath !== NULL && file_exists($trProfilePath)) {
            unlink($trProfilePath);
        }
        $response['status'] = "error";
        $response['message'] = "Failed to add teacher: " . $stmt->error;
    }

    $stmt->close();

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only POST is allowed.";
}

echo json_encode($response);
$conn->close();

?>