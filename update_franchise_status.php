<?php
header("Content-Type: application/json");
include 'db_connect.php';

$response = array();

if ($_SERVER['REQUEST_METHOD'] === 'POST') {
    // Get data from $_POST superglobal
    $frID = $_POST['frID'] ?? '';
    $frStatus = $_POST['frStatus'] ?? ''; // Expected to be "Inactive"

    if (empty($frID) || empty($frStatus)) {
        $response['status'] = "error";
        $response['message'] = "Franchise ID (frID) and Status (frStatus) are required.";
    } else {
        // Prepare an update statement
        $stmt = $conn->prepare("UPDATE franchise SET frStatus = ? WHERE frID = ?");
        // Ensure frID exists in your database and frStatus is a valid value for your column
        $stmt->bind_param("ss", $frStatus, $frID);

        if ($stmt->execute()) {
            if ($stmt->affected_rows > 0) {
                $response['status'] = "success";
                $response['message'] = "Franchise status updated successfully!";
            } else {
                $response['status'] = "error";
                $response['message'] = "No franchise found with the provided ID, or status is already '$frStatus'.";
            }
        } else {
            $response['status'] = "error";
            $response['message'] = "Failed to update franchise status: " . $stmt->error;
        }
        $stmt->close();
    }
} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only POST requests are allowed.";
}

echo json_encode($response);
$conn->close();
?>