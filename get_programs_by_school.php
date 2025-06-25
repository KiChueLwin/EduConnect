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

    // This query fetches programs associated with the given school ID.
    // It joins program, frapro, and franchise tables.
    $sql = "
        SELECT DISTINCT p.pgID, p.pgName, p.pgStatus
        FROM program p
        JOIN frapro fp ON p.pgID = fp.pgID
        JOIN franchise f ON fp.frID = f.frID
        WHERE f.schID = ? AND p.pgStatus = 'Active'; -- Assuming you only want active programs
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