<?php
header("Content-Type: application/json");
include 'db_connect.php';

$response = array();

if ($_SERVER['REQUEST_METHOD'] === 'GET') {
    // Get parameters from the GET request
    $schID = $_GET['schID'] ?? '';
    $frStatus = $_GET['frStatus'] ?? 'Active'; 

    if (empty($schID)) {
        $response['status'] = "error";
        $response['message'] = "School ID (schID) is required.";
    } else {
        // Prepare a SQL statement to select franchises for the given school ID and status
        // Ensure your table and column names match your actual database schema
        $stmt = $conn->prepare("SELECT frID, frName, frAddress, frPhone, frGmail, frStatus, schID, adminID FROM franchise WHERE schID = ? AND frStatus = ?");
        $stmt->bind_param("ss", $schID, $frStatus);
        $stmt->execute();
        $result = $stmt->get_result();

        $franchises = array();
        if ($result->num_rows > 0) {
            while ($row = $result->fetch_assoc()) {
                $franchises[] = $row;
            }
            $response['status'] = "success";
            $response['message'] = "Franchises retrieved successfully.";
            $response['franchises'] = $franchises;
        } else {
            $response['status'] = "success"; // Still 'success' but no data found
            $response['message'] = "No active franchises found for this school.";
            $response['franchises'] = []; // Return an empty array
        }
        $stmt->close();
    }
} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only GET requests are allowed.";
}

echo json_encode($response);
$conn->close();
?>