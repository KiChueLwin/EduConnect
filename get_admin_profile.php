<?php

header("Content-Type: application/json");
include 'db_connect.php'; // Your database connection file

$response = array();

// Establish database connection
$conn = new mysqli($servername, $username, $password, $dbname);

if ($conn->connect_error) {
    error_log("DB Connection Failed: " . $conn->connect_error);
    echo json_encode(["status" => "error", "message" => "Database connection failed."]);
    exit();
}

if ($_SERVER['REQUEST_METHOD'] === 'GET') {
    // Expect admin_id from GET parameter
    $adminId = $_GET['admin_id'] ?? '';

    if (empty($adminId)) {
        $response['status'] = "error";
        $response['message'] = "Admin ID is missing.";
    } else {
        // Prepare statement to prevent SQL injection
        $stmt = $conn->prepare("SELECT adminID, adminName, adminGmail, adminPhone, adminStatus, adminProfile, schID FROM admin WHERE adminID = ?");

        if ($stmt === false) {
            $response['status'] = "error";
            $response['message'] = "Failed to prepare statement: " . $conn->error;
        } else {
            // Bind the admin ID parameter
            $stmt->bind_param("s", $adminId); // 's' indicates string type
            
            // Execute the prepared statement
            $stmt->execute();
            
            // Get the result set
            $result = $stmt->get_result();

            if ($result->num_rows > 0) {
                // Fetch the associative array for the admin details
                $admin = $result->fetch_assoc();
                
                $response['status'] = "success";
                $response['message'] = "Admin profile retrieved successfully.";
                $response['admin'] = [
                    "id" => $admin['adminID'],
                    "name" => $admin['adminName'],
                    "gmail" => $admin['adminGmail'],
                    "phone" => $admin['adminPhone'],
                    "status" => $admin['adminStatus'],
                    "school_id" => $admin['schID'],
                    // Construct full URL for the profile picture.
                    // Assuming adminProfile field stores relative path like 'uploads/admin_profiles/...'
                    // Adjust the base URL if needed.
                    "profile_url" => ($admin['adminProfile'] ? "http://10.0.2.2:8080/CommunicationBookAPI/" . $admin['adminProfile'] : null)
                ];
            } else {
                $response['status'] = "error";
                $response['message'] = "Admin not found.";
            }
            // Close the statement
            $stmt->close();
        }
    }
} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only GET is allowed.";
}

// Encode the response array to JSON and output it
echo json_encode($response);

// Close the database connection
$conn->close();

?>