<?php
header("Content-Type: application/json");
include 'db_connect.php'; 

$response = array();

if ($_SERVER['REQUEST_METHOD'] === 'GET') {
    $frID = $_GET['frID'] ?? '';

    if (empty($frID)) {
        $response['status'] = "error";
        $response['message'] = "Franchise ID (frID) is required.";
    } else {
        $stmt = $conn->prepare("SELECT frID, frName, frAddress, frPhone, frGmail, frStatus, schID, adminID FROM franchise WHERE frID = ?");
        $stmt->bind_param("s", $frID);
        $stmt->execute();
        $result = $stmt->get_result();

        if ($result->num_rows > 0) {
            $franchise = $result->fetch_assoc();
            $response['status'] = "success";
            $response['message'] = "Franchise details retrieved successfully.";
            $response['franchise'] = $franchise;
        } else {
            $response['status'] = "error"; 
            $response['message'] = "Franchise not found with ID: " . $frID;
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