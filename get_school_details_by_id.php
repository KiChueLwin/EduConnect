<?php

header("Content-Type: application/json");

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
        
        $stmt = $conn->prepare("SELECT schID, schName, schLogo, schCreateDate, schColor FROM school WHERE schID = ?"); // Added schColor back for completeness

        if ($stmt === false) {
            $response['status'] = "error";
            $response['message'] = "Failed to prepare statement: " . $conn->error;
        } else {
            $stmt->bind_param("s", $schoolId);
            $stmt->execute();
            $result = $stmt->get_result();

            if ($result->num_rows > 0) {
                $school = $result->fetch_assoc();
                
                // --- CRITICAL DEBUGGING LINES START HERE ---
                error_log("DEBUG PHP: --- Processing School ID: " . $schoolId . " ---");
                error_log("DEBUG PHP: Raw schLogo from DB: '" . ($school['schLogo'] ?? 'NULL/NotSet') . "' (Type: " . gettype($school['schLogo']) . ")");
                error_log("DEBUG PHP: Is schLogo empty() in PHP? " . (empty($school['schLogo']) ? 'Yes' : 'No'));
                error_log("DEBUG PHP: Boolean evaluation of schLogo in PHP? " . (!!$school['schLogo'] ? 'True' : 'False')); // Explicitly force boolean conversion
                // --- CRITICAL DEBUGGING LINES END HERE ---

                $response['status'] = "success";
                $response['message'] = "School details retrieved successfully.";
                
                $base_logo_url = "http://10.0.2.2:8080/CommunicationBookAPI/"; 
                $logo_full_url = null;

                if (!empty($school['schLogo'])) { // This is equivalent to your ternary check, but perhaps more explicit
                     $logo_full_url = $base_logo_url . $school['schLogo'];
                     error_log("DEBUG PHP: Constructed logo_full_url: " . $logo_full_url);
                } else {
                    error_log("DEBUG PHP: schLogo was empty, logo_full_url remains null. Setting placeholder in Android.");
                }

                $response['school'] = [
                    "id" => $school['schID'],
                    "name" => $school['schName'], 
                    "created_date" => $school['schCreateDate'],
                    "theme_color" => $school['schColor'],
                    "logo_url" => $logo_full_url
                ];
            } else {
                $response['status'] = "error";
                $response['message'] = "School not found.";
            }
            $stmt->close();
        }
    }
} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only GET is allowed.";
}

echo json_encode($response);
$conn->close();

?>