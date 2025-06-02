<?php
header("Content-Type: application/json");
include 'db_connect.php'; 

$response = array();

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    $json_data = file_get_contents("php://input");
    $data = json_decode($json_data, true);

    if (json_last_error() === JSON_ERROR_NONE && !empty($data)) {
        $frID = $data['frID'] ?? '';
        $frName = $data['frName'] ?? '';
        $frAddress = $data['frAddress'] ?? '';
        $frPhone = $data['frPhone'] ?? '';
        $frGmail = $data['frGmail'] ?? '';
        $frStatus = $data['frStatus'] ?? '';

        if (empty($frID) || empty($frName) || empty($frAddress) || empty($frPhone) || empty($frGmail) || empty($frStatus)) {
            $response['status'] = "error";
            $response['message'] = "All fields (Franchise ID, Name, Address, Phone, Gmail, Status) are required for update.";
        } else if (!filter_var($frGmail, FILTER_VALIDATE_EMAIL)) {
            $response['status'] = "error";
            $response['message'] = "Invalid Gmail format.";
        } else {
            
            $stmt_check = $conn->prepare("SELECT frID FROM franchise WHERE frGmail = ? AND frID != ?");
            $stmt_check->bind_param("ss", $frGmail, $frID);
            $stmt_check->execute();
            $stmt_check->store_result();
            if ($stmt_check->num_rows > 0) {
                $response['status'] = "error";
                $response['message'] = "Another franchise already exists with this Gmail address.";
                $stmt_check->close();
            } else {
                $stmt_check->close();
                // Prepare an update statement
                $stmt = $conn->prepare("UPDATE franchise SET frName = ?, frAddress = ?, frPhone = ?, frGmail = ?, frStatus = ? WHERE frID = ?");
                $stmt->bind_param("ssssss", $frName, $frAddress, $frPhone, $frGmail, $frStatus, $frID);

                if ($stmt->execute()) {
                    if ($stmt->affected_rows > 0) {
                        $response['status'] = "success";
                        $response['message'] = "Franchise updated successfully!";
                    } else {
                        
                        $check_exist_stmt = $conn->prepare("SELECT COUNT(*) FROM franchise WHERE frID = ?");
                        $check_exist_stmt->bind_param("s", $frID);
                        $check_exist_stmt->execute();
                        $check_exist_stmt->bind_result($count);
                        $check_exist_stmt->fetch();
                        $check_exist_stmt->close();

                        if ($count > 0) {
                            $response['status'] = "success"; 
                            $response['message'] = "Franchise data is up to date. No changes made.";
                        } else {
                            $response['status'] = "error";
                            $response['message'] = "Franchise not found with ID: " . $frID;
                        }
                    }
                } else {
                    $response['status'] = "error";
                    $response['message'] = "Failed to update franchise: " . $stmt->error;
                }
                $stmt->close();
            }
        }
    } else {
        $response['status'] = "error";
        $response['message'] = "Invalid JSON input or empty data.";
    }
} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only POST requests are allowed.";
}

echo json_encode($response);
$conn->close();
?>