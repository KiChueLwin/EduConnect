<?php
header("Content-Type: application/json");
include 'db_connect.php'; 

$response = array();

// Check for POST request method
if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    // Get the raw POST data
    $json_data = file_get_contents("php://input");
    $data = json_decode($json_data, true); // Decode JSON as associative array

    // Check if JSON decoding was successful and data exists
    if (json_last_error() === JSON_ERROR_NONE && !empty($data)) {
        // Extract data with null coalescing operator for safety, using correct names
        $frName = $data['frName'] ?? '';
        $frAddress = $data['frAddress'] ?? '';
        $frPhone = $data['frPhone'] ?? '';
        $frGmail = $data['frGmail'] ?? '';
        $frStatus = $data['frStatus'] ?? '';
        $schID = $data['schID'] ?? '';
        $adminID = $data['adminID'] ?? ''; // Assuming adminID is also passed

        // Validate required fields
        if (empty($frName) || empty($frAddress) || empty($frPhone) || empty($frGmail) || empty($frStatus) || empty($schID) || empty($adminID)) {
            $response['status'] = "error";
            $response['message'] = "All fields (Franchise Name, Address, Phone, Gmail, Status, School ID, Admin ID) are required.";
        } else if (!filter_var($frGmail, FILTER_VALIDATE_EMAIL)) {
            $response['status'] = "error";
            $response['message'] = "Invalid Gmail format.";
        } else {
            // Check if franchise with the same Gmail already exists for this school
            $stmt_check = $conn->prepare("SELECT COUNT(*) FROM franchise WHERE frGmail = ? AND schID = ?");
            $stmt_check->bind_param("ss", $frGmail, $schID);
            $stmt_check->execute();
            $stmt_check->bind_result($count);
            $stmt_check->fetch();
            $stmt_check->close();

            if ($count > 0) {
                $response['status'] = "error";
                $response['message'] = "A franchise with this Gmail already exists for this school.";
            } else {
         
                $timestamp_part = substr(str_replace('.', '', microtime(true)), -8); // Last 8 digits of microtime
                $random_part = substr(md5(uniqid(rand(), true)), 0, 3); // A 3-char random hash
                $frID = "FR" . $timestamp_part . $random_part; // Total 2 + 8 + 3 = 13 chars. Still too long for varchar(11).

                
                try {
                    $frID = rtrim(strtr(base64_encode(random_bytes(7)), '+/', '-_'), '='); // Generate 10-11 char unique ID
                } catch (Exception $e) {
                    // Fallback if random_bytes fails (unlikely on modern PHP)
                    $frID = uniqid('fr', true); // Fallback, but might be longer than 11
                    $frID = substr(md5($frID), 0, 11); // Ensure it fits 11 chars, but not truly unique by itself
                }


                // Prepare an insert statement using the correct column names
                $stmt = $conn->prepare("INSERT INTO franchise (frID, frName, frAddress, frPhone, frGmail, frStatus, schID, adminID) VALUES (?, ?, ?, ?, ?, ?, ?, ?)");
                $stmt->bind_param("ssssssss", $frID, $frName, $frAddress, $frPhone, $frGmail, $frStatus, $schID, $adminID);

                if ($stmt->execute()) {
                    $response['status'] = "success";
                    $response['message'] = "Franchise added successfully!";
                } else {
                    $response['status'] = "error";
                    $response['message'] = "Failed to add franchise: " . $stmt->error;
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