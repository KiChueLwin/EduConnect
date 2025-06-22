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
    $stStatus = unquoteAndTrimString($_GET['stStatus'] ?? 'Active'); 

    if (empty($schID)) {
        $response['status'] = "error";
        $response['message'] = "School ID (schID) is required to fetch students.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    
    $sql = "SELECT stID, stName, stDob, stAddress, stGmail, stStatus, stProfile, parID, schID
            FROM student
            WHERE schID = ? AND stStatus = ?";

    $stmt = $conn->prepare($sql);

    if ($stmt === false) {
        error_log("Failed to prepare statement for student query: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare the student query statement.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $stmt->bind_param("ss", $schID, $stStatus);

    if ($stmt->execute()) {
        $result = $stmt->get_result();
        $students = array();

        if ($result->num_rows > 0) {
            while ($row = $result->fetch_assoc()) {
                // Apply unquoteAndTrimString to each string field fetched from the database.
                $cleanedStID = unquoteAndTrimString($row['stID'] ?? '');
                $cleanedStName = unquoteAndTrimString($row['stName'] ?? '');
                $cleanedStDob = unquoteAndTrimString($row['stDob'] ?? '');
                $cleanedStAddress = unquoteAndTrimString($row['stAddress'] ?? '');
                $cleanedStGmail = unquoteAndTrimString($row['stGmail'] ?? '');
                $cleanedStStatus = unquoteAndTrimString($row['stStatus'] ?? '');
                $cleanedStProfilePath = unquoteAndTrimString($row['stProfile'] ?? '');
                $cleanedParID = unquoteAndTrimString($row['parID'] ?? '');
                $cleanedSchID = unquoteAndTrimString($row['schID'] ?? '');

                // Construct the full profile URL if 'stProfile' path exists.
                $profile_url = null;
                if (!empty($cleanedStProfilePath)) {
                    $profile_url = $base_url . $cleanedStProfilePath;
                }

                $students[] = array(
                    'stID' => $cleanedStID,
                    'stName' => $cleanedStName,
                    'stDob' => $cleanedStDob,
                    'stAddress' => $cleanedStAddress,
                    'stGmail' => $cleanedStGmail,
                    'stStatus' => $cleanedStStatus,
                    'stProfile' => $profile_url, 
                    'parID' => $cleanedParID,
                    'schID' => $cleanedSchID
                );
            }
            $response['status'] = "success";
            $response['message'] = "Students fetched successfully.";
            $response['students'] = $students;
        } else {
            $response['status'] = "success";
            $response['message'] = "No active students found for the provided school ID.";
            $response['students'] = array(); 
        }
    } else {
        error_log("Error executing statement for student query: " . $stmt->error);
        $response['status'] = "error";
        $response['message'] = "Failed to retrieve students from the database: " . $stmt->error;
    }

    $stmt->close();
} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only GET is allowed.";
}

echo json_encode($response);
$conn->close();

?>