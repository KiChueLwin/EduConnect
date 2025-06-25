<?php

// For production: set display_errors to 0 to prevent sensitive error information from being exposed.
ini_set('display_errors', 0); // Set to 0 for production, 1 for debugging
ini_set('display_startup_errors', 0); // Set to 0 for production, 1 for debugging
error_reporting(E_ALL); // Log all errors

header("Content-Type: application/json"); // Always send JSON header

include 'db_connect.php'; // Include your database connection details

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

// Check if the request method is POST
if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    // Sanitize and retrieve POST data
    $postID = unquoteAndTrimString($_POST['postID'] ?? '');
    $pdType = unquoteAndTrimString($_POST['pdType'] ?? ''); // e.g., TEXT, IMAGE
    $pdContent = unquoteAndTrimString($_POST['pdContent'] ?? ''); // Actual text or image ID/URL
    $pdOrder = intval(unquoteAndTrimString($_POST['pdOrder'] ?? 0)); // Ensure it's an integer

    error_log("add_post_detail.php: Received data - postID: $postID, pdType: $pdType, pdContent: " . substr($pdContent, 0, 50) . "..., pdOrder: $pdOrder"); // Log received data

    // Set default values for other fields
    $pdStatus = "Active"; // Default status for new post details
    $pdDate = date('Y-m-d H:i:s'); // Current timestamp

    // Validate required fields
    if (empty($postID) || empty($pdType) || empty($pdContent) || $pdOrder < 0) {
        $response['status'] = "error";
        $response['message'] = "Post ID, Detail Type, Content, and Order are required and valid.";
        error_log("add_post_detail.php: Validation failed - Missing required fields.");
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Generate a new unique pdID (e.g., PD000001)
    $conn->begin_transaction(); // Start transaction for safe ID generation
    try {
        $sql_last_id = "SELECT pdID FROM postdetail ORDER BY pdID DESC LIMIT 1 FOR UPDATE";
        $result_last_id = $conn->query($sql_last_id);

        $last_id_num = 0;
        if ($result_last_id === false) {
             throw new Exception("SQL query for last pdID failed: " . $conn->error);
        }

        if ($result_last_id->num_rows > 0) {
            $row = $result_last_id->fetch_assoc();
            if (!empty($row['pdID'])) {
                $last_id_num = (int) substr($row['pdID'], 2); // Assuming format PDXXXXXX
            }
        }
        $new_pd_id = "PD" . str_pad($last_id_num + 1, 6, '0', STR_PAD_LEFT);
        error_log("add_post_detail.php: Generated new pdID: $new_pd_id");

    } catch (Exception $e) {
        $conn->rollback();
        error_log("add_post_detail.php: Error generating pdID: " . $e->getMessage());
        $response['status'] = "error";
        $response['message'] = "Failed to generate unique post detail ID.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Prepare and execute the INSERT statement for the 'postdetail' table
    // Ensure column names match your 'postdetail' table: pdID, postID, pdType, pdContent, pdOrder, pdStatus, pdDate
    $stmt = $conn->prepare("INSERT INTO postdetail (pdID, postID, pdType, pdContent, pdOrder, pdStatus, pdDate) VALUES (?, ?, ?, ?, ?, ?, ?)");
    if ($stmt === false) {
        $conn->rollback();
        error_log("add_post_detail.php: Failed to prepare statement for post detail insertion: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare post detail insertion statement.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Bind parameters: ssssiss (strings for ID, type, content, status, date; integer for order)
    $stmt->bind_param("ssssiss", $new_pd_id, $postID, $pdType, $pdContent, $pdOrder, $pdStatus, $pdDate);
    error_log("add_post_detail.php: Binding parameters for post detail insertion.");

    try {
        if ($stmt->execute()) {
            $conn->commit();
            $response['status'] = "success";
            $response['message'] = "Post detail added successfully!";
            $response['pdID'] = $new_pd_id; // Optionally return the new ID
            error_log("add_post_detail.php: Post detail inserted successfully. New pdID: $new_pd_id");
        } else {
            $conn->rollback();
            error_log("add_post_detail.php: Error executing post detail insertion: " . $stmt->error);
            $response['status'] = "error";
            $response['message'] = "Failed to add post detail: " . $stmt->error;
        }
    } catch (mysqli_sql_exception $e) {
        $conn->rollback();
        error_log("add_post_detail.php: SQL Exception: " . $e->getMessage() . " Code: " . $e->getCode());
        if ($e->getCode() == 1452) { // Foreign key constraint (e.g., postID not found)
            $response['status'] = "error";
            $response['message'] = "Invalid Post ID. The provided post does not exist.";
        } else {
            $response['status'] = "error";
            $response['message'] = "Database error: " . $e->getMessage();
        }
    } catch (Exception $e) {
        $conn->rollback();
        error_log("add_post_detail.php: General Exception: " . $e->getMessage());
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
    error_log("add_post_detail.php: Invalid request method: " . $_SERVER['REQUEST_METHOD']);
}

echo json_encode($response);
$conn->close();

?>
