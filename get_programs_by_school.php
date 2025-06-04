<?php
header("Content-Type: application/json");
include 'db_connect.php';

$response = array();

if ($_SERVER['REQUEST_METHOD'] === 'GET') {
    $schID = $_GET['schID'] ?? '';

    if (empty($schID)) {
        $response['status'] = "error";
        $response['message'] = "School ID (schID) is required.";
    } else {
        // Query to get programs associated with a school via the frapro table
        // We'll select distinct programs to avoid duplicates if a program is linked to multiple franchises under the same school.
        $stmt = $conn->prepare("
            SELECT DISTINCT p.pgID, p.pgName, p.pgStatus
            FROM program p
            INNER JOIN frapro fp ON p.pgID = fp.pgID
            INNER JOIN franchise f ON fp.frID = f.frID
            WHERE f.schID = ?
        ");
        $stmt->bind_param("s", $schID);
        $stmt->execute();
        $result = $stmt->get_result();

        $programs = array();
        if ($result->num_rows > 0) {
            while ($row = $result->fetch_assoc()) {
                $programs[] = $row;
            }
            $response['status'] = "success";
            $response['message'] = "Programs retrieved successfully.";
            $response['programs'] = $programs;
        } else {
            $response['status'] = "success"; // Still 'success' but no data found
            $response['message'] = "No programs found for this school.";
            $response['programs'] = []; // Return an empty array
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