<?php


ini_set('display_errors', 0); 
ini_set('display_startup_errors', 0); 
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
 * This is crucial for handling potential quotes and extra spaces from multipart/form-data.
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


if ($_SERVER['REQUEST_METHOD'] === 'GET') {
    
    $schID = unquoteAndTrimString($_GET['schID'] ?? '');
    
    $parStatus = unquoteAndTrimString($_GET['parStatus'] ?? 'Active');


    if (empty($schID)) {
        $response['status'] = "error";
        $response['message'] = "School ID (schID) is required to fetch parents.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    
    $sql = "SELECT parID, parName, parPhone, parNRC, parAddress, parGmail, parStatus, parProfile, schID
            FROM parents
            WHERE schID = ? AND parStatus = ?";

    $stmt = $conn->prepare($sql);

    if ($stmt === false) {
        error_log("Failed to prepare statement for parents query: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare the parent query statement.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    
    $stmt->bind_param("ss", $schID, $parStatus);

    
    if ($stmt->execute()) {
        $result = $stmt->get_result(); 
        $parents = array(); 

        
        if ($result->num_rows > 0) {
            
            while ($row = $result->fetch_assoc()) {

                // Apply unquoteAndTrimString to each string field fetched from the database
                $cleanedParID = unquoteAndTrimString($row['parID'] ?? '');
                $cleanedParName = unquoteAndTrimString($row['parName'] ?? '');
                $cleanedParPhone = unquoteAndTrimString($row['parPhone'] ?? '');
                $cleanedParNRC = unquoteAndTrimString($row['parNRC'] ?? '');
                $cleanedParAddress = unquoteAndTrimString($row['parAddress'] ?? '');
                $cleanedParGmail = unquoteAndTrimString($row['parGmail'] ?? '');
                $cleanedParStatus = unquoteAndTrimString($row['parStatus'] ?? '');
                $cleanedParProfilePath = unquoteAndTrimString($row['parProfile'] ?? ''); 
                $cleanedSchID = unquoteAndTrimString($row['schID'] ?? '');

               
                $profile_url = null;
                if (!empty($cleanedParProfilePath)) {
                    $profile_url = $base_url . $cleanedParProfilePath;
                }

                
                $parents[] = array(
                    'parID' => $cleanedParID,
                    'parName' => $cleanedParName,
                    'parPhone' => $cleanedParPhone,
                    'parNRC' => $cleanedParNRC,
                    'parAddress' => $cleanedParAddress,
                    'parGmail' => $cleanedParGmail,
                    'parStatus' => $cleanedParStatus,
                    'parProfile' => $profile_url,
                    'schID' => $cleanedSchID 
                );
            }
            
            $response['status'] = "success";
            $response['message'] = "Parents fetched successfully.";
            $response['parents'] = $parents;
        } else {
            // No parents found, but the query itself was successful.
            $response['status'] = "success";
            $response['message'] = "No active parents found for the provided school ID.";
            $response['parents'] = array(); 
        }
    } else {
        // Error occurred during statement execution.
        error_log("Error executing statement for parents query: " . $stmt->error);
        $response['status'] = "error";
        $response['message'] = "Failed to retrieve parents from the database: " . $stmt->error;
    }

    $stmt->close(); 

} else {
    // Handle invalid request method
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only GET is allowed.";
}

echo json_encode($response); 
$conn->close();

?>