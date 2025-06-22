<?php


ini_set('display_errors', 1);
ini_set('display_startup_errors', 1);
error_reporting(E_ALL);

header("Content-Type: application/json"); 

include 'db_connect.php';

$response = array();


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
 * This is crucial for handling potential quotes and extra spaces that might be
 * stored in the database or sent from the client (e.g., from Android's multipart/form-data).
 * It removes quotes from the beginning and end of the string, then trims any whitespace.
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
    return $str; // Return as is if not a string
}

// Check if the request method is GET
if ($_SERVER['REQUEST_METHOD'] === 'GET') {
    
    $schID = unquoteAndTrimString($_GET['schID'] ?? '');
    
    $trStatus = unquoteAndTrimString($_GET['trStatus'] ?? 'Active');

    // --- DEBUGGING LOGS 
    error_log("DEBUG PHP (get_teachers.php): Received schID (from GET, cleaned): '" . $schID . "' (length: " . strlen($schID) . ")");
    error_log("DEBUG PHP (get_teachers.php): Received trStatus (from GET, cleaned): '" . $trStatus . "' (length: " . strlen($trStatus) . ")");
    


    
    if (empty($schID)) {
        $response['status'] = "error";
        $response['message'] = "School ID (schID) is required to fetch teachers.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    
    $sql = "SELECT trID, trName, trPosition, trMail, trStatus, trProfile 
            FROM teacher 
            WHERE schID = ? AND trStatus = ?";

    $stmt = $conn->prepare($sql);

    if ($stmt === false) {
        error_log("Failed to prepare statement: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare the teacher query statement.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // Bind parameters: 'ss' 
    $stmt->bind_param("ss", $schID, $trStatus);

    // Execute the prepared statement.
    if ($stmt->execute()) {
        $result = $stmt->get_result(); 
        $teachers = array(); // Initialize an empty array to hold teacher data

        
        if ($result->num_rows > 0) {
            
            while ($row = $result->fetch_assoc()) {
                
                
                error_log("DEBUG PHP (get_teachers.php): Raw DB row: " . json_encode($row));
                

               
                $cleanedTrID = unquoteAndTrimString($row['trID'] ?? '');
                $cleanedTrName = unquoteAndTrimString($row['trName'] ?? '');
                $cleanedTrPosition = unquoteAndTrimString($row['trPosition'] ?? '');
                $cleanedTrMail = unquoteAndTrimString($row['trMail'] ?? '');
                $cleanedTrStatus = unquoteAndTrimString($row['trStatus'] ?? '');
                $cleanedTrProfilePath = unquoteAndTrimString($row['trProfile'] ?? ''); // Clean the profile path too

                
                $profile_url = null;
                if (!empty($cleanedTrProfilePath)) {
                    
                    $profile_url = $base_url . $cleanedTrProfilePath;
                }

                
                $teachers[] = array(
                    'trID' => $cleanedTrID,
                    'trName' => $cleanedTrName,
                    'trPosition' => $cleanedTrPosition,
                    'trMail' => $cleanedTrMail,
                    'trStatus' => $cleanedTrStatus,
                    'trProfile' => $profile_url 
                );
            }


            // Set success response with fetched teachers.
            $response['status'] = "success";
            $response['message'] = "Teachers fetched successfully.";
            $response['teachers'] = $teachers;
        } else {

            
            $response['status'] = "success";
            $response['message'] = "No active teachers found for the provided school ID.";
            $response['teachers'] = array(); 
        }
    } else {
        


        error_log("Error executing statement: " . $stmt->error);
        $response['status'] = "error";
        $response['message'] = "Failed to retrieve teachers from the database: " . $stmt->error;
    }

    $stmt->close();  

} else {
    
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only GET is allowed.";
}

echo json_encode($response); 
$conn->close(); 

?>
