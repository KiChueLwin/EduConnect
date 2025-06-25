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

    
    if (empty($schID)) {
        $response['status'] = "error";
        $response['message'] = "School ID (schID) is required to fetch active post categories.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    
    $sql = "SELECT catID, catName, catStatus, schID FROM category WHERE schID = ? AND catStatus = 'Active' ORDER BY catName ASC";

    $stmt = $conn->prepare($sql);

    if ($stmt === false) {
        error_log("Failed to prepare statement for active category query: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare the active category query statement.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    
    $stmt->bind_param("s", $schID);

    
    if ($stmt->execute()) {
        $result = $stmt->get_result();
        $categories = array();

        if ($result->num_rows > 0) {
            while ($row = $result->fetch_assoc()) {
                
                $categories[] = array(
                    'catID' => unquoteAndTrimString($row['catID']),
                    'catName' => unquoteAndTrimString($row['catName']),
                    'catStatus' => unquoteAndTrimString($row['catStatus']),
                    'schID' => unquoteAndTrimString($row['schID'])
                );
            }
            $response['status'] = "success";
            $response['message'] = "Active Post Categories fetched successfully.";
            $response['categories'] = $categories;
        } else {
            $response['status'] = "success";
            $response['message'] = "No active post categories found for the provided school ID.";
            $response['categories'] = array(); 
        }
    } else {
        error_log("Error executing statement for active category query: " . $stmt->error);
        $response['status'] = "error";
        $response['message'] = "Failed to retrieve active post categories from the database: " . $stmt->error;
    }

    $stmt->close();

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only GET is allowed.";
}

echo json_encode($response);
$conn->close();

?>