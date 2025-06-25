<?php
header("Content-Type: application/json");
include 'db_connect.php'; 

$response = array();

// Establish database connection
$conn = new mysqli($servername, $username, $password, $dbname);

if ($conn->connect_error) {
    error_log("DB Connection Failed: " . $conn->connect_error);
    echo json_encode(["status" => "error", "message" => "Database connection failed. " . $conn->connect_error]);
    exit();
}

// Function to generate the next sequential franchise ID
function generateNextFranchiseID($conn) {
    $last_id_num = 0; 

    // MODIFIED QUERY: Select the frID that starts with 'FR' and has 6 digits after it.
    // ORDER BY CAST(SUBSTRING(frID, 3) AS UNSIGNED) DESC ensures numeric sorting of the suffix.
    $sql_last_id = "SELECT frID FROM franchise 
                    WHERE frID LIKE 'FR%' 
                    AND LENGTH(frID) = 8 
                    AND SUBSTRING(frID, 3) REGEXP '^[0-9]{6}$' -- Ensures exactly 6 digits
                    ORDER BY CAST(SUBSTRING(frID, 3) AS UNSIGNED) DESC 
                    LIMIT 1";
    
    $result_last_id = $conn->query($sql_last_id);

    if ($result_last_id && $result_last_id->num_rows > 0) {
        $row = $result_last_id->fetch_assoc();
        
        // Extract the numeric part and convert to int
        // preg_match is still good here for a final sanity check, but the SQL WHERE clause is doing the heavy lifting now.
        if (preg_match('/^FR(\d{6})$/', $row['frID'], $matches)) {
            $last_id_num = (int) $matches[1];
        }
    }
    // Increment and format the new ID
    return "FR" . str_pad($last_id_num + 1, 6, '0', STR_PAD_LEFT);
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
        $adminID = $data['adminID'] ?? '';

        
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
                // --- ID Generation and Insertion Logic with Retry ---
                $max_retries = 5; 
                $new_fr_id = '';
                $inserted = false;

                for ($i = 0; $i < $max_retries; $i++) {
                    $new_fr_id = generateNextFranchiseID($conn); 

                    $stmt = $conn->prepare("INSERT INTO franchise (frID, frName, frAddress, frPhone, frGmail, frStatus, schID, adminID) VALUES (?, ?, ?, ?, ?, ?, ?, ?)");
                    if ($stmt === false) {
                        $response['status'] = "error";
                        $response['message'] = "Failed to prepare insert statement: " . $conn->error;
                        break; 
                    }
                    $stmt->bind_param("ssssssss", $new_fr_id, $frName, $frAddress, $frPhone, $frGmail, $frStatus, $schID, $adminID);

                    try {
                        if ($stmt->execute()) {
                            $response['status'] = "success";
                            $response['message'] = "Franchise added successfully!";
                            $response['frID'] = $new_fr_id;
                            $inserted = true;
                            break; 
                        }
                    } catch (mysqli_sql_exception $e) {
                        if ($e->getCode() == 1062) { // MySQL error code for duplicate entry
                            error_log("Duplicate frID detected: $new_fr_id. Retrying... (Attempt " . ($i + 1) . ")");
                            // Important: If connection drops during retry, reconnect.
                            if (!$conn->ping()) { 
                                $conn->close();
                                $conn = new mysqli($servername, $username, $password, $dbname);
                                if ($conn->connect_error) {
                                    $response['status'] = "error";
                                    $response['message'] = "Database re-connection failed during retry: " . $conn->connect_error;
                                    break; 
                                }
                            }
                        } else {
                            $response['status'] = "error";
                            $response['message'] = "Failed to add franchise (SQL Error): " . $e->getMessage();
                            break; 
                        }
                    } finally {
                         if ($stmt) {
                            $stmt->close(); 
                        }
                    }
                }

                if (!$inserted && !isset($response['status'])) { 
                    $response['status'] = "error";
                    $response['message'] = "Failed to add franchise after $max_retries attempts due to persistent duplicate ID issues. Check database for non-conforming IDs or try again.";
                }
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