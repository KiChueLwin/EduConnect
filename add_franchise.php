<?php
header("Content-Type: application/json");
include 'db_connect.php';

$response = array();

// Establish database connection
$conn = new mysqli($servername, $username, $password, $dbname);

if ($conn->connect_error) {
    error_log("DB Connection Failed: " . $conn->connect_error);
    echo json_encode(["status" => "error", "message" => "Database connection failed."]);
    exit();
}

// Check for POST request method
if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    
    $json_data = file_get_contents("php://input");
    $data = json_decode($json_data, true); 
    
    if (json_last_error() === JSON_ERROR_NONE && !empty($data)) {
        
        $frName = $data['frName'] ?? '';
        $frAddress = $data['frAddress'] ?? '';
        $frPhone = $data['frPhone'] ?? '';
        $frGmail = $data['frGmail'] ?? '';
        $frStatus = $data['frStatus'] ?? '';
        $schID = $data['schID'] ?? '';
        $adminID = $data['adminID'] ?? ''; // Assuming adminID is also passed

        
        if (empty($frName) || empty($frAddress) || empty($frPhone) || empty($frGmail) || empty($frStatus) || empty($schID) || empty($adminID)) {
            $response['status'] = "error";
            $response['message'] = "All fields (Franchise Name, Address, Phone, Gmail, Status, School ID, Admin ID) are required.";
        } else if (!filter_var($frGmail, FILTER_VALIDATE_EMAIL)) {
            $response['status'] = "error";
            $response['message'] = "Invalid Gmail format.";
        } else {
            // Check if franchise with the same Gmail already exists for this school
            $stmt_check = $conn->prepare("SELECT COUNT(*) FROM franchise WHERE frGmail = ? AND schID = ?");
            if ($stmt_check === false) {
                $response['status'] = "error";
                $response['message'] = "Failed to prepare check statement: " . $conn->error;
                echo json_encode($response);
                $conn->close();
                exit();
            }
            $stmt_check->bind_param("ss", $frGmail, $schID);
            $stmt_check->execute();
            $stmt_check->bind_result($count);
            $stmt_check->fetch();
            $stmt_check->close();

            if ($count > 0) {
                $response['status'] = "error";
                $response['message'] = "A franchise with this Gmail already exists for this school.";
            } else {
                
                // Fetch the last frID to generate the next sequential ID
                $sql_last_id = "SELECT frID FROM franchise ORDER BY frID DESC LIMIT 1";
                $result_last_id = $conn->query($sql_last_id);
                $last_id_num = 0; 

                if ($result_last_id && $result_last_id->num_rows > 0) {
                    $row = $result_last_id->fetch_assoc();
                    
                    
                    $last_id_num = (int) substr($row['frID'], 2);
                }

               
                
                $new_fr_id = "FR" . str_pad($last_id_num + 1, 6, '0', STR_PAD_LEFT);
                

                // insert statement using 
                $stmt = $conn->prepare("INSERT INTO franchise (frID, frName, frAddress, frPhone, frGmail, frStatus, schID, adminID) VALUES (?, ?, ?, ?, ?, ?, ?, ?)");
                if ($stmt === false) {
                    $response['status'] = "error";
                    $response['message'] = "Failed to prepare insert statement: " . $conn->error;
                    echo json_encode($response);
                    $conn->close();
                    exit();
                }
                $stmt->bind_param("ssssssss", $new_fr_id, $frName, $frAddress, $frPhone, $frGmail, $frStatus, $schID, $adminID);

                if ($stmt->execute()) {
                    $response['status'] = "success";
                    $response['message'] = "Franchise added successfully!";
                    
                    $response['frID'] = $new_fr_id;
                } else {
                    $response['status'] = "error";
                    // Check for duplicate key error (if frID is PRIMARY KEY or UNIQUE)

                    
                    if ($conn->errno == 1062) { // MySQL error code for duplicate entry
                        $response['message'] = "Failed to add franchise: Duplicate ID generated. Please try again or check database.";
                    } else {
                        $response['message'] = "Failed to add franchise: " . $stmt->error;
                    }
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