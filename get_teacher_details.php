<?php


ini_set('display_errors', 1);
ini_set('display_startup_errors', 1);
error_reporting(E_ALL);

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

/**
 * Function to safely unquote and trim a string.
 * This is crucial for handling potential quotes and extra spaces that might be
 * stored in the database or sent from the client.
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
    return $str;
}

// Check if the request method is GET
if ($_SERVER['REQUEST_METHOD'] === 'GET') {
    // Get trID from the GET request and clean it
    $trID = unquoteAndTrimString($_GET['trID'] ?? '');

    // debugs log
    error_log("DEBUG PHP (get_teacher_details.php): Received trID: '" . $trID . "' (length: " . strlen($trID) . ")");
    
    // Validate trID
    if (empty($trID)) {
        $response['status'] = "error";
        $response['message'] = "Teacher ID (trID) is required to fetch details.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    
    $sql = "SELECT trID, trName, trPosition, trMail, trStatus, trProfile, schID 
            FROM teacher 
            WHERE trID = ?";

    $stmt = $conn->prepare($sql);

    if ($stmt === false) {
        error_log("Failed to prepare statement: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare the teacher details query statement.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    
    $stmt->bind_param("s", $trID);

    // Execute the statement
    if ($stmt->execute()) {
        $result = $stmt->get_result();

        if ($result->num_rows > 0) {
            $row = $result->fetch_assoc();

            
            error_log("DEBUG PHP (get_teacher_details.php): Raw DB row: " . json_encode($row));
            

            // Clean the data fetched from the database 
            $cleanedTrID = unquoteAndTrimString($row['trID'] ?? '');
            $cleanedTrName = unquoteAndTrimString($row['trName'] ?? '');
            $cleanedTrPosition = unquoteAndTrimString($row['trPosition'] ?? '');
            $cleanedTrMail = unquoteAndTrimString($row['trMail'] ?? '');
            $cleanedTrStatus = unquoteAndTrimString($row['trStatus'] ?? '');
            $cleanedSchID = unquoteAndTrimString($row['schID'] ?? '');
            $cleanedTrProfilePath = unquoteAndTrimString($row['trProfile'] ?? '');

            // Construct the full profile URL
            $profile_url = null;
            if (!empty($cleanedTrProfilePath)) {
                $profile_url = $base_url . $cleanedTrProfilePath;
            }

            // Create the teacher details array
            $teacherDetails = array(
                'trID' => $cleanedTrID,
                'trName' => $cleanedTrName,
                'trPosition' => $cleanedTrPosition,
                'trMail' => $cleanedTrMail,
                'trStatus' => $cleanedTrStatus,
                'trProfile' => $profile_url,
                'schID' => $cleanedSchID 
            );

            $response['status'] = "success";
            $response['message'] = "Teacher details fetched successfully.";
            $response['teacher'] = $teacherDetails; 
        } else {
            $response['status'] = "error"; 
            $response['message'] = "Teacher not found with the provided ID.";
        }
    } else {
        error_log("Error executing statement: " . $stmt->error);
        $response['status'] = "error";
        $response['message'] = "Failed to retrieve teacher details: " . $stmt->error;
    }

    $stmt->close(); 

} else {
    
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only GET is allowed.";
}

echo json_encode($response); 
$conn->close(); 

?>
