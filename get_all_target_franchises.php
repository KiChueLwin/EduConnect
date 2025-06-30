<?php

ini_set('display_errors', 0);
ini_set('display_startup_errors', 0);
error_reporting(E_ALL);

header("Content-Type: application/json");

include 'db_connect.php'; // Your database connection details

$response = array();

$conn = new mysqli($servername, $username, $password, $dbname);

if ($conn->connect_error) {
    error_log("DB Connection Failed: " . $conn->connect_error);
    $response['status'] = "error";
    $response['message'] = "Database connection failed.";
    echo json_encode($response);
    exit();
}

if ($_SERVER['REQUEST_METHOD'] === 'GET') {
    // Get schID from the request
    $schID = $_GET['schID'] ?? '';

    if (empty($schID)) {
        $response['status'] = "error";
        $response['message'] = "School ID (schID) is required to fetch franchises.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $franchises = array();

    // Query to fetch all active franchises for the given school ID.
    $sql = "SELECT frID, frName FROM franchise WHERE schID = ? AND frStatus = 'Active' ORDER BY frName ASC";
    $stmt = $conn->prepare($sql);

    if ($stmt === false) {
        error_log("get_all_target_franchises.php: Failed to prepare statement: " . $conn->error);
        $response['status'] = "error";
        $response['message'] = "Failed to prepare query.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $stmt->bind_param("s", $schID);
    $stmt->execute();
    $result = $stmt->get_result();

    if ($result) {
        if ($result->num_rows > 0) {
            while ($row = $result->fetch_assoc()) {
                $franchises[] = $row;
            }
            $response['status'] = "success";
            $response['message'] = "Franchises fetched successfully for school ID: $schID.";
            $response['franchises'] = $franchises;
        } else {
            $response['status'] = "success";
            $response['message'] = "No active franchises found for the given school ID: $schID.";
            $response['franchises'] = [];
        }
        $result->free();
    } else {
        error_log("get_all_target_franchises.php: Query failed: " . $stmt->error);
        $response['status'] = "error";
        $response['message'] = "Failed to fetch franchises.";
    }

    $stmt->close();

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only GET is allowed.";
}

echo json_encode($response);
$conn->close();

?>
