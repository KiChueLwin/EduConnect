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
    $catStatus = unquoteAndTrimString($_GET['catStatus'] ?? 'Active'); 

    // Validate required field
    if (empty($schID)) {
        $response['status'] = "error";
        $response['message'] = "School ID (schID) is required to fetch category count.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    
    $stmt = $conn->prepare("SELECT COUNT(catID) AS category_count FROM category WHERE schID = ? AND catStatus = ?");
    if ($stmt === false) {
        error_log("Failed to prepare statement for category count query: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare the category count query statement.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    
    $stmt->bind_param("ss", $schID, $catStatus);

    
    if ($stmt->execute()) {
        $result = $stmt->get_result();
        $row = $result->fetch_assoc();
        $categoryCount = $row['category_count'] ?? 0;

        $response['status'] = "success";
        $response['message'] = "Post Category count fetched successfully.";
        $response['count'] = (int)$categoryCount; // Ensure count is an integer
    } else {
        error_log("Error executing category count query: " . $stmt->error);
        $response['status'] = "error";
        $response['message'] = "Failed to retrieve post category count: " . $stmt->error;
    }

    $stmt->close();

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only GET is allowed.";
}

echo json_encode($response);
$conn->close();

?>