<?php

header("Content-Type: application/json");

// Include your database connection details. Make sure this file contains:
// $servername, $username, $password, $dbname
include 'db_connect.php'; 

$response = array();

// Establish database connection
$conn = new mysqli($servername, $username, $password, $dbname);

if ($conn->connect_error) {
    // Log the error for debugging purposes (check your server's error logs)
    error_log("DB Connection Failed: " . $conn->connect_error);
    // Return a generic error message to the client for security
    echo json_encode(["status" => "error", "message" => "Database connection failed."]);
    exit(); // Stop script execution
}

if ($_SERVER['REQUEST_METHOD'] === 'GET') {
    // Expect schID from GET parameter, matching your database column name
    $schoolId = $_GET['schID'] ?? '';

    if (empty($schoolId)) {
        $response['status'] = "error";
        $response['message'] = "School ID is missing.";
    } else {
        // Prepare the SQL statement to prevent SQL injection
        // IMPORTANT: Added 'schCreateDate' to the SELECT statement as per your DB schema.
        // Using exact column names from your table: schID, schName, schAddress, etc.
        $stmt = $conn->prepare("SELECT schID, schName, schAddress, schContact, schLogo, schCreateDate FROM school WHERE schID = ?");

        if ($stmt === false) {
            $response['status'] = "error";
            $response['message'] = "Failed to prepare statement: " . $conn->error;
        } else {
            // Bind the school ID parameter to the prepared statement
            // 's' indicates the parameter is a string
            $stmt->bind_param("s", $schoolId);
            
            // Execute the prepared statement
            $stmt->execute();
            
            // Get the result set from the executed statement
            $result = $stmt->get_result();

            if ($result->num_rows > 0) {
                // Fetch the associative array for the school details
                $school = $result->fetch_assoc();
                
                $response['status'] = "success";
                $response['message'] = "School details retrieved successfully.";
                $response['school'] = [
                    "id" => $school['schID'],
                    "name" => $school['schName'], // Retrieved school name
                    
                    
                    "created_date" => $school['schCreateDate'], // Map schCreateDate from DB to 'created_date' in JSON
                    // Construct full URL for the logo. Adjust the base URL if needed.
                    // Assuming schLogo field stores relative path like 'uploads/school_logos/...'
                    "logo_url" => ($school['schLogo'] ? "http://10.0.2.2:8080/CommunicationBookAPI/" . $school['schLogo'] : null)
                ];
            } else {
                $response['status'] = "error";
                $response['message'] = "School not found.";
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