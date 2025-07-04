<?php

header("Content-Type: application/json");
include 'db_connect.php'; // Make sure this path is correct

$response = array();

$conn = new mysqli($servername, $username, $password, $dbname);

if ($conn->connect_error) {
    error_log("DB Connection Failed: " . $conn->connect_error);
    echo json_encode(["status" => "error", "message" => "Database connection failed."]);
    exit();
}

if ($_SERVER['REQUEST_METHOD'] === 'GET') {
    $schID = $_GET['schID'] ?? '';

    if (empty($schID)) {
        $response['status'] = "error";
        $response['message'] = "School ID (schID) is required.";
        echo json_encode($response);
        $conn->close();
        exit();
    }

    // CORRECTED SQL QUERY:
    // Now selecting franchise name (f.frName) and program creation date (p.created_at)
    $sql = "
        SELECT 
            p.pgID, 
            p.pgName, 
            p.pgStatus,
            f.frName,          -- Added: Franchise Name
            p.created_at       -- Added: Program Created Date
        FROM program p
        JOIN frapro fp ON p.pgID = fp.pgID
        JOIN franchise f ON fp.frID = f.frID
        WHERE f.schID = ? 
        AND p.pgStatus = 'Active'
        ORDER BY p.created_at DESC; -- Optional: Order by creation date for consistent listing
    ";

    $stmt = $conn->prepare($sql);
    if ($stmt === false) {
        $response['status'] = "error";
        $response['message'] = "Failed to prepare statement: " . $conn->error;
        echo json_encode($response);
        $conn->close();
        exit();
    }

    $stmt->bind_param("s", $schID);
    $stmt->execute();
    $result = $stmt->get_result();

    $programs = array();
    if ($result->num_rows > 0) {
        while ($row = $result->fetch_assoc()) {
            // Ensure all expected fields are present, even if null in DB
            $row['frName'] = $row['frName'] ?? null;
            $row['created_at'] = $row['created_at'] ?? null;
            $programs[] = $row;
        }
        $response['status'] = "success";
        $response['message'] = "Programs retrieved successfully.";
        $response['programs'] = $programs;
    } else {
        $response['status'] = "success"; // Still success, just 0 programs
        $response['message'] = "No active programs found for this school.";
        $response['programs'] = []; // Empty array
    }

    $stmt->close();

} else {
    $response['status'] = "error";
    $response['message'] = "Invalid request method. Only GET is allowed.";
}

echo json_encode($response);
$conn->close();

?>